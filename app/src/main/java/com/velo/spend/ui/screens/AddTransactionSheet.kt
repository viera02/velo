package com.velo.spend.ui.screens

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.velo.spend.R
import com.velo.spend.data.model.CategoryEntity
import com.velo.spend.data.model.PendingNotificationEntity
import com.velo.spend.data.model.TransactionEntity
import com.velo.spend.data.util.BankNotificationParser
import com.velo.spend.data.util.CurrencyRegistry
import com.velo.spend.data.util.localizedCategoryName
import com.velo.spend.ui.components.CalculatorNumpad
import com.velo.spend.ui.components.CategoryBadge
import com.velo.spend.ui.components.DismissibleTipBanner
import com.velo.spend.ui.components.GuideIconButton
import com.velo.spend.ui.components.VeloMoneyOutlinedField
import com.velo.spend.ui.components.VeloHairline
import com.velo.spend.ui.components.VeloSegmentedControl
import com.velo.spend.ui.components.evalSimpleMathToMinor
import com.velo.spend.ui.components.formatCompactMoney
import com.velo.spend.ui.components.formatMoney
import com.velo.spend.ui.components.formatNumberOnly
import com.velo.spend.ui.components.formatRawIntegerWithCommas
import com.velo.spend.ui.theme.LocalVeloTheme
import com.velo.spend.ui.viewmodel.VeloUiState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Zero-scroll 1-thumb quick entry sheet:
 * - Segmented control + Hero amount
 * - 1-row frequency-sorted Category strip (+ expandable All Categories picker)
 * - Compact inline Note + Account + Date + Receipt strip
 * - Tactile borderless calculator keypad with 000 VND key
 * - Sticky pinned Save CTA always visible without scrolling
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddTransactionSheet(
    state: VeloUiState,
    editing: TransactionEntity?,
    initialType: String = "expense",
    prefillAlert: PendingNotificationEntity? = null,
    prefillCategory: String? = null,
    prefillWalletId: Long? = null,
    onDismiss: () -> Unit,
    onSave: (TransactionEntity, Long) -> Unit,
    onDelete: (TransactionEntity) -> Unit,
    onDuplicate: (TransactionEntity) -> Unit,
    onAddCategory: (CategoryEntity) -> Unit,
    onOpenGuide: () -> Unit = {},
    onDismissTip: () -> Unit = {}
) {
    val theme = LocalVeloTheme.current
    val ctx = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var type by remember(editing, initialType, prefillAlert) {
        mutableStateOf(editing?.type ?: prefillAlert?.detectedType ?: initialType)
    }
    var selectedCategory by remember(editing, initialType, prefillAlert, prefillCategory) {
        mutableStateOf(
            editing?.categoryName ?: prefillCategory ?: prefillAlert?.suggestedCategory ?: when (initialType) {
                "income" -> "Salary"
                "transfer" -> "Transfer"
                else -> "Food & Beverage"
            }
        )
    }
    var categoryManuallyPicked by remember(editing, prefillAlert, prefillCategory) {
        mutableStateOf(editing != null || prefillCategory != null)
    }
    val smartDefaultWalletId = remember(state.wallets, state.settings.lastWalletId) {
        val last = state.wallets.firstOrNull { it.wallet.id == state.settings.lastWalletId }
        when {
            last != null && last.wallet.role == "spending" -> last.wallet.id
            else -> state.wallets.firstOrNull { it.wallet.role == "spending" }?.wallet?.id
                ?: last?.wallet?.id
                ?: state.wallets.firstOrNull()?.wallet?.id
                ?: 1L
        }
    }
    var walletId by remember(editing, prefillWalletId) {
        mutableStateOf(editing?.walletId ?: prefillWalletId ?: smartDefaultWalletId)
    }
    val initialWalletCurrency = remember(editing, prefillWalletId, state.walletsById, state.settings.defaultCurrency) {
        editing?.currency
            ?: state.walletsById[prefillWalletId ?: smartDefaultWalletId]?.currency
            ?: state.settings.defaultCurrency
    }
    var expr by remember(editing, prefillAlert) {
        val initialExpr = when {
            editing != null -> CurrencyRegistry.formatMinorForInput(editing.amount, editing.currency)
            prefillAlert != null -> {
                val targetWallet = state.walletsById[prefillWalletId ?: smartDefaultWalletId]
                val alertCurrency = BankNotificationParser.detectCurrencyInText(prefillAlert.rawText, initialWalletCurrency)
                val converted = CurrencyRegistry.convertMinor(
                    amountMinor = prefillAlert.detectedAmount,
                    fromCurrency = alertCurrency,
                    fromRateToVnd = CurrencyRegistry.defaultRateToVnd(alertCurrency),
                    toCurrency = initialWalletCurrency,
                    toRateToVnd = targetWallet?.exchangeRateToVnd ?: CurrencyRegistry.defaultRateToVnd(initialWalletCurrency)
                )
                CurrencyRegistry.formatMinorForInput(converted, initialWalletCurrency)
            }
            else -> ""
        }
        mutableStateOf(initialExpr)
    }
    var toWalletId by remember(editing, walletId) {
        val candidate = editing?.toWalletId?.takeIf { it != walletId }
            ?: state.wallets.firstOrNull { it.wallet.id != walletId }?.wallet?.id
            ?: smartDefaultWalletId
        mutableStateOf(candidate)
    }
    var transferFeeText by remember(editing) { mutableStateOf("") }
    var dateIso by remember(editing, prefillAlert) {
        val initial = editing?.dateIso
            ?: prefillAlert?.timestampMillis?.let {
                Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate().toString()
            }
            ?: LocalDate.now().toString()
        mutableStateOf(initial)
    }
    var note by remember(editing, prefillAlert) {
        mutableStateOf(
            editing?.note
                ?: prefillAlert?.rawTitle?.takeIf { it.isNotBlank() && !it.contains("Biến động", ignoreCase = true) }
                ?: ""
        )
    }
    var tags by remember(editing) { mutableStateOf(editing?.tags ?: "") }
    var receiptUri by remember(editing) { mutableStateOf(editing?.receiptUri) }

    var showAllCategories by remember { mutableStateOf(false) }
    var showMoreOptions by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showNewCatDialog by remember { mutableStateOf(false) }
    var showReceiptPreview by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var submitted by remember(editing, prefillAlert) { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            receiptUri = uri.toString()
        }
    }

    fun autoMatchCategoryForNote(text: String) {
        if (categoryManuallyPicked || type == "transfer") return
        val low = text.trim().lowercase()
        if (low.length < 2) return
        // 1. Check the user's own learned merchant history first
        val learned = state.merchantMemory.suggest(text, type)
        if (learned != null && state.categoriesByName.containsKey(learned.categoryName)) {
            selectedCategory = learned.categoryName
            return
        }
        // 2. Fallback to static keyword hints for brand-new merchants
        val guess = when {
            type == "income" && listOf("salary", "lương", "pay").any { low.contains(it) } -> "Salary"
            type == "income" -> return
            listOf("lunch", "dinner", "breakfast", "coffee", "cafe", "milk tea", "milktea", "kfc", "burger", "bingsu", "snack", "food", "phở", "bún", "cơm", "gs25", "highlands").any { low.contains(it) } -> "Food & Beverage"
            listOf("gasoline", "gas", "xăng", "grab", "be ", "xanh sm", "parking", "bus", "taxi").any { low.contains(it) } -> "Transportation"
            listOf("spotify", "google ai", "gg ai", "netflix", "youtube", "icloud", "chatgpt").any { low.contains(it) } -> "Subscriptions"
            listOf("haircut", "hair wash", "skincare", "barber", "salon").any { low.contains(it) } -> "Personal Care"
            listOf("rent", "tiền nhà").any { low.contains(it) } -> "Rentals"
            listOf("internet", "wifi", "fpt").any { low.contains(it) } -> "Internet Bill"
            listOf("laundry", "electric", "water", "điện", "nước").any { low.contains(it) } -> "Bills & Utilities"
            listOf("shopee", "lazada", "uniqlo", "clothes", "shampoo", "charger", "phone case").any { low.contains(it) } -> "Shopping"
            listOf("bida", "karaoke", "cinema", "steam", "net", "movie").any { low.contains(it) } -> "Entertainment"
            listOf("withdrawal", "atm fee", "phí rút").any { low.contains(it) } -> "Withdrawal fee"
            listOf("family", "home", "ba mẹ", "mẹ").any { low.contains(it) } -> "Family"
            listOf("gift", "grad", "birthday", "quà").any { low.contains(it) } -> "Gifts & Donations"
            else -> null
        }
        if (guess != null && state.categoriesByName.containsKey(guess)) {
            selectedCategory = guess
        }
    }

    val categoriesForType = if (type == "income") state.incomeCategoriesByFreq else state.expenseCategoriesByFreq
    val currentWallet = state.wallets.firstOrNull { it.wallet.id == walletId }?.wallet
    val currentWalletName = currentWallet?.name ?: stringResource(R.string.wallet_type_cash)
    val currentWalletCurrency = currentWallet?.currency ?: state.settings.defaultCurrency
    val currentCurrencySpec = CurrencyRegistry.get(currentWalletCurrency)
    val allowDecimal = currentCurrencySpec.decimals > 0
    val amountVal = evalSimpleMathToMinor(expr, decimals = currentCurrencySpec.decimals)
    val hasMathOps = expr.any { it in listOf('+', '-', '×', '÷') }
    val heroNumberText = remember(expr, amountVal, allowDecimal, hasMathOps, currentWalletCurrency) {
        when {
            expr.isEmpty() -> formatNumberOnly(0L, currency = currentWalletCurrency)
            allowDecimal && !hasMathOps && expr.contains('.') -> formatRawIntegerWithCommas(expr)
            else -> formatNumberOnly(amountVal, currency = currentWalletCurrency)
        }
    }
    val transferValid = type != "transfer" || (state.wallets.size > 1 && toWalletId != walletId)
    val feeVal = if (type == "transfer" && editing == null) {
        CurrencyRegistry.parseInputToMinor(transferFeeText, currentWalletCurrency) ?: 0L
    } else 0L

    val outerScrollState = rememberScrollState()
    val blockSheetDragConnection = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset = Offset(0f, available.y)

            override suspend fun onPostFling(
                consumed: Velocity,
                available: Velocity
            ): Velocity = Velocity(0f, available.y)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 8.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(outerScrollState, enabled = !showAllCategories),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
            // Compact Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(if (editing == null) R.string.entry_title_new else R.string.entry_title_edit),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.width(4.dp))
                    GuideIconButton(onClick = onOpenGuide)
                }
                if (editing != null) {
                    Row {
                        IconButton(onClick = { onDuplicate(editing) }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.cd_duplicate_today), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
                        }
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_delete), tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(21.dp))
                        }
                    }
                }
            }

            if (editing == null && "entry" !in state.settings.dismissedTips) {
                DismissibleTipBanner(
                    text = stringResource(R.string.tip_entry_banner),
                    onOpenGuide = onOpenGuide,
                    onDismiss = onDismissTip
                )
            }

            // Gliding Segmented Control
            VeloSegmentedControl(
                options = listOf(
                    "expense" to stringResource(R.string.type_expense),
                    "income" to stringResource(R.string.type_income),
                    "transfer" to stringResource(R.string.type_transfer)
                ),
                selectedKey = type,
                onSelect = { key ->
                    type = key
                    if (key == "income" && state.incomeCategoriesByFreq.none { it.name == selectedCategory }) {
                        selectedCategory = state.incomeCategoriesByFreq.firstOrNull()?.name ?: "Salary"
                    } else if (key == "expense" && state.expenseCategoriesByFreq.none { it.name == selectedCategory }) {
                        selectedCategory = state.expenseCategoriesByFreq.firstOrNull()?.name ?: "Food & Beverage"
                    } else if (key == "transfer") {
                        selectedCategory = "Transfer"
                        showAllCategories = false
                    }
                }
            )

            // Hero Centered Amount Display
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (hasMathOps) {
                    Text(
                        text = expr,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    val baseAmtColor = when (type) {
                        "income" -> theme.incomeColor
                        "transfer" -> theme.transferColor
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    if (!currentCurrencySpec.symbolAfter) {
                        Text(
                            text = currentCurrencySpec.symbol,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (amountVal == 0L) 0.35f else 0.72f),
                            modifier = Modifier.padding(bottom = 7.dp, end = 4.dp)
                        )
                    }
                    Text(
                        text = heroNumberText,
                        fontSize = 44.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-1.0).sp,
                        color = if (amountVal == 0L) baseAmtColor.copy(alpha = 0.38f) else baseAmtColor
                    )
                    if (currentCurrencySpec.symbolAfter) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = currentCurrencySpec.symbol,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (amountVal == 0L) 0.35f else 0.72f),
                            modifier = Modifier.padding(bottom = 7.dp)
                        )
                    }
                }
            }

            // 1-Row Frequency-Sorted Category Strip with Right-Edge Fade Scrim + Pinned 1-Tap "All"
            if (type != "transfer") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            items(categoriesForType.take(8), key = { it.id }) { cat ->
                                val selected = selectedCategory == cat.name
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.primaryContainer
                                            else theme.recessedSurface
                                        )
                                        .then(
                                            if (selected) Modifier.border(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), CircleShape)
                                            else Modifier
                                        )
                                        .clickable {
                                            selectedCategory = cat.name
                                            categoryManuallyPicked = true
                                        }
                                        .padding(start = 6.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CategoryBadge(iconKey = cat.iconKey, colorHex = cat.colorHex, size = 24.dp)
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = localizedCategoryName(cat.name),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            item(key = "cat_end_pad") { Spacer(Modifier.width(20.dp)) }
                        }
                        // Wide smooth right-edge fade scrim so clipped pills dissolve completely into "All"
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .width(42.dp)
                                .height(38.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        0.0f to Color.Transparent,
                                        0.68f to MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                        1.0f to MaterialTheme.colorScheme.surface
                                    )
                                )
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { showAllCategories = !showAllCategories },
                        color = theme.elevatedSurface,
                        shape = CircleShape
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(stringResource(R.string.action_all), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Icon(
                                if (showAllCategories) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                if (showAllCategories) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .nestedScroll(blockSheetDragConnection)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.background)
                            .border(0.5.dp, theme.hairline, RoundedCornerShape(16.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.entry_all_categories),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .border(0.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                        .clickable { showNewCatDialog = true },
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                    shape = CircleShape
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(3.dp))
                                        Text(stringResource(R.string.action_new), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                Surface(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { showAllCategories = false },
                                    color = theme.elevatedSurface,
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = stringResource(R.string.action_done),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(310.dp)
                                .nestedScroll(blockSheetDragConnection),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(categoriesForType, key = { it.id }) { cat ->
                                val selected = selectedCategory == cat.name
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                                        .border(
                                            width = if (selected) 1.dp else 0.5.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else theme.hairline,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable {
                                            selectedCategory = cat.name
                                            categoryManuallyPicked = true
                                            showAllCategories = false
                                        }
                                        .padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CategoryBadge(iconKey = cat.iconKey, colorHex = cat.colorHex, size = 24.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = localizedCategoryName(cat.name),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Inline Borderless Recessed Note + Metadata Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(theme.recessedSurface)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.EditNote, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (note.isEmpty()) {
                        Text(stringResource(R.string.entry_add_note_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f))
                    }
                    BasicTextField(
                        value = note,
                        onValueChange = {
                            note = it
                            autoMatchCategoryForNote(it)
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { showMoreOptions = !showMoreOptions },
                    color = theme.elevatedSurface,
                    shape = CircleShape
                ) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 152.dp)
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when (dateIso) {
                                LocalDate.now().toString() -> stringResource(R.string.date_today)
                                LocalDate.now().minusDays(1).toString() -> stringResource(R.string.date_yest_short)
                                else -> dateIso.takeLast(5)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1
                        )
                        Text(
                            text = " · $currentWalletName",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Expandable Details Drawer (Account, Date, Tags, Receipt)
            AnimatedVisibility(visible = showMoreOptions || type == "transfer") {
                val reserveRoleLabel = stringResource(R.string.wallet_role_reserve)
                val savingsRoleLabel = stringResource(R.string.wallet_role_savings)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.background)
                        .border(0.5.dp, theme.hairline, RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(state.wallets) { wb ->
                                val active = walletId == wb.wallet.id
                                val roleSuffix = when (wb.wallet.role) {
                                    "reserve" -> " · $reserveRoleLabel"
                                    "savings" -> " · $savingsRoleLabel"
                                    else -> ""
                                }
                                Surface(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .border(0.5.dp, if (active) MaterialTheme.colorScheme.primary else theme.hairline, CircleShape)
                                        .clickable { walletId = wb.wallet.id },
                                    color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                                ) {
                                    Text(
                                        "${wb.wallet.name}$roleSuffix",
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                    if (type == "transfer" && state.wallets.size > 1) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(stringResource(R.string.entry_to_label), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(state.wallets.filter { it.wallet.id != walletId }) { wb ->
                                    val active = toWalletId == wb.wallet.id
                                    val roleSuffix = when (wb.wallet.role) {
                                        "reserve" -> " · $reserveRoleLabel"
                                        "savings" -> " · $savingsRoleLabel"
                                        else -> ""
                                    }
                                    Surface(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .border(0.5.dp, if (active) MaterialTheme.colorScheme.primary else theme.hairline, CircleShape)
                                            .clickable { toWalletId = wb.wallet.id },
                                        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                                    ) {
                                        Text(
                                            "${wb.wallet.name}$roleSuffix",
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                        if (editing == null) {
                            VeloMoneyOutlinedField(
                                value = transferFeeText,
                                onValueChange = { transferFeeText = it },
                                label = stringResource(R.string.entry_transfer_fee_label, currentWalletCurrency),
                                currency = currentWalletCurrency,
                                maxDigits = 10,
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    } else if (type == "transfer") {
                        Text(
                            stringResource(R.string.entry_need_second_account),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CalendarToday, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        listOf(
                            LocalDate.now().toString() to stringResource(R.string.date_today),
                            LocalDate.now().minusDays(1).toString() to stringResource(R.string.date_yest_short)
                        ).forEach { (iso, lbl) ->
                            val active = dateIso == iso
                            Surface(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .border(0.5.dp, if (active) MaterialTheme.colorScheme.primary else theme.hairline, CircleShape)
                                    .clickable { dateIso = iso },
                                color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                            ) {
                                Text(lbl, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                            }
                        }
                        val isCustomDate = dateIso != LocalDate.now().toString() && dateIso != LocalDate.now().minusDays(1).toString()
                        Surface(
                            modifier = Modifier
                                .clip(CircleShape)
                                .border(0.5.dp, if (isCustomDate) MaterialTheme.colorScheme.primary else theme.hairline, CircleShape)
                                .clickable { showDatePicker = true },
                            color = if (isCustomDate) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                        ) {
                            Text(
                                text = if (isCustomDate) dateIso else stringResource(R.string.entry_pick_date),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isCustomDate) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Surface(
                            modifier = Modifier
                                .clip(CircleShape)
                                .border(0.5.dp, theme.hairline, CircleShape)
                                .clickable {
                                    if (receiptUri != null) showReceiptPreview = true
                                    else photoPicker.launch(arrayOf("image/*"))
                                },
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(if (receiptUri != null) R.string.entry_photo_attached else R.string.entry_receipt), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = tags,
                        onValueChange = { tags = it },
                        label = { Text(stringResource(R.string.entry_tags_label)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (!showAllCategories) {
            // 1-Tap Frequent Habit Templates (only when starting a fresh expense!)
            if (editing == null && prefillAlert == null && type == "expense" && expr.isEmpty() && note.isEmpty() && state.quickTemplates.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(state.quickTemplates, key = { "${it.note}_${it.categoryName}" }) { tpl ->
                        val tplCur = state.walletsById[tpl.walletId]?.currency ?: state.settings.defaultCurrency
                        Surface(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    note = tpl.note
                                    selectedCategory = tpl.categoryName
                                    categoryManuallyPicked = true
                                    expr = CurrencyRegistry.formatMinorForInput(tpl.amount, tplCur)
                                    if (state.walletsById.containsKey(tpl.walletId)) {
                                        walletId = tpl.walletId
                                    }
                                },
                            color = theme.elevatedSurface,
                            shape = CircleShape
                        ) {
                            Text(
                                text = "${tpl.note} · ${formatCompactMoney(tpl.amount, tplCur)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f),
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            // Borderless Recessed Quick Amount Presets (Currency-Aware)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val presets = currentCurrencySpec.quickPresetsMinor
                items(presets) { (valAmt, lbl) ->
                    val active = amountVal == valAmt
                    Surface(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { expr = CurrencyRegistry.formatMinorForInput(valAmt, currentWalletCurrency) },
                        color = if (active) MaterialTheme.colorScheme.primaryContainer else theme.recessedSurface,
                        shape = CircleShape
                    ) {
                        Text(
                            text = lbl,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Tactile Minimalist Calculator Keypad
            CalculatorNumpad(
                expression = expr,
                onExpressionChange = { expr = it },
                allowDecimal = allowDecimal
            )
            }
            }

            // Sticky Primary Save CTA (Always pinned cleanly at bottom!)
            Button(
                onClick = {
                    if (amountVal > 0L && transferValid && !submitted) {
                        submitted = true
                        val validDate = runCatching { LocalDate.parse(dateIso).toString() }
                            .getOrDefault(LocalDate.now().toString())
                        onSave(
                            TransactionEntity(
                                id = editing?.id ?: 0L,
                                type = type,
                                amount = amountVal,
                                currency = currentWalletCurrency,
                                categoryName = if (type == "transfer") "Transfer" else selectedCategory,
                                walletId = walletId,
                                toWalletId = if (type == "transfer") toWalletId else null,
                                dateIso = validDate,
                                monthIso = validDate.take(7),
                                timestampMillis = editing?.timestampMillis ?: System.currentTimeMillis(),
                                note = note.trim(),
                                tags = tags.trim(),
                                receiptUri = receiptUri,
                                source = editing?.source ?: if (prefillAlert != null) "notification" else "manual"
                            ),
                            feeVal
                        )
                    }
                },
                enabled = amountVal > 0L && transferValid && !submitted,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    disabledContainerColor = theme.elevatedSurface,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.52f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                val formattedAmt = formatMoney(amountVal, currentWalletCurrency)
                val ctaLabel = when {
                    editing != null -> stringResource(R.string.entry_cta_update, formattedAmt)
                    type == "transfer" && feeVal > 0L -> stringResource(
                        R.string.entry_cta_transfer_fee,
                        formattedAmt,
                        formatCompactMoney(feeVal, currentWalletCurrency)
                    )
                    else -> stringResource(R.string.entry_cta_save, formattedAmt)
                }
                Text(
                    text = ctaLabel,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(8.dp))
        }
    }

    if (showReceiptPreview && receiptUri != null) {
        val bmp = remember(receiptUri) {
            runCatching {
                ctx.contentResolver.openInputStream(Uri.parse(receiptUri!!))?.use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            }.getOrNull()
        }
        AlertDialog(
            onDismissRequest = { showReceiptPreview = false },
            title = { Text(stringResource(R.string.entry_receipt_dialog_title)) },
            text = {
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = stringResource(R.string.cd_receipt_photo),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                } else {
                    Text(
                        stringResource(R.string.entry_receipt_unavailable),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    showReceiptPreview = false
                    photoPicker.launch(arrayOf("image/*"))
                }) { Text(stringResource(R.string.action_replace)) }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        receiptUri = null
                        showReceiptPreview = false
                    }) { Text(stringResource(R.string.action_remove), color = MaterialTheme.colorScheme.error) }
                    TextButton(onClick = { showReceiptPreview = false }) { Text(stringResource(R.string.action_close)) }
                }
            }
        )
    }

    if (showDeleteConfirm && editing != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.entry_delete_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.entry_delete_body,
                        localizedCategoryName(editing.categoryName),
                        formatMoney(editing.amount, editing.currency)
                    )
                )
            },
            confirmButton = {
                Button(onClick = {
                    showDeleteConfirm = false
                    onDelete(editing)
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    if (showDatePicker) {
        val initialMillis = runCatching {
            LocalDate.parse(dateIso).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }.getOrDefault(System.currentTimeMillis())
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        dateIso = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString()
                    }
                    showDatePicker = false
                }) { Text(stringResource(R.string.action_select)) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showNewCatDialog) {
        var catName by remember { mutableStateOf("") }
        var pickedIcon by remember { mutableStateOf("receipt_long") }
        var pickedColor by remember { mutableStateOf(0xFF38BDF8L) }
        val iconChoices = listOf(
            "receipt_long", "payments", "restaurant", "shopping_bag",
            "bolt", "directions_car", "sports_esports", "subscriptions",
            "fitness_center", "flight", "card_giftcard", "build"
        )
        val colorChoices = listOf(
            0xFF38BDF8L, 0xFF10B981L, 0xFFF97316L, 0xFFEC4899L,
            0xFF8B5CF6L, 0xFFEAB308L, 0xFFFB7185L, 0xFFE2C285L
        )
        AlertDialog(
            onDismissRequest = { showNewCatDialog = false },
            title = { Text(stringResource(R.string.cat_dialog_new)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = catName,
                        onValueChange = { catName = it },
                        label = { Text(stringResource(R.string.cat_label_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        iconChoices.forEach { key ->
                            val active = pickedIcon == key
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(
                                        if (active) 1.5.dp else 0.5.dp,
                                        if (active) MaterialTheme.colorScheme.primary else theme.hairline,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { pickedIcon = key }
                                    .padding(4.dp)
                            ) {
                                CategoryBadge(iconKey = key, colorHex = pickedColor, size = 32.dp)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        colorChoices.forEach { hex ->
                            val active = pickedColor == hex
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(
                                        if (active) 2.5.dp else 0.dp,
                                        MaterialTheme.colorScheme.onSurface,
                                        CircleShape
                                    )
                                    .clickable { pickedColor = hex }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (catName.isNotBlank()) {
                        onAddCategory(
                            CategoryEntity(
                                name = catName.trim(),
                                type = if (type == "income") "income" else "expense",
                                iconKey = pickedIcon,
                                colorHex = pickedColor
                            )
                        )
                        selectedCategory = catName.trim()
                        showNewCatDialog = false
                        showAllCategories = false
                    }
                }) { Text(stringResource(R.string.action_create)) }
            },
            dismissButton = { TextButton(onClick = { showNewCatDialog = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
}
