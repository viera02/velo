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
    val tag: String, // "" = system default, "en", "vi", "es", "ja", "ko", "zh-CN"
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
        AppLanguageOption(tag = "vi", nativeLabel = "Tiếng Việt"),
        AppLanguageOption(tag = "es", nativeLabel = "Español"),
        AppLanguageOption(tag = "ja", nativeLabel = "日本語"),
        AppLanguageOption(tag = "ko", nativeLabel = "한국어"),
        AppLanguageOption(tag = "zh-CN", nativeLabel = "简体中文")
    )

    fun getSavedTagSync(context: Context): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val mgr = context.getSystemService(LocaleManager::class.java)
            val appLocales = mgr?.applicationLocales
            if (appLocales != null && !appLocales.isEmpty) {
                val loc = appLocales[0]
                if (loc != null) {
                    val normalized = normalizeTag(loc.toLanguageTag())
                    if (normalized.isNotEmpty()) return normalized
                }
            }
        }
        return normalizeTag(
            context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .getString(KEY_LANG, "")
                .orEmpty()
        )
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

    fun normalizeTag(tag: String): String {
        val low = tag.trim().lowercase(Locale.US).replace('_', '-')
        return when {
            low == "en" || low.startsWith("en-") -> "en"
            low == "vi" || low.startsWith("vi-") -> "vi"
            low == "es" || low.startsWith("es-") -> "es"
            low == "ja" || low.startsWith("ja-") -> "ja"
            low == "ko" || low.startsWith("ko-") -> "ko"
            low == "zh" || low.startsWith("zh-") -> "zh-CN"
            else -> ""
        }
    }
}
