package com.velo.spend.ui.screens

import android.widget.Toast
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import com.velo.spend.data.model.PendingNotificationEntity
import com.velo.spend.data.util.localizedCategoryName
import com.velo.spend.service.BankNotificationListener
import com.velo.spend.ui.components.VeloCard
import com.velo.spend.ui.components.VeloTonalButton
import com.velo.spend.ui.components.formatMoney
import com.velo.spend.ui.theme.LocalVeloTheme
import com.velo.spend.ui.viewmodel.VeloUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PendingAlertsSheet(
    state: VeloUiState,
    matchWalletId: (String) -> Long,
    onDismiss: () -> Unit,
    onApprove: (PendingNotificationEntity, String, Long, String) -> Unit,
    onEditInQuickEntry: (PendingNotificationEntity, String, Long) -> Unit,
    onDismissItem: (PendingNotificationEntity) -> Unit,
    onDismissAll: () -> Unit
) {
    val ctx = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showClearAllConfirm by remember { mutableStateOf(false) }
    val listenerConnected by BankNotificationListener.isConnected.collectAsStateWithLifecycle()
    val notifAccessGranted = remember(ctx) { BankNotificationListener.isAccessGranted(ctx) }

    LaunchedEffect(Unit) {
        if (notifAccessGranted) {
            BankNotificationListener.ensureConnectedOrRecover(ctx)
        }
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
                Column {
                    Text(stringResource(R.string.inbox_title), style = MaterialTheme.typography.titleLarge)
                    Text(
                        stringResource(R.string.inbox_count, state.pendingNotifications.size),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (state.pendingNotifications.isNotEmpty()) {
                    TextButton(onClick = { showClearAllConfirm = true }) {
                        Text(stringResource(R.string.inbox_clear_all))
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
                    items(state.pendingNotifications, key = { it.id }) { alert ->
                        PendingAlertReviewCard(
                            alert = alert,
                            state = state,
                            initialWalletId = remember(alert.id, state.wallets) { matchWalletId(alert.appLabel) },
                            onApprove = onApprove,
                            onEdit = onEditInQuickEntry,
                            onDismiss = { onDismissItem(alert) }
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
                    onDismissAll()
                }) { Text(stringResource(R.string.inbox_clear_all)) }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllConfirm = false }) { Text(stringResource(R.string.action_cancel)) }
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
    onEdit: (PendingNotificationEntity, String, Long) -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalVeloTheme.current
    var selectedWalletId by remember(alert.id, initialWalletId) { mutableStateOf(initialWalletId) }
    var selectedCategory by remember(alert.id, alert.suggestedCategory) { mutableStateOf(alert.suggestedCategory) }
    var showRawText by remember(alert.id) { mutableStateOf(false) }
    var approving by remember(alert.id) { mutableStateOf(false) }

    val cats = if (alert.detectedType == "income") state.incomeCategoriesByFreq else state.expenseCategoriesByFreq
    val displayCats = remember(cats, selectedCategory) {
        val top = cats.take(8)
        if (top.any { it.name == selectedCategory }) top
        else {
            val matched = cats.firstOrNull { it.name == selectedCategory }
            if (matched != null) listOf(matched) + top.take(7) else top
        }
    }
    val cleanTitle = alert.rawTitle.takeIf { it.isNotBlank() && !it.contains("Biến động", ignoreCase = true) }
        ?: alert.appLabel

    VeloCard(cornerRadius = 18.dp) {
        Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = cleanTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = alert.appLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val alertCurrency = state.walletsById[selectedWalletId]?.currency ?: state.settings.defaultCurrency
                Text(
                    text = formatMoney(
                        if (alert.detectedType == "income") alert.detectedAmount else -alert.detectedAmount,
                        alertCurrency,
                        showSign = alert.detectedType == "income"
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (alert.detectedType == "income") theme.incomeColor else theme.expenseColor
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_dismiss), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
            }

            Text(
                text = alert.rawText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (showRawText) 6 else 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable { showRawText = !showRawText }
            )

            // Account Picker Strip (Auto-matched!)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(state.wallets, key = { it.wallet.id }) { wb ->
                    val active = wb.wallet.id == selectedWalletId
                    Surface(
                        modifier = Modifier
                            .clip(CircleShape)
                            .border(0.5.dp, if (active) MaterialTheme.colorScheme.primary else theme.hairline, CircleShape)
                            .clickable { selectedWalletId = wb.wallet.id },
                        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.background,
                        shape = CircleShape
                    ) {
                        Text(
                            text = wb.wallet.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Category Picker Strip (Top frequent categories, always including suggested!)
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

            // Action Buttons: Quick Approve or Open in Quick Entry
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        if (!approving) {
                            approving = true
                            onApprove(alert, selectedCategory, selectedWalletId, cleanTitle)
                        }
                    },
                    enabled = !approving,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(if (approving) R.string.inbox_saving else R.string.inbox_approve))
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
