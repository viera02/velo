package com.velo.spend.ui.viewmodel

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.velo.spend.VeloApp
import com.velo.spend.data.model.BudgetEntity
import com.velo.spend.data.model.CategoryEntity
import com.velo.spend.data.model.DebtEntity
import com.velo.spend.data.model.PendingNotificationEntity
import com.velo.spend.data.model.RecurringEntity
import com.velo.spend.data.model.SavingsGoalEntity
import com.velo.spend.data.model.TransactionEntity
import com.velo.spend.data.model.WalletEntity
import com.velo.spend.data.prefs.AppSettings
import com.velo.spend.data.util.AppUpdateManager
import com.velo.spend.data.util.BankCaptureLog
import com.velo.spend.data.util.BankCaptureLogEntry
import com.velo.spend.data.util.BankNotificationParser
import com.velo.spend.data.util.BudgetStatusInput
import com.velo.spend.data.util.CashflowCycleInput
import com.velo.spend.data.util.CategoryDeltaInput
import com.velo.spend.data.util.CurrencyRegistry
import com.velo.spend.data.util.CycleExpenseItem
import com.velo.spend.data.util.CycleRecapSummary
import com.velo.spend.data.util.DayExpenseInput
import com.velo.spend.data.util.HolidayCalendar
import com.velo.spend.data.util.InsightEngine
import com.velo.spend.data.util.LocaleHelper
import com.velo.spend.data.util.MerchantMemoryIndex
import com.velo.spend.data.util.PaydayCycle
import com.velo.spend.data.util.VeloInsights
import com.velo.spend.data.util.WeeklyPaceSummary
import com.velo.spend.service.VeloReminderManager
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

@Immutable
data class WalletWithBalance(
    val wallet: WalletEntity,
    val balance: Long,
    val balanceVnd: Long
)

@Immutable
data class CategorySpendStat(
    val categoryName: String,
    val amount: Long,
    val count: Int,
    val share: Float
)

@Immutable
data class MonthlyCashflowStat(
    val monthIso: String,
    val shortLabel: String,
    val income: Long,
    val expense: Long,
    val net: Long
)

@Immutable
data class NetWorthPoint(
    val monthIso: String,
    val shortLabel: String,
    val balance: Long
)

@Immutable
data class QuickTemplate(
    val note: String,
    val categoryName: String,
    val amount: Long,
    val walletId: Long,
    val count: Int
)

@Immutable
data class VeloUiState(
    val wallets: List<WalletWithBalance> = emptyList(),
    val walletsById: Map<Long, WalletEntity> = emptyMap(),
    val totalNetWorthVnd: Long = 0L,
    val spendableTotalVnd: Long = 0L,
    val billsEnvelopeTotalVnd: Long = 0L,
    val reserveTotalVnd: Long = 0L,
    val savingsTotalVnd: Long = 0L,
    val upcomingBillsInCycle: List<RecurringEntity> = emptyList(),
    val upcomingBillsTotalVnd: Long = 0L,
    val upcomingBillsFromSpendingVnd: Long = 0L,
    val freeToSpendVnd: Long = 0L,
    val goalEffectiveSavedMap: Map<Long, Long> = emptyMap(),
    val currentWeeklyPace: WeeklyPaceSummary? = null,
    val selectedWeeklyPace: WeeklyPaceSummary? = null,
    val lastCompletedCycleRecap: CycleRecapSummary? = null,
    val selectedCycleRecap: CycleRecapSummary? = null,
    val showHomeRecapBanner: Boolean = false,
    val maturingSoonWallet: WalletWithBalance? = null,
    val categories: List<CategoryEntity> = emptyList(),
    val categoriesByName: Map<String, CategoryEntity> = emptyMap(),
    val expenseCategoriesByFreq: List<CategoryEntity> = emptyList(),
    val incomeCategoriesByFreq: List<CategoryEntity> = emptyList(),
    val quickTemplates: List<QuickTemplate> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val availableMonths: List<String> = emptyList(),
    val monthIncome: Long = 0L,
    val monthExpense: Long = 0L,
    val monthNet: Long = 0L,
    val monthBudgetedExpense: Long = 0L,
    val monthExcludedExpense: Long = 0L,
    val excludedBudgetCategories: Set<String> = emptySet(),
    val paceTargetVnd: Long = 0L,
    val paceUsingBudget: Boolean = false,
    val cycleDayIndex: Int = 1,
    val cycleTotalDays: Int = 30,
    val cycleElapsedFraction: Float = 0.5f,
    val prev3AvgExpense: Long = 0L,
    val safeToSpendDaily: Long? = null,
    val daysLeftInMonth: Int = 1,
    val topMonthCategories: List<CategorySpendStat> = emptyList(),
    val recentTransactions: List<TransactionEntity> = emptyList(),
    val sixMonthCashflow: List<MonthlyCashflowStat> = emptyList(),
    val netWorthHistory: List<NetWorthPoint> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val recurring: List<RecurringEntity> = emptyList(),
    val debts: List<DebtEntity> = emptyList(),
    val goals: List<SavingsGoalEntity> = emptyList(),
    val pendingNotifications: List<PendingNotificationEntity> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val settingsLoaded: Boolean = false,
    val selectedMonth: String = LocalDate.now().toString().take(7),
    val currentMonthIso: String = LocalDate.now().toString().take(7),
    val currentCycleTitle: String = "",
    val selectedCycleTitle: String = "",
    val nextPaydayIso: String = "",
    val insights: VeloInsights = VeloInsights(),
    val merchantMemory: MerchantMemoryIndex = MerchantMemoryIndex.EMPTY,
    val ready: Boolean = false
)

class VeloViewModel(app: Application) : AndroidViewModel(app) {
    val repo = (app as VeloApp).repository

    private val selectedMonthFlow = MutableStateFlow<String?>(null)
    private val readyFlow = MutableStateFlow(false)

