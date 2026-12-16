package com.velo.spend.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.velo.spend.MainActivity
import com.velo.spend.R
import com.velo.spend.data.db.VeloDatabase
import com.velo.spend.data.prefs.VeloPrefs
import com.velo.spend.data.util.PaydayCycle
import com.velo.spend.ui.components.formatMoney
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

class VeloWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_UPDATE_WIDGET) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, VeloWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                updateWidgets(context, mgr, ids)
            }
        }
    }

    private fun updateWidgets(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = VeloDatabase.get(context).dao()
                val settings = VeloPrefs(context).getSettingsOnce()
                val hide = settings.hideBalances
                val wallets = dao.getWalletsOnce()
                val walletsById = wallets.associateBy { it.id }
                val txs = dao.getAllTransactionsOnce()
                val today = LocalDate.now()
                val pdEnabled = settings.paydayCycleEnabled
                val pdDay = settings.paydayDay
                val pdShift = settings.paydayShiftBusinessDay
                val curCycleKey = PaydayCycle.cycleKeyForDate(today, pdEnabled, pdDay, pdShift)

                var totalVnd = 0L
                for (w in wallets.filter { it.includeInTotal }) {
                    var bal = w.initialBalance
                    for (tx in txs) {
                        when (tx.type) {
                            "income" -> if (tx.walletId == w.id) bal += tx.amount
                            "expense" -> if (tx.walletId == w.id) bal -= tx.amount
                            "transfer" -> {
                                if (tx.walletId == w.id) bal -= tx.amount
                                if (tx.toWalletId == w.id) bal += tx.amount
                            }
                        }
                    }
                    totalVnd += (bal * w.exchangeRateToVnd).toLong()
                }
                val cycleSpent = txs.filter { tx ->
                    tx.type == "expense" &&
                        PaydayCycle.cycleKeyForIso(tx.dateIso, pdEnabled, pdDay, pdShift) == curCycleKey
                }.sumOf { tx ->
                    val rate = walletsById[tx.walletId]?.exchangeRateToVnd ?: 1.0
                    (tx.amount * rate).toLong()
                }
                val spentLabel = if (pdEnabled) "Spent this cycle:" else "Spent this month:"

                val openAppIntent = Intent(context, MainActivity::class.java)
                val openAppPending = PendingIntent.getActivity(
                    context,
                    0,
                    openAppIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val addIntent = Intent(context, MainActivity::class.java).apply {
                    putExtra(MainActivity.EXTRA_OPEN_ADD, true)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val addPending = PendingIntent.getActivity(
                    context,
                    1,
                    addIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                for (id in ids) {
                    val views = RemoteViews(context.packageName, R.layout.velo_widget).apply {
                        setTextViewText(R.id.widget_balance, formatMoney(totalVnd, "VND", hide = hide))
                        setTextViewText(R.id.widget_month_spent, "$spentLabel ${formatMoney(cycleSpent, "VND", hide = hide)}")
                        setOnClickPendingIntent(R.id.widget_root, openAppPending)
                        setOnClickPendingIntent(R.id.widget_add_btn, addPending)
                    }
                    mgr.updateAppWidget(id, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_UPDATE_WIDGET = "com.velo.spend.ACTION_UPDATE_WIDGET"
    }
}
