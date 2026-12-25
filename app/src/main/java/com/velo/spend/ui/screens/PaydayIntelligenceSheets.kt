package com.velo.spend.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.unit.sp
import com.velo.spend.R
import com.velo.spend.data.util.CurrencyRegistry
import com.velo.spend.data.util.CycleRecapSummary
import com.velo.spend.data.util.HolidayCalendar
import com.velo.spend.data.util.LocaleHelper
import com.velo.spend.data.util.PaydayCycle
import com.velo.spend.data.util.WeeklyPaceSummary
import com.velo.spend.data.util.localizedCategoryName
import com.velo.spend.ui.components.VeloCard
import com.velo.spend.ui.components.VeloHairline
import com.velo.spend.ui.components.VeloMoneyOutlinedField
import com.velo.spend.ui.components.VeloMoneyText
import com.velo.spend.ui.components.VeloProgressBar
import com.velo.spend.ui.components.formatCompactMoney
import com.velo.spend.ui.components.formatMoney
import com.velo.spend.ui.theme.LocalVeloTheme
import com.velo.spend.ui.viewmodel.VeloUiState

@Composable
fun WeeklyPaceCard(
    pace: WeeklyPaceSummary,
    baseCurrency: String,
    hide: Boolean,
    modifier: Modifier = Modifier
) {
    val theme = LocalVeloTheme.current
    val amber = if (theme.isDark) Color(0xFFE5A93B) else Color(0xFFC27A14)
    val maxVal = pace.weeks.maxOfOrNull { maxOf(it.spentMinor, it.targetMinor) }?.coerceAtLeast(1L) ?: 1L
    val badgeColor = if (pace.isFrontLoaded) amber else theme.incomeColor

    VeloCard(modifier = modifier) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.reports_weekly_pace),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    color = badgeColor.copy(alpha = 0.14f),
                    shape = CircleShape
                ) {
                    Text(
                        text = stringResource(
                            if (pace.isFrontLoaded) R.string.reports_weekly_front_loaded
                            else R.string.reports_weekly_balanced
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                pace.weeks.forEach { wk ->
                    val ratio = (wk.spentMinor.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                    val targetMarker = if (wk.targetMinor > 0L) {
                        (wk.targetMinor.toFloat() / maxVal.toFloat()).coerceIn(0.05f, 0.98f)
                    } else null
                    val isOverWeek = wk.targetMinor > 0L && wk.spentMinor > wk.targetMinor
                    val barColor = when {
                        wk.isFuture && wk.spentMinor == 0L -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
                        isOverWeek -> theme.expenseColor
                        wk.isCurrent -> MaterialTheme.colorScheme.primary
                        else -> theme.incomeColor
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.reports_week_short, wk.weekIndex),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (wk.isCurrent) FontWeight.Bold else FontWeight.Medium,
                            color = if (wk.isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(30.dp)
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            VeloProgressBar(
                                progress = ratio,
                                color = barColor,
                                height = 6.dp,
                                markerProgress = targetMarker
                            )
                        }
                        Text(
                            text = if (hide) "••••" else formatCompactMoney(wk.spentMinor, baseCurrency),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (wk.isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isOverWeek) theme.expenseColor else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.width(62.dp)
                        )
                    }
                }
            }

            if (pace.firstHalfDailyMinor > 0L || pace.secondHalfDailyMinor > 0L) {
                val noteText = if (pace.isFrontLoaded && pace.secondHalfDailyMinor > 0L) {
                    stringResource(
                        R.string.reports_weekly_front_note,
                        if (hide) "••" else formatCompactMoney(pace.firstHalfDailyMinor, baseCurrency),
                        if (hide) "••" else formatCompactMoney(pace.secondHalfDailyMinor, baseCurrency)
                    )
                } else {
                    val avg = if (pace.secondHalfDailyMinor > 0L) {
                        (pace.firstHalfDailyMinor + pace.secondHalfDailyMinor) / 2L
                    } else pace.firstHalfDailyMinor
                    stringResource(
                        R.string.reports_weekly_balanced_note,
                        if (hide) "••" else formatCompactMoney(avg, baseCurrency)
                    )
                }
                Text(
                    text = noteText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CycleRecapSheet(
    recap: CycleRecapSummary,
    state: VeloUiState,
    onDismiss: () -> Unit
) {
    val theme = LocalVeloTheme.current
    val ctx = LocalContext.current
    val locale = LocaleHelper.activeLocale(ctx)
    val baseCurrency = state.settings.defaultCurrency
    val hide = state.settings.hideBalances
    val cycleTitle = remember(recap.cycleKey, state.settings, locale) {
        PaydayCycle.formatCycleTitle(
            recap.cycleKey,
            state.settings.paydayCycleEnabled,
            state.settings.paydayDay,
            state.settings.paydayShiftBusinessDay,
            locale,
            HolidayCalendar.fromCode(state.settings.paydayHolidayRegion)
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.recap_sheet_title),
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                    Text(
                        text = cycleTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close))
                }
            }

            // Net Saved + Savings Rate Hero Strip
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = theme.recessedSurface,
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.recap_net_saved),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        VeloMoneyText(
                            amount = recap.netMinor,
                            currency = baseCurrency,
                            hide = hide,
                            showSign = true,
                            style = MaterialTheme.typography.titleLarge,
                            color = if (recap.netMinor >= 0L) theme.incomeColor else theme.expenseColor
                        )
                    }
                    recap.savingsRatePct?.let { rate ->
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = stringResource(R.string.recap_savings_rate),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "$rate%",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (rate >= 0) theme.incomeColor else theme.expenseColor
                            )
                            recap.prev3AvgSavingsRatePct?.let { avg ->
                                Text(
                                    text = stringResource(R.string.recap_vs_3m_rate, avg),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Weekly Pace Bars inside Recap
            WeeklyPaceCard(
                pace = recap.weeklyPace,
                baseCurrency = baseCurrency,
                hide = hide
            )

            // Key Takeaways Card
            VeloCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    recap.budgetLimitMinor?.let { limit ->
                        val text = if (recap.budgetBreachDay != null) {
                            stringResource(
                                R.string.recap_budget_breached,
                                if (hide) "••" else formatCompactMoney(limit, baseCurrency),
                                recap.budgetBreachDay
                            )
                        } else {
                            val under = (limit - recap.budgetSpentMinor).coerceAtLeast(0L)
                            stringResource(
                                R.string.recap_budget_under,
                                if (hide) "••" else formatCompactMoney(under, baseCurrency),
                                if (hide) "••" else formatCompactMoney(limit, baseCurrency)
                            )
                        }
                        RecapBulletRow(
                            text = text,
                            dotColor = if (recap.budgetBreachDay != null) theme.expenseColor else theme.incomeColor
                        )
                    }

                    if (recap.weeklyPace.isFrontLoaded && recap.weeklyPace.secondHalfDailyMinor > 0L) {
                        RecapBulletRow(
                            text = stringResource(
                                R.string.recap_pace_front,
                                if (hide) "••" else formatCompactMoney(recap.weeklyPace.firstHalfDailyMinor, baseCurrency),
                                if (hide) "••" else formatCompactMoney(recap.weeklyPace.secondHalfDailyMinor, baseCurrency)
                            ),
                            dotColor = if (theme.isDark) Color(0xFFE5A93B) else Color(0xFFC27A14)
                        )
                    }

                    recap.outlier?.let { out ->
                        RecapBulletRow(
                            text = stringResource(
                                R.string.recap_outlier_line,
                                out.itemCount,
                                out.sharePct,
                                localizedCategoryName(out.categoryName),
                                if (hide) "••" else formatCompactMoney(out.itemsTotalMinor, baseCurrency)
                            ),
                            dotColor = theme.expenseColor
                        )
                    }

                    recap.topRisingCategory?.takeIf { recap.topRisingDeltaMinor > 0L }?.let { cat ->
                        RecapBulletRow(
                            text = stringResource(
                                R.string.recap_mover_up,
                                localizedCategoryName(cat),
                                if (hide) "••" else formatCompactMoney(recap.topRisingDeltaMinor, baseCurrency)
                            ),
                            dotColor = theme.expenseColor
                        )
                    }

                    recap.topDroppingCategory?.takeIf { recap.topDroppingDeltaMinor > 0L }?.let { cat ->
                        RecapBulletRow(
                            text = stringResource(
                                R.string.recap_mover_down,
                                localizedCategoryName(cat),
                                if (hide) "••" else formatCompactMoney(recap.topDroppingDeltaMinor, baseCurrency)
                            ),
                            dotColor = theme.incomeColor
                        )
                    }

                    VeloHairline()
                    Text(
                        text = if (recap.activeDebtRemainingMinor > 0L) {
                            stringResource(
                                R.string.recap_debt_left,
                                if (hide) "••••" else formatMoney(recap.activeDebtRemainingMinor, baseCurrency)
                            )
                        } else {
                            stringResource(R.string.recap_debt_free)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (recap.activeDebtRemainingMinor > 0L) MaterialTheme.colorScheme.onSurfaceVariant else theme.incomeColor
                    )
                }
            }
        }
    }
}

