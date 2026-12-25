package com.velo.spend.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.velo.spend.R
import com.velo.spend.data.util.CurrencyRegistry
import com.velo.spend.data.util.HolidayCalendar
import com.velo.spend.data.util.InsightEngine
import com.velo.spend.data.util.LocaleHelper
import com.velo.spend.data.util.PaydayCycle
import com.velo.spend.data.util.localizedCategoryName
import com.velo.spend.ui.components.CashflowBarChart
import com.velo.spend.ui.components.DismissibleTipBanner
import com.velo.spend.ui.components.DonutChart
import com.velo.spend.ui.components.DonutSlice
import com.velo.spend.ui.components.EmptyStateCard
import com.velo.spend.ui.components.GuideIconButton
import com.velo.spend.ui.components.InsightStrip
import com.velo.spend.ui.components.LineChartPoint
import com.velo.spend.ui.components.MonthlyBarPoint
import com.velo.spend.ui.components.SectionHeader
import com.velo.spend.ui.components.TrendLineChart
import com.velo.spend.ui.components.VeloCard
import com.velo.spend.ui.components.VeloCycleArrowBar
import com.velo.spend.ui.components.VeloHairline
import com.velo.spend.ui.components.VeloMoneyText
import com.velo.spend.ui.components.VeloSegmentedControl
import com.velo.spend.ui.components.VeloVerticalHairline
import com.velo.spend.ui.components.formatCompactMoney
import com.velo.spend.ui.components.formatMoney
import com.velo.spend.ui.components.resolveCashflowText
import com.velo.spend.ui.components.resolveHeatmapText
import com.velo.spend.ui.components.resolveMoversText
import com.velo.spend.ui.components.resolveNetWorthText
import com.velo.spend.ui.theme.LocalVeloTheme
import com.velo.spend.ui.viewmodel.VeloUiState
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun AnalyticsScreen(
    state: VeloUiState,
    onSelectMonth: (String) -> Unit = {},
    onShiftMonth: (Long) -> Unit = {},
    onInspectCategory: (String) -> Unit = {},
    onQuickAdd: () -> Unit = {},
    onOpenCycleRecap: () -> Unit = {},
    onOpenGuide: () -> Unit = {},
    onDismissTip: () -> Unit = {}
) {
    val theme = LocalVeloTheme.current
    val ctx = LocalContext.current
    val locale = LocaleHelper.activeLocale(ctx)
    val baseCurrency = state.settings.defaultCurrency
    val haptic = LocalHapticFeedback.current
    val hide = state.settings.hideBalances
    var range by remember { mutableStateOf("month") }
    var donutType by remember { mutableStateOf("expense") }
    var selectedSliceIdx by remember(range, donutType) { mutableStateOf<Int?>(null) }
    var selectedBarIdx by remember { mutableStateOf<Int?>(null) }
    var selectedLineIdx by remember { mutableStateOf<Int?>(null) }
    var selectedHeatmapDay by remember(state.selectedMonth, state.settings) { mutableStateOf<LocalDate?>(null) }

    val pdEnabled = state.settings.paydayCycleEnabled
    val pdDay = state.settings.paydayDay
    val pdShift = state.settings.paydayShiftBusinessDay
    val holidayCal = remember(state.settings.paydayHolidayRegion) {
        HolidayCalendar.fromCode(state.settings.paydayHolidayRegion)
    }
    val activeWindow = remember(state.selectedMonth, pdEnabled, pdDay, pdShift, holidayCal) {
        PaydayCycle.windowForKey(state.selectedMonth, pdEnabled, pdDay, pdShift, holidayCal)
    }

    val scopedTxs = remember(state.transactions, state.selectedMonth, range, pdEnabled, pdDay, pdShift, holidayCal) {
        val base = runCatching { YearMonth.parse(state.selectedMonth) }.getOrDefault(YearMonth.now())
        when (range) {
            "month" -> state.transactions.filter {
                PaydayCycle.cycleKeyForIso(it.dateIso, pdEnabled, pdDay, pdShift, holidayCal) == state.selectedMonth
            }
            "3m" -> {
                val allowed = (0L..2L).map { base.minusMonths(it).toString() }.toSet()
                state.transactions.filter {
                    PaydayCycle.cycleKeyForIso(it.dateIso, pdEnabled, pdDay, pdShift, holidayCal) in allowed
                }
            }
            "6m" -> {
                val allowed = (0L..5L).map { base.minusMonths(it).toString() }.toSet()
                state.transactions.filter {
                    PaydayCycle.cycleKeyForIso(it.dateIso, pdEnabled, pdDay, pdShift, holidayCal) in allowed
                }
            }
            else -> state.transactions
        }
    }

    // Previous cycle transactions for Month-over-Month Insights
    val prevCycleTxs = remember(state.transactions, state.selectedMonth, pdEnabled, pdDay, pdShift, holidayCal) {
        val base = runCatching { YearMonth.parse(state.selectedMonth) }.getOrDefault(YearMonth.now())
        val prevKey = base.minusMonths(1).toString()
        state.transactions.filter {
            it.type == "expense" && PaydayCycle.cycleKeyForIso(it.dateIso, pdEnabled, pdDay, pdShift, holidayCal) == prevKey
        }
    }

    fun txBase(amount: Long, walletId: Long, txCurrency: String = baseCurrency): Long {
        val w = state.walletsById[walletId]
        val fromCur = w?.currency ?: txCurrency
        val fromRate = w?.exchangeRateToVnd ?: CurrencyRegistry.defaultRateToVnd(fromCur)
        return CurrencyRegistry.convertMinor(amount, fromCur, fromRate, baseCurrency)
    }

    val totalInc = remember(scopedTxs, state.walletsById, baseCurrency) {
        scopedTxs.filter { it.type == "income" }.sumOf { txBase(it.amount, it.walletId, it.currency) }
    }
    val totalExp = remember(scopedTxs, state.walletsById, baseCurrency) {
        scopedTxs.filter { it.type == "expense" }.sumOf { txBase(it.amount, it.walletId, it.currency) }
    }

    // Smart primary metric: never display absurd -10173% mid-month before payday!
    val hasReasonableSavingsRate = totalInc > 0L && totalInc >= totalExp * 0.25
    val primaryMetricLabel: String
    val primaryMetricValue: String
    val primaryMetricColor: Color
    if (hasReasonableSavingsRate) {
        val rate = ((totalInc - totalExp).toDouble() / totalInc.toDouble() * 100.0)
        primaryMetricLabel = stringResource(R.string.metric_savings_rate)
        primaryMetricValue = String.format(Locale.US, "%+.1f%%", rate)
        primaryMetricColor = if (rate >= 0) theme.incomeColor else theme.expenseColor
    } else if (range == "month" && state.prev3AvgExpense > 0L) {
        val pacePct = (totalExp.toDouble() / state.prev3AvgExpense.toDouble() * 100.0).toInt()
        primaryMetricLabel = stringResource(R.string.metric_vs_3m_pace)
        primaryMetricValue = stringResource(R.string.metric_pct_of_avg, pacePct)
        primaryMetricColor = if (pacePct <= 100) theme.incomeColor else theme.expenseColor
    } else {
        primaryMetricLabel = stringResource(R.string.metric_net_cashflow)
        val net = totalInc - totalExp
        primaryMetricValue = if (hide) "••••" else formatCompactMoney(net, baseCurrency)
        primaryMetricColor = if (net >= 0) theme.incomeColor else theme.expenseColor
    }

    val categoryTotals = remember(scopedTxs, donutType, state.walletsById, baseCurrency) {
        scopedTxs.filter { it.type == donutType }
            .groupBy { it.categoryName }
            .mapValues { (_, list) -> list.sumOf { txBase(it.amount, it.walletId, it.currency) } }
            .entries
            .sortedByDescending { it.value }
    }

    val donutTotal = categoryTotals.sumOf { it.value }
    val palette = listOf(
        Color(0xFFE2C285), Color(0xFF6EE7B7), Color(0xFF93C5FD), Color(0xFFFCA5A5),
        Color(0xFFC4B5FD), Color(0xFFFCD34D), Color(0xFF5EEAD4), Color(0xFFF9A8D4)
    )
    // Group categories beyond top 6 into "Other" so Donut proportions match Legend % 100%!
    val displayBreakdown = remember(categoryTotals) {
        if (categoryTotals.size <= 7) {
            categoryTotals.map { it.key to it.value }
        } else {
            val top6 = categoryTotals.take(6).map { it.key to it.value }
            val otherSum = categoryTotals.drop(6).sumOf { it.value }
            top6 + ("Other" to otherSum)
        }
    }
    val slices = remember(displayBreakdown, state.categoriesByName) {
        displayBreakdown.mapIndexed { idx, (cat, amt) ->
            val col = if (cat == "Other") Color(0xFF64748B)
            else state.categoriesByName[cat]?.colorHex?.let { Color(it) } ?: palette[idx % palette.size]
            DonutSlice(cat, amt, col)
        }
    }

    val monthlyPoints = remember(state.sixMonthCashflow) {
        state.sixMonthCashflow.map { MonthlyBarPoint(it.shortLabel, it.income, it.expense) }
    }
    val netWorthPoints = remember(state.netWorthHistory) {
        state.netWorthHistory.map { LineChartPoint(it.shortLabel, it.balance) }
    }

    val activeDays = remember(scopedTxs) {
        scopedTxs.filter { it.type == "expense" }.map { it.dateIso }.distinct().size.coerceAtLeast(1)
    }
    val dailyAvg = totalExp / activeDays
    val biggestDay = remember(scopedTxs, state.walletsById, baseCurrency) {
        scopedTxs.filter { it.type == "expense" }
            .groupBy { it.dateIso }
            .mapValues { (_, list) -> list.sumOf { txBase(it.amount, it.walletId, it.currency) } }
            .maxByOrNull { it.value }
    }

    // Daily expense map & Month-over-Month movers for the active cycle
    val dailySpendMap = remember(scopedTxs, state.walletsById, baseCurrency) {
        scopedTxs.filter { it.type == "expense" }
            .groupBy { it.dateIso }
            .mapValues { (_, list) -> list.sumOf { txBase(it.amount, it.walletId, it.currency) } }
    }
    val dailyTxsMap = remember(scopedTxs) {
        scopedTxs.filter { it.type == "expense" }.groupBy { it.dateIso }
    }
    val cycleDays = remember(activeWindow) {
        val list = ArrayList<LocalDate>(32)
        var d = activeWindow.start
        while (!d.isAfter(activeWindow.end)) {
            list.add(d)
            d = d.plusDays(1)
        }
        list
    }
    val today = remember { LocalDate.now() }
    val noSpendDaysCount = remember(cycleDays, dailySpendMap, today) {
        cycleDays.count { d -> !d.isAfter(today) && (dailySpendMap[d.toString()] ?: 0L) == 0L }
    }
    val prevCycleExp = remember(prevCycleTxs, state.walletsById, baseCurrency) {
        prevCycleTxs.sumOf { txBase(it.amount, it.walletId, it.currency) }
    }
    val categoryMovers = remember(scopedTxs, prevCycleTxs, state.walletsById, baseCurrency) {
        val curMap = scopedTxs.filter { it.type == "expense" }
            .groupBy { it.categoryName }
            .mapValues { (_, l) -> l.sumOf { txBase(it.amount, it.walletId, it.currency) } }
        val prevMap = prevCycleTxs
            .groupBy { it.categoryName }
            .mapValues { (_, l) -> l.sumOf { txBase(it.amount, it.walletId, it.currency) } }
        (curMap.keys + prevMap.keys).map { cat ->
            val cur = curMap[cat] ?: 0L
            val prev = prevMap[cat] ?: 0L
            val delta = cur - prev
            val pct = if (prev > 0L) ((delta.toDouble() / prev.toDouble()) * 100.0).roundToInt() else null
            Triple(cat, delta, pct)
        }.filter { it.second != 0L }
            .sortedByDescending { abs(it.second) }
            .take(3)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 124.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item(key = "hdr") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.reports_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(Modifier.width(4.dp))
                    GuideIconButton(onClick = onOpenGuide)
                }
                if (range == "month") {
                    val localizedCycleTitle = remember(state.selectedMonth, pdEnabled, pdDay, pdShift, locale, holidayCal) {
                        PaydayCycle.formatCycleTitle(state.selectedMonth, pdEnabled, pdDay, pdShift, locale, holidayCal)
                    }
                    VeloCycleArrowBar(
                        title = localizedCycleTitle,
                        isCurrentCycle = state.selectedMonth == state.currentMonthIso,
                        onShiftMonth = onShiftMonth,
                        onJumpCurrent = { onSelectMonth(state.currentMonthIso) }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            VeloSegmentedControl(
                options = listOf(
                    "month" to stringResource(R.string.range_month),
                    "3m" to stringResource(R.string.range_3m),
                    "6m" to stringResource(R.string.range_6m),
                    "all" to stringResource(R.string.range_all)
                ),
                selectedKey = range,
                onSelect = { range = it }
            )
        }

        if ("reports" !in state.settings.dismissedTips && scopedTxs.isNotEmpty()) {
            item(key = "reports_tip") {
                DismissibleTipBanner(
                    text = stringResource(R.string.tip_reports_banner),
                    onOpenGuide = onOpenGuide,
                    onDismiss = onDismissTip
                )
            }
        }

        if (scopedTxs.isEmpty()) {
            item(key = "reports_empty") {
                EmptyStateCard(
                    title = stringResource(R.string.reports_empty_title),
                    body = stringResource(R.string.reports_empty_body),
                    actionLabel = stringResource(R.string.action_log_tx),
                    onAction = onQuickAdd
                )
            }
        }

        // Unified Institutional 2x2 Key Metrics Bento Card
        if (range == "month" && state.selectedCycleRecap != null) {
            item(key = "analytics_recap_cta") {
                val recap = state.selectedCycleRecap
                val recapTitle = remember(recap.cycleKey, pdEnabled, pdDay, pdShift, locale, holidayCal) {
                    PaydayCycle.formatCycleTitle(recap.cycleKey, pdEnabled, pdDay, pdShift, locale, holidayCal)
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .border(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                        .clickable { onOpenCycleRecap() },
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.recap_banner_title, recapTitle),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (recap.savingsRatePct != null && recap.netMinor >= 0L) {
                                    stringResource(
                                        R.string.recap_banner_saved,
                                        if (hide) "••••" else formatCompactMoney(recap.netMinor, baseCurrency),
                                        recap.savingsRatePct
                                    )
                                } else {
                                    stringResource(
                                        R.string.recap_banner_spent,
                                        if (hide) "••••" else formatCompactMoney(recap.expenseMinor, baseCurrency)
                                    )
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = CircleShape
                        ) {
                            Text(
                                text = stringResource(R.string.recap_open_btn),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }

        if (range == "month" && state.selectedWeeklyPace != null && scopedTxs.isNotEmpty()) {
            item(key = "analytics_weekly_pace") {
                WeeklyPaceCard(
                    pace = state.selectedWeeklyPace,
                    baseCurrency = baseCurrency,
                    hide = hide
                )
            }
        }

        item(key = "metrics") {
            VeloCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MetricCell(
                        label = primaryMetricLabel,
                        value = primaryMetricValue,
                        color = primaryMetricColor,
                        modifier = Modifier.weight(1f)
                    )
                    VeloVerticalHairline(height = 34.dp)
                    Spacer(Modifier.width(16.dp))
                    MetricCell(
                        label = stringResource(R.string.metric_daily_avg),
                        value = if (hide) "••••" else formatCompactMoney(dailyAvg, baseCurrency),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }
                VeloHairline(insetStart = 18.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MetricCell(
                        label = stringResource(R.string.metric_total_outflow),
                        value = if (hide) "••••" else formatCompactMoney(totalExp, baseCurrency),
                        color = theme.expenseColor,
                        modifier = Modifier.weight(1f)
                    )
                    VeloVerticalHairline(height = 34.dp)
                    Spacer(Modifier.width(16.dp))
                    MetricCell(
                        label = stringResource(R.string.metric_peak_day),
                        value = biggestDay?.let {
                            val peakPat = if (locale.language.equals("vi", ignoreCase = true)) "d MMM" else "MMM d"
                            val prettyDate = runCatching {
                                LocalDate.parse(it.key).format(DateTimeFormatter.ofPattern(peakPat, locale))
                            }.getOrDefault(it.key.takeLast(5))
                            if (hide) "$prettyDate · ••••" else "$prettyDate · ${formatCompactMoney(it.value, baseCurrency)}"
                        } ?: "—",
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Month-over-Month Insights Card (Cycle comparison + No-Spend Days + Top Category Movers)
        if (range == "month" && (prevCycleExp > 0L || noSpendDaysCount > 0)) {
            item(key = "mom_insights") {
                val overallDelta = totalExp - prevCycleExp
                val overallPct = if (prevCycleExp > 0L) {
                    ((overallDelta.toDouble() / prevCycleExp.toDouble()) * 100.0).roundToInt()
                } else null
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(stringResource(if (pdEnabled) R.string.reports_insights_cycle else R.string.reports_insights_month))
                    VeloCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (overallPct != null) {
                                    val lowerIsGood = overallDelta <= 0L
                                    val badgeColor = if (lowerIsGood) theme.incomeColor else theme.expenseColor
                                    val arrow = if (overallDelta <= 0L) "↓" else "↑"
                                    Surface(
                                        color = badgeColor.copy(alpha = 0.13f),
                                        shape = CircleShape
                                    ) {
                                        Text(
                                            text = if (hide) {
                                                stringResource(R.string.reports_spend_hidden, arrow)
                                            } else {
                                                "$arrow ${abs(overallPct)}% (${formatCompactMoney(abs(overallDelta), baseCurrency)})"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = badgeColor,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                                Surface(
                                    color = theme.recessedSurface,
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = stringResource(
                                            if (noSpendDaysCount == 1) R.string.reports_no_spend_day else R.string.reports_no_spend_days,
                                            noSpendDaysCount
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                            state.insights.movers?.let { moversInsight ->
                                InsightStrip(
                                    text = resolveMoversText(moversInsight, baseCurrency, hide),
                                    tone = moversInsight.tone
                                )
                            }
                            if (categoryMovers.isNotEmpty()) {
                                VeloHairline()
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    categoryMovers.forEach { (cat, delta, pct) ->
                                        val isDown = delta < 0L
                                        val col = if (isDown) theme.incomeColor else theme.expenseColor
                                        val arrow = if (isDown) "↓" else "↑"
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { onInspectCategory(cat) }
                                                .padding(vertical = 2.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = localizedCategoryName(cat),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            val deltaLabel = when {
                                                hide -> "$arrow ••••"
                                                pct != null -> "$arrow ${abs(pct)}% · ${formatCompactMoney(abs(delta), baseCurrency)}"
                                                else -> "$arrow ${formatCompactMoney(abs(delta), baseCurrency)}"
                                            }
                                            Text(
                                                text = deltaLabel,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Medium,
                                                color = col
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Interactive Daily Spending Calendar Heatmap
        if (range == "month" && cycleDays.isNotEmpty()) {
            item(key = "heatmap") {
                val maxDaySpend = (dailySpendMap.values.maxOrNull() ?: 0L).coerceAtLeast(1L)
                val leadingBlanks = (cycleDays.first().dayOfWeek.value - 1).coerceIn(0, 6) // Mon=0..Sun=6
                val cells: List<LocalDate?> = List(leadingBlanks) { null } + cycleDays
                val weeks = cells.chunked(7)
                val dayFmt = remember(locale) {
                    val pat = if (locale.language.equals("vi", ignoreCase = true)) "EEE, d MMM" else "EEE, MMM d"
                    DateTimeFormatter.ofPattern(pat, locale)
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = stringResource(R.string.reports_daily_spending),
                        actionLabel = if (selectedHeatmapDay != null) stringResource(R.string.action_clear) else null,
                        onAction = { selectedHeatmapDay = null }
                    )
                    VeloCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                listOf(
                                    stringResource(R.string.weekday_mon),
                                    stringResource(R.string.weekday_tue),
                                    stringResource(R.string.weekday_wed),
                                    stringResource(R.string.weekday_thu),
                                    stringResource(R.string.weekday_fri),
                                    stringResource(R.string.weekday_sat),
                                    stringResource(R.string.weekday_sun)
                                ).forEach { wd ->
                                    Text(
                                        text = wd,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            weeks.forEach { week ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    for (i in 0 until 7) {
                                        val date = week.getOrNull(i)
                                        if (date == null) {
                                            Spacer(Modifier.weight(1f).aspectRatio(1f))
                                        } else {
                                            val iso = date.toString()
                                            val amt = dailySpendMap[iso] ?: 0L
                                            val isFuture = date.isAfter(today)
                                            val isToday = date == today
                                            val isSelected = selectedHeatmapDay == date
                                            val ratio = if (amt > 0L) (amt.toFloat() / maxDaySpend.toFloat()).coerceIn(0.05f, 1f) else 0f
                                            val cellBg = when {
                                                isFuture -> Color.Transparent
                                                amt == 0L -> theme.recessedSurface
                                                ratio < 0.25f -> theme.expenseColor.copy(alpha = if (theme.isDark) 0.22f else 0.14f)
                                                ratio < 0.60f -> theme.expenseColor.copy(alpha = if (theme.isDark) 0.45f else 0.30f)
                                                else -> theme.expenseColor.copy(alpha = if (theme.isDark) 0.78f else 0.56f)
                                            }
                                            val cellTextCol = when {
                                                isFuture -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                                amt > 0L && ratio >= 0.60f && !theme.isDark -> Color.White
                                                amt > 0L && ratio >= 0.60f && theme.isDark -> Color.White
                                                amt == 0L -> MaterialTheme.colorScheme.onSurfaceVariant
                                                else -> MaterialTheme.colorScheme.onSurface
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .aspectRatio(1f)
                                                    .clip(RoundedCornerShape(9.dp))
                                                    .background(cellBg)
                                                    .then(
                                                        when {
                                                            isSelected -> Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(9.dp))
                                                            isToday -> Modifier.border(1.dp, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f), RoundedCornerShape(9.dp))
                                                            isFuture -> Modifier.border(0.5.dp, theme.hairline.copy(alpha = 0.5f), RoundedCornerShape(9.dp))
                                                            else -> Modifier
                                                        }
                                                    )
                                                    .clickable(enabled = !isFuture) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        selectedHeatmapDay = if (isSelected) null else date
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = date.dayOfMonth.toString(),
                                                    fontSize = 11.5.sp,
                                                    fontWeight = if (isToday || isSelected || amt > 0L) FontWeight.SemiBold else FontWeight.Normal,
                                                    color = cellTextCol
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Legend + tapped day inline inspector
                            Spacer(Modifier.height(4.dp))
                            val inspected = selectedHeatmapDay
                            if (inspected != null) {
                                val iso = inspected.toString()
                                val dayAmt = dailySpendMap[iso] ?: 0L
                                val dayList = dailyTxsMap[iso].orEmpty()
                                Surface(
                                    color = theme.recessedSurface,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = inspected.format(dayFmt),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = if (dayAmt == 0L) stringResource(R.string.reports_no_spending) else if (hide) "••••" else formatMoney(dayAmt, baseCurrency),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (dayAmt == 0L) theme.incomeColor else theme.expenseColor
                                            )
                                        }
                                        if (dayList.isNotEmpty()) {
                                            val moreStr = if (dayList.size > 3) " ${stringResource(R.string.reports_more_items, dayList.size - 3)}" else ""
                                            val summary = dayList.take(3).joinToString(" · ") { tx ->
                                                val lbl = tx.note.ifBlank { com.velo.spend.data.util.CategoryLocalization.display(ctx, tx.categoryName) }
                                                if (hide) lbl else "$lbl (${formatCompactMoney(txBase(tx.amount, tx.walletId, tx.currency), baseCurrency)})"
                                            } + moreStr
                                            Text(
                                                text = summary,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(formatMoney(0L, baseCurrency), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.width(6.dp))
                                    listOf(
                                        theme.recessedSurface,
                                        theme.expenseColor.copy(alpha = if (theme.isDark) 0.22f else 0.14f),
                                        theme.expenseColor.copy(alpha = if (theme.isDark) 0.45f else 0.30f),
                                        theme.expenseColor.copy(alpha = if (theme.isDark) 0.78f else 0.56f)
                                    ).forEach { c ->
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(c)
                                        )
                                        Spacer(Modifier.width(3.dp))
                                    }
                                    Spacer(Modifier.width(3.dp))
                                    Text(stringResource(R.string.reports_peak_legend), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            state.insights.heatmap?.let { heatmapInsight ->
                                Spacer(Modifier.height(6.dp))
                                InsightStrip(
                                    text = resolveHeatmapText(heatmapInsight),
                                    tone = heatmapInsight.tone
                                )
                            }
                        }
                    }
                }
            }
        }

        // Interactive Category Breakdown Card
        item(key = "donut") {
            val focusedSlice = selectedSliceIdx?.let { slices.getOrNull(it) }
            val centerLabel = focusedSlice?.let { localizedCategoryName(it.label).take(14) }
                ?: stringResource(if (donutType == "expense") R.string.reports_spent else R.string.reports_earned)
            val centerValue = if (hide) "••••" else formatCompactMoney(focusedSlice?.value ?: donutTotal, baseCurrency)

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    title = stringResource(R.string.reports_breakdown),
                    actionLabel = when {
                        focusedSlice != null && focusedSlice.label != "Other" -> stringResource(R.string.reports_view_in_ledger)
                        selectedSliceIdx != null -> stringResource(R.string.action_reset)
                        else -> null
                    },
                    onAction = {
                        if (focusedSlice != null && focusedSlice.label != "Other") {
                            onInspectCategory(focusedSlice.label)
                        } else {
                            selectedSliceIdx = null
                        }
                    }
                )
                VeloCard {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        VeloSegmentedControl(
                            options = listOf(
                                "expense" to stringResource(R.string.reports_outflow),
                                "income" to stringResource(R.string.reports_inflow)
                            ),
                            selectedKey = donutType,
                            onSelect = { donutType = it }
                        )
                        Spacer(Modifier.height(18.dp))
                        DonutChart(
                            slices = slices,
                            selectedIndex = selectedSliceIdx,
                            onSelectSlice = { selectedSliceIdx = it },
                            centerTitle = centerValue,
                            centerSubtitle = centerLabel
                        )
                        Spacer(Modifier.height(16.dp))
                        displayBreakdown.forEachIndexed { idx, (cat, amt) ->
                            val pct = if (donutTotal > 0L) (amt * 100.0 / donutTotal) else 0.0
                            val dotColor = if (cat == "Other") Color(0xFF64748B)
                            else state.categoriesByName[cat]?.colorHex?.let { Color(it) } ?: palette[idx % palette.size]
                            val isSelected = selectedSliceIdx == idx
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) theme.elevatedSurface else Color.Transparent)
                                    .clickable {
                                        if (idx < slices.size) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            selectedSliceIdx = if (isSelected) null else idx
                                        }
                                    }
                                    .padding(horizontal = 6.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    localizedCategoryName(cat),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    String.format(Locale.US, "%.0f%%", pct),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.width(12.dp))
                                VeloMoneyText(
                                    amount = amt,
                                    currency = baseCurrency,
                                    hide = hide,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (idx < displayBreakdown.lastIndex) {
                                VeloHairline(insetStart = 24.dp)
                            }
                        }
                    }
                }
            }
        }

        // Interactive 6-Month Cashflow Bar Chart
        item(key = "bars") {
            val focusedMonth = selectedBarIdx?.let { state.sixMonthCashflow.getOrNull(it) }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(stringResource(R.string.reports_cashflow_6m))
                VeloCard {
                    Column(modifier = Modifier.padding(18.dp)) {
                        if (focusedMonth != null) {
                            val barPeriodLabel = if (pdEnabled && pdDay > 1) {
                                PaydayCycle.formatCycleTitle(focusedMonth.monthIso, true, pdDay, pdShift, locale, holidayCal)
                            } else {
                                formatShortMonth(focusedMonth.monthIso, locale)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(theme.elevatedSurface)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = barPeriodLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    stringResource(R.string.reports_bar_in, if (hide) "••" else formatCompactMoney(focusedMonth.income, baseCurrency)),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = theme.incomeColor,
                                    maxLines = 1
                                )
                                Text(
                                    stringResource(R.string.reports_bar_out, if (hide) "••" else formatCompactMoney(focusedMonth.expense, baseCurrency)),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = theme.expenseColor,
                                    maxLines = 1
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                        }
                        CashflowBarChart(
                            points = monthlyPoints,
                            selectedIndex = selectedBarIdx,
                            onSelectIndex = { selectedBarIdx = it },
                            incomeColor = theme.incomeColor,
                            expenseColor = theme.expenseColor,
                            currency = baseCurrency
                        )
                        state.insights.cashflow?.let { cfInsight ->
                            Spacer(Modifier.height(12.dp))
                            InsightStrip(
                                text = resolveCashflowText(cfInsight, baseCurrency, hide),
                                tone = cfInsight.tone
                            )
                        }
                    }
                }
            }
        }

        // Interactive Scrubbable Net Worth Trajectory
        if (netWorthPoints.size >= 2) {
            item(key = "trajectory") {
                val activeIdx = (selectedLineIdx ?: state.netWorthHistory.lastIndex)
                    .coerceIn(0, state.netWorthHistory.lastIndex)
                val activePoint = state.netWorthHistory[activeIdx]
                val prevPoint = state.netWorthHistory.getOrNull(activeIdx - 1)
                val cycleDelta = prevPoint?.let { activePoint.balance - it.balance }
                val isCurrentCyclePoint = activePoint.monthIso == state.currentMonthIso
                val baseCycleText = remember(activePoint.monthIso, pdEnabled, pdDay, pdShift, locale, holidayCal) {
                    PaydayCycle.formatCycleTitle(activePoint.monthIso, pdEnabled, pdDay, pdShift, locale, holidayCal)
                }
                val periodTitle = stringResource(
                    if (isCurrentCyclePoint) R.string.reports_now_prefix else R.string.reports_end_of_prefix,
                    baseCycleText
                ).uppercase(locale)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(stringResource(R.string.reports_net_worth))
                    VeloCard {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = periodTitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    VeloMoneyText(
                                        amount = activePoint.balance,
                                        currency = baseCurrency,
                                        hide = hide,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (cycleDelta != null) {
                                    val deltaColor = when {
                                        cycleDelta > 0L -> theme.incomeColor
                                        cycleDelta < 0L -> theme.expenseColor
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                    val deltaText = when {
                                        hide -> "••••"
                                        cycleDelta > 0L -> "+${formatCompactMoney(cycleDelta, baseCurrency)}"
                                        cycleDelta < 0L -> formatCompactMoney(cycleDelta, baseCurrency)
                                        else -> formatMoney(0L, baseCurrency)
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Surface(
                                        color = deltaColor.copy(alpha = 0.13f),
                                        shape = CircleShape
                                    ) {
                                        Text(
                                            text = deltaText,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = deltaColor,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            TrendLineChart(
                                points = netWorthPoints,
                                selectedIndex = selectedLineIdx,
                                onSelectIndex = { selectedLineIdx = it },
                                lineColor = MaterialTheme.colorScheme.primary
                            )
                            val dynamicNwInsight = remember(state.netWorthHistory, activeIdx) {
                                InsightEngine.computeNetWorth(
                                    state.netWorthHistory.take(activeIdx + 1).map { it.balance }
                                )
                            }
                            dynamicNwInsight?.let { nwInsight ->
                                Spacer(Modifier.height(12.dp))
                                InsightStrip(
                                    text = resolveNetWorthText(nwInsight, baseCurrency, hide),
                                    tone = nwInsight.tone
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricCell(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = color)
    }
}
