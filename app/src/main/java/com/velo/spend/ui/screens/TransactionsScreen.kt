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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.velo.spend.R
import com.velo.spend.data.model.TransactionEntity
import com.velo.spend.data.util.CategoryLocalization
import com.velo.spend.data.util.CurrencyRegistry
import com.velo.spend.data.util.HolidayCalendar
import com.velo.spend.data.util.LocaleHelper
import com.velo.spend.data.util.PaydayCycle
import com.velo.spend.data.util.localizedCategoryName
import com.velo.spend.ui.components.DismissibleTipBanner
import com.velo.spend.ui.components.EmptyStateCard
import com.velo.spend.ui.components.GuideIconButton
import com.velo.spend.ui.components.VeloCard
import com.velo.spend.ui.components.VeloHairline
import com.velo.spend.ui.components.VeloMoneyText
import com.velo.spend.ui.components.VeloSegmentedControl
import com.velo.spend.ui.components.VeloVerticalHairline
import com.velo.spend.ui.components.formatCompactMoney
import com.velo.spend.ui.theme.LocalVeloTheme
import com.velo.spend.ui.viewmodel.VeloUiState

@Composable
fun TransactionsScreen(
    state: VeloUiState,
    categoryFilter: String? = null,
    onClearCategoryFilter: () -> Unit = {},
    onSelectMonth: (String) -> Unit,
    onShiftMonth: (Long) -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    onQuickAdd: () -> Unit = {},
    onOpenGuide: () -> Unit = {},
    onDismissTip: () -> Unit = {}
) {
    val theme = LocalVeloTheme.current
    val ctx = LocalContext.current
    val locale = LocaleHelper.activeLocale(ctx)
    val baseCurrency = state.settings.defaultCurrency
    val hide = state.settings.hideBalances
    var query by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("all") }
    var walletFilterId by remember { mutableStateOf<Long?>(null) }

    val filtered = remember(state.transactions, state.selectedMonth, state.settings, query, typeFilter, walletFilterId, categoryFilter) {
        val pdEnabled = state.settings.paydayCycleEnabled
        val pdDay = state.settings.paydayDay
        val pdShift = state.settings.paydayShiftBusinessDay
        val holidayCal = HolidayCalendar.fromCode(state.settings.paydayHolidayRegion)
        state.transactions.filter { tx ->
            val monthOk = query.isNotBlank() ||
                PaydayCycle.cycleKeyForIso(tx.dateIso, pdEnabled, pdDay, pdShift, holidayCal) == state.selectedMonth
            val typeOk = typeFilter == "all" || tx.type == typeFilter
            val walletOk = walletFilterId == null || tx.walletId == walletFilterId || tx.toWalletId == walletFilterId
            val catOk = categoryFilter == null || tx.categoryName.equals(categoryFilter, ignoreCase = true)
            val q = query.trim().lowercase()
            val locCat = CategoryLocalization.display(ctx, tx.categoryName).lowercase()
            val queryOk = q.isEmpty() ||
                tx.categoryName.lowercase().contains(q) ||
                locCat.contains(q) ||
                tx.note.lowercase().contains(q) ||
                tx.tags.lowercase().contains(q) ||
                tx.amount.toString().contains(q)
            monthOk && typeOk && walletOk && catOk && queryOk
        }
    }

    fun txBase(tx: TransactionEntity): Long {
        val w = state.walletsById[tx.walletId]
        val fromCur = w?.currency ?: tx.currency
        val fromRate = w?.exchangeRateToVnd ?: CurrencyRegistry.defaultRateToVnd(fromCur)
        return CurrencyRegistry.convertMinor(tx.amount, fromCur, fromRate, baseCurrency)
    }

    val isTransferOnlyView = typeFilter == "transfer" && walletFilterId == null
    val transferVolume = remember(filtered, state.walletsById, baseCurrency) {
        filtered.filter { it.type == "transfer" }.sumOf { txBase(it) }
    }
    val inflow = remember(filtered, walletFilterId, state.walletsById, baseCurrency) {
        filtered.sumOf { tx ->
            when {
                tx.type == "income" -> txBase(tx)
                walletFilterId != null && tx.type == "transfer" && tx.toWalletId == walletFilterId -> txBase(tx)
                else -> 0L
            }
        }
    }
    val outflow = remember(filtered, walletFilterId, state.walletsById, baseCurrency) {
        filtered.sumOf { tx ->
            when {
                tx.type == "expense" -> txBase(tx)
                walletFilterId != null && tx.type == "transfer" && tx.walletId == walletFilterId -> txBase(tx)
                else -> 0L
            }
        }
    }
    val net = inflow - outflow

    val groupedByDay = remember(filtered) {
        filtered.groupBy { it.dateIso }.entries.sortedByDescending { it.key }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(6.dp))

        // Crisp Header with Month Switcher
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { onShiftMonth(-1) },
                enabled = query.isBlank()
            ) {
                Icon(
                    Icons.Rounded.ChevronLeft,
                    contentDescription = stringResource(R.string.cd_prev_cycle),
                    tint = if (query.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
                )
            }
            val isCurrentCycle = state.selectedMonth == state.currentMonthIso
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = query.isBlank() && !isCurrentCycle) {
                        onSelectMonth(state.currentMonthIso)
                    }
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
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
                Text(
                    text = if (query.isNotBlank()) stringResource(R.string.ledger_all_time_search) else localizedCycleTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = if (query.isBlank() && !isCurrentCycle) {
                        stringResource(R.string.ledger_entries_tap_current, filtered.size)
                    } else {
                        stringResource(R.string.ledger_entries_count, filtered.size)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (query.isBlank() && !isCurrentCycle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = { onShiftMonth(1) },
                enabled = query.isBlank()
            ) {
                Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = stringResource(R.string.cd_next_cycle),
                    tint = if (query.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
                )
            }
        }

        // Chronological 1-Tap Cycle Pill Strip (oldest left -> newest right, aligned with < / > arrows)
        if (query.isBlank() && state.availableMonths.size > 1) {
            val monthListState = rememberLazyListState()
            var hasInitialMonthScroll by remember { mutableStateOf(false) }
            LaunchedEffect(state.selectedMonth, state.availableMonths) {
                val idx = state.availableMonths.indexOf(state.selectedMonth)
                if (idx >= 0) {
                    if (!hasInitialMonthScroll) {
                        hasInitialMonthScroll = true
                        monthListState.scrollToItem(idx)
                    } else {
                        val visible = monthListState.layoutInfo.visibleItemsInfo
                        val itemInfo = visible.firstOrNull { it.index == idx }
                        val viewportWidth = monthListState.layoutInfo.viewportEndOffset - monthListState.layoutInfo.viewportStartOffset
                        val fullyVisible = itemInfo != null &&
                            itemInfo.offset >= 0 &&
                            (itemInfo.offset + itemInfo.size) <= viewportWidth
                        if (!fullyVisible) {
                            val target = when {
                                itemInfo == null || itemInfo.offset < 0 -> (idx - 1).coerceAtLeast(0)
                                else -> (idx - 2).coerceAtLeast(0)
                            }
                            monthListState.animateScrollToItem(target)
                        }
                    }
                }
            }
            Box(modifier = Modifier.fillMaxWidth()) {
                LazyRow(
                    state = monthListState,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    contentPadding = PaddingValues(top = 2.dp, bottom = 2.dp, start = 4.dp, end = 4.dp)
                ) {
                    items(state.availableMonths, key = { it }) { ym ->
                        val active = ym == state.selectedMonth
                        Surface(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { onSelectMonth(ym) },
                            color = if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                            shape = CircleShape
                        ) {
                            Text(
                                text = formatShortMonth(ym, locale),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
                if (monthListState.canScrollBackward) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .width(24.dp)
                            .height(30.dp)
                            .background(Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.background, Color.Transparent)))
                    )
                }
                if (monthListState.canScrollForward) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .width(24.dp)
                            .height(30.dp)
                            .background(Brush.horizontalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.background)))
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // Sleek Recessed Tonal Summary Bar (Optically centered 3-col grid!)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = theme.recessedSurface,
            shape = RoundedCornerShape(15.dp)
        ) {
            if (isTransferOnlyView) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(stringResource(R.string.metric_transferred), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            if (hide) "••••" else formatCompactMoney(transferVolume, baseCurrency),
                            style = MaterialTheme.typography.titleMedium,
                            color = theme.transferColor
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(stringResource(R.string.metric_transfers), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "${filtered.size}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.metric_inflow), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            if (hide) "••••" else formatCompactMoney(inflow, baseCurrency),
                            style = MaterialTheme.typography.titleMedium,
                            color = theme.incomeColor
                        )
                    }
                    VeloVerticalHairline(height = 24.dp)
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.metric_outflow), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            if (hide) "••••" else formatCompactMoney(outflow, baseCurrency),
                            style = MaterialTheme.typography.titleMedium,
                            color = theme.expenseColor
                        )
                    }
                    VeloVerticalHairline(height = 24.dp)
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.metric_net), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            if (hide) "••••" else formatCompactMoney(net, baseCurrency),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (net >= 0) theme.incomeColor else theme.expenseColor
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Borderless Recessed Search Well + Guide Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(13.dp))
                    .background(theme.recessedSurface)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            stringResource(R.string.ledger_search_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (query.isNotEmpty()) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_clear),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { query = "" }
                    )
                }
            }
            GuideIconButton(onClick = onOpenGuide)
        }

        Spacer(Modifier.height(8.dp))

        // Gliding Borderless Segmented Control
        VeloSegmentedControl(
            options = listOf(
                "all" to stringResource(R.string.action_all),
                "expense" to stringResource(R.string.type_expense),
                "income" to stringResource(R.string.type_income),
                "transfer" to stringResource(R.string.type_transfer)
            ),
            selectedKey = typeFilter,
            onSelect = { typeFilter = it }
        )

        // Borderless Tonal Account Filter Pills with soft right-edge fade
        if (state.wallets.size > 1) {
            Spacer(Modifier.height(8.dp))
            Box(modifier = Modifier.fillMaxWidth()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(end = 24.dp)
                ) {
                    item(key = "w_all") {
                        val active = walletFilterId == null
                        Surface(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { walletFilterId = null },
                            color = if (active) MaterialTheme.colorScheme.primaryContainer else theme.recessedSurface,
                            shape = CircleShape
                        ) {
                            Text(
                                stringResource(R.string.ledger_all_accounts),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                            )
                        }
                    }
                    items(state.wallets, key = { "wf_${it.wallet.id}" }) { wb ->
                        val active = walletFilterId == wb.wallet.id
                        Surface(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { walletFilterId = if (active) null else wb.wallet.id },
                            color = if (active) MaterialTheme.colorScheme.primaryContainer else theme.recessedSurface,
                            shape = CircleShape
                        ) {
                            Text(
                                wb.wallet.name,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(26.dp)
                        .height(28.dp)
                        .background(Brush.horizontalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.background)))
                )
            }
        }

        if (categoryFilter != null) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onClearCategoryFilter() },
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = CircleShape
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = localizedCategoryName(categoryFilter),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_clear_category_filter),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if ("ledger" !in state.settings.dismissedTips) {
            DismissibleTipBanner(
                text = stringResource(R.string.tip_ledger_banner),
                onOpenGuide = onOpenGuide,
                onDismiss = onDismissTip
            )
            Spacer(Modifier.height(10.dp))
        }

        // Unified Day-Grouped Ledger
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 128.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            if (groupedByDay.isEmpty()) {
                item(key = "empty") {
                    val hasFilters = query.isNotBlank() || typeFilter != "all" || walletFilterId != null || categoryFilter != null
                    EmptyStateCard(
                        title = stringResource(
                            if (hasFilters) R.string.ledger_empty_title else R.string.ledger_empty_fresh_title
                        ),
                        body = stringResource(
                            if (hasFilters) R.string.ledger_empty_sub else R.string.ledger_empty_fresh_body
                        ),
                        actionLabel = stringResource(
                            if (hasFilters) R.string.ledger_clear_filters else R.string.action_log_tx
                        ),
                        onAction = {
                            if (hasFilters) {
                                query = ""
                                typeFilter = "all"
                                walletFilterId = null
                                onClearCategoryFilter()
                            } else {
                                onQuickAdd()
                            }
                        }
                    )
                }
            }
            groupedByDay.forEach { (dateIso, dayTxs) ->
                val dayNet = dayTxs.sumOf {
                    when {
                        it.type == "income" -> txBase(it)
                        it.type == "expense" -> -txBase(it)
                        walletFilterId != null && it.type == "transfer" && it.toWalletId == walletFilterId -> txBase(it)
                        walletFilterId != null && it.type == "transfer" && it.walletId == walletFilterId -> -txBase(it)
                        else -> 0L
                    }
                }
                val hasNonTransferImpact = dayNet != 0L || dayTxs.any { it.type != "transfer" }
                item(key = "day_$dateIso", contentType = "day_group") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formatDayHeader(
                                    dateIso = dateIso,
                                    todayLabel = stringResource(R.string.date_today),
                                    yesterdayLabel = stringResource(R.string.date_yesterday),
                                    locale = locale
                                ).uppercase(locale),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (hasNonTransferImpact) {
                                VeloMoneyText(
                                    amount = dayNet,
                                    currency = baseCurrency,
                                    hide = hide,
                                    showSign = dayNet != 0L,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (dayNet > 0) theme.incomeColor else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        VeloCard(cornerRadius = 18.dp) {
                            dayTxs.forEachIndexed { idx, tx ->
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
                                    showDate = false,
                                    onClick = { onEditTransaction(tx) }
                                )
                                if (idx < dayTxs.lastIndex) {
                                    VeloHairline(insetStart = 68.dp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