    val uiState: StateFlow<VeloUiState> = combine(
        combine(
            repo.walletsFlow,
            repo.categoriesFlow,
            repo.transactionsFlow,
            repo.budgetsFlow,
            repo.recurringFlow
        ) { wallets, cats, txs, budgets, rec ->
            Tuple5(wallets, cats, txs, budgets, rec)
        },
        combine(
            repo.debtsFlow,
            repo.goalsFlow,
            repo.pendingNotificationsFlow,
            repo.prefs.settingsFlow,
            selectedMonthFlow
        ) { debts, goals, pending, settings, month ->
            Tuple5(debts, goals, pending, settings, month)
        },
        readyFlow
    ) { part1, part2, ready ->
        val (wallets, cats, txs, budgets, rec) = part1
        val (debts, goals, pending, settings, month) = part2

        val baseCurrency = settings.defaultCurrency
        val appLocale = LocaleHelper.resolveLocale(settings.languageTag)
        val walletsById = wallets.associateBy { it.id }
        fun walletToBase(amountMinor: Long, wallet: WalletEntity?): Long {
            val fromCur = wallet?.currency ?: baseCurrency
            val fromRate = wallet?.exchangeRateToVnd ?: CurrencyRegistry.defaultRateToVnd(fromCur)
            return CurrencyRegistry.convertMinor(
                amountMinor = amountMinor,
                fromCurrency = fromCur,
                fromRateToVnd = fromRate,
                toCurrency = baseCurrency
            )
        }
        fun txBase(tx: TransactionEntity): Long {
            val w = walletsById[tx.walletId]
            val fromCur = w?.currency ?: tx.currency
            val fromRate = w?.exchangeRateToVnd ?: CurrencyRegistry.defaultRateToVnd(fromCur)
            return CurrencyRegistry.convertMinor(
                amountMinor = tx.amount,
                fromCurrency = fromCur,
                fromRateToVnd = fromRate,
                toCurrency = baseCurrency
            )
        }
        fun transferCreditToDest(tx: TransactionEntity, destWallet: WalletEntity): Long {
            val fromW = walletsById[tx.walletId]
            val fromCur = fromW?.currency ?: tx.currency
            if (fromCur.equals(destWallet.currency, ignoreCase = true)) return tx.amount
            val fromRate = fromW?.exchangeRateToVnd ?: CurrencyRegistry.defaultRateToVnd(fromCur)
            return CurrencyRegistry.convertMinor(
                amountMinor = tx.amount,
                fromCurrency = fromCur,
                fromRateToVnd = fromRate,
                toCurrency = destWallet.currency,
                toRateToVnd = destWallet.exchangeRateToVnd
            )
        }

        // Precompute wallet balances off main thread and sort cleanly by purpose (Spending -> Bills -> Reserve -> Savings)
        fun roleOrder(role: String): Int = when (role.lowercase()) {
            "spending" -> 0
            "bills" -> 1
            "reserve" -> 2
            "savings" -> 3
            else -> 4
        }
        val computedWallets = wallets.map { w ->
            var bal = w.initialBalance
            for (tx in txs) {
                when (tx.type) {
                    "income" -> if (tx.walletId == w.id) bal += tx.amount
                    "expense" -> if (tx.walletId == w.id) bal -= tx.amount
                    "transfer" -> {
                        if (tx.walletId == w.id) bal -= tx.amount
                        if (tx.toWalletId == w.id) bal += transferCreditToDest(tx, w)
                    }
                }
            }
            val inBase = walletToBase(bal, w)
            WalletWithBalance(w, bal, inBase)
        }.sortedWith(compareBy<WalletWithBalance> { roleOrder(it.wallet.role) }.thenByDescending { it.balanceVnd })
        val computedById = computedWallets.associateBy { it.wallet.id }
        val includedComputed = computedWallets.filter { it.wallet.includeInTotal }
        val netWorth = includedComputed.sumOf { it.balanceVnd }
        val spendableTotal = includedComputed.filter { it.wallet.role == "spending" }.sumOf { it.balanceVnd }
        val billsEnvelopeTotal = includedComputed.filter { it.wallet.role == "bills" }.sumOf { it.balanceVnd }
        val reserveTotal = includedComputed.filter { it.wallet.role == "reserve" }.sumOf { it.balanceVnd }
        val savingsTotal = includedComputed.filter { it.wallet.role == "savings" }.sumOf { it.balanceVnd }

        // Wallet-linked savings goals compute live effective progress from linked wallets' base balances
        val goalEffectiveSaved = goals.associate { g ->
            val linkedIds = g.linkedWalletIdSet()
            val effective = if (linkedIds.isNotEmpty()) {
                linkedIds.sumOf { id -> computedById[id]?.balanceVnd ?: 0L }.coerceAtLeast(0L)
            } else {
                g.savedAmount
            }
            g.id to effective
        }

        // Category frequency ordering for 1-thumb quick entry
        val freqMap = txs.groupingBy { it.categoryName }.eachCount()
        val catByName = cats.associateBy { it.name }
        val expByFreq = cats.filter { it.type == "expense" }
            .sortedWith(compareByDescending<CategoryEntity> { freqMap[it.name] ?: 0 }.thenBy { it.name })
        val incByFreq = cats.filter { it.type == "income" }
            .sortedWith(compareByDescending<CategoryEntity> { freqMap[it.name] ?: 0 }.thenBy { it.name })

        // Active cycle calculation (supports standard 1st-of-month OR Payday-to-Payday adjusted for weekends & regional holidays)
        val today = LocalDate.now()
        val pdEnabled = settings.paydayCycleEnabled
        val pdDay = settings.paydayDay
        val pdShift = settings.paydayShiftBusinessDay
        val holidayCal = HolidayCalendar.fromCode(settings.paydayHolidayRegion)
        val currentMonthStr = PaydayCycle.cycleKeyForDate(today, pdEnabled, pdDay, pdShift, holidayCal)
        val currentWindow = PaydayCycle.windowForKey(currentMonthStr, pdEnabled, pdDay, pdShift, holidayCal)
        val activeSelectedMonth = month ?: currentMonthStr
        val currentYm = runCatching { YearMonth.parse(currentMonthStr) }.getOrDefault(YearMonth.from(today))

        fun txCycleKey(tx: TransactionEntity): String =
            PaydayCycle.cycleKeyForIso(tx.dateIso, pdEnabled, pdDay, pdShift, holidayCal)

        val byMonthMap = txs.groupBy { txCycleKey(it) }
        val curMonthTxs = byMonthMap[currentMonthStr].orEmpty()
        val monthInc = curMonthTxs.filter { it.type == "income" }.sumOf { txBase(it) }
        val monthExp = curMonthTxs.filter { it.type == "expense" }.sumOf { txBase(it) }
        val monthNet = monthInc - monthExp

        val prev3Keys = (1L..3L).map { currentYm.minusMonths(it).toString() }.toSet()
        val prev3Txs = txs.filter { it.type == "expense" && txCycleKey(it) in prev3Keys }
        val prev3ActiveMonths = prev3Txs.map { txCycleKey(it) }.distinct().size.coerceAtLeast(1)
        val prev3Sum = prev3Txs.sumOf { txBase(it) }
        val prev3Avg = prev3Sum / prev3ActiveMonths.toLong()

        // Controllable spending pace & safe-to-spend daily allowance (respects excluded fixed categories like Family!)
        val daysLeft = PaydayCycle.daysLeftInWindow(today, currentWindow)
        val cycleTotalDays = PaydayCycle.daysTotalInWindow(currentWindow)
        val cycleDayIndex = PaydayCycle.dayIndexInWindow(today, currentWindow)
        val cycleElapsedFrac = PaydayCycle.cycleElapsedFraction(today, currentWindow)

        val overallBudget = budgets.firstOrNull { it.active && it.categoryName == null }
        val excludedCats = overallBudget?.excludedSet().orEmpty()
        val monthExcludedExp = if (excludedCats.isEmpty()) 0L else {
            curMonthTxs.filter { it.type == "expense" && it.categoryName in excludedCats }.sumOf { txBase(it) }
        }
        val monthBudgetedExp = (monthExp - monthExcludedExp).coerceAtLeast(0L)
        val paceTarget = overallBudget?.limitAmount ?: prev3Avg
        val paceUsingBudget = overallBudget != null && overallBudget.limitAmount > 0L

        val safeDaily = paceTarget.takeIf { it > 0L }?.let { limit ->
            ((limit - monthBudgetedExp) / daysLeft).coerceAtLeast(0L)
        }

        // Upcoming active bills due on or before the end of the current cycle -> Bill-Aware Free to Spend
        // Bills assigned to a dedicated "bills" envelope wallet are already ring-fenced, so don't double-deduct them from spending wallets.
        val upcomingBills = rec.filter { r ->
            if (!r.active || r.type != "expense") return@filter false
            val due = runCatching { LocalDate.parse(r.nextDueDateIso) }.getOrNull() ?: return@filter false
            !due.isAfter(currentWindow.end)
        }.sortedBy { it.nextDueDateIso }
        val upcomingBillsTotal = upcomingBills.sumOf { r ->
            walletToBase(r.amount, walletsById[r.walletId])
        }
        val upcomingBillsFromSpending = upcomingBills
            .filter { r -> !walletsById[r.walletId]?.role.equals("bills", ignoreCase = true) }
            .sumOf { r -> walletToBase(r.amount, walletsById[r.walletId]) }
        val freeToSpend = (spendableTotal - upcomingBillsFromSpending).coerceAtLeast(0L)

        // Check if any term savings account matures within 30 days
        val maturingSoon = computedWallets
            .filter { it.wallet.role == "savings" && it.wallet.maturityDateIso.isNotBlank() }
            .mapNotNull { wb ->
                val mat = runCatching { LocalDate.parse(wb.wallet.maturityDateIso) }.getOrNull() ?: return@mapNotNull null
                val days = ChronoUnit.DAYS.between(today, mat)
                if (days in 0L..30L) wb to days else null
            }
            .minByOrNull { it.second }?.first

        // Top categories for current cycle on Dashboard
        val topCats = curMonthTxs.filter { it.type == "expense" }
            .groupBy { it.categoryName }
            .map { (name, list) ->
                val sum = list.sumOf { txBase(it) }
                CategorySpendStat(
                    categoryName = name,
                    amount = sum,
                    count = list.size,
                    share = if (monthExp > 0L) sum.toFloat() / monthExp.toFloat() else 0f
                )
            }
            .sortedByDescending { it.amount }
            .take(4)

        // Available cycles in chronological order (oldest left -> newest right) so direct pills match < / > arrows
        val monthsSet = linkedSetOf(currentMonthStr, activeSelectedMonth)
        byMonthMap.keys.forEach { monthsSet.add(it) }
        val availMonths = monthsSet.sorted()

        // 6-cycle cashflow anchored to activeSelectedMonth
        val baseYm = runCatching { YearMonth.parse(activeSelectedMonth) }.getOrDefault(currentYm)
        val shortMonthFmt = DateTimeFormatter.ofPattern("MMM", appLocale)
        fun shortMonthLabel(ym: YearMonth): String {
            return if (appLocale.language.equals("vi", ignoreCase = true)) {
                "T${ym.monthValue}"
            } else {
                ym.format(shortMonthFmt)
            }
        }
        val cashflow6 = (5L downTo 0L).map { offset ->
            val ym = baseYm.minusMonths(offset)
            val key = ym.toString()
            val list = byMonthMap[key].orEmpty()
            val inc = list.filter { it.type == "income" }.sumOf { txBase(it) }
            val exp = list.filter { it.type == "expense" }.sumOf { txBase(it) }
            MonthlyCashflowStat(
                monthIso = key,
                shortLabel = shortMonthLabel(ym),
                income = inc,
                expense = exp,
                net = inc - exp
            )
        }

        // Running Net Worth history (accurate for includeInTotal wallets, cross-currency transfers, and FX rates!)
        val includedWallets = wallets.filter { it.includeInTotal }
        val includedById = includedWallets.associateBy { it.id }
        val sortedMonthEntries = byMonthMap.entries.sortedBy { it.key }
        val runningByWallet = includedWallets.associate { it.id to it.initialBalance }.toMutableMap()
        val nwHistory = sortedMonthEntries.map { (ymStr, list) ->
            for (tx in list) {
                when (tx.type) {
                    "income" -> if (tx.walletId in includedById) {
                        runningByWallet[tx.walletId] = (runningByWallet[tx.walletId] ?: 0L) + tx.amount
                    }
                    "expense" -> if (tx.walletId in includedById) {
                        runningByWallet[tx.walletId] = (runningByWallet[tx.walletId] ?: 0L) - tx.amount
                    }
                    "transfer" -> {
                        if (tx.walletId in includedById) {
                            runningByWallet[tx.walletId] = (runningByWallet[tx.walletId] ?: 0L) - tx.amount
                        }
                        val destWallet = tx.toWalletId?.let { includedById[it] }
                        if (destWallet != null) {
                            runningByWallet[destWallet.id] = (runningByWallet[destWallet.id] ?: 0L) + transferCreditToDest(tx, destWallet)
                        }
                    }
                }
            }
            val totalAtMonth = includedWallets.sumOf { w ->
                walletToBase(runningByWallet[w.id] ?: 0L, w)
            }
            val ymParsed = runCatching { YearMonth.parse(ymStr) }.getOrDefault(currentYm)
            NetWorthPoint(monthIso = ymStr, shortLabel = shortMonthLabel(ymParsed), balance = totalAtMonth)
        }.takeLast(8)

        // Frequent 1-tap quick-entry templates from real habits (e.g. Dinner, Lunch, Gasoline, Laundry)
        val templates = txs.filter { it.type == "expense" && it.note.trim().length in 2..24 && !it.note.contains("?") }
            .groupBy { it.note.trim().lowercase() }
            .mapNotNull { (_, group) ->
                if (group.size < 3) return@mapNotNull null
                val latest = group.first()
                // Use median/most recent common amount
                val modeAmt = group.groupingBy { it.amount }.eachCount().maxByOrNull { it.value }?.key ?: latest.amount
                QuickTemplate(
                    note = latest.note.trim(),
                    categoryName = latest.categoryName,
                    amount = modeAmt,
                    walletId = latest.walletId,
                    count = group.size
                )
            }
            .sortedByDescending { it.count }
            .take(5)

        // Plain-language financial insights (all local, computed off main thread)
        val prevCurrentKey = currentYm.minusMonths(1).toString()
        val prevCurrentWindow = PaydayCycle.windowForKey(prevCurrentKey, pdEnabled, pdDay, pdShift, holidayCal)
        val prevCutoffDate = prevCurrentWindow.start.plusDays((cycleDayIndex - 1).toLong().coerceAtLeast(0L))
        val prevCurrentTxsToSameDay = byMonthMap[prevCurrentKey].orEmpty().filter { tx ->
            if (tx.type != "expense") return@filter false
            if (excludedCats.isNotEmpty() && tx.categoryName in excludedCats) return@filter false
            val d = runCatching { LocalDate.parse(tx.dateIso) }.getOrNull() ?: return@filter false
            !d.isAfter(prevCutoffDate)
        }
        val prevCycleSpendToSameDay = prevCurrentTxsToSameDay.sumOf { txBase(it) }
        val homePaceCats = curMonthTxs
            .filter { it.type == "expense" && (excludedCats.isEmpty() || it.categoryName !in excludedCats) }
            .groupBy { it.categoryName }
            .mapValues { (_, list) -> list.sumOf { txBase(it) } }
        val homeTopEntry = homePaceCats.maxByOrNull { it.value }
        val homeTopShare = if (monthBudgetedExp > 0L && homeTopEntry != null) {
            homeTopEntry.value.toFloat() / monthBudgetedExp.toFloat()
        } else 0f
        val homePaceInsight = InsightEngine.computeHomePace(
            currentCycleSpendMinor = monthBudgetedExp,
            prevCycleSpendToSameDayMinor = prevCycleSpendToSameDay,
            cycleDayIndex = cycleDayIndex,
            daysLeftInCycle = daysLeft,
            safeToSpendDailyMinor = safeDaily,
            topCategoryName = homeTopEntry?.key,
            topCategoryShare = homeTopShare,
            budgetLimitMinor = overallBudget?.limitAmount?.takeIf { it > 0L }
        )

        val selectedCycleTxs = byMonthMap[activeSelectedMonth].orEmpty()
        val selectedCycleExpTxs = selectedCycleTxs.filter { it.type == "expense" }
        val prevSelectedKey = baseYm.minusMonths(1).toString()
        val prevSelectedExpTxs = byMonthMap[prevSelectedKey].orEmpty().filter { it.type == "expense" }
        val selCatMap = selectedCycleExpTxs.groupBy { it.categoryName }.mapValues { (_, l) -> l.sumOf { txBase(it) } }
        val prevSelCatMap = prevSelectedExpTxs.groupBy { it.categoryName }.mapValues { (_, l) -> l.sumOf { txBase(it) } }
        val moverInputs = (selCatMap.keys + prevSelCatMap.keys).map { cat ->
            CategoryDeltaInput(cat, selCatMap[cat] ?: 0L, prevSelCatMap[cat] ?: 0L)
        }
        val moversInsight = InsightEngine.computeMovers(
            deltas = moverInputs,
            prevCycleTotalSpendMinor = prevSelCatMap.values.sum()
        )
        val selTopExpCat = selCatMap.maxByOrNull { it.value }?.key
        val cashflowInsight = InsightEngine.computeCashflow(
            sixMonthCycles = cashflow6.map { CashflowCycleInput(it.monthIso, it.income, it.expense) },
            selectedMonthIso = activeSelectedMonth,
            topExpenseCategory = selTopExpCat
        )
        val netWorthInsight = InsightEngine.computeNetWorth(nwHistory.map { it.balance })
        val heatmapInputs = selectedCycleExpTxs.mapNotNull { tx ->
            val d = runCatching { LocalDate.parse(tx.dateIso) }.getOrNull() ?: return@mapNotNull null
            DayExpenseInput(d.dayOfWeek, txBase(tx))
        }
        val heatmapInsight = InsightEngine.computeHeatmap(heatmapInputs)
        val budgetInputs = budgets.filter { it.active }.map { b ->
            val excl = if (b.categoryName == null) b.excludedSet() else emptySet()
            val spent = if (b.categoryName == null) {
                selectedCycleExpTxs.filterNot { it.categoryName in excl }.sumOf { txBase(it) }
            } else {
                selectedCycleExpTxs.filter { it.categoryName == b.categoryName }.sumOf { txBase(it) }
            }
            BudgetStatusInput(
                name = b.name,
                categoryName = b.categoryName,
                limitMinor = b.limitAmount,
                spentMinor = spent
            )
        }
        val budgetsInsight = InsightEngine.computeBudgets(
            budgets = budgetInputs,
            cycleElapsedFraction = cycleElapsedFrac,
            daysLeftInCycle = daysLeft,
            isCurrentCycle = activeSelectedMonth == currentMonthStr
        )
        val computedInsights = VeloInsights(
            homePace = homePaceInsight,
            movers = moversInsight,
            cashflow = cashflowInsight,
            netWorth = netWorthInsight,
            heatmap = heatmapInsight,
            budgets = budgetsInsight
        )

        val merchantMem = MerchantMemoryIndex.build(txs, catByName.keys)

        fun expenseItemsFor(list: List<TransactionEntity>): List<CycleExpenseItem> =
            list.filter { it.type == "expense" }.mapNotNull { tx ->
                val d = runCatching { LocalDate.parse(tx.dateIso) }.getOrNull() ?: return@mapNotNull null
                CycleExpenseItem(d, tx.categoryName, txBase(tx))
            }

        val currentWeeklyPace = InsightEngine.computeWeeklyPace(
            cycleStart = currentWindow.start,
            cycleEnd = currentWindow.end,
            today = today,
            expenses = expenseItemsFor(curMonthTxs),
            cycleTargetMinor = paceTarget,
            excludedCategories = excludedCats
        )

        val selectedWindow = PaydayCycle.windowForKey(activeSelectedMonth, pdEnabled, pdDay, pdShift, holidayCal)
        val selectedWeeklyPace = InsightEngine.computeWeeklyPace(
            cycleStart = selectedWindow.start,
            cycleEnd = selectedWindow.end,
            today = if (activeSelectedMonth == currentMonthStr) today else selectedWindow.end.plusDays(1),
            expenses = expenseItemsFor(selectedCycleTxs),
            cycleTargetMinor = paceTarget,
            excludedCategories = excludedCats
        )

        val activeDebtRemaining = debts
            .filter { !it.settled && it.direction == "i_owe" }
            .sumOf { (it.totalAmount - it.paidAmount).coerceAtLeast(0L) }

        fun buildRecapFor(key: String): CycleRecapSummary? {
            val ym = runCatching { YearMonth.parse(key) }.getOrNull() ?: return null
            val win = PaydayCycle.windowForKey(key, pdEnabled, pdDay, pdShift, holidayCal)
            val list = byMonthMap[key].orEmpty()
            val inc = list.filter { it.type == "income" }.sumOf { txBase(it) }
            val exp = list.filter { it.type == "expense" }.sumOf { txBase(it) }
            val p3Keys = (1L..3L).map { ym.minusMonths(it).toString() }
            val p3NonEmpty = p3Keys.filter { byMonthMap[it].orEmpty().any { tx -> tx.type == "expense" } }
            val p3Count = p3NonEmpty.size.coerceAtLeast(1)
            val p3CatAvg = p3NonEmpty
                .flatMap { byMonthMap[it].orEmpty().filter { tx -> tx.type == "expense" } }
                .groupBy { it.categoryName }
                .mapValues { (_, items) -> items.sumOf { txBase(it) } / p3Count.toLong() }
            val p3Rates = p3Keys.mapNotNull { k ->
                val l = byMonthMap[k].orEmpty()
                val ki = l.filter { it.type == "income" }.sumOf { txBase(it) }
                val ke = l.filter { it.type == "expense" }.sumOf { txBase(it) }
                if (ki > 0L && ki >= ke * 0.25) (((ki - ke).toDouble() / ki.toDouble()) * 100.0).toInt() else null
            }
            val avgRate = if (p3Rates.isNotEmpty()) p3Rates.sum() / p3Rates.size else null
            return InsightEngine.computeCycleRecap(
                cycleKey = key,
                cycleStart = win.start,
                cycleEnd = win.end,
                incomeMinor = inc,
                expenseMinor = exp,
                expenses = expenseItemsFor(list),
                budgetLimitMinor = overallBudget?.limitAmount?.takeIf { it > 0L },
                excludedCategories = excludedCats,
                prev3CategoryAvgMinor = p3CatAvg,
                prev3AvgSavingsRatePct = avgRate,
                activeDebtRemainingMinor = activeDebtRemaining
            )
        }

        val lastCompletedRecap = buildRecapFor(currentYm.minusMonths(1).toString())
        val selectedRecap = if (activeSelectedMonth == currentMonthStr) {
            lastCompletedRecap
        } else {
            buildRecapFor(activeSelectedMonth)
        }
        val showRecapBanner = cycleDayIndex <= 4 &&
            lastCompletedRecap != null &&
            lastCompletedRecap.txCount >= 5 &&
            settings.dismissedRecapCycle != lastCompletedRecap.cycleKey

        VeloUiState(
            wallets = computedWallets,
            walletsById = walletsById,
            totalNetWorthVnd = netWorth,
            spendableTotalVnd = spendableTotal,
            billsEnvelopeTotalVnd = billsEnvelopeTotal,
            reserveTotalVnd = reserveTotal,
            savingsTotalVnd = savingsTotal,
            upcomingBillsInCycle = upcomingBills,
            upcomingBillsTotalVnd = upcomingBillsTotal,
            upcomingBillsFromSpendingVnd = upcomingBillsFromSpending,
            freeToSpendVnd = freeToSpend,
            goalEffectiveSavedMap = goalEffectiveSaved,
            currentWeeklyPace = currentWeeklyPace,
            selectedWeeklyPace = selectedWeeklyPace,
            lastCompletedCycleRecap = lastCompletedRecap,
            selectedCycleRecap = selectedRecap,
            showHomeRecapBanner = showRecapBanner,
            maturingSoonWallet = maturingSoon,
            categories = cats,
            categoriesByName = catByName,
            expenseCategoriesByFreq = expByFreq,
            incomeCategoriesByFreq = incByFreq,
            quickTemplates = templates,
            transactions = txs,
            availableMonths = availMonths,
            monthIncome = monthInc,
            monthExpense = monthExp,
            monthNet = monthNet,
            monthBudgetedExpense = monthBudgetedExp,
            monthExcludedExpense = monthExcludedExp,
            excludedBudgetCategories = excludedCats,
            paceTargetVnd = paceTarget,
            paceUsingBudget = paceUsingBudget,
            cycleDayIndex = cycleDayIndex,
            cycleTotalDays = cycleTotalDays,
            cycleElapsedFraction = cycleElapsedFrac,
            prev3AvgExpense = prev3Avg,
            safeToSpendDaily = safeDaily,
            daysLeftInMonth = daysLeft,
            topMonthCategories = topCats,
            recentTransactions = txs.take(6),
            sixMonthCashflow = cashflow6,
            netWorthHistory = nwHistory,
            budgets = budgets,
            recurring = rec,
            debts = debts,
            goals = goals,
            pendingNotifications = pending,
            settings = settings,
            settingsLoaded = true,
            selectedMonth = activeSelectedMonth,
            currentMonthIso = currentMonthStr,
            currentCycleTitle = PaydayCycle.formatCycleTitle(currentMonthStr, pdEnabled, pdDay, pdShift, appLocale, holidayCal),
            selectedCycleTitle = PaydayCycle.formatCycleTitle(activeSelectedMonth, pdEnabled, pdDay, pdShift, appLocale, holidayCal),
            nextPaydayIso = currentWindow.nextPayday.toString(),
            insights = computedInsights,
            merchantMemory = merchantMem,
            ready = ready
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), VeloUiState())

