package com.velo.spend.data.util

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import java.util.Locale

data class AppLanguageOption(
    val tag: String, // "" = system default, "en" = English, "vi" = Vietnamese
    val nativeLabel: String
)

/**
 * Per-app locale helper supporting Android 8–15 cleanly without requiring AppCompat:
 * - API 33+: delegates to the official system [LocaleManager] (syncs with Android per-app language settings).
 * - API 26–32: mirrors the chosen tag in a tiny synchronous SharedPreferences file so
 *   [MainActivity.attachBaseContext], widgets, and reminder notifications apply the exact locale.
 */
object LocaleHelper {
    private const val PREF_NAME = "velo_locale_sync"
    private const val KEY_LANG = "language_tag"

    val supportedLanguages: List<AppLanguageOption> = listOf(
        AppLanguageOption(tag = "", nativeLabel = ""), // resolved via string resource "System Default"
        AppLanguageOption(tag = "en", nativeLabel = "English"),
        AppLanguageOption(tag = "vi", nativeLabel = "Tiếng Việt")
    )

    fun getSavedTagSync(context: Context): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val mgr = context.getSystemService(LocaleManager::class.java)
            val appLocales = mgr?.applicationLocales
            if (appLocales != null && !appLocales.isEmpty) {
                val lang = appLocales[0]?.language.orEmpty()
                if (lang == "en" || lang == "vi") return lang
            }
        }
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LANG, "")
            .orEmpty()
    }

    fun persistTagSync(context: Context, tag: String) {
        val clean = normalizeTag(tag)
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANG, clean)
            .apply()
    }

    fun applyLanguage(context: Context, tag: String, activityToRecreate: Activity? = null) {
        val clean = normalizeTag(tag)
        val previous = getSavedTagSync(context)
        persistTagSync(context, clean)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val mgr = context.getSystemService(LocaleManager::class.java)
            val targetList = if (clean.isEmpty()) {
                LocaleList.getEmptyLocaleList()
            } else {
                LocaleList.forLanguageTags(clean)
            }
            if (mgr != null && mgr.applicationLocales != targetList) {
                mgr.applicationLocales = targetList
            }
        } else {
            val locale = resolveLocale(clean)
            Locale.setDefault(locale)
            if (previous != clean) {
                activityToRecreate?.recreate()
            }
        }
    }

    /** Wraps [base] with the configured app locale (used in Activity.attachBaseContext, widgets, and reminders). */
    fun wrapContext(base: Context, explicitTag: String? = null): Context {
        val tag = normalizeTag(explicitTag ?: getSavedTagSync(base))
        if (tag.isEmpty()) return base
        val locale = resolveLocale(tag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLocales(LocaleList(locale))
        return base.createConfigurationContext(config)
    }

    fun activeLocale(context: Context): Locale {
        val locales = context.resources.configuration.locales
        return if (!locales.isEmpty) locales[0] else Locale.getDefault()
    }

    fun resolveLocale(tag: String): Locale {
        val clean = normalizeTag(tag)
        if (clean.isNotEmpty()) return Locale.forLanguageTag(clean)
        val sysLocales = runCatching { Resources.getSystem().configuration.locales }.getOrNull()
        return if (sysLocales != null && !sysLocales.isEmpty) sysLocales[0] else Locale.getDefault()
    }

    private fun normalizeTag(tag: String): String = when (tag.trim().lowercase(Locale.US)) {
        "en", "en-us", "en-gb" -> "en"
        "vi", "vi-vn" -> "vi"
        else -> ""
    }
}