@Composable
private fun RecapBulletRow(text: String, dotColor: Color) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaydaySplitSheet(
    state: VeloUiState,
    onDismiss: () -> Unit,
    onTransferNow: (Long, Long, Long, String) -> Unit
) {
    val theme = LocalVeloTheme.current
    val baseCurrency = state.settings.defaultCurrency
    val hide = state.settings.hideBalances

    val spendingWallets = remember(state.wallets) {
        state.wallets.filter { it.wallet.role.equals("spending", ignoreCase = true) }
    }
    val destWallets = remember(state.wallets) {
        state.wallets.filter { !it.wallet.role.equals("spending", ignoreCase = true) }
    }
    var fromWalletId by remember(spendingWallets) {
        mutableStateOf(spendingWallets.firstOrNull()?.wallet?.id ?: state.wallets.firstOrNull()?.wallet?.id ?: 1L)
    }
    var toWalletId by remember(destWallets, fromWalletId) {
        mutableStateOf(
            destWallets.firstOrNull()?.wallet?.id
                ?: state.wallets.firstOrNull { it.wallet.id != fromWalletId }?.wallet?.id
                ?: fromWalletId
        )
    }

    val fromWalletBal = state.wallets.firstOrNull { it.wallet.id == fromWalletId }?.balanceVnd ?: state.spendableTotalVnd
    var extraTransferText by remember(baseCurrency) { mutableStateOf("") }
    val extraTransferMinor = CurrencyRegistry.parseInputToMinor(extraTransferText, baseCurrency) ?: 0L

    val spendingBills = state.upcomingBillsInCycle.filter { r ->
        !state.walletsById[r.walletId]?.role.equals("bills", ignoreCase = true)
    }
    val billsDueMinor = state.upcomingBillsFromSpendingVnd
    val daysLeft = state.daysLeftInMonth.coerceAtLeast(1)
    val freeAfterSplit = fromWalletBal - billsDueMinor - extraTransferMinor
    val dailySafe = (freeAfterSplit / daysLeft.toLong()).coerceAtLeast(0L)
    val weeklySafe = dailySafe * 7L
    val activeDebtTotal = remember(state.debts) {
        state.debts.filter { !it.settled && it.direction == "i_owe" }.sumOf { (it.totalAmount - it.paidAmount).coerceAtLeast(0L) }
    }

    val amber = if (theme.isDark) Color(0xFFE5A93B) else Color(0xFFC27A14)
    val statusColor = when {
        freeAfterSplit < 0L -> theme.expenseColor
        state.paceTargetVnd > 0L && freeAfterSplit < (state.paceTargetVnd * daysLeft) / (state.cycleTotalDays.coerceAtLeast(1) * 2L) -> amber
        else -> theme.incomeColor
    }
    val statusText = stringResource(
        when {
            freeAfterSplit < 0L -> R.string.payday_split_status_over
            statusColor == amber -> R.string.payday_split_status_tight
            else -> R.string.payday_split_status_ok
        }
    )

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.payday_split_title), style = MaterialTheme.typography.titleLarge)
                    Text(
                        stringResource(R.string.payday_split_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close))
                }
            }

            // Live Runway Preview Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.75.dp, statusColor.copy(alpha = 0.45f), RoundedCornerShape(16.dp)),
                color = theme.recessedSurface,
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.payday_split_runway_title, daysLeft),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(color = statusColor.copy(alpha = 0.14f), shape = CircleShape) {
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    VeloMoneyText(
                        amount = freeAfterSplit,
                        currency = baseCurrency,
                        hide = hide,
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (freeAfterSplit >= 0L) MaterialTheme.colorScheme.onSurface else theme.expenseColor
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(
                            text = stringResource(
                                R.string.payday_split_per_day,
                                if (hide) "••" else formatCompactMoney(dailySafe, baseCurrency)
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = statusColor
                        )
                        Text(
                            text = stringResource(
                                R.string.payday_split_per_week,
                                if (hide) "••" else formatCompactMoney(weeklySafe, baseCurrency)
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Breakdown lines
            VeloCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = stringResource(R.string.payday_split_pool, state.walletsById[fromWalletId]?.name ?: ""),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        VeloMoneyText(amount = fromWalletBal, currency = baseCurrency, hide = hide, style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = stringResource(R.string.payday_split_bills_row, spendingBills.size),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        VeloMoneyText(
                            amount = -billsDueMinor,
                            currency = baseCurrency,
                            hide = hide,
                            showSign = billsDueMinor > 0L,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (billsDueMinor > 0L) theme.expenseColor else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (activeDebtTotal > 0L) {
                        VeloHairline()
                        Text(
                            text = stringResource(
                                R.string.payday_split_debt_note,
                                if (hide) "••••" else formatMoney(activeDebtTotal, baseCurrency)
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // From wallet selector (if multiple spending wallets)
            if (state.wallets.size > 1) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        stringResource(R.string.payday_split_from_wallet),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(state.wallets, key = { it.wallet.id }) { wb ->
                            FilterChip(
                                selected = fromWalletId == wb.wallet.id,
                                onClick = { fromWalletId = wb.wallet.id },
                                colors = chipColors,
                                label = { Text(wb.wallet.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                }
            }

            // Extra reserve / savings transfer input + destination
            VeloMoneyOutlinedField(
                value = extraTransferText,
                onValueChange = { extraTransferText = it },
                label = stringResource(R.string.payday_split_extra_row, baseCurrency),
                currency = baseCurrency
            )

            if (state.wallets.size > 1) {
                val targetChoices = state.wallets.filter { it.wallet.id != fromWalletId }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        stringResource(R.string.payday_split_to_wallet),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(targetChoices, key = { it.wallet.id }) { wb ->
                            FilterChip(
                                selected = toWalletId == wb.wallet.id,
                                onClick = { toWalletId = wb.wallet.id },
                                colors = chipColors,
                                label = { Text(wb.wallet.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                }

                val destName = state.walletsById[toWalletId]?.name ?: ""
                Button(
                    onClick = {
                        if (extraTransferMinor > 0L && fromWalletId != toWalletId) {
                            onTransferNow(fromWalletId, toWalletId, extraTransferMinor, destName)
                            onDismiss()
                        }
                    },
                    enabled = extraTransferMinor > 0L && fromWalletId != toWalletId,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            R.string.payday_split_transfer_btn,
                            if (extraTransferMinor > 0L) formatCompactMoney(extraTransferMinor, baseCurrency) else "0"
                        )
                    )
                }
            }
        }
    }
}