    init {
        viewModelScope.launch {
            val s = repo.prefs.getSettingsOnce()
            if (s.seeded || s.onboardingCompleted) {
                repo.ensureSeeded()
            }
            repo.processAutoRecurring()
            VeloReminderManager.scheduleDailyCheck(getApplication())
            VeloReminderManager.checkAndNotify(getApplication(), force = false)
            readyFlow.value = true
        }
    }

    fun completeOnboarding(
        currency: String,
        languageTag: String,
        themeKey: String,
        paydayEnabled: Boolean,
        paydayDay: Int,
        initialBankBalance: Long = 0L,
        initialCashBalance: Long = 0L
    ) = viewModelScope.launch {
        val holidayRegion = if (currency.equals("VND", ignoreCase = true)) {
            HolidayCalendar.VIETNAM.code
        } else {
            HolidayCalendar.suggestedForLocale(Locale.getDefault()).code
        }
        repo.prefs.completeOnboarding(
            currency = currency,
            languageTag = languageTag,
            themeKey = themeKey,
            paydayEnabled = paydayEnabled,
            paydayDay = paydayDay,
            holidayRegion = holidayRegion
        )
        LocaleHelper.persistTagSync(getApplication(), languageTag)
        repo.ensureSeeded(
            initialBankBalance = initialBankBalance,
            initialCashBalance = initialCashBalance
        )
        selectedMonthFlow.value = null
        repo.notifyWidgetUpdate()
    }

