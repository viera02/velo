package com.velo.spend.data.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

@Immutable
sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class UpToDate(val checkedAtMillis: Long) : UpdateState
    data class Available(val release: ReleaseInfo) : UpdateState
    data class Downloading(
        val release: ReleaseInfo,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : UpdateState {
        val progress: Float?
            get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else null
    }
    data class ReadyToInstall(val release: ReleaseInfo, val apkPath: String) : UpdateState
    data class Error(val reason: UpdateErrorReason, val detail: String = "", val release: ReleaseInfo? = null) : UpdateState
}

enum class UpdateErrorReason {
    NETWORK,
    NO_APK,
    CHECKSUM_MISMATCH,
    INVALID_APK,
    INSTALL_FAILED
}

enum class InstallLaunchResult {
    LAUNCHED,
    NEEDS_UNKNOWN_SOURCES_PERMISSION,
    FILE_MISSING,
    FAILED
}

object AppUpdateManager {

    private const val UPDATES_DIR_NAME = "updates"
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 20_000
    private const val MAX_REDIRECTS = 6

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    @Volatile
    private var downloadJob: Job? = null

    @Volatile
    private var checkJob: Job? = null

    @Volatile
    private var pendingInstallApkPath: String? = null

    fun currentVersionName(context: Context): String = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                context.packageName,
                android.content.pm.PackageManager.PackageInfoFlags.of(0)
            ).versionName
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }
    }.getOrNull().orEmpty().ifBlank { "1.2.2" }

    fun cleanupStaleApks(context: Context) {
        scope.launch {
            runCatching {
                val current = currentVersionName(context)
                val dir = File(context.cacheDir, UPDATES_DIR_NAME)
                if (!dir.exists()) return@runCatching
                dir.listFiles()?.forEach { file ->
                    if (file.name.endsWith(".part")) {
                        file.delete()
                    } else if (file.name.endsWith(".apk")) {
                        val ver = file.name.removePrefix("velo-").removeSuffix(".apk")
                        if (!AppUpdateChecker.isNewerVersion(ver, current)) {
                            file.delete()
                        }
                    }
                }
            }
        }
    }

    fun checkForUpdates(
        context: Context,
        silent: Boolean,
        onCheckedTimestamp: ((Long) -> Unit)? = null
    ) {
        val curState = _state.value
        if (curState is UpdateState.Checking || curState is UpdateState.Downloading) return

        checkJob?.cancel()
        val appCtx = context.applicationContext
        val currentVersion = currentVersionName(appCtx)
        if (!silent) {
            _state.value = UpdateState.Checking
        }

        checkJob = scope.launch {
            try {
                val json = fetchString(AppUpdateChecker.LATEST_RELEASE_API_URL, currentVersion)
                val now = System.currentTimeMillis()
                onCheckedTimestamp?.invoke(now)

                val release = AppUpdateChecker.parseReleaseJson(json)
                if (release == null) {
                    if (!silent) {
                        _state.value = UpdateState.Error(UpdateErrorReason.NO_APK)
                    }
                    return@launch
                }

                if (AppUpdateChecker.isNewerVersion(release.version, currentVersion)) {
                    val cachedApk = apkFileFor(appCtx, release)
                    if (cachedApk.exists() && isValidApkFile(cachedApk, release.expectedSha256)) {
                        _state.value = UpdateState.ReadyToInstall(release, cachedApk.absolutePath)
                    } else {
                        _state.value = UpdateState.Available(release)
                    }
                } else {
                    if (!silent) {
                        _state.value = UpdateState.UpToDate(now)
                    } else if (_state.value is UpdateState.Available || _state.value is UpdateState.ReadyToInstall) {
                        _state.value = UpdateState.Idle
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                if (!silent) {
                    _state.value = UpdateState.Error(
                        reason = UpdateErrorReason.NETWORK,
                        detail = t.localizedMessage.orEmpty()
                    )
                }
            }
        }
    }

    fun downloadAndInstall(
        context: Context,
        release: ReleaseInfo,
        onReadyForInstall: (File) -> Unit
    ) {
        downloadJob?.cancel()
        val appCtx = context.applicationContext
        val currentVersion = currentVersionName(appCtx)

        downloadJob = scope.launch {
            val updatesDir = File(appCtx.cacheDir, UPDATES_DIR_NAME).apply { mkdirs() }
            val targetFile = apkFileFor(appCtx, release)
            val partFile = File(updatesDir, "${targetFile.name}.part")

            try {
                if (targetFile.exists() && isValidApkFile(targetFile, release.expectedSha256)) {
                    _state.value = UpdateState.ReadyToInstall(release, targetFile.absolutePath)
                    withContext(Dispatchers.Main) { onReadyForInstall(targetFile) }
                    return@launch
                }

                _state.value = UpdateState.Downloading(release, 0L, release.apkSizeBytes)

                val conn = openFollowingRedirects(release.apkDownloadUrl, currentVersion, acceptJson = false)
                try {
                    val code = conn.responseCode
                    if (code !in 200..299) {
                        error("HTTP $code")
                    }
                    val contentLength = conn.contentLengthLong.takeIf { it > 0L } ?: release.apkSizeBytes
                    val digest = MessageDigest.getInstance("SHA-256")
                    var downloaded = 0L
                    var lastEmitMillis = 0L

                    conn.inputStream.use { input ->
                        FileOutputStream(partFile).use { out ->
                            val buf = ByteArray(16 * 1024)
                            while (true) {
                                if (!isActive) throw CancellationException("Download cancelled")
                                val read = input.read(buf)
                                if (read == -1) break
                                out.write(buf, 0, read)
                                digest.update(buf, 0, read)
                                downloaded += read
                                val now = System.currentTimeMillis()
                                if (now - lastEmitMillis >= 120L || (contentLength > 0L && downloaded >= contentLength)) {
                                    lastEmitMillis = now
                                    _state.value = UpdateState.Downloading(release, downloaded, contentLength)
                                }
                            }
                            out.flush()
                        }
                    }

                    if (!hasApkZipMagic(partFile)) {
                        partFile.delete()
                        _state.value = UpdateState.Error(UpdateErrorReason.INVALID_APK, release = release)
                        return@launch
                    }

                    val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
                    val expectedSha = release.expectedSha256
                    if (!expectedSha.isNullOrBlank() && !actualSha.equals(expectedSha, ignoreCase = true)) {
                        partFile.delete()
                        _state.value = UpdateState.Error(UpdateErrorReason.CHECKSUM_MISMATCH, release = release)
                        return@launch
                    }

                    if (targetFile.exists()) targetFile.delete()
                    if (!partFile.renameTo(targetFile)) {
                        partFile.copyTo(targetFile, overwrite = true)
                        partFile.delete()
                    }

                    // Clean up older APK files in cache
                    updatesDir.listFiles()?.forEach { f ->
                        if (f.absolutePath != targetFile.absolutePath) f.delete()
                    }

                    _state.value = UpdateState.ReadyToInstall(release, targetFile.absolutePath)
                    withContext(Dispatchers.Main) { onReadyForInstall(targetFile) }
                } finally {
                    conn.disconnect()
                }
            } catch (ce: CancellationException) {
                partFile.delete()
                _state.value = UpdateState.Available(release)
                throw ce
            } catch (t: Throwable) {
                partFile.delete()
                _state.value = UpdateState.Error(
                    reason = UpdateErrorReason.NETWORK,
                    detail = t.localizedMessage.orEmpty(),
                    release = release
                )
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
    }

    fun launchInstaller(context: Context, apkFile: File): InstallLaunchResult {
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            return InstallLaunchResult.FILE_MISSING
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            pendingInstallApkPath = apkFile.absolutePath
            return InstallLaunchResult.NEEDS_UNKNOWN_SOURCES_PERMISSION
        }
        pendingInstallApkPath = null
        return runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            InstallLaunchResult.LAUNCHED
        }.getOrElse {
            InstallLaunchResult.FAILED
        }
    }

    fun openUnknownSourcesSettings(context: Context) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        }
    }

    fun resumePendingInstallIfAllowed(context: Context): Boolean {
        val path = pendingInstallApkPath ?: return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            return false
        }
        val file = File(path)
        pendingInstallApkPath = null
        return launchInstaller(context, file) == InstallLaunchResult.LAUNCHED
    }

    private fun apkFileFor(context: Context, release: ReleaseInfo): File {
        val safeVer = release.version.replace(Regex("[^0-9A-Za-z._-]"), "_")
        val dir = File(context.cacheDir, UPDATES_DIR_NAME).apply { mkdirs() }
        return File(dir, "velo-$safeVer.apk")
    }

    private fun isValidApkFile(file: File, expectedSha256: String?): Boolean {
        if (!file.exists() || file.length() < 1024L) return false
        if (!hasApkZipMagic(file)) return false
        if (expectedSha256.isNullOrBlank()) return true
        val actual = sha256OfFile(file) ?: return false
        return actual.equals(expectedSha256, ignoreCase = true)
    }

    private fun hasApkZipMagic(file: File): Boolean = runCatching {
        val header = ByteArray(4)
        file.inputStream().use { it.read(header) == 4 } &&
            header[0] == 0x50.toByte() &&
            header[1] == 0x4B.toByte() &&
            header[2] == 0x03.toByte() &&
            header[3] == 0x04.toByte()
    }.getOrDefault(false)

    private fun sha256OfFile(file: File): String? = runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n == -1) break
                digest.update(buf, 0, n)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()

    private fun fetchString(urlString: String, currentVersion: String): String {
        val conn = openFollowingRedirects(urlString, currentVersion, acceptJson = true)
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                error("HTTP $code")
            }
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun openFollowingRedirects(
        startUrl: String,
        currentVersion: String,
        acceptJson: Boolean
    ): HttpURLConnection {
        var currentUrl = startUrl
        repeat(MAX_REDIRECTS) {
            require(currentUrl.startsWith("https://", ignoreCase = true)) {
                "Refusing non-HTTPS update URL"
            }
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("User-Agent", "Velo-Android/$currentVersion")
                if (acceptJson) {
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                }
            }
            val code = conn.responseCode
            if (code in setOf(
                    HttpURLConnection.HTTP_MOVED_PERM,
                    HttpURLConnection.HTTP_MOVED_TEMP,
                    HttpURLConnection.HTTP_SEE_OTHER,
                    307,
                    308
                )
            ) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) error("Redirect without Location header")
                currentUrl = URL(URL(currentUrl), location).toString()
            } else {
                return conn
            }
        }
        error("Too many redirects while fetching update")
    }
}
