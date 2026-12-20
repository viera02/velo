package com.velo.spend.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import com.velo.spend.VeloApp
import com.velo.spend.data.model.PendingNotificationEntity
import com.velo.spend.data.repo.CaptureInsertResult
import com.velo.spend.data.util.BankCaptureLog
import com.velo.spend.data.util.BankCaptureLogEntry
import com.velo.spend.data.util.BankNotificationParser
import com.velo.spend.data.util.BankParseResult
import com.velo.spend.data.util.ParseSkipReason
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class BankNotificationListener : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onListenerConnected() {
        super.onListenerConnected()
        activeInstance = this
        _isConnected.value = true
        sweepActiveNotifications()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        if (activeInstance === this) activeInstance = null
        _isConnected.value = false
        requestRebindIfPermitted(applicationContext)
    }

    override fun onDestroy() {
        if (activeInstance === this) activeInstance = null
        _isConnected.value = false
        scope.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        scope.launch {
            processNotification(sbn)
        }
    }

    fun sweepActiveNotifications() {
        scope.launch {
            val active = runCatching { activeNotifications }.getOrNull() ?: return@launch
            active.sortedBy { it.postTime }.forEach { sbn ->
                processNotification(sbn)
            }
        }
    }

    private suspend fun processNotification(sbn: StatusBarNotification) {
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return
        val notif = sbn.notification ?: return
        if ((notif.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = notif.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: extras.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
                ?.takeIf { it.isNotEmpty() }
            ?: extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
                ?.mapNotNull { it?.toString()?.trim()?.takeIf(String::isNotEmpty) }
                ?.joinToString("\n")
                .orEmpty()
        if (text.isBlank() && title.isBlank()) return

        val repo = (application as? VeloApp)?.repository ?: return
        val settings = runCatching { repo.prefs.getSettingsOnce() }.getOrNull()
        val disabledPackages = settings?.disabledBankPackages ?: emptySet()
        val customBankApps = settings?.customBankApps ?: emptyMap()
        val postTime = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis()
        val isKnownFinanceApp = BankNotificationParser.knownFinancePackages.containsKey(pkg) ||
            customBankApps.containsKey(pkg)

        when (
            val result = BankNotificationParser.parseWithOutcome(
                pkg = pkg,
                rawTitle = title,
                rawText = text,
                disabledPackages = disabledPackages,
                customFinancePackages = customBankApps
            )
        ) {
            is BankParseResult.Skipped -> {
                if (isKnownFinanceApp && result.reason != ParseSkipReason.EMPTY && result.reason != ParseSkipReason.UNKNOWN_APP) {
                    val outcomeKey = when (result.reason) {
                        ParseSkipReason.PROMO -> "skipped_promo"
                        ParseSkipReason.UNSETTLED -> "skipped_unsettled"
                        ParseSkipReason.NO_AMOUNT -> "skipped_no_amount"
                        ParseSkipReason.TOO_SMALL -> "skipped_too_small"
                        ParseSkipReason.DISABLED_APP -> "skipped_disabled"
                        else -> "skipped_unsettled"
                    }
                    BankCaptureLog.record(
                        applicationContext,
                        BankCaptureLogEntry(
                            id = System.nanoTime(),
                            timestampMillis = postTime,
                            appPackage = pkg,
                            appLabel = result.appLabel,
                            rawTitle = title,
                            rawText = text,
                            outcome = outcomeKey
                        )
                    )
                }
            }
            is BankParseResult.Captured -> {
                val parsed = result.parsed
                val insertOutcome = repo.addOrMergePendingNotification(
                    PendingNotificationEntity(
                        appPackage = parsed.appPackage,
                        appLabel = parsed.appLabel,
                        rawTitle = parsed.title,
                        rawText = parsed.text,
                        detectedType = parsed.detectedType,
                        detectedAmount = parsed.detectedAmount,
                        suggestedCategory = parsed.suggestedCategory,
                        timestampMillis = postTime
                    )
                )
                if (insertOutcome != CaptureInsertResult.DUPLICATE_IGNORED) {
                    BankCaptureLog.record(
                        applicationContext,
                        BankCaptureLogEntry(
                            id = System.nanoTime(),
                            timestampMillis = postTime,
                            appPackage = parsed.appPackage,
                            appLabel = parsed.appLabel,
                            rawTitle = parsed.title,
                            rawText = parsed.text,
                            outcome = if (insertOutcome == CaptureInsertResult.MERGED) "merged" else "captured",
                            detectedAmount = parsed.detectedAmount,
                            detectedType = parsed.detectedType
                        )
                    )
                }
            }
        }
    }

    companion object {
        private val recoveryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        @Volatile
        private var activeInstance: BankNotificationListener? = null

        @Volatile
        private var lastAutoRecoverMillis: Long = 0L

        fun isAccessGranted(context: Context): Boolean {
            return runCatching {
                NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
            }.getOrDefault(false)
        }

        fun requestRebindIfPermitted(context: Context) {
            val appCtx = context.applicationContext
            if (!isAccessGranted(appCtx)) {
                _isConnected.value = false
                return
            }
            val current = activeInstance
            if (current != null && _isConnected.value) {
                current.sweepActiveNotifications()
                return
            }
            val component = ComponentName(appCtx, BankNotificationListener::class.java)
            runCatching { requestRebind(component) }
        }

        /**
         * Ensures the listener is bound and catches up on active notifications.
         * If Android/Samsung left the service in an unbound zombie state after a low-memory
         * kill or recents swipe, falls back once per minute to a component toggle rebind.
         */
        fun ensureConnectedOrRecover(context: Context) {
            val appCtx = context.applicationContext
            if (!isAccessGranted(appCtx)) {
                _isConnected.value = false
                return
            }
            val current = activeInstance
            if (current != null && _isConnected.value) {
                current.sweepActiveNotifications()
                return
            }
            val component = ComponentName(appCtx, BankNotificationListener::class.java)
            runCatching { requestRebind(component) }

            val now = System.currentTimeMillis()
            if (now - lastAutoRecoverMillis < 60_000L) return
            lastAutoRecoverMillis = now

            recoveryScope.launch {
                delay(1_800L)
                if (!_isConnected.value && isAccessGranted(appCtx)) {
                    forceReconnect(appCtx)
                }
            }
        }

        /** Forces Android's NotificationManagerService to drop a stale binding and rebind cleanly. */
        fun forceReconnect(context: Context) {
            val appCtx = context.applicationContext
            if (!isAccessGranted(appCtx)) {
                _isConnected.value = false
                return
            }
            val pm = appCtx.packageManager
            val component = ComponentName(appCtx, BankNotificationListener::class.java)
            runCatching {
                pm.setComponentEnabledSetting(
                    component,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
                pm.setComponentEnabledSetting(
                    component,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
                requestRebind(component)
            }
        }

        fun syncActiveNow(context: Context): Boolean {
            val appCtx = context.applicationContext
            if (!isAccessGranted(appCtx)) return false
            val current = activeInstance
            return if (current != null && _isConnected.value) {
                current.sweepActiveNotifications()
                true
            } else {
                forceReconnect(appCtx)
                false
            }
        }

        fun extractCleanNote(rawText: String): String = BankNotificationParser.extractCleanNote(rawText)

        fun guessCategory(text: String, type: String): String = BankNotificationParser.guessCategory(text, type)
    }
}