    fun dismissStarterChecklist() = viewModelScope.launch {
        repo.prefs.setStarterChecklistDismissed(true)
    }

    fun dismissFeatureTip(tipId: String) = viewModelScope.launch {
        repo.prefs.dismissFeatureTip(tipId)
    }

    fun selectMonth(ym: String) {
        selectedMonthFlow.value = ym
    }

    fun shiftMonth(deltaMonths: Long) {
        val active = selectedMonthFlow.value ?: uiState.value.currentMonthIso
        val cur = runCatching { LocalDate.parse("$active-01") }.getOrDefault(LocalDate.now().withDayOfMonth(1))
        selectedMonthFlow.value = cur.plusMonths(deltaMonths).toString().take(7)
    }

    fun saveTransaction(tx: TransactionEntity) = viewModelScope.launch { repo.saveTransaction(tx) }
    fun moveTransactionToWallet(tx: TransactionEntity, targetWalletId: Long) = viewModelScope.launch {
        if (tx.walletId == targetWalletId || tx.type == "transfer") return@launch
        val targetWallet = uiState.value.walletsById[targetWalletId] ?: return@launch
        repo.saveTransaction(
            tx.copy(
                walletId = targetWallet.id,
                currency = targetWallet.currency
            )
        )
    }
    fun saveTransferWithFee(tx: TransactionEntity, feeAmount: Long, feeCategory: String) =
        viewModelScope.launch { repo.saveTransferWithOptionalFee(tx, feeAmount, feeCategory) }
    fun deleteTransaction(tx: TransactionEntity) = viewModelScope.launch { repo.deleteTransaction(tx) }
    fun duplicateTransaction(tx: TransactionEntity) = viewModelScope.launch {
        val today = LocalDate.now()
        repo.saveTransaction(
            tx.copy(
                id = 0L,
                dateIso = today.toString(),
                monthIso = today.toString().take(7),
                timestampMillis = System.currentTimeMillis()
            )
        )
    }

