package com.velo.spend.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PieChartOutline
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.velo.spend.R
import com.velo.spend.data.model.TransactionEntity
import com.velo.spend.data.model.WalletEntity
import com.velo.spend.data.util.CategoryLocalization
import com.velo.spend.data.util.CurrencyRegistry
import com.velo.spend.data.util.HolidayCalendar
import com.velo.spend.data.util.LocaleHelper
import com.velo.spend.data.util.PaydayCycle
import com.velo.spend.data.util.UpdateState
import com.velo.spend.data.util.localizedCategoryName
import com.velo.spend.ui.components.CategoryBadge
import com.velo.spend.ui.components.GuideIconButton
import com.velo.spend.ui.components.InsightStrip
import com.velo.spend.ui.components.SectionHeader
import com.velo.spend.ui.components.UpdateAvailableBanner
import com.velo.spend.ui.components.VeloBrandMark
import com.velo.spend.ui.components.VeloCard
import com.velo.spend.ui.components.VeloHairline
import com.velo.spend.ui.components.VeloMoneyOutlinedField
import com.velo.spend.ui.components.VeloMoneyText
import com.velo.spend.ui.components.VeloProgressBar
import com.velo.spend.ui.components.VeloTonalButton
import com.velo.spend.ui.components.VeloVerticalHairline
import com.velo.spend.ui.components.formatCompactMoney
import com.velo.spend.ui.components.formatMoney
import com.velo.spend.ui.components.formatNumberOnly
import com.velo.spend.ui.components.resolveHomePaceText
import com.velo.spend.ui.theme.LocalVeloTheme
import com.velo.spend.ui.viewmodel.VeloUiState
import com.velo.spend.ui.viewmodel.WalletWithBalance
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    state: VeloUiState,
    onToggleHide: () -> Unit,
    onToggleSpendableHero: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenInbox: () -> Unit,
    onOpenTransactions: () -> Unit,
    onInspectCategory: (String) -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenPlanning: () -> Unit,
    onQuickAdd: (String) -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    onSaveWallet: (WalletEntity) -> Unit,
    onReconcileWallet: (WalletEntity, Long, Long) -> Unit,
    onDeleteWallet: (WalletEntity) -> Unit,
    onDismissStarterChecklist: () -> Unit = {},
    onOpenGuide: () -> Unit = {},
    updateState: UpdateState = UpdateState.Idle,
    onOpenUpdateDialog: () -> Unit = {},
    onDismissUpdateBanner: (String) -> Unit = {},
    onOpenCycleRecap: () -> Unit = {},
    onDismissCycleRecap: (String) -> Unit = {},
    onOpenPaydaySplit: () -> Unit = {}
) {
    val theme = LocalVeloTheme.current
    val ctx = LocalContext.current
    val locale = LocaleHelper.activeLocale(ctx)
    val baseCurrency = state.settings.defaultCurrency
    val baseSpec = CurrencyRegistry.get(baseCurrency)
    val hide = state.settings.hideBalances
    var showAddWalletDialog by remember { mutableStateOf(false) }
    var editingWallet by remember { mutableStateOf<WalletWithBalance?>(null) }
    val showSpendableHero = state.settings.showSpendableHero
    val accountsRowState = rememberLazyListState()
    val firstWalletId = state.wallets.firstOrNull()?.wallet?.id
    LaunchedEffect(firstWalletId) {
        if (firstWalletId != null) {
            accountsRowState.scrollToItem(0)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Subtle editorial ambient glow
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(270.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            theme.ambientGlow.copy(alpha = if (theme.isDark) 0.08f else 0.14f),
                            Color.Transparent
                        )
                    )
                )
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 128.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            // Minimal Top Bar with Bespoke Folded-Ribbon Velo Mark
            item(key = "top_bar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        VeloBrandMark(
                            size = 28.dp,
                            iconKey = state.settings.appIconKey,
                            useAppTheme = true
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Velo",
                            style = MaterialTheme.typography.titleLarge,
                            letterSpacing = (-0.3).sp,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GuideIconButton(onClick = onOpenGuide)
                        Box {
                            IconButton(onClick = onOpenInbox) {
                                Icon(
                                    imageVector = if (state.pendingNotifications.isNotEmpty()) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsNone,
                                    contentDescription = stringResource(R.string.cd_bank_inbox),
                                    tint = if (state.pendingNotifications.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            if (state.pendingNotifications.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 10.dp, end = 10.dp)
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(theme.expenseColor)
                                )
                            }
                        }
                        IconButton(onClick = onToggleHide) {
                            Icon(
                                imageVector = if (hide) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = stringResource(R.string.cd_toggle_privacy),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = stringResource(R.string.cd_preferences),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
            }

            // Editorial Open-Canvas Hero Balance + Liquidity Split + Calm Status Dot Pills
            item(key = "hero") {
                val hasMultiRole = state.billsEnvelopeTotalVnd > 0L || state.reserveTotalVnd > 0L || state.savingsTotalVnd > 0L
                val heroAmount = if (showSpendableHero && hasMultiRole) state.spendableTotalVnd else state.totalNetWorthVnd
                val cycleLabel = PaydayCycle.formatCycleTitle(
                    state.currentMonthIso,
                    state.settings.paydayCycleEnabled,
                    state.settings.paydayDay,
                    state.settings.paydayShiftBusinessDay,
                    locale,
                    HolidayCalendar.fromCode(state.settings.paydayHolidayRegion)
                ).uppercase(locale)
                val heroCaption = stringResource(
                    if (showSpendableHero && hasMultiRole) R.string.hero_spendable_now else R.string.hero_total_balance,
                    cycleLabel
                )
                val spendColor = theme.incomeColor
                val billsColor = if (theme.isDark) Color(0xFFE5A93B) else Color(0xFFD97706)
                val reserveColor = Color(0xFF818CF8)
                val savingsColor = Color(0xFF94A3B8)

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.Start
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = heroCaption,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (hasMultiRole) {
                            Surface(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onToggleSpendableHero() },
                                color = theme.recessedSurface,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = stringResource(if (showSpendableHero) R.string.hero_show_total else R.string.hero_spendable),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = hasMultiRole) { onToggleSpendableHero() },
                        verticalAlignment = Alignment.Bottom
                    ) {
                        val isNegHero = heroAmount < 0L && !hide
                        if (isNegHero && !baseSpec.symbolAfter) {
                            Text(
                                text = "-",
                                style = MaterialTheme.typography.displayLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        if (!hide && !baseSpec.symbolAfter) {
                            Text(
                                text = baseSpec.symbol,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                modifier = Modifier.padding(bottom = 6.dp, end = 4.dp)
                            )
                        }
                        Text(
                            text = if (isNegHero && !baseSpec.symbolAfter) {
                                formatNumberOnly(kotlin.math.abs(heroAmount), hide = false, currency = baseCurrency)
                            } else {
                                formatNumberOnly(heroAmount, hide = hide, currency = baseCurrency)
                            },
                            style = MaterialTheme.typography.displayLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (!hide && baseSpec.symbolAfter) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = baseSpec.symbol,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }
                    }

                    // Proportional Liquidity Split (Spendable vs Bills vs Reserve vs Savings)
                    if (hasMultiRole && state.totalNetWorthVnd > 0L) {
                        val spPos = state.spendableTotalVnd.coerceAtLeast(0L)
                        val blPos = state.billsEnvelopeTotalVnd.coerceAtLeast(0L)
                        val rsPos = state.reserveTotalVnd.coerceAtLeast(0L)
                        val svPos = state.savingsTotalVnd.coerceAtLeast(0L)
                        val denom = (spPos + blPos + rsPos + svPos).coerceAtLeast(1L).toFloat()
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.5.dp)
                                .clip(CircleShape),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (spPos > 0L) {
                                Box(
                                    modifier = Modifier
                                        .weight((spPos / denom).coerceAtLeast(0.04f))
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(spendColor.copy(alpha = if (showSpendableHero) 1f else 0.85f))
                                )
                            }
                            if (blPos > 0L) {
                                Box(
                                    modifier = Modifier
                                        .weight((blPos / denom).coerceAtLeast(0.04f))
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(billsColor.copy(alpha = if (showSpendableHero) 0.45f else 0.85f))
                                )
                            }
                            if (rsPos > 0L) {
                                Box(
                                    modifier = Modifier
                                        .weight((rsPos / denom).coerceAtLeast(0.04f))
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(reserveColor.copy(alpha = if (showSpendableHero) 0.32f else 0.78f))
                                )
                            }
                            if (svPos > 0L) {
                                Box(
                                    modifier = Modifier
                                        .weight((svPos / denom).coerceAtLeast(0.04f))
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(savingsColor.copy(alpha = if (showSpendableHero) 0.28f else 0.72f))
                                )
                            }
                        }
                        Spacer(Modifier.height(7.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            LiquidityDotItem(
                                color = spendColor,
                                label = stringResource(
                                    R.string.liquidity_spendable,
                                    if (hide) "••••" else formatCompactMoney(state.spendableTotalVnd, baseCurrency)
                                ),
                                emphasized = showSpendableHero
                            )
                            if (state.billsEnvelopeTotalVnd != 0L) {
                                LiquidityDotItem(
                                    color = billsColor,
                                    label = stringResource(
                                        R.string.liquidity_bills,
                                        if (hide) "••••" else formatCompactMoney(state.billsEnvelopeTotalVnd, baseCurrency)
                                    ),
                                    emphasized = false
                                )
                            }
                            if (state.reserveTotalVnd != 0L) {
                                LiquidityDotItem(
                                    color = reserveColor,
                                    label = stringResource(
                                        R.string.liquidity_reserve,
                                        if (hide) "••••" else formatCompactMoney(state.reserveTotalVnd, baseCurrency)
                                    ),
                                    emphasized = false
                                )
                            }
                            if (state.savingsTotalVnd != 0L) {
                                LiquidityDotItem(
                                    color = savingsColor,
                                    label = stringResource(
                                        R.string.liquidity_savings,
                                        if (hide) "••••" else formatCompactMoney(state.savingsTotalVnd, baseCurrency)
                                    ),
                                    emphasized = false
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = theme.elevatedSurface.copy(alpha = if (theme.isDark) 0.9f else 1f),
                            shape = CircleShape
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (state.monthNet >= 0) theme.incomeColor else theme.expenseColor)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(
                                        if (state.settings.paydayCycleEnabled) R.string.pill_this_cycle else R.string.pill_this_month,
                                        if (hide) "••••" else formatCompactMoney(state.monthNet, baseCurrency)
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f)
                                )
                            }
                        }
                        state.safeToSpendDaily?.let { daily ->
                            val cashPerDay = (state.freeToSpendVnd / state.daysLeftInMonth.coerceAtLeast(1)).coerceAtLeast(0L)
                            val showCashFallback = daily <= 0L && cashPerDay > 0L
                            val pillText = when {
                                hide -> stringResource(R.string.pill_safe_daily_hidden)
                                showCashFallback -> stringResource(
                                    R.string.pill_cash_daily,
                                    formatCompactMoney(cashPerDay, baseCurrency),
                                    state.daysLeftInMonth
                                )
                                else -> stringResource(
                                    R.string.pill_safe_daily,
                                    formatCompactMoney(daily, baseCurrency),
                                    state.daysLeftInMonth
                                )
                            }
                            Surface(
                                color = theme.elevatedSurface.copy(alpha = if (theme.isDark) 0.9f else 1f),
                                shape = CircleShape
                            ) {
                                Text(
                                    text = pillText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                                )
                            }
                        }
                        val displayedBillsAmt = if (state.billsEnvelopeTotalVnd > 0L) {
                            state.upcomingBillsFromSpendingVnd
                        } else {
                            state.upcomingBillsTotalVnd
                        }
                        if (displayedBillsAmt > 0L) {
                            Surface(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onOpenPlanning() },
                                color = theme.elevatedSurface.copy(alpha = if (theme.isDark) 0.9f else 1f),
                                shape = CircleShape
                            ) {
                                Text(
                                    text = if (hide) {
                                        stringResource(R.string.pill_bills_due_hidden, state.upcomingBillsInCycle.size)
                                    } else {
                                        stringResource(
                                            R.string.pill_bills_free,
                                            formatCompactMoney(displayedBillsAmt, baseCurrency),
                                            formatCompactMoney(state.freeToSpendVnd, baseCurrency)
                                        )
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                                )
                            }
                        }
                        state.maturingSoonWallet?.let { mat ->
                            Surface(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { editingWallet = mat },
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = "${mat.wallet.name}: ${formatMaturityCountdown(mat.wallet.maturityDateIso, ctx, locale)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(22.dp))
            }

            // Machined Squircle Quick Action Orbs
            item(key = "actions") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    QuickActionOrb(
                        icon = Icons.Rounded.ArrowUpward,
                        label = stringResource(R.string.quick_spend),
                        tint = theme.expenseColor,
                        onClick = { onQuickAdd("expense") },
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionOrb(
                        icon = Icons.Rounded.ArrowDownward,
                        label = stringResource(R.string.quick_income),
                        tint = theme.incomeColor,
                        onClick = { onQuickAdd("income") },
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionOrb(
                        icon = Icons.Rounded.SwapHoriz,
                        label = stringResource(R.string.quick_transfer),
                        tint = theme.transferColor,
                        onClick = { onQuickAdd("transfer") },
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionOrb(
                        icon = Icons.Rounded.PieChartOutline,
                        label = stringResource(R.string.quick_budgets),
                        tint = MaterialTheme.colorScheme.primary,
                        iconSize = 19.dp,
                        onClick = onOpenPlanning,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(22.dp))
            }

            // Progressive First-Steps Checklist (fresh installs only, auto-completing & dismissible)
            if (state.settings.onboardingCompleted && !state.settings.starterChecklistDismissed) {
                item(key = "starter_checklist") {
                    val hasBalance = state.wallets.any { it.balance != 0L }
                    val hasTx = state.transactions.isNotEmpty()
                    val hasBudget = state.budgets.isNotEmpty()
                    val doneCount = listOf(hasBalance, hasTx, hasBudget).count { it }
                    val allDone = doneCount == 3
                    VeloCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.starter_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = stringResource(R.string.starter_progress, doneCount, 3),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = onDismissStarterChecklist,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.action_close),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            VeloHairline()
                            StarterChecklistRow(
                                label = stringResource(R.string.starter_step_balance),
                                done = hasBalance,
                                onClick = {
                                    val firstWallet = state.wallets.firstOrNull()
                                    if (firstWallet != null) editingWallet = firstWallet
                                    else showAddWalletDialog = true
                                }
                            )
                            StarterChecklistRow(
                                label = stringResource(R.string.starter_step_first_tx),
                                done = hasTx,
                                onClick = { onQuickAdd("expense") }
                            )
                            StarterChecklistRow(
                                label = stringResource(R.string.starter_step_budget),
                                done = hasBudget,
                                onClick = onOpenPlanning
                            )
                            if (allDone) {
                                VeloTonalButton(
                                    onClick = onDismissStarterChecklist,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = stringResource(R.string.starter_done_cta),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(22.dp))
                }
            }

            // Monthly Cashflow Instrument Strip + Pace Caption
            item(key = "cashflow_strip") {
                VeloCard {
                    Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(stringResource(R.string.metric_inflow), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (hide) "••••" else formatCompactMoney(state.monthIncome, baseCurrency),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = theme.incomeColor
                                )
                            }
                            VeloVerticalHairline(height = 26.dp)
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(stringResource(R.string.metric_outflow), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (hide) "••••" else formatCompactMoney(state.monthExpense, baseCurrency),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = theme.expenseColor
                                )
                            }
                            VeloVerticalHairline(height = 26.dp)
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(stringResource(R.string.metric_3m_avg), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (hide) "••••" else formatCompactMoney(state.prev3AvgExpense, baseCurrency),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        if (state.paceTargetVnd > 0L) {
                            Spacer(Modifier.height(14.dp))
                            val spentForPace = state.monthBudgetedExpense
                            val targetForPace = state.paceTargetVnd
                            val rawRatio = spentForPace.toFloat() / targetForPace.toFloat()
                            val barRatio = rawRatio.coerceIn(0f, 1f)
                            val pacePct = (rawRatio * 100f).toInt()
                            val elapsed = state.cycleElapsedFraction
                            val isOver = rawRatio > 1.0f
                            val isFast = !isOver && rawRatio > elapsed + 0.10f
                            val amberColor = if (theme.isDark) Color(0xFFE5A93B) else Color(0xFFC27A14)
                            val paceColor = when {
                                isOver -> theme.expenseColor
                                isFast -> amberColor
                                else -> theme.incomeColor
                            }
                            val statusWord = stringResource(
                                when {
                                    isOver -> R.string.pace_status_over
                                    isFast -> R.string.pace_status_fast
                                    else -> R.string.pace_status_on_pace
                                }
                            )
                            val targetLabel = if (state.paceUsingBudget) {
                                formatCompactMoney(targetForPace, baseCurrency)
                            } else {
                                stringResource(R.string.pace_3m_avg_short)
                            }
                            val excludedSummary = when {
                                state.excludedBudgetCategories.isEmpty() -> null
                                state.excludedBudgetCategories.size == 1 -> {
                                    val catName = localizedCategoryName(state.excludedBudgetCategories.first())
                                    if (state.monthExcludedExpense > 0L && !hide) {
                                        stringResource(
                                            R.string.pace_excl_one_amt,
                                            catName,
                                            formatCompactMoney(state.monthExcludedExpense, baseCurrency)
                                        )
                                    } else {
                                        stringResource(R.string.pace_excl_one, catName)
                                    }
                                }
                                else -> {
                                    val n = state.excludedBudgetCategories.size
                                    if (state.monthExcludedExpense > 0L && !hide) {
                                        stringResource(
                                            R.string.pace_excl_many_amt,
                                            n,
                                            formatCompactMoney(state.monthExcludedExpense, baseCurrency)
                                        )
                                    } else {
                                        stringResource(R.string.pace_excl_many, n)
                                    }
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onOpenPlanning() }
                                    .padding(vertical = 2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(if (state.paceUsingBudget) R.string.pace_spending else R.string.pace_monthly),
                                        fontSize = 9.5.sp,
                                        letterSpacing = 0.8.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                                    )
                                    Text(
                                        text = if (hide) {
                                            stringResource(R.string.pace_pct_hidden, statusWord)
                                        } else {
                                            stringResource(R.string.pace_pct_of_target, pacePct, targetLabel, statusWord)
                                        },
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = paceColor
                                    )
                                }
                                Spacer(Modifier.height(5.dp))
                                VeloProgressBar(
                                    progress = barRatio,
                                    color = paceColor,
                                    height = 4.dp,
                                    markerProgress = elapsed
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = excludedSummary ?: (
                                            if (hide) stringResource(R.string.pace_tap_edit_budget)
                                            else stringResource(
                                                R.string.pace_of_target,
                                                formatCompactMoney(spentForPace, baseCurrency),
                                                formatCompactMoney(targetForPace, baseCurrency)
                                            )
                                            ),
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.pace_day_progress, state.cycleDayIndex, state.cycleTotalDays),
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                                    )
                                }
                                state.currentWeeklyPace?.let { wp ->
                                    val curWk = wp.weeks.getOrNull(wp.currentWeekIndex - 1)
                                    if (curWk != null && curWk.targetMinor > 0L) {
                                        Spacer(Modifier.height(8.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            val wkOver = curWk.spentMinor > curWk.targetMinor
                                            Text(
                                                text = if (hide) {
                                                    stringResource(R.string.pace_week_chip_hidden, curWk.weekIndex)
                                                } else {
                                                    stringResource(
                                                        R.string.pace_week_chip,
                                                        curWk.weekIndex,
                                                        formatCompactMoney(curWk.spentMinor, baseCurrency),
                                                        formatCompactMoney(curWk.targetMinor, baseCurrency)
                                                    )
                                                },
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = if (wkOver) theme.expenseColor else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Surface(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .clickable { onOpenPaydaySplit() },
                                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                                                shape = CircleShape
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.payday_split_btn),
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        state.insights.homePace?.let { paceInsight ->
                            Spacer(Modifier.height(12.dp))
                            InsightStrip(
                                text = resolveHomePaceText(paceInsight, baseCurrency, hide),
                                tone = paceInsight.tone
                            )
                        }
                    }
                }
                Spacer(Modifier.height(26.dp))
            }

            // Last Cycle Recap Banner (auto-surfaces on Days 1-4 after payday, dismissible per cycle)
            if (state.showHomeRecapBanner && state.lastCompletedCycleRecap != null) {
                val recap = state.lastCompletedCycleRecap
                item(key = "cycle_recap_banner") {
                    val recapPeriod = remember(recap.cycleKey, state.settings, locale) {
                        PaydayCycle.formatCycleTitle(
                            recap.cycleKey,
                            state.settings.paydayCycleEnabled,
                            state.settings.paydayDay,
                            state.settings.paydayShiftBusinessDay,
                            locale,
                            HolidayCalendar.fromCode(state.settings.paydayHolidayRegion)
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .border(0.75.dp, theme.incomeColor.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                            .clickable { onOpenCycleRecap() },
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.recap_banner_title, recapPeriod),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = theme.incomeColor
                                )
                                Spacer(Modifier.height(2.dp))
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
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            IconButton(
                                onClick = { onDismissCycleRecap(recap.cycleKey) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.action_close),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }

            // In-App Update Available Banner (dismissible per release tag)
            val updateRelease = when (updateState) {
                is UpdateState.Available -> updateState.release
                is UpdateState.Downloading -> updateState.release
                is UpdateState.ReadyToInstall -> updateState.release
                else -> null
            }
            if (updateRelease != null && state.settings.dismissedUpdateTag != updateRelease.tagName) {
                item(key = "app_update_banner") {
                    UpdateAvailableBanner(
                        release = updateRelease,
                        isDownloading = updateState is UpdateState.Downloading,
                        isReady = updateState is UpdateState.ReadyToInstall,
                        progress = (updateState as? UpdateState.Downloading)?.progress,
                        onOpenDialog = onOpenUpdateDialog,
                        onDismiss = { onDismissUpdateBanner(updateRelease.tagName) }
                    )
                    Spacer(Modifier.height(16.dp))
                }
            }

            // Pending Bank Auto-Capture Banner (1-tap straight to Bank Inbox Sheet!)
            if (state.pendingNotifications.isNotEmpty()) {
                item(key = "pending_banner") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onOpenInbox() },
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.banner_alerts_waiting, state.pendingNotifications.size),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = stringResource(R.string.banner_alerts_sub),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }

            // Physical-Presence Fintech Accounts Carousel
            item(key = "accounts") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = stringResource(R.string.section_accounts),
                        actionLabel = stringResource(R.string.action_plus_add),
                        onAction = { showAddWalletDialog = true }
                    )
                    LazyRow(
                        state = accountsRowState,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(state.wallets, key = { it.wallet.id }) { wb ->
                            val cardShape = RoundedCornerShape(20.dp)
                            val tint = Color(wb.wallet.colorHex)
                            val localizedType = localizedWalletType(wb.wallet.type).uppercase(locale)
                            val roleTag = when (wb.wallet.role.lowercase()) {
                                "bills" -> "${stringResource(R.string.wallet_role_bills).uppercase(locale)} · $localizedType"
                                "reserve" -> "${stringResource(R.string.wallet_role_reserve).uppercase(locale)} · $localizedType"
                                "savings" -> if (wb.wallet.maturityDateIso.isNotBlank()) {
                                    stringResource(R.string.wallet_role_term_savings)
                                } else {
                                    "${stringResource(R.string.wallet_role_savings).uppercase(locale)} · $localizedType"
                                }
                                else -> "${stringResource(R.string.wallet_role_spending).uppercase(locale)} · $localizedType"
                            }
                            val metaCaption = buildWalletCardMeta(wb.wallet, ctx, locale)
                            Surface(
                                modifier = Modifier
                                    .width(218.dp)
                                    .height(126.dp)
                                    .clip(cardShape)
                                    .then(
                                        if (theme.isDark) {
                                            Modifier.border(
                                                0.75.dp,
                                                Brush.verticalGradient(listOf(theme.specularTop, theme.specularBottom)),
                                                cardShape
                                            )
                                        } else {
                                            Modifier.border(0.75.dp, theme.hairline, cardShape)
                                        }
                                    )
                                    .clickable { editingWallet = wb },
                                color = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                shape = cardShape,
                                shadowElevation = 0.dp
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.radialGradient(
                                                colors = listOf(
                                                    tint.copy(alpha = if (theme.isDark) 0.13f else 0.06f),
                                                    Color.Transparent
                                                ),
                                                center = androidx.compose.ui.geometry.Offset(48f, 36f),
                                                radius = 240f
                                            )
                                        )
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            CategoryBadge(iconKey = wb.wallet.iconKey, colorHex = wb.wallet.colorHex, size = 34.dp)
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f).padding(end = 2.dp)) {
                                                Text(
                                                    wb.wallet.name,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    roleTag,
                                                    fontSize = 9.5.sp,
                                                    letterSpacing = 0.75.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Column {
                                            VeloMoneyText(
                                                amount = wb.balance,
                                                currency = wb.wallet.currency,
                                                hide = hide,
                                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = metaCaption,
                                                fontSize = 10.5.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        item(key = "add_wallet_ghost") {
                            val ghostShape = RoundedCornerShape(20.dp)
                            Surface(
                                modifier = Modifier
                                    .width(152.dp)
                                    .height(126.dp)
                                    .clip(ghostShape)
                                    .border(0.5.dp, theme.hairline.copy(alpha = 0.7f), ghostShape)
                                    .clickable { showAddWalletDialog = true },
                                color = theme.recessedSurface,
                                shape = ghostShape
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.Add,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = stringResource(R.string.wallet_add_card),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = stringResource(R.string.wallet_add_card_sub),
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(28.dp))
            }

            // Top Spending Unified Card with % Share
            if (state.topMonthCategories.isNotEmpty()) {
                item(key = "top_spending") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(
                            title = stringResource(R.string.section_top_spending),
                            actionLabel = stringResource(R.string.action_analytics),
                            onAction = onOpenAnalytics
                        )
                        VeloCard {
                            state.topMonthCategories.forEachIndexed { idx, stat ->
                                val cat = state.categoriesByName[stat.categoryName]
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onInspectCategory(stat.categoryName) }
                                        .padding(horizontal = 16.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CategoryBadge(
                                        iconKey = cat?.iconKey ?: "category",
                                        colorHex = cat?.colorHex ?: 0xFF64748B,
                                        size = 36.dp
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = localizedCategoryName(stat.categoryName),
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "${(stat.share * 100f).roundToInt()}%",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            VeloMoneyText(
                                                amount = stat.amount,
                                                currency = baseCurrency,
                                                hide = hide,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        Spacer(Modifier.height(7.dp))
                                        VeloProgressBar(
                                            progress = stat.share,
                                            color = Color(cat?.colorHex ?: 0xFFE2C285),
                                            height = 3.5.dp
                                        )
                                    }
                                }
                                if (idx < state.topMonthCategories.lastIndex) {
                                    VeloHairline(insetStart = 64.dp)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(28.dp))
                }
            }

            // Recent Activity Unified Grouped Card
            item(key = "recent_activity") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = stringResource(R.string.section_recent_activity),
                        actionLabel = stringResource(R.string.action_view_all),
                        onAction = onOpenTransactions
                    )
                    VeloCard {
                        if (state.recentTransactions.isEmpty()) {
                            Text(
                                text = stringResource(R.string.empty_recent_tx),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                        state.recentTransactions.forEachIndexed { idx, tx ->
                            val cat = state.categoriesByName[tx.categoryName]
                            val fromName = state.walletsById[tx.walletId]?.name
                            val toName = tx.toWalletId?.let { state.walletsById[it]?.name }
                            val accountLabel = if (tx.type == "transfer" && fromName != null && toName != null) {
                                "$fromName → $toName"
                            } else {
                                fromName
                            }
                            TransactionListItem(
                                tx = tx,
                                iconKey = cat?.iconKey ?: if (tx.type == "transfer") "transfer" else "category",
                                colorHex = cat?.colorHex ?: 0xFF64748B,
                                accountLabel = accountLabel,
                                hide = hide,
                                showDate = true,
                                onClick = { onEditTransaction(tx) }
                            )
                            if (idx < state.recentTransactions.lastIndex) {
                                VeloHairline(insetStart = 68.dp)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddWalletDialog || editingWallet != null) {
        WalletEditorDialog(
            editing = editingWallet,
            baseCurrency = baseCurrency,
            canDelete = state.wallets.size > 1,
            onDismiss = {
                showAddWalletDialog = false
                editingWallet = null
            },
            onSave = { wallet, logAdjustment, curBal, targetBal ->
                onSaveWallet(wallet)
                if (logAdjustment && curBal != targetBal) {
                    onReconcileWallet(wallet, curBal, targetBal)
                }
                showAddWalletDialog = false
                editingWallet = null
            },
            onDelete = {
                onDeleteWallet(it)
                editingWallet = null
            }
        )
    }
}

@Composable
private fun QuickActionOrb(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: androidx.compose.ui.unit.Dp = 21.dp
) {
    val theme = LocalVeloTheme.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.91f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "orb_scale"
    )
    val squircle = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(squircle)
                .background(
                    if (theme.isDark) {
                        Brush.verticalGradient(listOf(theme.elevatedSurface.copy(alpha = 0.72f), MaterialTheme.colorScheme.surface))
                    } else {
                        Brush.verticalGradient(listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surface))
                    }
                )
                .then(
                    if (theme.isDark) {
                        Modifier.border(
                            0.75.dp,
                            Brush.verticalGradient(listOf(theme.specularTop, theme.specularBottom)),
                            squircle
                        )
                    } else {
                        Modifier.border(0.5.dp, theme.hairline, squircle)
                    }
                )
                .clickable(interactionSource = interaction, indication = null, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(iconSize))
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun TransactionListItem(
    tx: TransactionEntity,
    iconKey: String,
    colorHex: Long,
    accountLabel: String? = null,
    hide: Boolean,
    showDate: Boolean,
    onClick: () -> Unit
) {
    val theme = LocalVeloTheme.current
    val amtColor = when (tx.type) {
        "income" -> theme.incomeColor
        "transfer" -> theme.transferColor
        else -> MaterialTheme.colorScheme.onSurface
    }
    val signedAmount = when (tx.type) {
        "income" -> tx.amount
        "expense" -> -tx.amount
        else -> tx.amount
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CategoryBadge(iconKey = iconKey, colorHex = colorHex, size = 38.dp)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = localizedCategoryName(tx.categoryName),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val subtitle = buildString {
                if (!accountLabel.isNullOrBlank() && tx.type == "transfer") {
                    append(accountLabel)
                    if (tx.note.isNotBlank()) append(" · ${tx.note}")
                } else {
                    if (tx.note.isNotBlank()) append(tx.note)
                    if (!accountLabel.isNullOrBlank()) {
                        if (isNotEmpty()) append(" · ")
                        append(accountLabel)
                    }
                }
                if (tx.tags.isNotBlank()) {
                    if (isNotEmpty()) append(" · ")
                    append("#${tx.tags}")
                }
                if (isEmpty() && showDate) append(tx.dateIso)
            }
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(1.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            VeloMoneyText(
                amount = signedAmount,
                currency = tx.currency,
                hide = hide,
                showSign = tx.type == "income",
                style = MaterialTheme.typography.bodyLarge,
                color = amtColor
            )
            if (showDate) {
                Text(
                    text = tx.dateIso.takeLast(5),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletEditorDialog(
    editing: WalletWithBalance?,
    baseCurrency: String = "VND",
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onSave: (WalletEntity, Boolean, Long, Long) -> Unit,
    onDelete: (WalletEntity) -> Unit
) {
    val theme = LocalVeloTheme.current
    val ctx = LocalContext.current
    val locale = LocaleHelper.activeLocale(ctx)
    val existing = editing?.wallet
    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var role by remember(existing) { mutableStateOf(existing?.role ?: "spending") }
    var type by remember(existing) {
        val raw = existing?.type ?: "Bank"
        mutableStateOf(if (raw.equals("Savings", ignoreCase = true)) "Bank" else raw)
    }
    var currency by remember(existing, baseCurrency) { mutableStateOf(existing?.currency ?: baseCurrency) }
    var fxRateText by remember(existing, baseCurrency) {
        val initCur = existing?.currency ?: baseCurrency
        val initRate = if (existing != null) {
            CurrencyRegistry.rateInBase(initCur, existing.exchangeRateToVnd, baseCurrency)
        } else {
            CurrencyRegistry.defaultRateBetween(initCur, baseCurrency)
        }
        mutableStateOf(CurrencyRegistry.formatRateForInput(initRate))
    }
    var balanceText by remember(editing) {
        val cur = existing?.currency ?: baseCurrency
        mutableStateOf(CurrencyRegistry.formatMinorForInput(editing?.balance ?: 0L, cur))
    }
    var maturityDateIso by remember(existing) { mutableStateOf(existing?.maturityDateIso ?: "") }
    var interestText by remember(existing) {
        mutableStateOf(
            if (existing != null && existing.interestRatePct > 0.0) {
                if (existing.interestRatePct % 1.0 == 0.0) existing.interestRatePct.toInt().toString()
                else existing.interestRatePct.toString()
            } else ""
        )
    }
    var note by remember(existing) { mutableStateOf(existing?.note ?: "") }
    var includeInTotal by remember(existing) { mutableStateOf(existing?.includeInTotal ?: true) }
    var logAdjustmentTx by remember(editing) { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember(existing) { mutableStateOf(false) }

    val roles = listOf(
        "spending" to stringResource(R.string.wallet_role_spending),
        "bills" to stringResource(R.string.wallet_role_bills),
        "reserve" to stringResource(R.string.wallet_role_reserve),
        "savings" to stringResource(R.string.wallet_role_savings)
    )
    val types = listOf("Bank", "Cash", "E-Wallet", "Card")
    val currencies = CurrencyRegistry.codes
    val parsedBal = CurrencyRegistry.parseInputToMinor(balanceText, currency)
    val parsedInterest = interestText.trim().replace(",", ".").toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 0.0
    val parsedFxRate = fxRateText.trim().replace(",", ".").toDoubleOrNull()?.takeIf { it > 0.0 && it.isFinite() }
    val showFxRateField = !currency.equals(baseCurrency, ignoreCase = true)
    val balanceChanged = editing != null && parsedBal != null && parsedBal != editing.balance

    val roleHint = stringResource(
        when (role) {
            "bills" -> R.string.wallet_hint_bills
            "reserve" -> R.string.wallet_hint_reserve
            "savings" -> R.string.wallet_hint_savings
            else -> R.string.wallet_hint_spending
        }
    )

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (existing == null) R.string.wallet_dialog_new else R.string.wallet_dialog_edit)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.wallet_label_name)) },
                    placeholder = { Text(stringResource(R.string.wallet_placeholder_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Purpose / Role selector
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.wallet_section_purpose),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(roles) { (key, label) ->
                            FilterChip(
                                selected = role == key,
                                onClick = { role = key },
                                colors = chipColors,
                                label = { Text(label) }
                            )
                        }
                    }
                    Text(
                        text = roleHint,
                        fontSize = 11.5.sp,
                        lineHeight = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Account medium / type selector
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.wallet_section_type),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(types) { t ->
                            FilterChip(
                                selected = type == t,
                                onClick = { type = t },
                                colors = chipColors,
                                label = { Text(localizedWalletType(t)) }
                            )
                        }
                    }
                }

                // Optional Term Deposit / Savings fields
                AnimatedVisibility(visible = role == "savings") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(theme.recessedSurface)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.wallet_section_savings),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .border(0.5.dp, theme.hairline, RoundedCornerShape(12.dp))
                                .clickable { showDatePicker = true },
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Rounded.CalendarToday,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (maturityDateIso.isBlank()) {
                                            stringResource(R.string.wallet_set_maturity)
                                        } else {
                                            formatMaturityCountdown(maturityDateIso, ctx, locale)
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (maturityDateIso.isBlank()) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                                if (maturityDateIso.isNotBlank()) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cd_clear_maturity),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable { maturityDateIso = "" }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = interestText,
                            onValueChange = { raw ->
                                val filtered = raw.filter { it.isDigit() || it == '.' || it == ',' }.take(6)
                                interestText = filtered
                            },
                            label = { Text(stringResource(R.string.wallet_label_interest)) },
                            placeholder = { Text(stringResource(R.string.wallet_placeholder_interest)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        val balForYield = parsedBal ?: 0L
                        if (balForYield > 0L && parsedInterest > 0.0) {
                            val yearlyInterest = (balForYield * (parsedInterest / 100.0)).roundToLong()
                            val monthlyInterest = yearlyInterest / 12L
                            Text(
                                text = stringResource(
                                    R.string.wallet_est_yield,
                                    formatCompactMoney(yearlyInterest, currency),
                                    formatCompactMoney(monthlyInterest, currency)
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = theme.incomeColor
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.wallet_section_currency),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(currencies) { c ->
                            val spec = CurrencyRegistry.get(c)
                            FilterChip(
                                selected = currency == c,
                                onClick = {
                                    if (currency != c) {
                                        currency = c
                                        val defRate = CurrencyRegistry.defaultRateBetween(c, baseCurrency)
                                        fxRateText = CurrencyRegistry.formatRateForInput(defRate)
                                        if (CurrencyRegistry.decimalsOf(c) == 0 && balanceText.contains('.')) {
                                            balanceText = balanceText.substringBefore('.')
                                        }
                                    }
                                },
                                colors = chipColors,
                                label = { Text("${spec.code} ${spec.symbol}") }
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = showFxRateField) {
                    OutlinedTextField(
                        value = fxRateText,
                        onValueChange = { raw ->
                            fxRateText = raw.filter { it.isDigit() || it == '.' || it == ',' }.take(12)
                        },
                        label = { Text(stringResource(R.string.wallet_label_fx_rate, currency, baseCurrency)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        isError = fxRateText.isNotEmpty() && parsedFxRate == null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                VeloMoneyOutlinedField(
                    value = balanceText,
                    onValueChange = { balanceText = it },
                    label = stringResource(if (existing == null) R.string.wallet_label_starting_balance else R.string.wallet_label_current_balance),
                    currency = currency,
                    maxDigits = 14,
                    allowNegative = true,
                    isError = balanceText.isNotEmpty() && parsedBal == null
                )
                if (balanceChanged) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = !logAdjustmentTx,
                            onClick = { logAdjustmentTx = false },
                            colors = chipColors,
                            label = { Text(stringResource(R.string.wallet_adjust_opening)) }
                        )
                        FilterChip(
                            selected = logAdjustmentTx,
                            onClick = { logAdjustmentTx = true },
                            colors = chipColors,
                            label = { Text(stringResource(R.string.wallet_log_adjustment)) }
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(48) },
                    label = { Text(stringResource(R.string.wallet_label_note)) },
                    placeholder = { Text(stringResource(R.string.wallet_placeholder_note)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.wallet_include_total), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = includeInTotal, onCheckedChange = { includeInTotal = it })
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && (balanceText.isEmpty() || parsedBal != null) && (!showFxRateField || parsedFxRate != null),
                onClick = {
                    if (name.isNotBlank() && (balanceText.isEmpty() || parsedBal != null) && (!showFxRateField || parsedFxRate != null)) {
                        val cleanedMaturity = if (role == "savings") maturityDateIso.trim() else ""
                        val cleanedInterest = if (role == "savings") parsedInterest else 0.0
                        val icon = when (role) {
                            "reserve" -> "reserve"
                            "savings" -> if (cleanedMaturity.isNotBlank()) "lock" else "savings"
                            else -> when (type) {
                                "Bank" -> "bank"
                                "Card" -> "card"
                                else -> "wallet"
                            }
                        }
                        val color = when (role) {
                            "reserve" -> 0xFF818CF8
                            "savings" -> 0xFF94A3B8
                            else -> when (type) {
                                "Bank" -> 0xFF38BDF8
                                "Card" -> 0xFFA855F7
                                "E-Wallet" -> 0xFFEC4899
                                else -> 0xFF10B981
                            }
                        }
                        val rateToVnd = if (showFxRateField) {
                            CurrencyRegistry.rateToVndFromBase(currency, parsedFxRate ?: 1.0, baseCurrency)
                        } else {
                            CurrencyRegistry.defaultRateToVnd(currency)
                        }
                        val enteredBal = parsedBal ?: 0L
                        val txDelta = if (editing != null) editing.balance - editing.wallet.initialBalance else 0L
                        val computedInitial = if (existing != null && logAdjustmentTx) {
                            existing.initialBalance
                        } else {
                            enteredBal - txDelta
                        }
                        onSave(
                            WalletEntity(
                                id = existing?.id ?: 0L,
                                name = name.trim(),
                                type = type,
                                role = role,
                                currency = currency,
                                initialBalance = computedInitial,
                                exchangeRateToVnd = rateToVnd,
                                colorHex = color,
                                iconKey = icon,
                                includeInTotal = includeInTotal,
                                maturityDateIso = cleanedMaturity,
                                interestRatePct = cleanedInterest,
                                note = note.trim(),
                                createdAt = existing?.createdAt ?: System.currentTimeMillis()
                            ),
                            existing != null && logAdjustmentTx,
                            editing?.balance ?: enteredBal,
                            enteredBal
                        )
                    }
                }
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (existing != null && canDelete) {
                    TextButton(onClick = { showDeleteConfirm = true }) {
                        Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
            }
        }
    )

    if (showDatePicker) {
        val initialMillis = runCatching {
            val d = if (maturityDateIso.isNotBlank()) LocalDate.parse(maturityDateIso) else LocalDate.now().plusMonths(6)
            d.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }.getOrNull()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { ms ->
                            val picked = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                            maturityDateIso = picked.toString()
                        }
                        showDatePicker = false
                    }
                ) { Text(stringResource(R.string.action_select)) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showDeleteConfirm && existing != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.wallet_delete_title, existing.name)) },
            text = {
                Text(stringResource(R.string.wallet_delete_body))
            },
            confirmButton = {
                Button(onClick = {
                    showDeleteConfirm = false
                    onDelete(existing)
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

@Composable
private fun localizedWalletType(type: String): String = when (type.lowercase()) {
    "bank" -> stringResource(R.string.wallet_type_bank)
    "cash" -> stringResource(R.string.wallet_type_cash)
    "e-wallet", "ewallet" -> stringResource(R.string.wallet_type_ewallet)
    "card" -> stringResource(R.string.wallet_type_card)
    else -> type
}

@Composable
private fun LiquidityDotItem(
    color: Color,
    label: String,
    emphasized: Boolean
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = if (emphasized) FontWeight.SemiBold else FontWeight.Normal,
            color = if (emphasized) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun formatMaturityCountdown(
    dateIso: String,
    ctx: android.content.Context,
    locale: Locale = Locale.US
): String {
    return runCatching {
        val target = LocalDate.parse(dateIso)
        val today = LocalDate.now()
        val pat = if (locale.language.equals("vi", ignoreCase = true)) "dd/MM/yyyy" else "dd MMM yyyy"
        val pretty = target.format(DateTimeFormatter.ofPattern(pat, locale))
        val days = ChronoUnit.DAYS.between(today, target)
        when {
            days <= 0L -> ctx.getString(R.string.maturity_matured, pretty)
            days < 30L -> ctx.getString(R.string.maturity_days_left, pretty, days)
            else -> {
                val months = ChronoUnit.MONTHS.between(today, target).coerceAtLeast(1L)
                if (months >= 12L) {
                    val yrs = months / 12L
                    val rem = months % 12L
                    if (rem > 0L) ctx.getString(R.string.maturity_years_months_left, pretty, yrs, rem)
                    else ctx.getString(R.string.maturity_years_left, pretty, yrs)
                } else {
                    ctx.getString(R.string.maturity_months_left, pretty, months)
                }
            }
        }
    }.getOrDefault(dateIso)
}

private fun buildWalletCardMeta(
    wallet: WalletEntity,
    ctx: android.content.Context,
    locale: Locale = Locale.US
): String {
    if (!wallet.includeInTotal) return ctx.getString(R.string.wallet_meta_excluded)
    val apyStr = if (wallet.interestRatePct > 0.0) {
        val fmt = if (wallet.interestRatePct % 1.0 == 0.0) "${wallet.interestRatePct.toInt()}%" else "${wallet.interestRatePct}%"
        ctx.getString(R.string.wallet_meta_per_yr, fmt)
    } else ""
    return when (wallet.role.lowercase()) {
        "savings" -> {
            when {
                wallet.maturityDateIso.isNotBlank() && apyStr.isNotEmpty() ->
                    "${formatMaturityCountdown(wallet.maturityDateIso, ctx, locale)} · $apyStr"
                wallet.maturityDateIso.isNotBlank() ->
                    formatMaturityCountdown(wallet.maturityDateIso, ctx, locale)
                apyStr.isNotEmpty() ->
                    if (wallet.note.isNotBlank()) "$apyStr · ${wallet.note}" else ctx.getString(R.string.wallet_meta_apy_savings, apyStr)
                wallet.note.isNotBlank() -> wallet.note
                else -> ctx.getString(R.string.wallet_meta_savings_vault)
            }
        }
        "bills" -> wallet.note.ifBlank { ctx.getString(R.string.wallet_meta_bills_envelope) }
        "reserve" -> wallet.note.ifBlank { ctx.getString(R.string.wallet_meta_backup_reserve) }
        else -> wallet.note.ifBlank { ctx.getString(R.string.wallet_meta_daily_liquid) }
    }
}

fun formatMonthTitle(ym: String, locale: Locale = Locale.US): String {
    return runCatching {
        val parsed = YearMonth.parse(ym)
        parsed.format(DateTimeFormatter.ofPattern("MMMM yyyy", locale))
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
    }.getOrDefault(ym)
}

fun formatShortMonth(ym: String, locale: Locale = Locale.US): String {
    return runCatching {
        val parsed = YearMonth.parse(ym)
        if (locale.language.equals("vi", ignoreCase = true)) {
            "T${parsed.monthValue}/${parsed.year % 100}"
        } else {
            parsed.format(DateTimeFormatter.ofPattern("MMM yy", locale))
        }
    }.getOrDefault(ym)
}

fun formatDayHeader(
    dateIso: String,
    todayLabel: String = "Today",
    yesterdayLabel: String = "Yesterday",
    locale: Locale = Locale.US
): String {
    return runCatching {
        val d = LocalDate.parse(dateIso)
        val today = LocalDate.now()
        val shortPat = if (locale.language.equals("vi", ignoreCase = true)) "dd/MM" else "dd MMM"
        val fullPat = if (locale.language.equals("vi", ignoreCase = true)) "EEE, dd/MM" else "EEE, dd MMM"
        when (d) {
            today -> "$todayLabel · ${d.format(DateTimeFormatter.ofPattern(shortPat, locale))}"
            today.minusDays(1) -> "$yesterdayLabel · ${d.format(DateTimeFormatter.ofPattern(shortPat, locale))}"
            else -> d.format(DateTimeFormatter.ofPattern(fullPat, locale))
        }
    }.getOrDefault(dateIso)
}

@Composable
private fun StarterChecklistRow(
    label: String,
    done: Boolean,
    onClick: () -> Unit
) {
    val theme = LocalVeloTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(vertical = 6.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (done) theme.incomeColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (!done) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
