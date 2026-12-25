package com.velo.spend.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.veloDataStore by preferencesDataStore(name = "velo_prefs")

data class AppSettings(
    val themeKey: String = "obsidian_emerald",
    val appIconKey: String = "wallet",
    val hideBalances: Boolean = false,
    val showSpendableHero: Boolean = false,
    val defaultCurrency: String = "VND",
    val languageTag: String = "",
    val pinCode: String = "",
    val biometricEnabled: Boolean = false,
    val autoApproveNotifications: Boolean = false,
    val paydayCycleEnabled: Boolean = true,
    val paydayDay: Int = 25,
    val paydayShiftBusinessDay: Boolean = true,
    val paydayHolidayRegion: String = "vn",
    val remindersEnabled: Boolean = true,
    val lastBackupMillis: Long = 0L,
    val lastReminderDateIso: String = "",
    val lastWalletId: Long = 0L,
    val seeded: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val starterChecklistDismissed: Boolean = false,
    val dismissedTips: Set<String> = emptySet(),
    val autoCheckUpdates: Boolean = true,
    val lastUpdateCheckMillis: Long = 0L,
    val dismissedUpdateTag: String = "",
    val disabledBankPackages: Set<String> = emptySet(),
    val customBankApps: Map<String, String> = emptyMap(),
    val bankWalletOverrides: Map<String, Long> = emptyMap(),
    val dismissedRecapCycle: String = ""
)

class VeloPrefs(private val context: Context) {
    private object Keys {
        val THEME = stringPreferencesKey("theme_key")
        val APP_ICON = stringPreferencesKey("app_icon_key")
        val HIDE_BALANCES = booleanPreferencesKey("hide_balances")
        val SHOW_SPENDABLE_HERO = booleanPreferencesKey("show_spendable_hero")
        val CURRENCY = stringPreferencesKey("default_currency")
        val LANGUAGE_TAG = stringPreferencesKey("language_tag")
        val PIN_CODE = stringPreferencesKey("pin_code")
        val BIOMETRIC = booleanPreferencesKey("biometric_enabled")
        val AUTO_APPROVE_NOTIF = booleanPreferencesKey("auto_approve_notif")
        val PAYDAY_CYCLE_ENABLED = booleanPreferencesKey("payday_cycle_enabled")
        val PAYDAY_DAY = intPreferencesKey("payday_day")
        val PAYDAY_SHIFT_BIZ = booleanPreferencesKey("payday_shift_biz")
        val PAYDAY_HOLIDAY_REGION = stringPreferencesKey("payday_holiday_region_v1")
        val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
        val LAST_BACKUP_MILLIS = longPreferencesKey("last_backup_millis")
        val LAST_REMINDER_DATE = stringPreferencesKey("last_reminder_date")
        val LAST_WALLET_ID = longPreferencesKey("last_wallet_id")
        val SEEDED = booleanPreferencesKey("seeded_v1")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed_v1")
        val STARTER_CHECKLIST_DISMISSED = booleanPreferencesKey("starter_checklist_dismissed_v1")
        val DISMISSED_TIPS = stringSetPreferencesKey("dismissed_tips_v1")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates_v1")
        val LAST_UPDATE_CHECK_MILLIS = longPreferencesKey("last_update_check_millis_v1")
        val DISMISSED_UPDATE_TAG = stringPreferencesKey("dismissed_update_tag_v1")
        val DISABLED_BANK_PACKAGES = stringSetPreferencesKey("disabled_bank_packages_v1")
        val CUSTOM_BANK_APPS = stringSetPreferencesKey("custom_bank_apps_v1")
        val BANK_WALLET_OVERRIDES = stringSetPreferencesKey("bank_wallet_overrides_v1")
        val DISMISSED_RECAP_CYCLE = stringPreferencesKey("dismissed_recap_cycle_v1")
    }

