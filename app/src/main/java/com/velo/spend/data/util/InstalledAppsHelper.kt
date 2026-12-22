package com.velo.spend.data.util

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
data class InstalledAppOption(
    val packageName: String,
    val label: String
)

/**
 * Lists user-launchable installed apps using the zero-permission MAIN/LAUNCHER <queries> intent.
 */
object InstalledAppsHelper {
    @Volatile
    private var cachedApps: List<InstalledAppOption>? = null

    /** Fast (<10ms) lookup of installed launchable package names without loading app labels. */
    suspend fun loadLaunchablePackageSet(context: Context): Set<String> = withContext(Dispatchers.IO) {
        cachedApps?.let { return@withContext it.mapTo(HashSet(it.size)) { app -> app.packageName } }
        val pm = context.packageManager
        val selfPkg = context.packageName
        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = runCatching { pm.queryIntentActivities(launcherIntent, 0) }.getOrDefault(emptyList())
        val out = HashSet<String>(resolved.size)
        for (ri in resolved) {
            val pkg = ri.activityInfo?.packageName ?: continue
            if (pkg != selfPkg) out.add(pkg)
        }
        out
    }

    /** Full launchable app list with human-readable labels, cached in memory after first load. */
    suspend fun loadLaunchableApps(context: Context): List<InstalledAppOption> = withContext(Dispatchers.IO) {
        cachedApps?.let { return@withContext it }
        val pm = context.packageManager
        val selfPkg = context.packageName
        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = runCatching { pm.queryIntentActivities(launcherIntent, 0) }.getOrDefault(emptyList())
        val byPkg = LinkedHashMap<String, String>(resolved.size)
        for (ri in resolved) {
            val ai = ri.activityInfo ?: continue
            val pkg = ai.packageName ?: continue
            if (pkg == selfPkg || pkg in byPkg) continue
            val fastLabel = ri.nonLocalizedLabel?.toString()?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: ai.nonLocalizedLabel?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            val label = fastLabel ?: runCatching {
                pm.getApplicationLabel(ai.applicationInfo).toString().trim()
            }.getOrDefault("")
            byPkg[pkg] = label.ifBlank { pkg.substringAfterLast('.') }
        }
        val list = byPkg.entries
            .map { InstalledAppOption(packageName = it.key, label = it.value) }
            .sortedBy { it.label.lowercase() }
        cachedApps = list
        list
    }
}