    fun saveWallet(w: WalletEntity) = viewModelScope.launch { repo.saveWallet(w) }
    fun reconcileWalletBalance(w: WalletEntity, currentBal: Long, targetBal: Long) =
        viewModelScope.launch { repo.reconcileWalletBalance(w, currentBal, targetBal) }
    fun deleteWallet(w: WalletEntity) = viewModelScope.launch { repo.deleteWallet(w) }

    fun addCategory(c: CategoryEntity) = viewModelScope.launch { repo.addCategory(c) }
    fun saveCategory(c: CategoryEntity, oldName: String? = null) =
        viewModelScope.launch { repo.saveCategory(c, oldName) }
    fun deleteCategory(c: CategoryEntity) = viewModelScope.launch { repo.deleteCategory(c) }

    fun saveBudget(b: BudgetEntity) = viewModelScope.launch { repo.saveBudget(b) }
    fun deleteBudget(b: BudgetEntity) = viewModelScope.launch { repo.deleteBudget(b) }

    fun saveRecurring(r: RecurringEntity) = viewModelScope.launch { repo.saveRecurring(r) }
    fun deleteRecurring(r: RecurringEntity) = viewModelScope.launch { repo.deleteRecurring(r) }
    fun logRecurringNow(
        r: RecurringEntity,
        actualAmount: Long? = null,
        walletIdOverride: Long? = null,
        updateEstimate: Boolean = false
    ) = viewModelScope.launch {
        repo.logRecurringNow(r, actualAmount, walletIdOverride, updateEstimate)
    }
    fun dismissCycleRecap(cycleKey: String) = viewModelScope.launch {
        repo.prefs.setDismissedRecapCycle(cycleKey)
    }
    fun logPaydayTransfer(fromWalletId: Long, toWalletId: Long, amount: Long, note: String) = viewModelScope.launch {
        if (fromWalletId == toWalletId || amount <= 0L) return@launch
        val fromW = uiState.value.walletsById[fromWalletId] ?: return@launch
        val today = LocalDate.now()
        repo.saveTransaction(
            TransactionEntity(
                type = "transfer",
                amount = amount,
                currency = fromW.currency,
                categoryName = "Transfer",
                walletId = fromWalletId,
                toWalletId = toWalletId,
                dateIso = today.toString(),
                monthIso = today.toString().take(7),
                note = note.ifBlank { "Payday split" },
                source = "manual"
            )
        )
    }