    val settingsFlow: Flow<AppSettings> = context.veloDataStore.data.map { p ->
        val alreadyOnboarded = p[Keys.ONBOARDING_COMPLETED] ?: (p[Keys.SEEDED] ?: false)
        val savedCurrency = p[Keys.CURRENCY] ?: "VND"
        val defaultHolidayRegion = p[Keys.PAYDAY_HOLIDAY_REGION]
            ?: if (savedCurrency.equals("VND", ignoreCase = true)) "vn" else "none"
        AppSettings(
            themeKey = p[Keys.THEME] ?: "obsidian_emerald",
            appIconKey = p[Keys.APP_ICON] ?: "wallet",
            hideBalances = p[Keys.HIDE_BALANCES] ?: false,
            showSpendableHero = p[Keys.SHOW_SPENDABLE_HERO] ?: false,
            defaultCurrency = savedCurrency,
            languageTag = p[Keys.LANGUAGE_TAG] ?: "",
            pinCode = p[Keys.PIN_CODE] ?: "",
            biometricEnabled = p[Keys.BIOMETRIC] ?: false,
            autoApproveNotifications = p[Keys.AUTO_APPROVE_NOTIF] ?: false,
            paydayCycleEnabled = p[Keys.PAYDAY_CYCLE_ENABLED] ?: true,
            paydayDay = p[Keys.PAYDAY_DAY] ?: 25,
            paydayShiftBusinessDay = p[Keys.PAYDAY_SHIFT_BIZ] ?: true,
            paydayHolidayRegion = defaultHolidayRegion,
            remindersEnabled = p[Keys.REMINDERS_ENABLED] ?: true,
            lastBackupMillis = p[Keys.LAST_BACKUP_MILLIS] ?: 0L,
            lastReminderDateIso = p[Keys.LAST_REMINDER_DATE] ?: "",
            lastWalletId = p[Keys.LAST_WALLET_ID] ?: 0L,
            seeded = p[Keys.SEEDED] ?: false,
            onboardingCompleted = alreadyOnboarded,
            starterChecklistDismissed = p[Keys.STARTER_CHECKLIST_DISMISSED] ?: alreadyOnboarded,
            dismissedTips = p[Keys.DISMISSED_TIPS] ?: emptySet(),
            autoCheckUpdates = p[Keys.AUTO_CHECK_UPDATES] ?: true,
            lastUpdateCheckMillis = p[Keys.LAST_UPDATE_CHECK_MILLIS] ?: 0L,
            dismissedUpdateTag = p[Keys.DISMISSED_UPDATE_TAG] ?: "",
            disabledBankPackages = p[Keys.DISABLED_BANK_PACKAGES] ?: emptySet(),
            customBankApps = parseCustomBankApps(p[Keys.CUSTOM_BANK_APPS] ?: emptySet()),
            bankWalletOverrides = parseBankWalletOverrides(p[Keys.BANK_WALLET_OVERRIDES] ?: emptySet()),
            dismissedRecapCycle = p[Keys.DISMISSED_RECAP_CYCLE] ?: ""
        )
    }

    suspend fun getSettingsOnce(): AppSettings = settingsFlow.first()

    suspend fun setTheme(key: String) {
        context.veloDataStore.edit { it[Keys.THEME] = key }
    }

    suspend fun setAppIcon(key: String) {
        context.veloDataStore.edit { it[Keys.APP_ICON] = key }
    }

    suspend fun setHideBalances(hide: Boolean) {
        context.veloDataStore.edit { it[Keys.HIDE_BALANCES] = hide }
    }

    suspend fun setShowSpendableHero(showSpendable: Boolean) {
        context.veloDataStore.edit { it[Keys.SHOW_SPENDABLE_HERO] = showSpendable }
    }

    suspend fun setDefaultCurrency(currency: String) {
        context.veloDataStore.edit { it[Keys.CURRENCY] = currency.uppercase() }
    }

    suspend fun setLanguageTag(tag: String) {
        context.veloDataStore.edit { it[Keys.LANGUAGE_TAG] = tag }
    }

    suspend fun setPaydayCycle(
        enabled: Boolean,
        day: Int,
        shiftBusinessDay: Boolean,
        holidayRegion: String? = null
    ) {
        context.veloDataStore.edit {
            it[Keys.PAYDAY_CYCLE_ENABLED] = enabled
            it[Keys.PAYDAY_DAY] = day.coerceIn(1, 28)
            it[Keys.PAYDAY_SHIFT_BIZ] = shiftBusinessDay
            if (holidayRegion != null) {
                it[Keys.PAYDAY_HOLIDAY_REGION] = holidayRegion
            }
        }
    }

    suspend fun setPaydayHolidayRegion(regionCode: String) {
        context.veloDataStore.edit {
            it[Keys.PAYDAY_HOLIDAY_REGION] = regionCode.trim().lowercase()
        }
    }

