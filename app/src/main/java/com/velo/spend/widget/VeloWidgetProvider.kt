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
import com.velo.spend.data.util.CurrencyRegistry
import com.velo.spend.data.util.HolidayCalendar
import com.velo.spend.data.util.LocaleHelper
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
                val lCtx = LocaleHelper.wrapContext(context, settings.languageTag)
                val baseCurrency = settings.defaultCurrency
                val hide = settings.hideBalances
                val wallets = dao.getWalletsOnce()
                val walletsById = wallets.associateBy { it.id }
                val txs = dao.getAllTransactionsOnce()
                val today = LocalDate.now()
                val pdEnabled = settings.paydayCycleEnabled
                val pdDay = settings.paydayDay
                val pdShift = settings.paydayShiftBusinessDay
                val holidayCal = HolidayCalendar.fromCode(settings.paydayHolidayRegion)
                val curCycleKey = PaydayCycle.cycleKeyForDate(today, pdEnabled, pdDay, pdShift, holidayCal)

                var totalBase = 0L
                for (w in wallets.filter { it.includeInTotal }) {
                    var bal = w.initialBalance
                    for (tx in txs) {
                        when (tx.type) {
                            "income" -> if (tx.walletId == w.id) bal += tx.amount
                            "expense" -> if (tx.walletId == w.id) bal -= tx.amount
                            "transfer" -> {
                                if (tx.walletId == w.id) bal -= tx.amount
                                if (tx.toWalletId == w.id) {
                                    val fromW = walletsById[tx.walletId]
                                    val fromCur = fromW?.currency ?: tx.currency
                                    val fromRate = fromW?.exchangeRateToVnd ?: CurrencyRegistry.defaultRateToVnd(fromCur)
                                    bal += CurrencyRegistry.convertMinor(
                                        amountMinor = tx.amount,
                                        fromCurrency = fromCur,
                                        fromRateToVnd = fromRate,
                                        toCurrency = w.currency,
                                        toRateToVnd = w.exchangeRateToVnd
                                    )
                                }
                            }
                        }
                    }
                    totalBase += CurrencyRegistry.convertMinor(
                        amountMinor = bal,
                        fromCurrency = w.currency,
                        fromRateToVnd = w.exchangeRateToVnd,
                        toCurrency = baseCurrency
                    )
                }
                val cycleSpent = txs.filter { tx ->
                    tx.type == "expense" &&
                        PaydayCycle.cycleKeyForIso(tx.dateIso, pdEnabled, pdDay, pdShift, holidayCal) == curCycleKey
                }.sumOf { tx ->
                    val w = walletsById[tx.walletId]
                    val fromCur = w?.currency ?: tx.currency
                    val fromRate = w?.exchangeRateToVnd ?: CurrencyRegistry.defaultRateToVnd(fromCur)
                    CurrencyRegistry.convertMinor(
                        amountMinor = tx.amount,
                        fromCurrency = fromCur,
                        fromRateToVnd = fromRate,
                        toCurrency = baseCurrency
                    )
                }
                val spentLabel = lCtx.getString(
                    if (pdEnabled) R.string.widget_spent_cycle else R.string.widget_spent_month
                )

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
                        setTextViewText(R.id.widget_title, lCtx.getString(R.string.widget_title_label))
                        setTextViewText(R.id.widget_add_btn, lCtx.getString(R.string.widget_add_btn))
                        setTextViewText(R.id.widget_balance, formatMoney(totalBase, baseCurrency, hide = hide))
                        setTextViewText(R.id.widget_month_spent, "$spentLabel ${formatMoney(cycleSpent, baseCurrency, hide = hide)}")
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