    fun saveDebt(d: DebtEntity) = viewModelScope.launch { repo.saveDebt(d) }
    fun deleteDebt(d: DebtEntity) = viewModelScope.launch { repo.deleteDebt(d) }
    fun recordDebtPayment(d: DebtEntity, amount: Long, walletId: Long, dateIso: String = LocalDate.now().toString()) =
        viewModelScope.launch { repo.recordDebtPayment(d, amount, walletId, dateIso) }

    fun saveGoal(g: SavingsGoalEntity) = viewModelScope.launch { repo.saveGoal(g) }
    fun deleteGoal(g: SavingsGoalEntity) = viewModelScope.launch { repo.deleteGoal(g) }
    fun contributeGoal(g: SavingsGoalEntity, amount: Long) =
        viewModelScope.launch { repo.contributeToGoal(g, amount) }

    fun approveNotification(n: PendingNotificationEntity, category: String, walletId: Long, note: String) =
        viewModelScope.launch { repo.approvePendingNotification(n, category, walletId, note) }

    fun approveNotificationAsTransfer(n: PendingNotificationEntity, fromWalletId: Long, toWalletId: Long, note: String) =
        viewModelScope.launch { repo.approveNotificationAsTransfer(n, fromWalletId, toWalletId, note) }

    fun linkNotificationsAsTransfer(
        outgoing: PendingNotificationEntity,
        incoming: PendingNotificationEntity,
        fromWalletId: Long,
        toWalletId: Long,
        note: String
    ) = viewModelScope.launch {
        repo.linkNotificationsAsTransfer(outgoing, incoming, fromWalletId, toWalletId, note)
    }