    suspend fun setRemindersEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.REMINDERS_ENABLED] = enabled }
    }

    suspend fun setLastBackupMillis(millis: Long) {
        context.veloDataStore.edit { it[Keys.LAST_BACKUP_MILLIS] = millis }
    }

    suspend fun setLastReminderDateIso(dateIso: String) {
        context.veloDataStore.edit { it[Keys.LAST_REMINDER_DATE] = dateIso }
    }

    suspend fun setPinCode(pin: String) {
        context.veloDataStore.edit { it[Keys.PIN_CODE] = pin }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.BIOMETRIC] = enabled }
    }

    suspend fun setAutoApproveNotifications(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.AUTO_APPROVE_NOTIF] = enabled }
    }

    suspend fun setLastWalletId(walletId: Long) {
        context.veloDataStore.edit { it[Keys.LAST_WALLET_ID] = walletId }
    }

    suspend fun markSeeded() {
        context.veloDataStore.edit { it[Keys.SEEDED] = true }
    }

    suspend fun setStarterChecklistDismissed(dismissed: Boolean) {
        context.veloDataStore.edit { it[Keys.STARTER_CHECKLIST_DISMISSED] = dismissed }
    }

    suspend fun dismissFeatureTip(tipId: String) {
        context.veloDataStore.edit { prefs ->
            val current = prefs[Keys.DISMISSED_TIPS] ?: emptySet()
            prefs[Keys.DISMISSED_TIPS] = current + tipId
        }
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.AUTO_CHECK_UPDATES] = enabled }
    }

    suspend fun setLastUpdateCheckMillis(millis: Long) {
        context.veloDataStore.edit { it[Keys.LAST_UPDATE_CHECK_MILLIS] = millis }
    }

    suspend fun setDismissedUpdateTag(tag: String) {
        context.veloDataStore.edit { it[Keys.DISMISSED_UPDATE_TAG] = tag }
    }

    suspend fun setDismissedRecapCycle(cycleKey: String) {
        context.veloDataStore.edit { it[Keys.DISMISSED_RECAP_CYCLE] = cycleKey }
    }

    suspend fun setBankPackageEnabled(pkg: String, enabled: Boolean) {
        context.veloDataStore.edit { prefs ->
            val current = prefs[Keys.DISABLED_BANK_PACKAGES] ?: emptySet()
            prefs[Keys.DISABLED_BANK_PACKAGES] = if (enabled) current - pkg else current + pkg
        }
    }

    suspend fun addCustomBankApp(pkg: String, label: String) {
        val cleanPkg = pkg.trim()
        val cleanLabel = label.trim().ifBlank { cleanPkg.substringAfterLast('.') }.replace("|", " ")
        if (cleanPkg.isEmpty()) return
        context.veloDataStore.edit { prefs ->
            val current = parseCustomBankApps(prefs[Keys.CUSTOM_BANK_APPS] ?: emptySet()).toMutableMap()
            current[cleanPkg] = cleanLabel
            prefs[Keys.CUSTOM_BANK_APPS] = current.entries.map { "${it.key}|${it.value}" }.toSet()
            val disabled = prefs[Keys.DISABLED_BANK_PACKAGES] ?: emptySet()
            prefs[Keys.DISABLED_BANK_PACKAGES] = disabled - cleanPkg
        }
    }

    suspend fun removeCustomBankApp(pkg: String) {
        val cleanPkg = pkg.trim()
        if (cleanPkg.isEmpty()) return
        context.veloDataStore.edit { prefs ->
            val current = parseCustomBankApps(prefs[Keys.CUSTOM_BANK_APPS] ?: emptySet()).toMutableMap()
            current.remove(cleanPkg)
            prefs[Keys.CUSTOM_BANK_APPS] = current.entries.map { "${it.key}|${it.value}" }.toSet()
            val disabled = prefs[Keys.DISABLED_BANK_PACKAGES] ?: emptySet()
            prefs[Keys.DISABLED_BANK_PACKAGES] = disabled - cleanPkg
        }
    }

    private fun parseCustomBankApps(raw: Set<String>): Map<String, String> {
        if (raw.isEmpty()) return emptyMap()
        val out = LinkedHashMap<String, String>(raw.size)
        for (entry in raw) {
            val idx = entry.indexOf('|')
            if (idx > 0) {
                val pkg = entry.substring(0, idx).trim()
                val label = entry.substring(idx + 1).trim()
                if (pkg.isNotEmpty()) out[pkg] = label.ifBlank { pkg.substringAfterLast('.') }
            }
        }
        return out
    }

    suspend fun setBankWalletOverride(pkg: String, walletId: Long) {
        if (pkg.isBlank() || walletId <= 0L) return
        context.veloDataStore.edit { prefs ->
            val current = parseBankWalletOverrides(prefs[Keys.BANK_WALLET_OVERRIDES] ?: emptySet()).toMutableMap()
            current[pkg] = walletId
            prefs[Keys.BANK_WALLET_OVERRIDES] = current.entries.map { "${it.key}=${it.value}" }.toSet()
        }
    }

    private fun parseBankWalletOverrides(raw: Set<String>): Map<String, Long> {
        if (raw.isEmpty()) return emptyMap()
        val out = LinkedHashMap<String, Long>(raw.size)
        for (entry in raw) {
            val idx = entry.indexOf('=')
            if (idx > 0) {
                val pkg = entry.substring(0, idx)
                val id = entry.substring(idx + 1).toLongOrNull()
                if (id != null && id > 0L) out[pkg] = id
            }
        }
        return out
    }

    suspend fun completeOnboarding(
        currency: String,
        languageTag: String,
        themeKey: String,
        paydayEnabled: Boolean,
        paydayDay: Int,
        holidayRegion: String = if (currency.equals("VND", ignoreCase = true)) "vn" else "none"
    ) {
        context.veloDataStore.edit {
            val wasSeeded = it[Keys.SEEDED] ?: false
            it[Keys.CURRENCY] = currency.uppercase()
            it[Keys.LANGUAGE_TAG] = languageTag
            it[Keys.THEME] = themeKey
            it[Keys.PAYDAY_CYCLE_ENABLED] = paydayEnabled
            it[Keys.PAYDAY_DAY] = paydayDay.coerceIn(1, 28)
            it[Keys.PAYDAY_HOLIDAY_REGION] = holidayRegion.trim().lowercase()
            it[Keys.ONBOARDING_COMPLETED] = true
            if (!wasSeeded && it[Keys.STARTER_CHECKLIST_DISMISSED] == null) {
                it[Keys.STARTER_CHECKLIST_DISMISSED] = false
            }
        }
    }
}
