package com.velo.spend.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.velo.spend.R
import com.velo.spend.data.model.BudgetEntity
import com.velo.spend.data.model.DebtEntity
import com.velo.spend.data.model.RecurringEntity
import com.velo.spend.data.model.SavingsGoalEntity
import com.velo.spend.data.util.CurrencyRegistry
import com.velo.spend.data.util.HolidayCalendar
import com.velo.spend.data.util.LocaleHelper
import com.velo.spend.data.util.PaydayCycle
import com.velo.spend.data.util.localizedCategoryName
import com.velo.spend.ui.components.DismissibleTipBanner
import com.velo.spend.ui.components.EmptyStateCard
import com.velo.spend.ui.components.GuideIconButton
import com.velo.spend.ui.components.InsightStrip
import com.velo.spend.ui.components.VeloCard
import com.velo.spend.ui.components.VeloCycleArrowBar
import com.velo.spend.ui.components.VeloMoneyOutlinedField
import com.velo.spend.ui.components.VeloMoneyText
import com.velo.spend.ui.components.VeloProgressBar
import com.velo.spend.ui.components.VeloSegmentedControl
import com.velo.spend.ui.components.VeloTonalButton
import com.velo.spend.ui.components.VeloVerticalHairline
import com.velo.spend.ui.components.formatCompactMoney
import com.velo.spend.ui.components.formatMoney
import com.velo.spend.ui.components.resolveBudgetText
import com.velo.spend.ui.theme.LocalVeloTheme
import com.velo.spend.ui.viewmodel.VeloUiState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanningScreen(
    state: VeloUiState,
    onSelectMonth: (String) -> Unit,
    onShiftMonth: (Long) -> Unit,
    onSaveBudget: (BudgetEntity) -> Unit,
    onDeleteBudget: (BudgetEntity) -> Unit,
    onSaveRecurring: (RecurringEntity) -> Unit,
    onDeleteRecurring: (RecurringEntity) -> Unit,
    onLogRecurring: (RecurringEntity, Long?, Long?, Boolean) -> Unit,
    onSaveDebt: (DebtEntity) -> Unit,
    onDeleteDebt: (DebtEntity) -> Unit,
    onPayDebt: (DebtEntity, Long, Long, String) -> Unit,
    onSaveGoal: (SavingsGoalEntity) -> Unit,
    onDeleteGoal: (SavingsGoalEntity) -> Unit,
    onContributeGoal: (SavingsGoalEntity, Long) -> Unit,
    onOpenPaydaySplit: () -> Unit = {},
    onOpenGuide: () -> Unit = {},
    onDismissTip: () -> Unit = {}
) {
    val theme = LocalVeloTheme.current
    val ctx = LocalContext.current
    val locale = LocaleHelper.activeLocale(ctx)
    val baseCurrency = state.settings.defaultCurrency
    val hide = state.settings.hideBalances
    var section by remember { mutableStateOf("budgets") }

    var showBudgetDlg by remember { mutableStateOf(false) }
    var editingBudget by remember { mutableStateOf<BudgetEntity?>(null) }
    var showRecDlg by remember { mutableStateOf(false) }
    var editingRec by remember { mutableStateOf<RecurringEntity?>(null) }
    var showDebtDlg by remember { mutableStateOf(false) }
    var editingDebt by remember { mutableStateOf<DebtEntity?>(null) }
    var showGoalDlg by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<SavingsGoalEntity?>(null) }
    var payingDebt by remember { mutableStateOf<DebtEntity?>(null) }
    var contributingGoal by remember { mutableStateOf<SavingsGoalEntity?>(null) }
    var confirmDeleteBudget by remember { mutableStateOf<BudgetEntity?>(null) }
    var confirmDeleteRec by remember { mutableStateOf<RecurringEntity?>(null) }
    var confirmDeleteDebt by remember { mutableStateOf<DebtEntity?>(null) }
    var confirmDeleteGoal by remember { mutableStateOf<SavingsGoalEntity?>(null) }
    var loggingVariableRec by remember { mutableStateOf<RecurringEntity?>(null) }
    var loggedRecIds by remember { mutableStateOf(setOf<Long>()) }

    val monthExpenses = remember(state.transactions, state.selectedMonth, state.settings) {
        val pdEnabled = state.settings.paydayCycleEnabled
        val pdDay = state.settings.paydayDay
        val pdShift = state.settings.paydayShiftBusinessDay
        val holidayCal = HolidayCalendar.fromCode(state.settings.paydayHolidayRegion)
        state.transactions.filter {
            it.type == "expense" && PaydayCycle.cycleKeyForIso(it.dateIso, pdEnabled, pdDay, pdShift, holidayCal) == state.selectedMonth
        }
    }
    fun txBase(amount: Long, walletId: Long, txCurrency: String = baseCurrency): Long {
        val w = state.walletsById[walletId]
        val fromCur = w?.currency ?: txCurrency
        val fromRate = w?.exchangeRateToVnd ?: CurrencyRegistry.defaultRateToVnd(fromCur)
        return CurrencyRegistry.convertMinor(amount, fromCur, fromRate, baseCurrency)
    }
    val defaultWalletId = state.wallets.firstOrNull { it.wallet.id == state.settings.lastWalletId }?.wallet?.id
        ?: state.wallets.firstOrNull()?.wallet?.id ?: 1L

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.plan_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.width(4.dp))
                GuideIconButton(onClick = onOpenGuide)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onOpenPaydaySplit() },
                    color = theme.recessedSurface,
                    shape = CircleShape
                ) {
                    Text(
                        stringResource(R.string.payday_split_btn),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                    )
                }
                Surface(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            when (section) {
                                "budgets" -> showBudgetDlg = true
                                "recurring" -> showRecDlg = true
                                "debts" -> showDebtDlg = true
                                "goals" -> showGoalDlg = true
                            }
                        },
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = CircleShape
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.action_new), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        VeloSegmentedControl(
            options = listOf(
                "budgets" to stringResource(R.string.plan_tab_budgets),
                "recurring" to stringResource(R.string.plan_tab_bills),
                "debts" to stringResource(R.string.plan_tab_debts),
                "goals" to stringResource(R.string.plan_tab_goals)
            ),
            selectedKey = section,
            onSelect = { section = it }
        )
        Spacer(Modifier.height(12.dp))

        if ("plan" !in state.settings.dismissedTips) {
            DismissibleTipBanner(
                text = stringResource(R.string.tip_plan_banner),
                onOpenGuide = onOpenGuide,
                onDismiss = onDismissTip
            )
            Spacer(Modifier.height(12.dp))
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 124.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (section) {
                "budgets" -> {
                    val isCurrentCycle = state.selectedMonth == state.currentMonthIso
                    item(key = "budget_cycle_bar") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(if (state.settings.paydayCycleEnabled) R.string.plan_label_cycle else R.string.plan_label_month),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val localizedCycleTitle = remember(state.selectedMonth, state.settings, locale) {
                                PaydayCycle.formatCycleTitle(
                                    state.selectedMonth,
                                    state.settings.paydayCycleEnabled,
                                    state.settings.paydayDay,
                                    state.settings.paydayShiftBusinessDay,
                                    locale,
                                    HolidayCalendar.fromCode(state.settings.paydayHolidayRegion)
                                )
                            }
                            VeloCycleArrowBar(
                                title = localizedCycleTitle,
                                isCurrentCycle = isCurrentCycle,
                                onShiftMonth = onShiftMonth,
                                onJumpCurrent = { onSelectMonth(state.currentMonthIso) }
                            )
                        }
                    }
                    if (state.budgets.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = stringResource(R.string.plan_empty_budgets_title),
                                body = stringResource(R.string.plan_empty_budgets),
                                actionLabel = stringResource(R.string.plan_add_budget_cta),
                                onAction = { showBudgetDlg = true }
                            )
                        }
                    } else {
                        val overallBudget = state.budgets.firstOrNull { it.categoryName == null }
                        val overallExcluded = overallBudget?.excludedSet().orEmpty()
                        val totalCap = overallBudget?.limitAmount ?: state.budgets.sumOf { it.limitAmount }
                        val totalSpent = if (overallBudget != null && overallExcluded.isNotEmpty()) {
                            monthExpenses.filterNot { it.categoryName in overallExcluded }.sumOf { txBase(it.amount, it.walletId, it.currency) }
                        } else {
                            monthExpenses.sumOf { txBase(it.amount, it.walletId, it.currency) }
                        }
                        val overallPct = if (totalCap > 0L) ((totalSpent * 100.0) / totalCap).roundToInt() else 0
                        item(key = "budget_overview") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = theme.recessedSurface,
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(stringResource(R.string.plan_monthly_cap), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            if (hide) "••••" else formatCompactMoney(totalCap, baseCurrency),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    VeloVerticalHairline(height = 24.dp)
                                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(stringResource(R.string.plan_spent), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            if (hide) "••••" else formatCompactMoney(totalSpent, baseCurrency),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (overallPct >= 100) theme.expenseColor else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    VeloVerticalHairline(height = 24.dp)
                                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(stringResource(R.string.plan_used), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            "$overallPct%",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (overallPct >= 100) theme.expenseColor else theme.incomeColor
                                        )
                                    }
                                }
                            }
                        }
                        state.insights.budgets?.let { bInsight ->
                            item(key = "budget_insight") {
                                InsightStrip(
                                    text = resolveBudgetText(bInsight, baseCurrency, hide),
                                    tone = bInsight.tone
                                )
                            }
                        }
                    }
                    items(state.budgets, key = { it.id }) { b ->
                        val excludedSet = if (b.categoryName == null) b.excludedSet() else emptySet()
                        val spent = if (b.categoryName == null) {
                            monthExpenses.filterNot { it.categoryName in excludedSet }.sumOf { txBase(it.amount, it.walletId, it.currency) }
                        } else {
                            monthExpenses.filter { it.categoryName == b.categoryName }.sumOf { txBase(it.amount, it.walletId, it.currency) }
                        }
                        val excludedAmt = if (excludedSet.isEmpty()) 0L else {
                            monthExpenses.filter { it.categoryName in excludedSet }.sumOf { txBase(it.amount, it.walletId, it.currency) }
                        }
                        val pct = if (b.limitAmount > 0L) (spent.toFloat() / b.limitAmount.toFloat()) else 0f
                        val barColor = when {
                            pct >= 1f -> theme.expenseColor
                            pct >= b.alertThresholdPct / 100f -> if (theme.isDark) Color(0xFFE5A93B) else Color(0xFFC27A14)
                            else -> theme.incomeColor
                        }
                        val periodLbl = localizedFrequency(b.period)
                        val allCatsLbl = stringResource(R.string.plan_all_categories)
                        val scopeSubtitle = when {
                            b.categoryName != null -> "${localizedCategoryName(b.categoryName)} · $periodLbl"
                            excludedSet.isEmpty() -> "$allCatsLbl · $periodLbl"
                            excludedSet.size == 1 -> "$allCatsLbl · ${stringResource(R.string.pace_excl_one, localizedCategoryName(excludedSet.first()))}"
                            else -> "$allCatsLbl · ${stringResource(R.string.pace_excl_many, excludedSet.size)}"
                        }
                        VeloCard(
                            modifier = Modifier.clickable { editingBudget = b }
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            b.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = scopeSubtitle,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Surface(
                                            color = barColor.copy(alpha = 0.12f),
                                            shape = CircleShape
                                        ) {
                                            Text(
                                                text = "${(pct * 100f).roundToInt()}%",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = barColor,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                            )
                                        }
                                        Icon(
                                            Icons.Rounded.MoreHoriz,
                                            contentDescription = stringResource(R.string.cd_edit_budget),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                VeloProgressBar(
                                    progress = pct,
                                    color = barColor,
                                    height = 4.5.dp,
                                    markerProgress = if (isCurrentCycle) state.cycleElapsedFraction else null
                                )
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    VeloMoneyText(
                                        amount = spent,
                                        currency = baseCurrency,
                                        hide = hide,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = stringResource(R.string.plan_of_limit, formatMoney(b.limitAmount, baseCurrency, hide)),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                val remaining = b.limitAmount - spent
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = when {
                                        remaining >= 0 && isCurrentCycle -> stringResource(
                                            R.string.plan_left_days,
                                            formatMoney(remaining, baseCurrency, hide),
                                            state.daysLeftInMonth
                                        )
                                        remaining >= 0 -> stringResource(
                                            R.string.plan_left,
                                            formatMoney(remaining, baseCurrency, hide)
                                        )
                                        else -> stringResource(
                                            R.string.plan_over_budget,
                                            formatMoney(-remaining, baseCurrency, hide)
                                        )
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (remaining >= 0) MaterialTheme.colorScheme.onSurfaceVariant else theme.expenseColor
                                )
                                if (excludedAmt > 0L) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = stringResource(
                                            R.string.plan_fixed_excluded,
                                            formatMoney(excludedAmt, baseCurrency, hide)
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                                    )
                                }
                            }
                        }
                    }
                }

                "recurring" -> {
                    if (state.recurring.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = stringResource(R.string.plan_empty_bills_title),
                                body = stringResource(R.string.plan_empty_bills),
                                actionLabel = stringResource(R.string.plan_add_bill_cta),
                                onAction = { showRecDlg = true }
                            )
                        }
                    }
                    items(state.recurring, key = { it.id }) { rec ->
                        val recWallet = state.walletsById[rec.walletId]
                        val alreadyLogged = rec.id in loggedRecIds
                        VeloCard(
                            modifier = Modifier.clickable { editingRec = rec }
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(rec.title, style = MaterialTheme.typography.titleMedium)
                                            if (rec.isVariable) {
                                                val amber = if (theme.isDark) Color(0xFFE5A93B) else Color(0xFFC27A14)
                                                Surface(
                                                    color = amber.copy(alpha = 0.15f),
                                                    shape = CircleShape
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.plan_bill_est_badge),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = amber,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            "${localizedCategoryName(rec.categoryName)} · ${localizedFrequency(rec.frequency)} · ${stringResource(R.string.plan_due_date, rec.nextDueDateIso)}" +
                                                (recWallet?.name?.let { " · $it" } ?: ""),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (rec.isVariable && !hide) {
                                            Text(
                                                text = "~",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        VeloMoneyText(
                                            amount = rec.amount,
                                            currency = recWallet?.currency ?: baseCurrency,
                                            hide = hide,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (rec.type == "income") theme.incomeColor else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    VeloTonalButton(
                                        onClick = {
                                            if (!alreadyLogged) {
                                                if (rec.isVariable) {
                                                    loggingVariableRec = rec
                                                } else {
                                                    loggedRecIds = loggedRecIds + rec.id
                                                    onLogRecurring(rec, null, null, false)
                                                }
                                            }
                                        },
                                        enabled = !alreadyLogged
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(stringResource(if (alreadyLogged) R.string.plan_logged else R.string.plan_log_now), style = MaterialTheme.typography.labelMedium)
                                    }
                                    Icon(
                                        Icons.Rounded.MoreHoriz,
                                        contentDescription = stringResource(R.string.cd_edit_bill),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                "debts" -> {
                    if (state.debts.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = stringResource(R.string.plan_empty_debts_title),
                                body = stringResource(R.string.plan_empty_debts),
                                actionLabel = stringResource(R.string.plan_add_debt_cta),
                                onAction = { showDebtDlg = true }
                            )
                        }
                    }
                    items(state.debts, key = { it.id }) { debt ->
                        val pct = if (debt.totalAmount > 0L) (debt.paidAmount.toFloat() / debt.totalAmount.toFloat()) else 0f
                        VeloCard(
                            modifier = Modifier.clickable { editingDebt = debt }
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(debt.personName, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            stringResource(if (debt.direction == "owe_me") R.string.plan_owes_me else R.string.plan_i_owe),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (debt.direction == "owe_me") theme.incomeColor else theme.expenseColor
                                        )
                                    }
                                    if (debt.settled) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = stringResource(R.string.plan_settled), tint = theme.incomeColor)
                                    } else {
                                        Text(
                                            stringResource(R.string.plan_left, formatMoney(debt.totalAmount - debt.paidAmount, baseCurrency, hide)),
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                VeloProgressBar(progress = pct, color = MaterialTheme.colorScheme.primary, height = 4.dp)
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (!debt.settled) {
                                        VeloTonalButton(onClick = { payingDebt = debt }) {
                                            Text(stringResource(R.string.plan_record_payment), style = MaterialTheme.typography.labelMedium)
                                        }
                                    } else {
                                        Text(stringResource(R.string.plan_settled), style = MaterialTheme.typography.labelMedium, color = theme.incomeColor)
                                    }
                                    Icon(
                                        Icons.Rounded.MoreHoriz,
                                        contentDescription = stringResource(R.string.cd_edit_debt),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                "goals" -> {
                    if (state.goals.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = stringResource(R.string.plan_empty_goals_title),
                                body = stringResource(R.string.plan_empty_goals),
                                actionLabel = stringResource(R.string.plan_add_goal_cta),
                                onAction = { showGoalDlg = true }
                            )
                        }
                    }
                    items(state.goals, key = { it.id }) { g ->
                        val linkedIds = g.linkedWalletIdSet()
                        val effectiveSaved = state.goalEffectiveSavedMap[g.id] ?: g.savedAmount
                        val pct = if (g.targetAmount > 0L) (effectiveSaved.toFloat() / g.targetAmount.toFloat()) else 0f
                        VeloCard(
                            modifier = Modifier.clickable { editingGoal = g }
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(g.name, style = MaterialTheme.typography.titleMedium)
                                        if (linkedIds.isNotEmpty()) {
                                            Text(
                                                text = if (linkedIds.size == 1) {
                                                    stringResource(R.string.plan_goal_synced_one)
                                                } else {
                                                    stringResource(R.string.plan_goal_synced_many, linkedIds.size)
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = theme.incomeColor
                                            )
                                        }
                                    }
                                    Text("${(pct * 100f).roundToInt()}%", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                                }
                                Spacer(Modifier.height(10.dp))
                                VeloProgressBar(progress = pct, color = MaterialTheme.colorScheme.primary, height = 5.dp)
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "${formatMoney(effectiveSaved, baseCurrency, hide)} / ${formatMoney(g.targetAmount, baseCurrency, hide)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (linkedIds.isEmpty()) {
                                        VeloTonalButton(onClick = { contributingGoal = g }) {
                                            Text(stringResource(R.string.plan_contribute), style = MaterialTheme.typography.labelMedium)
                                        }
                                    } else {
                                        Text(
                                            text = stringResource(R.string.plan_goal_synced_footer),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        Icons.Rounded.MoreHoriz,
                                        contentDescription = stringResource(R.string.cd_edit_goal),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
    )

    if (showBudgetDlg || editingBudget != null) {
        val existingB = editingBudget
        var name by remember(existingB) { mutableStateOf(existingB?.name ?: "") }
        var limit by remember(existingB, baseCurrency) {
            mutableStateOf(existingB?.let { CurrencyRegistry.formatMinorForInput(it.limitAmount, baseCurrency) } ?: "")
        }
        var cat by remember(existingB) { mutableStateOf<String?>(existingB?.categoryName) }
        var excluded by remember(existingB) { mutableStateOf(existingB?.excludedSet() ?: emptySet()) }
        val defaultBudgetName = stringResource(R.string.plan_budget_default_name)
        val fixedPriority = listOf("Family", "Rentals", "Repayment", "Bills & Utilities", "Home Maintenance")
        val excludeCandidates = remember(state.expenseCategoriesByFreq) {
            state.expenseCategoriesByFreq.sortedWith(
                compareBy<com.velo.spend.data.model.CategoryEntity> { c ->
                    val idx = fixedPriority.indexOf(c.name)
                    if (idx >= 0) idx else 100
                }.thenBy { it.name }
            )
        }
        AlertDialog(
            onDismissRequest = {
                showBudgetDlg = false
                editingBudget = null
            },
            title = { Text(stringResource(if (existingB == null) R.string.plan_budget_dialog_new else R.string.plan_budget_dialog_edit)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.plan_budget_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    VeloMoneyOutlinedField(
                        value = limit,
                        onValueChange = { limit = it },
                        label = stringResource(R.string.plan_budget_limit, baseCurrency),
                        currency = baseCurrency
                    )
                    Text(
                        stringResource(R.string.plan_budget_scope),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = cat == null,
                                onClick = { cat = null },
                                colors = chipColors,
                                label = { Text(stringResource(R.string.plan_all_categories_title)) }
                            )
                        }
                        items(state.expenseCategoriesByFreq) { c ->
                            FilterChip(
                                selected = cat == c.name,
                                onClick = { cat = c.name },
                                colors = chipColors,
                                label = { Text(localizedCategoryName(c.name)) }
                            )
                        }
                    }
                    if (cat == null) {
                        Text(
                            stringResource(R.string.plan_budget_exclude_hdr),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            stringResource(R.string.plan_budget_exclude_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(excludeCandidates, key = { it.id }) { c ->
                                val isExcluded = c.name in excluded
                                FilterChip(
                                    selected = isExcluded,
                                    onClick = {
                                        excluded = if (isExcluded) excluded - c.name else excluded + c.name
                                    },
                                    colors = chipColors,
                                    leadingIcon = if (isExcluded) {
                                        { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(15.dp)) }
                                    } else null,
                                    label = { Text(localizedCategoryName(c.name)) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = CurrencyRegistry.parseInputToMinor(limit, baseCurrency) ?: 0L
                    if (amt > 0L) {
                        val cleanedExcluded = if (cat == null) excluded.sorted().joinToString(",") else ""
                        onSaveBudget(
                            BudgetEntity(
                                id = existingB?.id ?: 0L,
                                name = name.ifBlank { cat?.let { com.velo.spend.data.util.CategoryLocalization.display(ctx, it) } ?: defaultBudgetName },
                                categoryName = cat,
                                limitAmount = amt,
                                period = existingB?.period ?: "monthly",
                                alertThresholdPct = existingB?.alertThresholdPct ?: 80,
                                active = existingB?.active ?: true,
                                excludedCategories = cleanedExcluded
                            )
                        )
                        showBudgetDlg = false
                        editingBudget = null
                    }
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (existingB != null) {
                        TextButton(onClick = {
                            editingBudget = null
                            confirmDeleteBudget = existingB
                        }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
                    }
                    TextButton(onClick = {
                        showBudgetDlg = false
                        editingBudget = null
                    }) { Text(stringResource(R.string.action_cancel)) }
                }
            }
        )
    }

    if (showRecDlg || editingRec != null) {
        val existingR = editingRec
        var title by remember(existingR) { mutableStateOf(existingR?.title ?: "") }
        var cat by remember(existingR) { mutableStateOf(existingR?.categoryName ?: "Bills & Utilities") }
        var pickedWalletId by remember(existingR) { mutableStateOf(existingR?.walletId ?: defaultWalletId) }
        val pickedWalletCurrency = state.walletsById[pickedWalletId]?.currency ?: baseCurrency
        var amt by remember(existingR) {
            val initCur = state.walletsById[existingR?.walletId ?: defaultWalletId]?.currency ?: baseCurrency
            mutableStateOf(existingR?.let { CurrencyRegistry.formatMinorForInput(it.amount, initCur) } ?: "")
        }
        var freq by remember(existingR) { mutableStateOf(existingR?.frequency ?: "monthly") }
        var dueDateIso by remember(existingR) {
            mutableStateOf(existingR?.nextDueDateIso ?: LocalDate.now().plusMonths(1).toString())
        }
        var isVariable by remember(existingR) { mutableStateOf(existingR?.isVariable ?: false) }
        var showBillDatePicker by remember(existingR) { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = {
                showRecDlg = false
                editingRec = null
            },
            title = { Text(stringResource(if (existingR == null) R.string.plan_bill_dialog_new else R.string.plan_bill_dialog_edit)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(stringResource(R.string.plan_bill_title_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    VeloMoneyOutlinedField(
                        value = amt,
                        onValueChange = { amt = it },
                        label = stringResource(R.string.plan_amount_currency, pickedWalletCurrency),
                        currency = pickedWalletCurrency
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(stringResource(R.string.plan_bill_variable_toggle), style = MaterialTheme.typography.bodyMedium)
                            Text(
                                stringResource(R.string.plan_bill_variable_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = isVariable, onCheckedChange = { isVariable = it })
                    }
                    OutlinedButton(
                        onClick = { showBillDatePicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("${stringResource(R.string.plan_bill_due_date_label)}: $dueDateIso")
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("weekly", "monthly", "yearly")) { f ->
                            FilterChip(selected = freq == f, onClick = { freq = f }, colors = chipColors, label = { Text(localizedFrequency(f)) })
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(state.expenseCategoriesByFreq) { c ->
                            FilterChip(selected = cat == c.name, onClick = { cat = c.name }, colors = chipColors, label = { Text(localizedCategoryName(c.name)) })
                        }
                    }
                    if (state.wallets.size > 1) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(state.wallets) { wb ->
                                FilterChip(
                                    selected = pickedWalletId == wb.wallet.id,
                                    onClick = { pickedWalletId = wb.wallet.id },
                                    colors = chipColors,
                                    label = { Text(wb.wallet.name) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val v = CurrencyRegistry.parseInputToMinor(amt, pickedWalletCurrency) ?: 0L
                    if (title.isNotBlank() && v > 0L) {
                        onSaveRecurring(
                            RecurringEntity(
                                id = existingR?.id ?: 0L,
                                title = title.trim(),
                                type = existingR?.type ?: "expense",
                                amount = v,
                                categoryName = cat.trim(),
                                walletId = pickedWalletId,
                                frequency = freq,
                                nextDueDateIso = dueDateIso,
                                autoLog = existingR?.autoLog ?: false,
                                active = existingR?.active ?: true,
                                note = existingR?.note ?: "",
                                isVariable = isVariable
                            )
                        )
                        showRecDlg = false
                        editingRec = null
                    }
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (existingR != null) {
                        TextButton(onClick = {
                            editingRec = null
                            confirmDeleteRec = existingR
                        }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
                    }
                    TextButton(onClick = {
                        showRecDlg = false
                        editingRec = null
                    }) { Text(stringResource(R.string.action_cancel)) }
                }
            }
        )

        if (showBillDatePicker) {
            val initMillis = runCatching {
                LocalDate.parse(dueDateIso).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            }.getOrDefault(System.currentTimeMillis())
            val dpState = rememberDatePickerState(initialSelectedDateMillis = initMillis)
            DatePickerDialog(
                onDismissRequest = { showBillDatePicker = false },
                confirmButton = {
                    TextButton(onClick = {
                        dpState.selectedDateMillis?.let { ms ->
                            dueDateIso = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toString()
                        }
                        showBillDatePicker = false
                    }) { Text(stringResource(R.string.action_ok)) }
                },
                dismissButton = {
                    TextButton(onClick = { showBillDatePicker = false }) { Text(stringResource(R.string.action_cancel)) }
                }
            ) {
                DatePicker(state = dpState)
            }
        }
    }

    loggingVariableRec?.let { rec ->
        var pickedWalletId by remember(rec.id) { mutableStateOf(rec.walletId) }
        val wCur = state.walletsById[pickedWalletId]?.currency ?: baseCurrency
        var actualText by remember(rec.id, wCur) {
            mutableStateOf(CurrencyRegistry.formatMinorForInput(rec.amount, wCur))
        }
        var updateEst by remember(rec.id) { mutableStateOf(true) }
        val parsedActual = CurrencyRegistry.parseInputToMinor(actualText, wCur) ?: 0L
        AlertDialog(
            onDismissRequest = { loggingVariableRec = null },
            title = { Text(stringResource(R.string.plan_log_confirm_title, rec.title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    VeloMoneyOutlinedField(
                        value = actualText,
                        onValueChange = { actualText = it },
                        label = stringResource(R.string.plan_amount_currency, wCur),
                        currency = wCur
                    )
                    if (state.wallets.size > 1) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(state.wallets) { wb ->
                                FilterChip(
                                    selected = pickedWalletId == wb.wallet.id,
                                    onClick = { pickedWalletId = wb.wallet.id },
                                    colors = chipColors,
                                    label = { Text(wb.wallet.name) }
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            stringResource(R.string.plan_log_update_estimate),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Switch(checked = updateEst, onCheckedChange = { updateEst = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = parsedActual > 0L,
                    onClick = {
                        if (parsedActual > 0L) {
                            loggedRecIds = loggedRecIds + rec.id
                            onLogRecurring(rec, parsedActual, pickedWalletId, updateEst)
                            loggingVariableRec = null
                        }
                    }
                ) { Text(stringResource(R.string.plan_log_confirm_btn)) }
            },
            dismissButton = {
                TextButton(onClick = { loggingVariableRec = null }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    if (showDebtDlg || editingDebt != null) {
        val existingD = editingDebt
        var person by remember(existingD) { mutableStateOf(existingD?.personName ?: "") }
        var amt by remember(existingD, baseCurrency) {
            mutableStateOf(existingD?.let { CurrencyRegistry.formatMinorForInput(it.totalAmount, baseCurrency) } ?: "")
        }
        var direction by remember(existingD) { mutableStateOf(existingD?.direction ?: "i_owe") }
        AlertDialog(
            onDismissRequest = {
                showDebtDlg = false
                editingDebt = null
            },
            title = { Text(stringResource(if (existingD == null) R.string.plan_debt_dialog_new else R.string.plan_debt_dialog_edit)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = direction == "i_owe", onClick = { direction = "i_owe" }, label = { Text(stringResource(R.string.plan_i_owe)) })
                        FilterChip(selected = direction == "owe_me", onClick = { direction = "owe_me" }, label = { Text(stringResource(R.string.plan_owes_me)) })
                    }
                    OutlinedTextField(
                        value = person,
                        onValueChange = { person = it },
                        label = { Text(stringResource(R.string.plan_debt_person)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    VeloMoneyOutlinedField(
                        value = amt,
                        onValueChange = { amt = it },
                        label = stringResource(R.string.plan_debt_total, baseCurrency),
                        currency = baseCurrency
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val v = CurrencyRegistry.parseInputToMinor(amt, baseCurrency) ?: 0L
                    if (person.isNotBlank() && v > 0L) {
                        onSaveDebt(
                            DebtEntity(
                                id = existingD?.id ?: 0L,
                                personName = person.trim(),
                                direction = direction,
                                totalAmount = v,
                                paidAmount = (existingD?.paidAmount ?: 0L).coerceAtMost(v),
                                dueDateIso = existingD?.dueDateIso ?: "",
                                note = existingD?.note ?: "",
                                settled = (existingD?.paidAmount ?: 0L) >= v,
                                createdAt = existingD?.createdAt ?: System.currentTimeMillis()
                            )
                        )
                        showDebtDlg = false
                        editingDebt = null
                    }
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (existingD != null) {
                        TextButton(onClick = {
                            editingDebt = null
                            confirmDeleteDebt = existingD
                        }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
                    }
                    TextButton(onClick = {
                        showDebtDlg = false
                        editingDebt = null
                    }) { Text(stringResource(R.string.action_cancel)) }
                }
            }
        )
    }

    if (showGoalDlg || editingGoal != null) {
        val existingG = editingGoal
        var name by remember(existingG) { mutableStateOf(existingG?.name ?: "") }
        var target by remember(existingG, baseCurrency) {
            mutableStateOf(existingG?.let { CurrencyRegistry.formatMinorForInput(it.targetAmount, baseCurrency) } ?: "")
        }
        var linkedWalletIds by remember(existingG) { mutableStateOf(existingG?.linkedWalletIdSet() ?: emptySet()) }
        AlertDialog(
            onDismissRequest = {
                showGoalDlg = false
                editingGoal = null
            },
            title = { Text(stringResource(if (existingG == null) R.string.plan_goal_dialog_new else R.string.plan_goal_dialog_edit)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.plan_goal_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    VeloMoneyOutlinedField(
                        value = target,
                        onValueChange = { target = it },
                        label = stringResource(R.string.plan_goal_target, baseCurrency),
                        currency = baseCurrency
                    )
                    if (state.wallets.isNotEmpty()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            stringResource(R.string.plan_goal_link_hdr),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            stringResource(R.string.plan_goal_link_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(state.wallets, key = { it.wallet.id }) { wb ->
                                val isLinked = wb.wallet.id in linkedWalletIds
                                FilterChip(
                                    selected = isLinked,
                                    onClick = {
                                        linkedWalletIds = if (isLinked) linkedWalletIds - wb.wallet.id else linkedWalletIds + wb.wallet.id
                                    },
                                    colors = chipColors,
                                    leadingIcon = if (isLinked) {
                                        { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(15.dp)) }
                                    } else null,
                                    label = { Text(wb.wallet.name) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val v = CurrencyRegistry.parseInputToMinor(target, baseCurrency) ?: 0L
                    if (name.isNotBlank() && v > 0L) {
                        onSaveGoal(
                            SavingsGoalEntity(
                                id = existingG?.id ?: 0L,
                                name = name.trim(),
                                targetAmount = v,
                                savedAmount = existingG?.savedAmount ?: 0L,
                                targetDateIso = existingG?.targetDateIso ?: "",
                                iconKey = existingG?.iconKey ?: "savings",
                                colorHex = existingG?.colorHex ?: 0xFF38BDF8,
                                note = existingG?.note ?: "",
                                linkedWalletIds = linkedWalletIds.sorted().joinToString(",")
                            )
                        )
                        showGoalDlg = false
                        editingGoal = null
                    }
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (existingG != null) {
                        TextButton(onClick = {
                            editingGoal = null
                            confirmDeleteGoal = existingG
                        }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
                    }
                    TextButton(onClick = {
                        showGoalDlg = false
                        editingGoal = null
                    }) { Text(stringResource(R.string.action_cancel)) }
                }
            }
        )
    }

    payingDebt?.let { debt ->
        val remaining = (debt.totalAmount - debt.paidAmount).coerceAtLeast(0L)
        var payAmt by remember(debt.id, baseCurrency) {
            mutableStateOf(CurrencyRegistry.formatMinorForInput(remaining, baseCurrency))
        }
        var pickedWalletId by remember(debt.id) { mutableStateOf(defaultWalletId) }
        val todayIso = remember { LocalDate.now().toString() }
        val yesterdayIso = remember { LocalDate.now().minusDays(1).toString() }
        var payDateIso by remember(debt.id) { mutableStateOf(todayIso) }
        var showPayDatePicker by remember(debt.id) { mutableStateOf(false) }
        val parsed = CurrencyRegistry.parseInputToMinor(payAmt, baseCurrency) ?: 0L
        AlertDialog(
            onDismissRequest = { payingDebt = null },
            title = { Text(stringResource(R.string.plan_pay_dialog_title, debt.personName)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    VeloMoneyOutlinedField(
                        value = payAmt,
                        onValueChange = { payAmt = it },
                        label = stringResource(R.string.plan_pay_amount_max, formatMoney(remaining, baseCurrency)),
                        currency = baseCurrency,
                        isError = parsed > remaining
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = payDateIso == todayIso,
                            onClick = { payDateIso = todayIso },
                            label = { Text(stringResource(R.string.date_today)) }
                        )
                        FilterChip(
                            selected = payDateIso == yesterdayIso,
                            onClick = { payDateIso = yesterdayIso },
                            label = { Text(stringResource(R.string.date_yest_short)) }
                        )
                        val isCustomDate = payDateIso != todayIso && payDateIso != yesterdayIso
                        FilterChip(
                            selected = isCustomDate,
                            onClick = { showPayDatePicker = true },
                            label = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.CalendarToday,
                                        contentDescription = null,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(if (isCustomDate) payDateIso.takeLast(5) else stringResource(R.string.action_pick_date))
                                }
                            }
                        )
                    }
                    if (state.wallets.size > 1) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(state.wallets) { wb ->
                                FilterChip(
                                    selected = pickedWalletId == wb.wallet.id,
                                    onClick = { pickedWalletId = wb.wallet.id },
                                    label = { Text(wb.wallet.name) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = parsed in 1L..remaining,
                    onClick = {
                        if (parsed in 1L..remaining) {
                            onPayDebt(debt, parsed, pickedWalletId, payDateIso)
                            payingDebt = null
                        }
                    }
                ) { Text(stringResource(R.string.action_confirm)) }
            },
            dismissButton = { TextButton(onClick = { payingDebt = null }) { Text(stringResource(R.string.action_cancel)) } }
        )

        if (showPayDatePicker) {
            val initMillis = runCatching {
                LocalDate.parse(payDateIso).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            }.getOrDefault(System.currentTimeMillis())
            val dpState = rememberDatePickerState(initialSelectedDateMillis = initMillis)
            DatePickerDialog(
                onDismissRequest = { showPayDatePicker = false },
                confirmButton = {
                    TextButton(onClick = {
                        dpState.selectedDateMillis?.let { ms ->
                            payDateIso = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toString()
                        }
                        showPayDatePicker = false
                    }) { Text(stringResource(R.string.action_ok)) }
                },
                dismissButton = {
                    TextButton(onClick = { showPayDatePicker = false }) { Text(stringResource(R.string.action_cancel)) }
                }
            ) {
                DatePicker(state = dpState)
            }
        }
    }

    contributingGoal?.let { goal ->
        var addAmt by remember(goal.id, baseCurrency) {
            mutableStateOf(
                CurrencyRegistry.formatMinorForInput(
                    CurrencyRegistry.defaultContributionMinor(baseCurrency),
                    baseCurrency
                )
            )
        }
        AlertDialog(
            onDismissRequest = { contributingGoal = null },
            title = { Text(stringResource(R.string.plan_contribute_title, goal.name)) },
            text = {
                VeloMoneyOutlinedField(
                    value = addAmt,
                    onValueChange = { addAmt = it },
                    label = stringResource(R.string.plan_amount_currency, baseCurrency),
                    currency = baseCurrency
                )
            },
            confirmButton = {
                Button(onClick = {
                    val v = CurrencyRegistry.parseInputToMinor(addAmt, baseCurrency) ?: 0L
                    if (v > 0L) {
                        onContributeGoal(goal, v)
                        contributingGoal = null
                    }
                }) { Text(stringResource(R.string.action_add)) }
            },
            dismissButton = { TextButton(onClick = { contributingGoal = null }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }

    confirmDeleteBudget?.let { b ->
        AlertDialog(
            onDismissRequest = { confirmDeleteBudget = null },
            title = { Text(stringResource(R.string.plan_delete_budget_title)) },
            text = { Text(stringResource(R.string.plan_delete_budget_body, b.name)) },
            confirmButton = {
                Button(onClick = {
                    onDeleteBudget(b)
                    confirmDeleteBudget = null
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteBudget = null }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }

    confirmDeleteRec?.let { r ->
        AlertDialog(
            onDismissRequest = { confirmDeleteRec = null },
            title = { Text(stringResource(R.string.plan_delete_bill_title)) },
            text = { Text(stringResource(R.string.plan_delete_bill_body, r.title)) },
            confirmButton = {
                Button(onClick = {
                    onDeleteRecurring(r)
                    confirmDeleteRec = null
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteRec = null }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }

    confirmDeleteDebt?.let { d ->
        AlertDialog(
            onDismissRequest = { confirmDeleteDebt = null },
            title = { Text(stringResource(R.string.plan_delete_debt_title)) },
            text = { Text(stringResource(R.string.plan_delete_debt_body, d.personName)) },
            confirmButton = {
                Button(onClick = {
                    onDeleteDebt(d)
                    confirmDeleteDebt = null
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteDebt = null }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }

    confirmDeleteGoal?.let { g ->
        AlertDialog(
            onDismissRequest = { confirmDeleteGoal = null },
            title = { Text(stringResource(R.string.plan_delete_goal_title)) },
            text = { Text(stringResource(R.string.plan_delete_goal_body, g.name)) },
            confirmButton = {
                Button(onClick = {
                    onDeleteGoal(g)
                    confirmDeleteGoal = null
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteGoal = null }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
}

@Composable
private fun localizedFrequency(freq: String): String = when (freq.lowercase()) {
    "daily" -> stringResource(R.string.freq_daily)
    "weekly" -> stringResource(R.string.freq_weekly)
    "yearly" -> stringResource(R.string.freq_yearly)
    else -> stringResource(R.string.freq_monthly)
}
