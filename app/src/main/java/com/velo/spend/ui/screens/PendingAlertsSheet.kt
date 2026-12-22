package com.velo.spend.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.velo.spend.R
import com.velo.spend.data.model.DebtEntity
import com.velo.spend.data.model.PendingNotificationEntity
import com.velo.spend.data.model.RecurringEntity
import com.velo.spend.data.model.TransactionEntity
import com.velo.spend.data.model.WalletEntity
import com.velo.spend.data.util.AlertPlanMatch
import com.velo.spend.data.util.AlertPlanMatcher
import com.velo.spend.data.util.BalanceSyncHelper
import com.velo.spend.data.util.BankNotificationParser
import com.velo.spend.data.util.LocaleHelper
import com.velo.spend.data.util.localizedCategoryName
import com.velo.spend.service.BankNotificationListener
import com.velo.spend.ui.components.VeloCard
import com.velo.spend.ui.components.VeloTonalButton
import com.velo.spend.ui.components.formatMoney
import com.velo.spend.ui.theme.LocalVeloTheme
import com.velo.spend.ui.viewmodel.VeloUiState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private data class TransferAlertPair(
    val outgoing: PendingNotificationEntity,
    val incoming: PendingNotificationEntity
)

private fun findTransferPairs(alerts: List<PendingNotificationEntity>): List<TransferAlertPair> {
    val expenses = alerts.filter { it.detectedType == "expense" }
    val incomes = alerts.filter { it.detectedType == "income" }.toMutableList()
    val pairs = mutableListOf<TransferAlertPair>()
    for (out in expenses) {
        val match = incomes.firstOrNull { inc ->
            inc.appPackage != out.appPackage &&
                inc.detectedAmount == out.detectedAmount &&
                abs(inc.timestampMillis - out.timestampMillis) <= 120_000L
        }
        if (match != null) {
            pairs.add(TransferAlertPair(out, match))
            incomes.remove(match)
        }
    }
    return pairs
}

