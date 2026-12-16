package com.velo.spend.data.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

data class AppIconOption(
    val key: String,
    val label: String,
    val subtitle: String,
    val aliasClassName: String
)

object AppIconManager {
    val options: List<AppIconOption> = listOf(
        AppIconOption(
            key = "wallet",
            label = "Dark Wallet",
            subtitle = "Obsidian · Emerald",
            aliasClassName = "com.velo.spend.LauncherWallet"
        ),
        AppIconOption(
            key = "wallet_ivory",
            label = "Ivory Wallet",
            subtitle = "Alabaster · Ink",
            aliasClassName = "com.velo.spend.LauncherWalletIvory"
        ),
        AppIconOption(
            key = "velo_v",
            label = "Sculpted V",
            subtitle = "Obsidian · Monogram",
            aliasClassName = "com.velo.spend.LauncherVDark"
        ),
        AppIconOption(
            key = "velo_v_ivory",
            label = "Ivory V",
            subtitle = "Editorial · Monogram",
            aliasClassName = "com.velo.spend.LauncherVIvory"
        ),
        AppIconOption(
            key = "velo_2d",
            label = "2D Kinetic",
            subtitle = "Classic Dual-Arc",
            aliasClassName = "com.velo.spend.Launcher2D"
        )
    )

    fun optionForKey(key: String): AppIconOption =
        options.firstOrNull { it.key == key } ?: options.first()

    /**
     * Switches the active launcher icon alias safely:
     * enables the chosen alias FIRST so the app always has an active launcher entry,
     * then disables all other aliases using DONT_KILL_APP.
     */
    fun applyIcon(context: Context, key: String) {
        val target = optionForKey(key)
        val pm = context.packageManager
        val pkg = context.packageName

        runCatching {
            val enableComp = ComponentName(pkg, target.aliasClassName)
            pm.setComponentEnabledSetting(
                enableComp,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            for (opt in options) {
                if (opt.key != target.key) {
                    val disableComp = ComponentName(pkg, opt.aliasClassName)
                    val current = pm.getComponentEnabledSetting(disableComp)
                    if (current != PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
                        pm.setComponentEnabledSetting(
                            disableComp,
                            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                            PackageManager.DONT_KILL_APP
                        )
                    }
                }
            }
        }
    }
}
