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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.velo.spend.data.model.BudgetEntity
import com.velo.spend.data.model.DebtEntity
import com.velo.spend.data.model.RecurringEntity
import com.velo.spend.data.model.SavingsGoalEntity
import com.velo.spend.data.util.PaydayCycle
import com.velo.spend.ui.components.VeloCard
import com.velo.spend.ui.components.VeloCycleArrowBar
import com.velo.spend.ui.components.VeloMoneyOutlinedField
import com.velo.spend.ui.components.VeloMoneyText
import com.velo.spend.ui.components.VeloProgressBar
import com.velo.spend.ui.components.VeloSegmentedControl
import com.velo.spend.ui.components.VeloTonalButton
import com.velo.spend.ui.components.VeloVerticalHairline
import com.velo.spend.ui.components.formatCompactVnd
import com.velo.spend.ui.components.formatMoney
import com.velo.spend.ui.theme.LocalVeloTheme
import com.velo.spend.ui.viewmodel.VeloUiState
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun PlanningScreen(
    state: VeloUiState,
    onSelectMonth: (String) -> Unit,
    onShiftMonth: (Long) -> Unit,
    onSaveBudget: (BudgetEntity) -> Unit,
    onDeleteBudget: (BudgetEntity) -> Unit,
    onSaveRecurring: (RecurringEntity) -> Unit,
    onDeleteRecurring: (RecurringEntity) -> Unit,
    onLogRecurring: (RecurringEntity) -> Unit,
    onSaveDebt: (DebtEntity) -> Unit,
    onDeleteDebt: (DebtEntity) -> Unit,
    onPayDebt: (DebtEntity, Long, Long) -> Unit,
    onSaveGoal: (SavingsGoalEntity) -> Unit,
    onDeleteGoal: (SavingsGoalEntity) -> Unit,
    onContributeGoal: (SavingsGoalEntity, Long) -> Unit
) {
    val theme = LocalVeloTheme.current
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
    var loggedRecIds by remember { mutableStateOf(setOf<Long>()) }

    val monthExpenses = remember(state.transactions, state.selectedMonth, state.settings) {
        val pdEnabled = state.settings.paydayCycleEnabled
        val pdDay = state.settings.paydayDay
        val pdShift = state.settings.paydayShiftBusinessDay
        state.transactions.filter {
            it.type == "expense" && PaydayCycle.cycleKeyForIso(it.dateIso, pdEnabled, pdDay, pdShift) == state.selectedMonth
        }
    }
    fun txVnd(amount: Long, walletId: Long): Long {
        val rate = state.walletsById[walletId]?.exchangeRateToVnd ?: 1.0
        return (amount * rate).toLong()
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
            Text(
                "Planning",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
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
                    Text("New", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        VeloSegmentedControl(
            options = listOf("budgets" to "Budgets", "recurring" to "Bills", "debts" to "Debts", "goals" to "Goals"),
            selectedKey = section,
            onSelect = { section = it }
        )
        Spacer(Modifier.height(14.dp))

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
                                text = if (state.settings.paydayCycleEnabled) "CYCLE" else "MONTH",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            VeloCycleArrowBar(
                                title = state.selectedCycleTitle.ifBlank { formatMonthTitle(state.selectedMonth) },
                                isCurrentCycle = isCurrentCycle,
                                onShiftMonth = onShiftMonth,
                                onJumpCurrent = { onSelectMonth(state.currentMonthIso) }
                            )
                        }
                    }
                    if (state.budgets.isEmpty()) {
                        item {
                            VeloCard {
                                Text(
                                    "No budgets set yet. Tap + New to set a monthly spending cap.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        }
                    } else {
                        val overallBudget = state.budgets.firstOrNull { it.categoryName == null }
                        val overallExcluded = overallBudget?.excludedSet().orEmpty()
                        val totalCap = overallBudget?.limitAmount ?: state.budgets.sumOf { it.limitAmount }
                        val totalSpent = if (overallBudget != null && overallExcluded.isNotEmpty()) {
                            monthExpenses.filterNot { it.categoryName in overallExcluded }.sumOf { txVnd(it.amount, it.walletId) }
                        } else {
                            monthExpenses.sumOf { txVnd(it.amount, it.walletId) }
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
                                        Text("MONTHLY CAP", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            if (hide) "••••" else formatCompactVnd(totalCap),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    VeloVerticalHairline(height = 24.dp)
                                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("SPENT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            if (hide) "••••" else formatCompactVnd(totalSpent),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (overallPct >= 100) theme.expenseColor else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    VeloVerticalHairline(height = 24.dp)
                                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("USED", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                    }
                    items(state.budgets, key = { it.id }) { b ->
                        val excludedSet = if (b.categoryName == null) b.excludedSet() else emptySet()
                        val spent = if (b.categoryName == null) {
                            monthExpenses.filterNot { it.categoryName in excludedSet }.sumOf { txVnd(it.amount, it.walletId) }
                        } else {
                            monthExpenses.filter { it.categoryName == b.categoryName }.sumOf { txVnd(it.amount, it.walletId) }
                        }
                        val excludedAmt = if (excludedSet.isEmpty()) 0L else {
                            monthExpenses.filter { it.categoryName in excludedSet }.sumOf { txVnd(it.amount, it.walletId) }
                        }
                        val pct = if (b.limitAmount > 0L) (spent.toFloat() / b.limitAmount.toFloat()) else 0f
                        val barColor = when {
                            pct >= 1f -> theme.expenseColor
                            pct >= b.alertThresholdPct / 100f -> if (theme.isDark) Color(0xFFE5A93B) else Color(0xFFC27A14)
                            else -> theme.incomeColor
                        }
                        val scopeSubtitle = when {
                            b.categoryName != null -> "${b.categoryName} · ${b.period}"
                            excludedSet.isEmpty() -> "All categories · ${b.period}"
                            excludedSet.size == 1 -> "All categories · excl. ${excludedSet.first()}"
                            else -> "All categories · excl. ${excludedSet.size} fixed"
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
                                            contentDescription = "Edit budget",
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
                                        currency = "VND",
                                        hide = hide,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "of ${formatMoney(b.limitAmount, "VND", hide)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                val remaining = b.limitAmount - spent
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = when {
                                        remaining >= 0 && isCurrentCycle -> "${formatMoney(remaining, "VND", hide)} left · ${state.daysLeftInMonth}d remaining"
                                        remaining >= 0 -> "${formatMoney(remaining, "VND", hide)} left"
                                        else -> "Over budget by ${formatMoney(-remaining, "VND", hide)}"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (remaining >= 0) MaterialTheme.colorScheme.onSurfaceVariant else theme.expenseColor
                                )
                                if (excludedAmt > 0L) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Fixed excluded: ${formatMoney(excludedAmt, "VND", hide)} (still in Outflow)",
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
                            VeloCard {
                                Text(
                                    "No recurring bills yet. Tap + New to track rent, subscriptions, or utilities.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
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
                                        Text(rec.title, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${rec.categoryName} · ${rec.frequency} · Due ${rec.nextDueDateIso}" +
                                                (recWallet?.name?.let { " · $it" } ?: ""),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    VeloMoneyText(
                                        amount = rec.amount,
                                        currency = recWallet?.currency ?: "VND",
                                        hide = hide,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (rec.type == "income") theme.incomeColor else MaterialTheme.colorScheme.onSurface
                                    )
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
                                                loggedRecIds = loggedRecIds + rec.id
                                                onLogRecurring(rec)
                                            }
                                        },
                                        enabled = !alreadyLogged
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (alreadyLogged) "Logged ✓" else "Log Now", style = MaterialTheme.typography.labelMedium)
                                    }
                                    Icon(
                                        Icons.Rounded.MoreHoriz,
                                        contentDescription = "Edit bill",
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
                            VeloCard {
                                Text(
                                    "No active debts or loans. Tap + New to track who owes you or who you owe.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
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
                                            if (debt.direction == "owe_me") "Owes me" else "I owe",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (debt.direction == "owe_me") theme.incomeColor else theme.expenseColor
                                        )
                                    }
                                    if (debt.settled) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = "Settled", tint = theme.incomeColor)
                                    } else {
                                        Text(
                                            formatMoney(debt.totalAmount - debt.paidAmount, "VND", hide) + " left",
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
                                            Text("Record Payment", style = MaterialTheme.typography.labelMedium)
                                        }
                                    } else {
                                        Text("Settled", style = MaterialTheme.typography.labelMedium, color = theme.incomeColor)
                                    }
                                    Icon(
                                        Icons.Rounded.MoreHoriz,
                                        contentDescription = "Edit debt",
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
                            VeloCard {
                                Text(
                                    "No savings goals yet. Tap + New to set a target (e.g. Emergency Fund, Travel, Laptop).",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        }
                    }
                    items(state.goals, key = { it.id }) { g ->
                        val pct = if (g.targetAmount > 0L) (g.savedAmount.toFloat() / g.targetAmount.toFloat()) else 0f
                        VeloCard(
                            modifier = Modifier.clickable { editingGoal = g }
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(g.name, style = MaterialTheme.typography.titleMedium)
                                    Text("${(pct * 100f).roundToInt()}%", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                                }
                                Spacer(Modifier.height(10.dp))
                                VeloProgressBar(progress = pct, color = MaterialTheme.colorScheme.primary, height = 5.dp)
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "${formatMoney(g.savedAmount, "VND", hide)} / ${formatMoney(g.targetAmount, "VND", hide)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    VeloTonalButton(onClick = { contributingGoal = g }) {
                                        Text("+ Contribute", style = MaterialTheme.typography.labelMedium)
                                    }
                                    Icon(
                                        Icons.Rounded.MoreHoriz,
                                        contentDescription = "Edit goal",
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
        var limit by remember(existingB) { mutableStateOf(existingB?.limitAmount?.toString() ?: "") }
        var cat by remember(existingB) { mutableStateOf<String?>(existingB?.categoryName) }
        var excluded by remember(existingB) { mutableStateOf(existingB?.excludedSet() ?: emptySet()) }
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
            title = { Text(if (existingB == null) "New Monthly Budget" else "Edit Budget") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Budget name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    VeloMoneyOutlinedField(
                        value = limit,
                        onValueChange = { limit = it },
                        label = "Monthly limit (VND)",
                        currency = "VND"
                    )
                    Text(
                        "SCOPE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = cat == null,
                                onClick = { cat = null },
                                colors = chipColors,
                                label = { Text("All Categories") }
                            )
                        }
                        items(state.expenseCategoriesByFreq) { c ->
                            FilterChip(
                                selected = cat == c.name,
                                onClick = { cat = c.name },
                                colors = chipColors,
                                label = { Text(c.name) }
                            )
                        }
                    }
                    if (cat == null) {
                        Text(
                            "EXCLUDE FIXED CATEGORIES (OPTIONAL)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Fixed transfers (e.g. Family) stay in Outflow & Net Worth, but won't count against this budget or Monthly Pace.",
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
                                    label = { Text(c.name) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = limit.toLongOrNull() ?: 0L
                    if (amt > 0L) {
                        val cleanedExcluded = if (cat == null) excluded.sorted().joinToString(",") else ""
                        onSaveBudget(
                            BudgetEntity(
                                id = existingB?.id ?: 0L,
                                name = name.ifBlank { cat ?: "Monthly Budget" },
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
                }) { Text("Save") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (existingB != null) {
                        TextButton(onClick = {
                            editingBudget = null
                            confirmDeleteBudget = existingB
                        }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                    }
                    TextButton(onClick = {
                        showBudgetDlg = false
                        editingBudget = null
                    }) { Text("Cancel") }
                }
            }
        )
    }

    if (showRecDlg || editingRec != null) {
        val existingR = editingRec
        var title by remember(existingR) { mutableStateOf(existingR?.title ?: "") }
        var amt by remember(existingR) { mutableStateOf(existingR?.amount?.toString() ?: "") }
        var cat by remember(existingR) { mutableStateOf(existingR?.categoryName ?: "Bills & Utilities") }
        var pickedWalletId by remember(existingR) { mutableStateOf(existingR?.walletId ?: defaultWalletId) }
        var freq by remember(existingR) { mutableStateOf(existingR?.frequency ?: "monthly") }
        AlertDialog(
            onDismissRequest = {
                showRecDlg = false
                editingRec = null
            },
            title = { Text(if (existingR == null) "New Recurring Bill" else "Edit Recurring Bill") },
            text = {
                val pickedWalletCurrency = state.walletsById[pickedWalletId]?.currency ?: "VND"
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title (e.g. Netflix, Gym)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    VeloMoneyOutlinedField(
                        value = amt,
                        onValueChange = { amt = it },
                        label = "Amount ($pickedWalletCurrency)",
                        currency = pickedWalletCurrency
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("weekly", "monthly", "yearly")) { f ->
                            FilterChip(selected = freq == f, onClick = { freq = f }, label = { Text(f.replaceFirstChar(Char::uppercase)) })
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(state.expenseCategoriesByFreq) { c ->
                            FilterChip(selected = cat == c.name, onClick = { cat = c.name }, label = { Text(c.name) })
                        }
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
                Button(onClick = {
                    val v = amt.toLongOrNull() ?: 0L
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
                                nextDueDateIso = existingR?.nextDueDateIso ?: LocalDate.now().plusMonths(1).toString(),
                                autoLog = existingR?.autoLog ?: false,
                                active = existingR?.active ?: true,
                                note = existingR?.note ?: ""
                            )
                        )
                        showRecDlg = false
                        editingRec = null
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (existingR != null) {
                        TextButton(onClick = {
                            editingRec = null
                            confirmDeleteRec = existingR
                        }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                    }
                    TextButton(onClick = {
                        showRecDlg = false
                        editingRec = null
                    }) { Text("Cancel") }
                }
            }
        )
    }

    if (showDebtDlg || editingDebt != null) {
        val existingD = editingDebt
        var person by remember(existingD) { mutableStateOf(existingD?.personName ?: "") }
        var amt by remember(existingD) { mutableStateOf(existingD?.totalAmount?.toString() ?: "") }
        var direction by remember(existingD) { mutableStateOf(existingD?.direction ?: "i_owe") }
        AlertDialog(
            onDismissRequest = {
                showDebtDlg = false
                editingDebt = null
            },
            title = { Text(if (existingD == null) "New Debt / Loan" else "Edit Debt / Loan") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = direction == "i_owe", onClick = { direction = "i_owe" }, label = { Text("I Owe") })
                        FilterChip(selected = direction == "owe_me", onClick = { direction = "owe_me" }, label = { Text("Owes Me") })
                    }
                    OutlinedTextField(
                        value = person,
                        onValueChange = { person = it },
                        label = { Text("Person / Lender") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    VeloMoneyOutlinedField(
                        value = amt,
                        onValueChange = { amt = it },
                        label = "Total amount (VND)",
                        currency = "VND"
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val v = amt.toLongOrNull() ?: 0L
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
                }) { Text("Save") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (existingD != null) {
                        TextButton(onClick = {
                            editingDebt = null
                            confirmDeleteDebt = existingD
                        }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                    }
                    TextButton(onClick = {
                        showDebtDlg = false
                        editingDebt = null
                    }) { Text("Cancel") }
                }
            }
        )
    }

    if (showGoalDlg || editingGoal != null) {
        val existingG = editingGoal
        var name by remember(existingG) { mutableStateOf(existingG?.name ?: "") }
        var target by remember(existingG) { mutableStateOf(existingG?.targetAmount?.toString() ?: "") }
        AlertDialog(
            onDismissRequest = {
                showGoalDlg = false
                editingGoal = null
            },
            title = { Text(if (existingG == null) "New Savings Goal" else "Edit Savings Goal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Goal name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    VeloMoneyOutlinedField(
                        value = target,
                        onValueChange = { target = it },
                        label = "Target amount (VND)",
                        currency = "VND"
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val v = target.toLongOrNull() ?: 0L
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
                                note = existingG?.note ?: ""
                            )
                        )
                        showGoalDlg = false
                        editingGoal = null
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (existingG != null) {
                        TextButton(onClick = {
                            editingGoal = null
                            confirmDeleteGoal = existingG
                        }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                    }
                    TextButton(onClick = {
                        showGoalDlg = false
                        editingGoal = null
                    }) { Text("Cancel") }
                }
            }
        )
    }

    payingDebt?.let { debt ->
        val remaining = (debt.totalAmount - debt.paidAmount).coerceAtLeast(0L)
        var payAmt by remember(debt.id) { mutableStateOf(remaining.toString()) }
        var pickedWalletId by remember(debt.id) { mutableStateOf(defaultWalletId) }
        val parsed = payAmt.toLongOrNull() ?: 0L
        AlertDialog(
            onDismissRequest = { payingDebt = null },
            title = { Text("Record Payment · ${debt.personName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    VeloMoneyOutlinedField(
                        value = payAmt,
                        onValueChange = { payAmt = it },
                        label = "Amount (max ${formatMoney(remaining)})",
                        currency = "VND",
                        isError = parsed > remaining
                    )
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
                            onPayDebt(debt, parsed, pickedWalletId)
                            payingDebt = null
                        }
                    }
                ) { Text("Confirm") }
            },
            dismissButton = { TextButton(onClick = { payingDebt = null }) { Text("Cancel") } }
        )
    }

    contributingGoal?.let { goal ->
        var addAmt by remember(goal.id) { mutableStateOf("500000") }
        AlertDialog(
            onDismissRequest = { contributingGoal = null },
            title = { Text("Contribute · ${goal.name}") },
            text = {
                VeloMoneyOutlinedField(
                    value = addAmt,
                    onValueChange = { addAmt = it },
                    label = "Amount (VND)",
                    currency = "VND"
                )
            },
            confirmButton = {
                Button(onClick = {
                    val v = addAmt.toLongOrNull() ?: 0L
                    if (v > 0L) {
                        onContributeGoal(goal, v)
                        contributingGoal = null
                    }
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { contributingGoal = null }) { Text("Cancel") } }
        )
    }

    confirmDeleteBudget?.let { b ->
        AlertDialog(
            onDismissRequest = { confirmDeleteBudget = null },
            title = { Text("Delete Budget?") },
            text = { Text("Remove \"${b.name}\"? Your transactions will not be affected.") },
            confirmButton = {
                Button(onClick = {
                    onDeleteBudget(b)
                    confirmDeleteBudget = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteBudget = null }) { Text("Cancel") } }
        )
    }

    confirmDeleteRec?.let { r ->
        AlertDialog(
            onDismissRequest = { confirmDeleteRec = null },
            title = { Text("Delete Recurring Bill?") },
            text = { Text("Remove \"${r.title}\"? Previously logged transactions will remain.") },
            confirmButton = {
                Button(onClick = {
                    onDeleteRecurring(r)
                    confirmDeleteRec = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteRec = null }) { Text("Cancel") } }
        )
    }

    confirmDeleteDebt?.let { d ->
        AlertDialog(
            onDismissRequest = { confirmDeleteDebt = null },
            title = { Text("Delete Debt?") },
            text = { Text("Remove \"${d.personName}\"? Previously logged payment transactions will remain.") },
            confirmButton = {
                Button(onClick = {
                    onDeleteDebt(d)
                    confirmDeleteDebt = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteDebt = null }) { Text("Cancel") } }
        )
    }

    confirmDeleteGoal?.let { g ->
        AlertDialog(
            onDismissRequest = { confirmDeleteGoal = null },
            title = { Text("Delete Savings Goal?") },
            text = { Text("Remove \"${g.name}\"?") },
            confirmButton = {
                Button(onClick = {
                    onDeleteGoal(g)
                    confirmDeleteGoal = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteGoal = null }) { Text("Cancel") } }
        )
    }
}