private fun formatAlertTimestamp(
    millis: Long,
    todayLabel: String,
    yesterdayLabel: String,
    locale: Locale
): String {
    if (millis <= 0L) return ""
    val zdt = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
    val date = zdt.toLocalDate()
    val today = LocalDate.now()
    val timeStr = zdt.format(DateTimeFormatter.ofPattern("HH:mm", locale))
    return when (date) {
        today -> "$todayLabel, $timeStr"
        today.minusDays(1) -> "$yesterdayLabel, $timeStr"
        else -> {
            val datePat = if (locale.language.equals("vi", ignoreCase = true)) "d MMM" else "MMM d"
            "${date.format(DateTimeFormatter.ofPattern(datePat, locale))}, $timeStr"
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PendingAlertsSheet(
    state: VeloUiState,
    matchWalletId: (String, String) -> Long,
    onDismiss: () -> Unit,
    onApprove: (PendingNotificationEntity, String, Long, String) -> Unit,
    onApproveAsTransfer: (PendingNotificationEntity, Long, Long, String) -> Unit,
    onLinkTransferPair: (PendingNotificationEntity, PendingNotificationEntity, Long, Long, String) -> Unit,
    onApproveAsDebt: (PendingNotificationEntity, DebtEntity, Long) -> Unit,
    onApproveAsBill: (PendingNotificationEntity, RecurringEntity, Long) -> Unit,
    onApproveAll: () -> Unit,
    onSyncWalletBalance: (WalletEntity, Long, Long) -> Unit,
    onMoveTransaction: (TransactionEntity, Long) -> Unit = { _, _ -> },
    onDeleteTransaction: (TransactionEntity) -> Unit = {},
    onEditInQuickEntry: (PendingNotificationEntity, String, Long) -> Unit,
    onDismissItem: (PendingNotificationEntity) -> Unit,
    onRestoreItem: (PendingNotificationEntity) -> Unit,
    onDismissAll: () -> Unit
) {
    val ctx = LocalContext.current
    val theme = LocalVeloTheme.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showClearAllConfirm by remember { mutableStateOf(false) }
    var showApproveAllConfirm by remember { mutableStateOf(false) }
    var lastDismissed by remember { mutableStateOf<PendingNotificationEntity?>(null) }
    val listenerConnected by BankNotificationListener.isConnected.collectAsStateWithLifecycle()
    val notifAccessGranted = remember(ctx) { BankNotificationListener.isAccessGranted(ctx) }

    LaunchedEffect(Unit) {
        if (notifAccessGranted) {
            BankNotificationListener.ensureConnectedOrRecover(ctx)
        }
    }

    val transferPairs = remember(state.pendingNotifications) {
        findTransferPairs(state.pendingNotifications)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.inbox_title), style = MaterialTheme.typography.titleLarge)
                    Text(
                        stringResource(R.string.inbox_count, state.pendingNotifications.size),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (state.pendingNotifications.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (state.pendingNotifications.size > 1) {
                            TextButton(onClick = { showApproveAllConfirm = true }) {
                                Text(stringResource(R.string.inbox_approve_all))
                            }
                        }
                        TextButton(onClick = { showClearAllConfirm = true }) {
                            Text(stringResource(R.string.inbox_clear_all))
                        }
                    }
                }
            }

            // Undo banner after dismissing an alert
            AnimatedVisibility(visible = lastDismissed != null) {
                lastDismissed?.let { dismissed ->
                    Surface(
                        color = theme.elevatedSurface,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.inbox_dismissed_undo_msg,
                                    dismissed.rawTitle.ifBlank { dismissed.appLabel }
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    onRestoreItem(dismissed)
                                    lastDismissed = null
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(stringResource(R.string.action_undo), fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            if (state.pendingNotifications.isEmpty()) {
                VeloCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Rounded.NotificationsNone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.inbox_empty_title), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            stringResource(R.string.inbox_empty_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (notifAccessGranted) {
                            Spacer(Modifier.height(14.dp))
                            VeloTonalButton(
                                onClick = {
                                    val synced = BankNotificationListener.syncActiveNow(ctx)
                                    val msg = if (synced) R.string.toast_listener_scanned else R.string.toast_listener_reconnecting
                                    Toast.makeText(ctx, ctx.getString(msg), Toast.LENGTH_SHORT).show()
                                },
                                accent = !listenerConnected
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    stringResource(
                                        if (listenerConnected) R.string.settings_listener_scan else R.string.settings_listener_reconnect
                                    ),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    if (transferPairs.isNotEmpty() && state.wallets.size > 1) {
                        items(transferPairs, key = { "pair_${it.outgoing.id}_${it.incoming.id}" }) { pair ->
                            val fromId = remember(pair.outgoing.id, state.wallets) {
                                matchWalletId(pair.outgoing.appLabel, pair.outgoing.appPackage)
                            }
                            val toId = remember(pair.incoming.id, state.wallets, fromId) {
                                val matched = matchWalletId(pair.incoming.appLabel, pair.incoming.appPackage)
                                if (matched != fromId) matched
                                else state.wallets.firstOrNull { it.wallet.id != fromId }?.wallet?.id ?: fromId
                            }
                            val fromName = state.walletsById[fromId]?.name ?: pair.outgoing.appLabel
                            val toName = state.walletsById[toId]?.name ?: pair.incoming.appLabel
                            if (fromId != toId) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.SwapHoriz,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Column {
                                                Text(
                                                    text = stringResource(R.string.inbox_pair_transfer_title),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                                Text(
                                                    text = "$fromName -> $toName · ${formatMoney(pair.outgoing.detectedAmount, state.walletsById[fromId]?.currency ?: state.settings.defaultCurrency)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        VeloTonalButton(
                                            onClick = {
                                                onLinkTransferPair(
                                                    pair.outgoing,
                                                    pair.incoming,
                                                    fromId,
                                                    toId,
                                                    "$fromName -> $toName"
                                                )
                                            },
                                            accent = true,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp)
                                        ) {
                                            Text(
                                                stringResource(R.string.inbox_pair_transfer_cta),
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    items(state.pendingNotifications, key = { it.id }) { alert ->
                        PendingAlertReviewCard(
                            alert = alert,
                            state = state,
                            initialWalletId = remember(alert.id, state.wallets, state.settings.bankWalletOverrides) {
                                matchWalletId(alert.appLabel, alert.appPackage)
                            },
                            onApprove = onApprove,
                            onApproveAsTransfer = onApproveAsTransfer,
                            onApproveAsDebt = onApproveAsDebt,
                            onApproveAsBill = onApproveAsBill,
                            onSyncWalletBalance = onSyncWalletBalance,
                            onMoveTransaction = onMoveTransaction,
                            onDeleteTransaction = onDeleteTransaction,
                            onEdit = onEditInQuickEntry,
                            onDismiss = {
                                lastDismissed = alert
                                onDismissItem(alert)
                            }
                        )
                    }
                }
            }
        }
    }

    if (showClearAllConfirm) {
        AlertDialog(
            onDismissRequest = { showClearAllConfirm = false },
            title = { Text(stringResource(R.string.inbox_clear_confirm_title)) },
            text = { Text(stringResource(R.string.inbox_clear_confirm_body, state.pendingNotifications.size)) },
            confirmButton = {
                Button(onClick = {
                    showClearAllConfirm = false
                    lastDismissed = null
                    onDismissAll()
                }) { Text(stringResource(R.string.inbox_clear_all)) }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllConfirm = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    if (showApproveAllConfirm) {
        AlertDialog(
            onDismissRequest = { showApproveAllConfirm = false },
            title = { Text(stringResource(R.string.inbox_approve_all_title)) },
            text = { Text(stringResource(R.string.inbox_approve_all_body, state.pendingNotifications.size)) },
            confirmButton = {
                Button(onClick = {
                    showApproveAllConfirm = false
                    onApproveAll()
                }) { Text(stringResource(R.string.inbox_approve_all)) }
            },
            dismissButton = {
                TextButton(onClick = { showApproveAllConfirm = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

@Composable
fun PendingAlertReviewCard(
    alert: PendingNotificationEntity,
    state: VeloUiState,
    initialWalletId: Long,
    onApprove: (PendingNotificationEntity, String, Long, String) -> Unit,
    onApproveAsTransfer: (PendingNotificationEntity, Long, Long, String) -> Unit = { _, _, _, _ -> },
    onApproveAsDebt: (PendingNotificationEntity, DebtEntity, Long) -> Unit = { _, _, _ -> },
    onApproveAsBill: (PendingNotificationEntity, RecurringEntity, Long) -> Unit = { _, _, _ -> },
    onSyncWalletBalance: (WalletEntity, Long, Long) -> Unit = { _, _, _ -> },
    onMoveTransaction: (TransactionEntity, Long) -> Unit = { _, _ -> },
    onDeleteTransaction: (TransactionEntity) -> Unit = {},
    onEdit: (PendingNotificationEntity, String, Long) -> Unit,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val locale = LocaleHelper.activeLocale(ctx)
    val theme = LocalVeloTheme.current

    val initialCleanTitle = remember(alert.id, alert.rawTitle, alert.appLabel) {
        alert.rawTitle.takeIf { it.isNotBlank() && !it.contains("Biến động", ignoreCase = true) }
            ?: alert.appLabel
    }
    val learnedSuggestion = remember(alert.id, initialCleanTitle, state.merchantMemory) {
        state.merchantMemory.suggest(initialCleanTitle, alert.detectedType)
    }
    val transferTargetHint = remember(alert.id, alert.rawText, initialCleanTitle) {
        BankNotificationParser.detectTransferTargetHint(alert.rawText, initialCleanTitle, alert.appLabel)
    }
    val hintedDestWalletId = remember(transferTargetHint, state.wallets, initialWalletId) {
        if (transferTargetHint == null || state.wallets.size < 2) null
        else {
            state.wallets.firstOrNull { wb ->
                wb.wallet.id != initialWalletId && wb.wallet.name.lowercase().contains(transferTargetHint)
            }?.wallet?.id
        }
    }

    var selectedWalletId by remember(alert.id, initialWalletId) { mutableStateOf(initialWalletId) }
    var isTransferMode by remember(alert.id, hintedDestWalletId) {
        mutableStateOf(hintedDestWalletId != null && alert.detectedType == "expense")
    }
    var destWalletId by remember(alert.id, hintedDestWalletId, selectedWalletId, state.wallets) {
        val candidate = hintedDestWalletId?.takeIf { it != selectedWalletId }
            ?: state.wallets.firstOrNull { it.wallet.id != selectedWalletId }?.wallet?.id
            ?: selectedWalletId
        mutableStateOf(candidate)
    }
    var selectedCategory by remember(alert.id, alert.suggestedCategory, learnedSuggestion) {
        mutableStateOf(learnedSuggestion?.categoryName ?: alert.suggestedCategory)
    }
    var noteText by remember(alert.id, initialCleanTitle) { mutableStateOf(initialCleanTitle) }
    var editingNote by remember(alert.id) { mutableStateOf(false) }
    var showRawText by remember(alert.id) { mutableStateOf(false) }
    var approving by remember(alert.id) { mutableStateOf(false) }
    var showSyncDialog by remember(alert.id) { mutableStateOf(false) }

    val cats = if (alert.detectedType == "income") state.incomeCategoriesByFreq else state.expenseCategoriesByFreq
    val displayCats = remember(cats, selectedCategory) {
        val top = cats.take(8)
        if (top.any { it.name == selectedCategory }) top
        else {
            val matched = cats.firstOrNull { it.name == selectedCategory }
            if (matched != null) listOf(matched) + top.take(7) else top
        }
    }
    val planMatch = remember(alert.id, state.debts, state.recurring) {
        AlertPlanMatcher.match(alert, state.debts, state.recurring)
    }
    val selectedWalletWithBal = state.wallets.firstOrNull { it.wallet.id == selectedWalletId }
    val alertCurrency = remember(alert.id, alert.rawText, selectedWalletWithBal, state.settings.defaultCurrency) {
        BankNotificationParser.detectCurrencyInText(
            alert.rawText,
            selectedWalletWithBal?.wallet?.currency ?: state.settings.defaultCurrency
        )
    }
    val reportedBalance = remember(alert.id, alert.rawText, alertCurrency) {
        BankNotificationParser.extractReportedBalance(alert.rawText, alertCurrency)
    }
    val timeText = formatAlertTimestamp(
        millis = alert.timestampMillis,
        todayLabel = stringResource(R.string.date_today),
        yesterdayLabel = stringResource(R.string.date_yesterday),
        locale = locale
    )

    VeloCard(cornerRadius = 18.dp) {
        Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (editingNote) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            OutlinedTextField(
                                value = noteText,
                                onValueChange = { noteText = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { editingNote = false },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = stringResource(R.string.action_save),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { editingNote = true }
                                .padding(vertical = 1.dp)
                        ) {
                            Text(
                                text = noteText.ifBlank { alert.appLabel },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Icon(
                                Icons.Rounded.Edit,
                                contentDescription = stringResource(R.string.cd_edit),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                    Text(
                        text = if (timeText.isNotEmpty()) "${alert.appLabel} · $timeText" else alert.appLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = formatMoney(
                        if (isTransferMode) alert.detectedAmount
                        else if (alert.detectedType == "income") alert.detectedAmount else -alert.detectedAmount,
                        alertCurrency,
                        showSign = !isTransferMode && alert.detectedType == "income"
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = when {
                        isTransferMode -> theme.transferColor
                        alert.detectedType == "income" -> theme.incomeColor
                        else -> theme.expenseColor
                    }
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_dismiss),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Text(
                text = alert.rawText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (showRawText) 6 else 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable { showRawText = !showRawText }
            )

            // Smart Debt / Recurring Bill match suggestion chip
            if (planMatch != null && !isTransferMode) {
                when (planMatch) {
                    is AlertPlanMatch.DebtMatch -> {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !approving) {
                                    approving = true
                                    onApproveAsDebt(alert, planMatch.debt, selectedWalletId)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Payments,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.inbox_match_debt, planMatch.debt.personName),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    is AlertPlanMatch.BillMatch -> {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !approving) {
                                    approving = true
                                    onApproveAsBill(alert, planMatch.bill, selectedWalletId)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.EventRepeat,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.inbox_match_bill, planMatch.bill.title),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Compact Mode Toggle (Expense/Income vs Transfer) when user has 2+ wallets
            if (state.wallets.size > 1) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val primaryTypeLabel = stringResource(
                        if (alert.detectedType == "income") R.string.type_income else R.string.type_expense
                    )
                    AlertModePill(
                        label = primaryTypeLabel,
                        selected = !isTransferMode,
                        onClick = { isTransferMode = false }
                    )
                    AlertModePill(
                        label = stringResource(R.string.type_transfer),
                        selected = isTransferMode,
                        onClick = {
                            isTransferMode = true
                            if (destWalletId == selectedWalletId) {
                                destWalletId = state.wallets.firstOrNull { it.wallet.id != selectedWalletId }?.wallet?.id
                                    ?: selectedWalletId
                            }
                        }
                    )
                }
            }

            // Account Picker Strip (Auto-matched + learned override)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(state.wallets, key = { it.wallet.id }) { wb ->
                    val active = wb.wallet.id == selectedWalletId
                    Surface(
                        modifier = Modifier
                            .clip(CircleShape)
                            .border(0.5.dp, if (active) MaterialTheme.colorScheme.primary else theme.hairline, CircleShape)
                            .clickable {
                                selectedWalletId = wb.wallet.id
                                if (destWalletId == wb.wallet.id) {
                                    destWalletId = state.wallets.firstOrNull { it.wallet.id != wb.wallet.id }?.wallet?.id
                                        ?: wb.wallet.id
                                }
                            },
                        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.background,
                        shape = CircleShape
                    ) {
                        Text(
                            text = if (isTransferMode && active) "${stringResource(R.string.inbox_from_prefix)} ${wb.wallet.name}" else wb.wallet.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            if (isTransferMode && state.wallets.size > 1) {
                // Destination Account Strip for Transfer mode
                val otherWallets = state.wallets.filter { it.wallet.id != selectedWalletId }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.inbox_to_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(otherWallets, key = { "dest_${it.wallet.id}" }) { wb ->
                            val active = wb.wallet.id == destWalletId
                            Surface(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .border(0.5.dp, if (active) theme.transferColor else theme.hairline, CircleShape)
                                    .clickable { destWalletId = wb.wallet.id },
                                color = if (active) theme.transferColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.background,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = wb.wallet.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) theme.transferColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                // Category Picker Strip (Top frequent categories, always including suggested/learned!)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(displayCats, key = { it.id }) { cat ->
                        val active = cat.name == selectedCategory
                        Surface(
                            modifier = Modifier
                                .clip(CircleShape)
                                .border(0.5.dp, if (active) MaterialTheme.colorScheme.primary else theme.hairline, CircleShape)
                                .clickable { selectedCategory = cat.name },
                            color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.background,
                            shape = CircleShape
                        ) {
                            Text(
                                text = localizedCategoryName(cat.name),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            // Post-tx Bank Balance Sync hint (only on the newest pending alert for this bank, eligible non-cash wallet, accounting for all queued alerts for the same bank)
            val queuedSameBankAlerts = remember(alert.appPackage, state.pendingNotifications) {
                state.pendingNotifications.filter {
                    it.appPackage == alert.appPackage && !it.appLabel.contains("(Test)", ignoreCase = true)
                }
            }
            val newestForSameBank = remember(alert.id, queuedSameBankAlerts) {
                queuedSameBankAlerts.maxByOrNull { it.timestampMillis }?.id == alert.id
            }
            val walletEligibleForBankSync = selectedWalletWithBal != null &&
                BalanceSyncHelper.isWalletEligibleForBankBalanceSync(
                    wallet = selectedWalletWithBal.wallet,
                    initialMatchedWalletId = initialWalletId,
                    appLabel = alert.appLabel,
                    alertCurrency = alertCurrency
                )
            val queuedBankDelta = remember(queuedSameBankAlerts) {
                queuedSameBankAlerts.sumOf { if (it.detectedType == "income") it.detectedAmount else -it.detectedAmount }
            }
            val syncDiff = if (
                newestForSameBank &&
                reportedBalance != null &&
                walletEligibleForBankSync &&
                !alert.appLabel.contains("(Test)", ignoreCase = true)
            ) {
                val projectedAfterAllApprove = selectedWalletWithBal!!.balance + queuedBankDelta
                reportedBalance - projectedAfterAllApprove
            } else {
                0L
            }
            if (reportedBalance != null && selectedWalletWithBal != null && syncDiff != 0L) {
                Surface(
                    color = theme.recessedSurface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.AccountBalance,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(
                                    R.string.inbox_bank_balance_diff,
                                    formatMoney(reportedBalance, selectedWalletWithBal.wallet.currency),
                                    formatMoney(syncDiff, selectedWalletWithBal.wallet.currency, showSign = true)
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = stringResource(R.string.inbox_sync_balance),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { showSyncDialog = true }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            if (showSyncDialog && reportedBalance != null && selectedWalletWithBal != null && syncDiff != 0L) {
                val targetWallet = selectedWalletWithBal.wallet
                val suspects = remember(targetWallet.id, syncDiff, state.transactions, state.walletsById) {
                    BalanceSyncHelper.findSuspectTransactionsForDiff(
                        targetWallet = targetWallet,
                        diff = syncDiff,
                        transactions = state.transactions,
                        walletsById = state.walletsById
                    )
                }
                val otherSameCurrencyWallets = remember(state.wallets, targetWallet.id, targetWallet.currency) {
                    state.wallets
                        .map { it.wallet }
                        .filter { it.id != targetWallet.id && it.currency.equals(targetWallet.currency, ignoreCase = true) }
                        .sortedByDescending { it.type.equals("Cash", ignoreCase = true) }
                }
                var syncSubmitted by remember(showSyncDialog) { mutableStateOf(false) }

                AlertDialog(
                    onDismissRequest = { showSyncDialog = false },
                    title = {
                        Text(stringResource(R.string.inbox_sync_dialog_title, targetWallet.name))
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = stringResource(
                                    R.string.inbox_sync_dialog_summary,
                                    formatMoney(reportedBalance, targetWallet.currency),
                                    formatMoney(syncDiff, targetWallet.currency, showSign = true)
                                ),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (queuedSameBankAlerts.size > 1) {
                                Text(
                                    text = stringResource(
                                        R.string.inbox_sync_dialog_pending_note,
                                        queuedSameBankAlerts.size,
                                        alert.appLabel
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (suspects.isNotEmpty()) {
                                Text(
                                    text = stringResource(R.string.inbox_sync_suspect_header),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                suspects.forEach { suspect ->
                                    val sTx = suspect.transaction
                                    val sTitle = sTx.note.ifBlank { localizedCategoryName(sTx.categoryName) }
                                    val sDate = formatShortDate(
                                        dateIso = sTx.dateIso,
                                        todayLabel = stringResource(R.string.date_today),
                                        yesterdayLabel = stringResource(R.string.date_yesterday),
                                        locale = locale
                                    )
                                    val sSignedAmt = if (sTx.type == "income") sTx.amount else -sTx.amount
                                    Surface(
                                        color = theme.recessedSurface,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = sTitle,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Medium,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    val meta = when (suspect.action) {
                                                        BalanceSyncHelper.SuspectAction.MOVE_TO_TARGET_WALLET ->
                                                            "${suspect.currentWalletName} · $sDate"
                                                        else -> sDate
                                                    }
                                                    Text(
                                                        text = meta,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = formatMoney(sSignedAmt, sTx.currency, showSign = true),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (sSignedAmt >= 0L) theme.incomeColor else theme.expenseColor
                                                )
                                            }
                                            when (suspect.action) {
                                                BalanceSyncHelper.SuspectAction.DELETE_OLD_ADJUSTMENT -> {
                                                    VeloTonalButton(
                                                        onClick = {
                                                            if (!syncSubmitted) {
                                                                syncSubmitted = true
                                                                onDeleteTransaction(sTx)
                                                                showSyncDialog = false
                                                                Toast.makeText(
                                                                    ctx,
                                                                    ctx.getString(R.string.toast_removed_old_adjustment),
                                                                    Toast.LENGTH_SHORT
                                                                ).show()
                                                            }
                                                        },
                                                        accent = true,
                                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                                    ) {
                                                        Text(
                                                            stringResource(R.string.inbox_sync_delete_old_adj),
                                                            style = MaterialTheme.typography.labelMedium
                                                        )
                                                    }
                                                }
                                                BalanceSyncHelper.SuspectAction.MOVE_TO_TARGET_WALLET -> {
                                                    VeloTonalButton(
                                                        onClick = {
                                                            if (!syncSubmitted) {
                                                                syncSubmitted = true
                                                                onMoveTransaction(sTx, targetWallet.id)
                                                                showSyncDialog = false
                                                                Toast.makeText(
                                                                    ctx,
                                                                    ctx.getString(R.string.toast_moved_tx_to_wallet, targetWallet.name),
                                                                    Toast.LENGTH_SHORT
                                                                ).show()
                                                            }
                                                        },
                                                        accent = true,
                                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                                    ) {
                                                        Text(
                                                            stringResource(R.string.inbox_sync_move_to, targetWallet.name),
                                                            style = MaterialTheme.typography.labelMedium
                                                        )
                                                    }
                                                }
                                                BalanceSyncHelper.SuspectAction.MOVE_OFF_WALLET_OR_DELETE -> {
                                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        items(otherSameCurrencyWallets, key = { "mv_${sTx.id}_${it.id}" }) { destW ->
                                                            VeloTonalButton(
                                                                onClick = {
                                                                    if (!syncSubmitted) {
                                                                        syncSubmitted = true
                                                                        onMoveTransaction(sTx, destW.id)
                                                                        showSyncDialog = false
                                                                        Toast.makeText(
                                                                            ctx,
                                                                            ctx.getString(R.string.toast_moved_tx_to_wallet, destW.name),
                                                                            Toast.LENGTH_SHORT
                                                                        ).show()
                                                                    }
                                                                },
                                                                accent = destW.type.equals("Cash", ignoreCase = true),
                                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                                            ) {
                                                                Text(
                                                                    stringResource(R.string.inbox_sync_move_to, destW.name),
                                                                    style = MaterialTheme.typography.labelMedium
                                                                )
                                                            }
                                                        }
                                                        item(key = "del_${sTx.id}") {
                                                            VeloTonalButton(
                                                                onClick = {
                                                                    if (!syncSubmitted) {
                                                                        syncSubmitted = true
                                                                        onDeleteTransaction(sTx)
                                                                        showSyncDialog = false
                                                                        Toast.makeText(
                                                                            ctx,
                                                                            ctx.getString(R.string.toast_deleted_duplicate_tx),
                                                                            Toast.LENGTH_SHORT
                                                                        ).show()
                                                                    }
                                                                },
                                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                                            ) {
                                                                Text(
                                                                    stringResource(R.string.action_delete),
                                                                    style = MaterialTheme.typography.labelMedium
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    text = stringResource(
                                        R.string.inbox_sync_dialog_no_suspect_hint,
                                        formatMoney(syncDiff, targetWallet.currency, showSign = true),
                                        targetWallet.name
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    confirmButton = {
                        val onConfirmAdj = {
                            if (!syncSubmitted) {
                                syncSubmitted = true
                                val targetPreApprove = reportedBalance - queuedBankDelta
                                onSyncWalletBalance(
                                    targetWallet,
                                    selectedWalletWithBal.balance,
                                    targetPreApprove
                                )
                                showSyncDialog = false
                                Toast.makeText(
                                    ctx,
                                    ctx.getString(
                                        R.string.toast_added_balance_adjustment,
                                        formatMoney(syncDiff, targetWallet.currency, showSign = true),
                                        targetWallet.name
                                    ),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                        if (suspects.isNotEmpty()) {
                            TextButton(onClick = onConfirmAdj) {
                                Text(
                                    stringResource(
                                        R.string.inbox_sync_add_adjustment,
                                        formatMoney(syncDiff, targetWallet.currency, showSign = true)
                                    )
                                )
                            }
                        } else {
                            Button(onClick = onConfirmAdj) {
                                Text(
                                    stringResource(
                                        R.string.inbox_sync_add_adjustment,
                                        formatMoney(syncDiff, targetWallet.currency, showSign = true)
                                    )
                                )
                            }
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showSyncDialog = false }) {
                            Text(stringResource(R.string.action_cancel))
                        }
                    }
                )
            }

            // Action Buttons: Quick Approve (or Approve Transfer) + Open in Quick Entry
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                val transferReady = !isTransferMode || (destWalletId != selectedWalletId)
                Button(
                    onClick = {
                        if (!approving && transferReady) {
                            approving = true
                            val finalNote = noteText.trim().ifBlank { initialCleanTitle }
                            if (isTransferMode) {
                                val fromId = if (alert.detectedType == "income") destWalletId else selectedWalletId
                                val toId = if (alert.detectedType == "income") selectedWalletId else destWalletId
                                onApproveAsTransfer(alert, fromId, toId, finalNote)
                            } else {
                                onApprove(alert, selectedCategory, selectedWalletId, finalNote)
                            }
                        }
                    },
                    enabled = !approving && transferReady,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        stringResource(
                            when {
                                approving -> R.string.inbox_saving
                                isTransferMode -> R.string.inbox_approve_transfer
                                else -> R.string.inbox_approve
                            }
                        )
                    )
                }
                OutlinedButton(
                    onClick = { onEdit(alert, selectedCategory, selectedWalletId) },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.action_edit))
                }
            }
        }
    }
}

private fun formatShortDate(
    dateIso: String,
    todayLabel: String,
    yesterdayLabel: String,
    locale: Locale
): String {
    val date = runCatching { LocalDate.parse(dateIso) }.getOrNull() ?: return dateIso
    val today = LocalDate.now()
    return when (date) {
        today -> todayLabel
        today.minusDays(1) -> yesterdayLabel
        else -> {
            val pat = if (locale.language.equals("vi", ignoreCase = true)) "d MMM" else "MMM d"
            date.format(DateTimeFormatter.ofPattern(pat, locale))
        }
    }
}

@Composable
private fun AlertModePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val theme = LocalVeloTheme.current
    Surface(
        modifier = Modifier
            .clip(CircleShape)
            .border(
                width = 0.5.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else theme.hairline,
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else theme.recessedSurface,
        shape = CircleShape
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
