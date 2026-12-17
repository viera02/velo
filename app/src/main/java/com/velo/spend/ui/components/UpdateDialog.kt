package com.velo.spend.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.velo.spend.R
import com.velo.spend.data.util.AppUpdateChecker
import com.velo.spend.data.util.AppUpdateManager
import com.velo.spend.data.util.InstallLaunchResult
import com.velo.spend.data.util.ReleaseInfo
import com.velo.spend.data.util.UpdateErrorReason
import com.velo.spend.data.util.UpdateState
import com.velo.spend.ui.theme.LocalVeloTheme
import java.io.File
import java.util.Locale

fun formatFileSizeMb(bytes: Long): String {
    if (bytes <= 0L) return ""
    val mb = bytes.toDouble() / (1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f MB", mb)
}

fun launchApkInstallWithFeedback(
    context: Context,
    apkFile: File,
    onNeedPermission: () -> Unit
) {
    when (AppUpdateManager.launchInstaller(context, apkFile)) {
        InstallLaunchResult.LAUNCHED -> Unit
        InstallLaunchResult.NEEDS_UNKNOWN_SOURCES_PERMISSION -> onNeedPermission()
        InstallLaunchResult.FILE_MISSING,
        InstallLaunchResult.FAILED -> {
            Toast.makeText(context, context.getString(R.string.update_install_failed), Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
fun UpdateAvailableBanner(
    release: ReleaseInfo,
    isDownloading: Boolean,
    isReady: Boolean,
    progress: Float?,
    onOpenDialog: () -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalVeloTheme.current
    VeloCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenDialog() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 11.dp, bottom = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdateAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.update_banner_title, release.version),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        isDownloading && progress != null -> stringResource(R.string.update_downloading_pct, (progress * 100).toInt())
                        isDownloading -> stringResource(R.string.update_downloading)
                        isReady -> stringResource(R.string.update_banner_ready)
                        else -> stringResource(R.string.update_banner_sub)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!isDownloading) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun AppUpdateDialog(
    updateState: UpdateState,
    release: ReleaseInfo,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val theme = LocalVeloTheme.current
    var showPermissionPrompt by remember { mutableStateOf(false) }
    var showFullNotes by remember(release.tagName) { mutableStateOf(false) }
    val formattedNotes = remember(release.notes) { AppUpdateChecker.formatReleaseNotes(release.notes) }

    val isDownloading = updateState is UpdateState.Downloading && updateState.release.tagName == release.tagName
    val readyPath = (updateState as? UpdateState.ReadyToInstall)
        ?.takeIf { it.release.tagName == release.tagName }
        ?.apkPath
    val errorState = (updateState as? UpdateState.Error)
        ?.takeIf { it.release == null || it.release.tagName == release.tagName }

    fun triggerInstall(apkFile: File) {
        launchApkInstallWithFeedback(
            context = ctx,
            apkFile = apkFile,
            onNeedPermission = { showPermissionPrompt = true }
        )
    }

    AlertDialog(
        onDismissRequest = {
            if (!isDownloading) onDismiss()
        },
        title = {
            Text(stringResource(R.string.update_dialog_title, release.version))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val sizeLabel = formatFileSizeMb(release.apkSizeBytes)
                if (sizeLabel.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.update_dialog_meta, release.apkName, sizeLabel),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (!formattedNotes.isEmpty) {
                    Surface(
                        color = theme.recessedSurface,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .heightIn(max = if (showFullNotes) 260.dp else 210.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 13.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.update_whats_new).uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!showFullNotes) {
                                formattedNotes.shortHighlights.forEach { bullet ->
                                    UpdateBulletRow(text = bullet)
                                }
                            } else {
                                formattedNotes.sections.forEachIndexed { idx, sec ->
                                    if (!sec.heading.isNullOrBlank()) {
                                        if (idx > 0) Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = sec.heading,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    sec.items.forEach { item ->
                                        UpdateBulletRow(text = item)
                                    }
                                }
                            }
                            if (formattedNotes.hasMoreDetail) {
                                Text(
                                    text = stringResource(
                                        if (showFullNotes) R.string.update_show_less
                                        else R.string.update_show_full_notes
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { showFullNotes = !showFullNotes }
                                        .padding(vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                if (isDownloading) {
                    val dl = updateState as UpdateState.Downloading
                    val prog = dl.progress
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (prog != null) {
                            LinearProgressIndicator(
                                progress = { prog },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape)
                            )
                            Text(
                                text = stringResource(
                                    R.string.update_downloading_progress,
                                    (prog * 100).toInt(),
                                    formatFileSizeMb(dl.downloadedBytes),
                                    formatFileSizeMb(dl.totalBytes)
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape)
                            )
                            Text(
                                text = stringResource(R.string.update_downloading),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (showPermissionPrompt) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.update_unknown_sources_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (errorState != null) {
                    val errText = when (errorState.reason) {
                        UpdateErrorReason.CHECKSUM_MISMATCH -> stringResource(R.string.update_error_checksum)
                        UpdateErrorReason.INVALID_APK -> stringResource(R.string.update_error_invalid_apk)
                        UpdateErrorReason.NO_APK -> stringResource(R.string.update_error_no_apk)
                        UpdateErrorReason.INSTALL_FAILED -> stringResource(R.string.update_install_failed)
                        UpdateErrorReason.NETWORK -> stringResource(R.string.update_error_network)
                    }
                    Text(
                        text = errText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            when {
                showPermissionPrompt -> {
                    Button(onClick = {
                        showPermissionPrompt = false
                        AppUpdateManager.openUnknownSourcesSettings(ctx)
                    }) {
                        Text(stringResource(R.string.update_allow_installs))
                    }
                }
                isDownloading -> {
                    TextButton(onClick = { AppUpdateManager.cancelDownload() }) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
                readyPath != null -> {
                    Button(onClick = { triggerInstall(File(readyPath)) }) {
                        Text(stringResource(R.string.update_install_now))
                    }
                }
                else -> {
                    Button(onClick = {
                        AppUpdateManager.downloadAndInstall(ctx, release) { apkFile ->
                            triggerInstall(apkFile)
                        }
                    }) {
                        Text(stringResource(R.string.update_download_install))
                    }
                }
            }
        },
        dismissButton = {
            if (!isDownloading) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        runCatching {
                            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release.htmlUrl)))
                        }
                    }) {
                        Text(stringResource(R.string.update_view_github))
                    }
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.action_close))
                    }
                }
            }
        }
    )
}

@Composable
private fun UpdateBulletRow(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .padding(top = 7.dp)
                .size(5.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}