    fun approveNotificationAsDebt(n: PendingNotificationEntity, debt: DebtEntity, walletId: Long) =
        viewModelScope.launch { repo.approveNotificationAsDebtPayment(n, debt, walletId) }

    fun approveNotificationAsBill(n: PendingNotificationEntity, bill: RecurringEntity, walletId: Long) =
        viewModelScope.launch { repo.approveNotificationAsBillPayment(n, bill, walletId) }

    fun approveAllPendingNotifications() = viewModelScope.launch {
        val snapshot = uiState.value
        val wallets = snapshot.wallets.map { it.wallet }
        val overrides = snapshot.settings.bankWalletOverrides
        snapshot.pendingNotifications.forEach { alert ->
            val cleanNote = alert.rawTitle.takeIf { it.isNotBlank() && !it.contains("Biến động", ignoreCase = true) }
                ?: alert.appLabel
            val wId = repo.matchWalletForBank(alert.appLabel, wallets, alert.appPackage, overrides)
            val learnedCat = snapshot.merchantMemory.suggest(cleanNote, alert.detectedType)?.categoryName
            val cat = learnedCat ?: alert.suggestedCategory
            repo.approvePendingNotification(alert, cat, wId, cleanNote)
        }
    }

    fun restoreNotification(n: PendingNotificationEntity) =
        viewModelScope.launch { repo.restorePendingNotification(n) }

    fun dismissNotification(n: PendingNotificationEntity) =
        viewModelScope.launch { repo.dismissPendingNotification(n) }

    fun dismissAllNotifications() =
        viewModelScope.launch { repo.dismissAllPendingNotifications() }

    fun setBankPackageEnabled(pkg: String, enabled: Boolean) =
        viewModelScope.launch { repo.prefs.setBankPackageEnabled(pkg, enabled) }

    fun addCustomBankApp(pkg: String, label: String) =
        viewModelScope.launch { repo.prefs.addCustomBankApp(pkg, label) }

    fun removeCustomBankApp(pkg: String) =
        viewModelScope.launch { repo.prefs.removeCustomBankApp(pkg) }

    fun addCaptureLogEntryAsDraft(entry: BankCaptureLogEntry) = viewModelScope.launch {
        val forced = BankNotificationParser.parse(
            pkg = entry.appPackage,
            rawTitle = entry.rawTitle,
            rawText = entry.rawText,
            customFinancePackages = uiState.value.settings.customBankApps
        )
        val draft = if (forced != null) {
            PendingNotificationEntity(
                appPackage = forced.appPackage,
                appLabel = forced.appLabel,
                rawTitle = forced.title,
                rawText = forced.text,
                detectedType = forced.detectedType,
                detectedAmount = forced.detectedAmount,
                suggestedCategory = forced.suggestedCategory,
                timestampMillis = entry.timestampMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
            )
        } else {
            PendingNotificationEntity(
                appPackage = entry.appPackage,
                appLabel = entry.appLabel,
                rawTitle = entry.rawTitle.ifBlank { entry.appLabel },
                rawText = entry.rawText,
                detectedType = entry.detectedType.ifBlank { "expense" },
                detectedAmount = entry.detectedAmount.coerceAtLeast(0L),
                suggestedCategory = BankNotificationParser.guessCategory("${entry.rawTitle} ${entry.rawText}", entry.detectedType),
                timestampMillis = entry.timestampMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
            )
        }
        repo.addOrMergePendingNotification(draft)
    }

    fun matchWalletIdForBank(appLabel: String, appPackage: String = ""): Long =
        repo.matchWalletForBank(
            appLabel = appLabel,
            wallets = uiState.value.wallets.map { it.wallet },
            appPackage = appPackage,
            overrides = uiState.value.settings.bankWalletOverrides
        )

