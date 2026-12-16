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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.velo.spend.data.model.TransactionEntity
import com.velo.spend.data.util.PaydayCycle
import com.velo.spend.ui.components.VeloCard
import com.velo.spend.ui.components.VeloHairline
import com.velo.spend.ui.components.VeloMoneyText
import com.velo.spend.ui.components.VeloSegmentedControl
import com.velo.spend.ui.components.VeloVerticalHairline
import com.velo.spend.ui.components.formatCompactVnd
import com.velo.spend.ui.components.formatMoney
import com.velo.spend.ui.theme.LocalVeloTheme
import com.velo.spend.ui.viewmodel.VeloUiState

@Composable
fun TransactionsScreen(
    state: VeloUiState,
    categoryFilter: String? = null,
    onClearCategoryFilter: () -> Unit = {},
    onSelectMonth: (String) -> Unit,
    onShiftMonth: (Long) -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit
) {
    val theme = LocalVeloTheme.current
    val hide = state.settings.hideBalances
    var query by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("all") }
    var walletFilterId by remember { mutableStateOf<Long?>(null) }

    val filtered = remember(state.transactions, state.selectedMonth, state.settings, query, typeFilter, walletFilterId, categoryFilter) {
        val pdEnabled = state.settings.paydayCycleEnabled
        val pdDay = state.settings.paydayDay
        val pdShift = state.settings.paydayShiftBusinessDay
        state.transactions.filter { tx ->
            val monthOk = query.isNotBlank() ||
                PaydayCycle.cycleKeyForIso(tx.dateIso, pdEnabled, pdDay, pdShift) == state.selectedMonth
            val typeOk = typeFilter == "all" || tx.type == typeFilter
            val walletOk = walletFilterId == null || tx.walletId == walletFilterId || tx.toWalletId == walletFilterId
            val catOk = categoryFilter == null || tx.categoryName.equals(categoryFilter, ignoreCase = true)
            val q = query.trim().lowercase()
            val queryOk = q.isEmpty() ||
                tx.categoryName.lowercase().contains(q) ||
                tx.note.lowercase().contains(q) ||
                tx.tags.lowercase().contains(q) ||
                tx.amount.toString().contains(q)
            monthOk && typeOk && walletOk && catOk && queryOk
        }
    }

    fun txVnd(tx: TransactionEntity): Long {
        val rate = state.walletsById[tx.walletId]?.exchangeRateToVnd ?: 1.0
        return (tx.amount * rate).toLong()
    }

    val isTransferOnlyView = typeFilter == "transfer" && walletFilterId == null
    val transferVolume = remember(filtered, state.walletsById) {
        filtered.filter { it.type == "transfer" }.sumOf { txVnd(it) }
    }
    val inflow = remember(filtered, walletFilterId, state.walletsById) {
        filtered.sumOf { tx ->
            when {
                tx.type == "income" -> txVnd(tx)
                walletFilterId != null && tx.type == "transfer" && tx.toWalletId == walletFilterId -> txVnd(tx)
                else -> 0L
            }
        }
    }
    val outflow = remember(filtered, walletFilterId, state.walletsById) {
        filtered.sumOf { tx ->
            when {
                tx.type == "expense" -> txVnd(tx)
                walletFilterId != null && tx.type == "transfer" && tx.walletId == walletFilterId -> txVnd(tx)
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
                    contentDescription = "Previous month",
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
                Text(
                    text = if (query.isNotBlank()) "All-Time Search" else state.selectedCycleTitle.ifBlank { formatMonthTitle(state.selectedMonth) },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = if (query.isBlank() && !isCurrentCycle) "${filtered.size} entries · Tap for current" else "${filtered.size} entries",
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
                    contentDescription = "Next month",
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
                                text = formatShortMonth(ym),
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
                        Text("TRANSFERRED", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            if (hide) "••••" else formatCompactVnd(transferVolume),
                            style = MaterialTheme.typography.titleMedium,
                            color = theme.transferColor
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("TRANSFERS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                        Text("INFLOW", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            if (hide) "••••" else formatCompactVnd(inflow),
                            style = MaterialTheme.typography.titleMedium,
                            color = theme.incomeColor
                        )
                    }
                    VeloVerticalHairline(height = 24.dp)
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("OUTFLOW", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            if (hide) "••••" else formatCompactVnd(outflow),
                            style = MaterialTheme.typography.titleMedium,
                            color = theme.expenseColor
                        )
                    }
                    VeloVerticalHairline(height = 24.dp)
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("NET", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            if (hide) "••••" else formatCompactVnd(net),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (net >= 0) theme.incomeColor else theme.expenseColor
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Borderless Recessed Search Well
        Row(
            modifier = Modifier
                .fillMaxWidth()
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
                        "Search all months by category, note, tag...",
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
                    contentDescription = "Clear",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { query = "" }
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Gliding Borderless Segmented Control
        VeloSegmentedControl(
            options = listOf("all" to "All", "expense" to "Expense", "income" to "Income", "transfer" to "Transfer"),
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
                                "All Accounts",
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
                            text = categoryFilter,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Clear category filter",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Unified Day-Grouped Ledger
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 128.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            if (groupedByDay.isEmpty()) {
                item(key = "empty") {
                    VeloCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("No transactions", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Tap + below to log an entry.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            groupedByDay.forEach { (dateIso, dayTxs) ->
                val dayNet = dayTxs.sumOf {
                    when {
                        it.type == "income" -> txVnd(it)
                        it.type == "expense" -> -txVnd(it)
                        walletFilterId != null && it.type == "transfer" && it.toWalletId == walletFilterId -> txVnd(it)
                        walletFilterId != null && it.type == "transfer" && it.walletId == walletFilterId -> -txVnd(it)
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
                                text = formatDayHeader(dateIso).uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (hasNonTransferImpact) {
                                VeloMoneyText(
                                    amount = dayNet,
                                    currency = "VND",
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
