package com.velo.spend.service

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.velo.spend.MainActivity
import com.velo.spend.R
import com.velo.spend.data.db.VeloDatabase
import com.velo.spend.data.prefs.VeloPrefs
import com.velo.spend.data.util.CurrencyRegistry
import com.velo.spend.data.util.LocaleHelper
import com.velo.spend.ui.components.formatCompactMoney
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Calendar

object VeloReminderManager {
    private const val CHANNEL_ID = "velo_reminders"
    private const val NOTIF_ID_BILLS = 4101
    private const val NOTIF_ID_MATURITY = 4102
    const val ACTION_DAILY_CHECK = "com.velo.spend.ACTION_DAILY_REMINDER_CHECK"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val existing = mgr.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val lCtx = LocaleHelper.wrapContext(context)
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    lCtx.getString(R.string.reminder_channel_name),
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = lCtx.getString(R.string.reminder_channel_desc)
                }
                mgr.createNotificationChannel(channel)
            }
        }
    }

    fun scheduleDailyCheck(context: Context) {
        runCatching {
            val alarm = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, VeloReminderReceiver::class.java).apply {
                action = ACTION_DAILY_CHECK
            }
            val pi = PendingIntent.getBroadcast(
                context,
                4100,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 9)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                if (timeInMillis <= System.currentTimeMillis()) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            alarm.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                cal.timeInMillis,
                AlarmManager.INTERVAL_DAY,
                pi
            )
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Checks active recurring bills due within 3 days and term savings maturing within 7 days.
     * Returns count of reminders dispatched.
     */
    suspend fun checkAndNotify(context: Context, force: Boolean = false): Int {
        val prefs = VeloPrefs(context)
        val settings = prefs.getSettingsOnce()
        if (!force && !settings.remindersEnabled) return 0
        if (!hasNotificationPermission(context)) return 0

        val today = LocalDate.now()
        val todayIso = today.toString()
        if (!force && settings.lastReminderDateIso == todayIso) return 0

        ensureChannel(context)
        val lCtx = LocaleHelper.wrapContext(context, settings.languageTag)
        val baseCurrency = settings.defaultCurrency
        val dao = VeloDatabase.get(context).dao()
        val recurring = dao.getActiveRecurringOnce().filter { it.type == "expense" }
        val wallets = dao.getWalletsOnce()
        val walletsById = wallets.associateBy { it.id }

        val dueBills = recurring.mapNotNull { rec ->
            val due = runCatching { LocalDate.parse(rec.nextDueDateIso) }.getOrNull() ?: return@mapNotNull null
            val daysUntil = ChronoUnit.DAYS.between(today, due)
            if (daysUntil <= 3L) rec to daysUntil else null
        }.sortedBy { it.second }

        val maturingDeposits = wallets.filter { it.role == "savings" && it.maturityDateIso.isNotBlank() }
            .mapNotNull { w ->
                val mat = runCatching { LocalDate.parse(w.maturityDateIso) }.getOrNull() ?: return@mapNotNull null
                val daysUntil = ChronoUnit.DAYS.between(today, mat)
                if (daysUntil in 0L..7L) w to daysUntil else null
            }.sortedBy { it.second }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            context,
            4105,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nm = NotificationManagerCompat.from(context)
        var sentCount = 0

        if (dueBills.isNotEmpty()) {
            val totalDueBase = dueBills.sumOf { (b, _) ->
                val w = walletsById[b.walletId]
                val cur = w?.currency ?: baseCurrency
                val rate = w?.exchangeRateToVnd ?: CurrencyRegistry.defaultRateToVnd(cur)
                CurrencyRegistry.convertMinor(b.amount, cur, rate, baseCurrency)
            }
            val title = if (dueBills.size == 1) {
                val (b, d) = dueBills.first()
                when {
                    d < 0L -> lCtx.getString(R.string.reminder_bill_overdue, b.title)
                    d == 0L -> lCtx.getString(R.string.reminder_bill_today, b.title)
                    d == 1L -> lCtx.getString(R.string.reminder_bill_tomorrow, b.title)
                    else -> lCtx.getString(R.string.reminder_bill_in_days, b.title, d)
                }
            } else {
                lCtx.getString(
                    R.string.reminder_bills_multi,
                    dueBills.size,
                    formatCompactMoney(totalDueBase, baseCurrency)
                )
            }
            val body = dueBills.take(3).joinToString(" · ") { (b, d) ->
                val billCur = walletsById[b.walletId]?.currency ?: baseCurrency
                val whenStr = when {
                    d < 0L -> lCtx.getString(R.string.reminder_when_overdue)
                    d == 0L -> lCtx.getString(R.string.reminder_when_today)
                    else -> lCtx.getString(R.string.reminder_when_in_days, d)
                }
                "${b.title} (${formatCompactMoney(b.amount, billCur)}, $whenStr)"
            }
            val notif = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(contentPi)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()
            runCatching { nm.notify(NOTIF_ID_BILLS, notif) }
            sentCount++
        }

        if (maturingDeposits.isNotEmpty()) {
            val (w, d) = maturingDeposits.first()
            val title = if (d == 0L) {
                lCtx.getString(R.string.reminder_matures_today, w.name)
            } else {
                lCtx.getString(R.string.reminder_matures_in_days, w.name, d)
            }
            val body = lCtx.getString(R.string.reminder_maturity_body, w.maturityDateIso)
            val notif = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle(title)
                .setContentText(body)
                .setContentIntent(contentPi)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()
            runCatching { nm.notify(NOTIF_ID_MATURITY, notif) }
            sentCount++
        }

        if (sentCount > 0 || !force) {
            prefs.setLastReminderDateIso(todayIso)
        }
        return sentCount
    }
}

class VeloReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            VeloReminderManager.scheduleDailyCheck(context)
            BankNotificationListener.requestRebindIfPermitted(context)
        }
        if (action == VeloReminderManager.ACTION_DAILY_CHECK || action == Intent.ACTION_BOOT_COMPLETED) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    VeloReminderManager.checkAndNotify(context, force = false)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