    fun simulateBankNotification() = viewModelScope.launch {
        val now = System.currentTimeMillis()
        val cur = uiState.value.settings.defaultCurrency.uppercase(Locale.US)
        val draft = when (cur) {
            "VND" -> PendingNotificationEntity(
                appPackage = "com.VCB",
                appLabel = "Vietcombank (Test)",
                rawTitle = "Highlands Coffee",
                rawText = "Số dư TK VCB 0000123456 -65,000 VND lúc 12:30. Số dư 950,000 VND. ND: Highlands Coffee",
                detectedType = "expense",
                detectedAmount = 65_000L,
                suggestedCategory = "Food & Beverage",
                timestampMillis = now
            )
            "USD" -> PendingNotificationEntity(
                appPackage = "com.chase.sig.android",
                appLabel = "Chase (Test)",
                rawTitle = "Starbucks",
                rawText = "You spent \$6.50 at Starbucks. Available balance: \$1,240.50",
                detectedType = "expense",
                detectedAmount = 650L,
                suggestedCategory = "Food & Beverage",
                timestampMillis = now
            )
            "EUR" -> PendingNotificationEntity(
                appPackage = "com.revolut.revolut",
                appLabel = "Revolut (Test)",
                rawTitle = "Blue Bottle Coffee",
                rawText = "You spent €5.40 at Blue Bottle Coffee. Available balance: €820.15",
                detectedType = "expense",
                detectedAmount = 540L,
                suggestedCategory = "Food & Beverage",
                timestampMillis = now
            )
            "GBP" -> PendingNotificationEntity(
                appPackage = "co.uk.getmondo",
                appLabel = "Monzo (Test)",
                rawTitle = "Pret A Manger",
                rawText = "You spent £4.80 at Pret A Manger. Balance: £640.20",
                detectedType = "expense",
                detectedAmount = 480L,
                suggestedCategory = "Food & Beverage",
                timestampMillis = now
            )
            "SGD" -> PendingNotificationEntity(
                appPackage = "com.dbs.sg.dbsmbanking",
                appLabel = "DBS (Test)",
                rawTitle = "Ya Kun Kaya Toast",
                rawText = "You paid S\$5.60 at Ya Kun Kaya Toast. Available balance: S\$1,420.00",
                detectedType = "expense",
                detectedAmount = 560L,
                suggestedCategory = "Food & Beverage",
                timestampMillis = now
            )
            "JPY" -> PendingNotificationEntity(
                appPackage = "jp.ne.paypay.android.app",
                appLabel = "PayPay (Test)",
                rawTitle = "7-Eleven",
                rawText = "You paid ¥680 at 7-Eleven. Balance: ¥42,500",
                detectedType = "expense",
                detectedAmount = 680L,
                suggestedCategory = "Food & Beverage",
                timestampMillis = now
            )
            "KRW" -> PendingNotificationEntity(
                appPackage = "com.kakaopay.app",
                appLabel = "KakaoPay (Test)",
                rawTitle = "Starbucks",
                rawText = "You paid ₩6,500 at Starbucks. Balance: ₩380,000",
                detectedType = "expense",
                detectedAmount = 6_500L,
                suggestedCategory = "Food & Beverage",
                timestampMillis = now
            )
            else -> {
                val spec = CurrencyRegistry.get(cur)
                val amtMinor = if (spec.decimals == 2) 1_250L else 500L
                val balMinor = if (spec.decimals == 2) 125_000L else 50_000L
                val amtStr = CurrencyRegistry.formatMinorForInput(amtMinor, cur)
                val balStr = CurrencyRegistry.formatMinorForInput(balMinor, cur)
                PendingNotificationEntity(
                    appPackage = "com.revolut.revolut",
                    appLabel = "Bank (Test)",
                    rawTitle = "Starbucks",
                    rawText = "You spent $amtStr $cur at Starbucks. Available balance: $balStr $cur",
                    detectedType = "expense",
                    detectedAmount = amtMinor,
                    suggestedCategory = "Food & Beverage",
                    timestampMillis = now
                )
            }
        }
        repo.addOrMergePendingNotification(draft)
    }

    fun setTheme(key: String) = viewModelScope.launch { repo.prefs.setTheme(key) }
    fun setDefaultCurrency(code: String) = viewModelScope.launch {
        repo.prefs.setDefaultCurrency(code)
        repo.notifyWidgetUpdate()
    }
    fun setLanguageTag(tag: String) = viewModelScope.launch {
        repo.prefs.setLanguageTag(tag)
        LocaleHelper.persistTagSync(getApplication(), tag)
        repo.notifyWidgetUpdate()
    }
    fun setAppIcon(key: String) = viewModelScope.launch {
        repo.prefs.setAppIcon(key)
        com.velo.spend.data.util.AppIconManager.applyIcon(getApplication(), key)
    }
    fun toggleHideBalances() = viewModelScope.launch {
        repo.prefs.setHideBalances(!uiState.value.settings.hideBalances)
        repo.notifyWidgetUpdate()
    }
    fun toggleSpendableHero() = viewModelScope.launch {
        repo.prefs.setShowSpendableHero(!uiState.value.settings.showSpendableHero)
    }
    fun setPaydayCycle(enabled: Boolean, day: Int, shiftBusinessDay: Boolean) = viewModelScope.launch {
        repo.prefs.setPaydayCycle(enabled, day, shiftBusinessDay)
        selectedMonthFlow.value = null // snap smoothly to current cycle under new setting
    }
    fun setPaydayHolidayRegion(regionCode: String) = viewModelScope.launch {
        repo.prefs.setPaydayHolidayRegion(regionCode)
        selectedMonthFlow.value = null
    }
    fun setRemindersEnabled(enabled: Boolean) = viewModelScope.launch {
        repo.prefs.setRemindersEnabled(enabled)
        if (enabled) {
            VeloReminderManager.scheduleDailyCheck(getApplication())
        }
    }
    fun setPinCode(pin: String) = viewModelScope.launch { repo.prefs.setPinCode(pin) }
    fun setBiometricEnabled(enabled: Boolean) = viewModelScope.launch { repo.prefs.setBiometricEnabled(enabled) }
    fun setAutoApproveNotif(enabled: Boolean) = viewModelScope.launch { repo.prefs.setAutoApproveNotifications(enabled) }
    fun setAutoCheckUpdates(enabled: Boolean) = viewModelScope.launch { repo.prefs.setAutoCheckUpdates(enabled) }
    fun dismissUpdateBanner(tag: String) = viewModelScope.launch { repo.prefs.setDismissedUpdateTag(tag) }
    fun recordUpdateChecked(millis: Long) = viewModelScope.launch { repo.prefs.setLastUpdateCheckMillis(millis) }

    fun checkForUpdates(silent: Boolean) {
        AppUpdateManager.checkForUpdates(
            context = getApplication(),
            silent = silent,
            onCheckedTimestamp = { ts -> recordUpdateChecked(ts) }
        )
    }

    fun maybeAutoCheckUpdates() {
        val s = uiState.value.settings
        if (!s.autoCheckUpdates) return
        val sixHoursMs = 6L * 60L * 60L * 1000L
        if (System.currentTimeMillis() - s.lastUpdateCheckMillis < sixHoursMs) return
        checkForUpdates(silent = true)
    }
}

private data class Tuple5<A, B, C, D, E>(val a: A, val b: B, val c: C, val d: D, val e: E)
