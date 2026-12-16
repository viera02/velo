package com.velo.spend.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.velo.spend.data.model.CategoryEntity
import com.velo.spend.data.model.PendingNotificationEntity
import com.velo.spend.data.repo.VeloRepository
import com.velo.spend.data.util.AppIconManager
import com.velo.spend.data.util.PaydayCycle
import com.velo.spend.service.VeloReminderManager
import com.velo.spend.ui.components.CategoryBadge
import com.velo.spend.ui.components.SectionHeader
import com.velo.spend.ui.components.VeloBrandMark
import com.velo.spend.ui.components.VeloCard
import com.velo.spend.ui.components.VeloHairline
import com.velo.spend.ui.components.VeloSegmentedControl
import com.velo.spend.ui.components.VeloTonalButton
import com.velo.spend.ui.components.formatMoney
import com.velo.spend.ui.theme.LocalVeloTheme
import com.velo.spend.ui.theme.VeloThemes
import com.velo.spend.ui.viewmodel.VeloUiState
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: VeloUiState,
    repo: VeloRepository,
    matchWalletId: (String) -> Long,
    onBack: () -> Unit,
    onSelectTheme: (String) -> Unit,
    onSelectAppIcon: (String) -> Unit = {},
    onSetPin: (String) -> Unit,
    onSetBiometric: (Boolean) -> Unit,
    onSetAutoApprove: (Boolean) -> Unit,
    onSetPaydayCycle: (Boolean, Int, Boolean) -> Unit = { _, _, _ -> },
    onSetRemindersEnabled: (Boolean) -> Unit = {},
    onSimulateNotif: () -> Unit,
    onApproveNotif: (PendingNotificationEntity, String, Long, String) -> Unit,
    onEditNotifInQuickEntry: (PendingNotificationEntity, String, Long) -> Unit,
    onDismissNotif: (PendingNotificationEntity) -> Unit,
    onDismissAllNotifs: () -> Unit,
    onSaveCategory: (CategoryEntity, String?) -> Unit = { _, _ -> },
    onDeleteCategory: (CategoryEntity) -> Unit = {}
) {
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val theme = LocalVeloTheme.current
    val defaultWalletId = state.wallets.firstOrNull()?.wallet?.id ?: 1L
    fun checkNotifAccess(): Boolean {
        val enabled = Settings.Secure.getString(ctx.contentResolver, "enabled_notification_listeners").orEmpty()
        return enabled.contains(ctx.packageName)
    }
    var notifAccessGranted by remember { mutableStateOf(checkNotifAccess()) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notifAccessGranted = checkNotifAccess()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val canUseBiometrics = remember(ctx) {
        val authenticators = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        }
        BiometricManager.from(ctx).canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
    }

    var showPinDialog by remember { mutableStateOf(false) }
    var showClearAlertsConfirm by remember { mutableStateOf(false) }
    var showCategoryManager by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var creatingNewCategory by remember { mutableStateOf(false) }
    var pendingRestoreRawJson by remember { mutableStateOf<String?>(null) }

    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            onSetRemindersEnabled(true)
            Toast.makeText(ctx, "Bill & maturity reminders enabled", Toast.LENGTH_SHORT).show()
        } else {
            onSetRemindersEnabled(false)
            Toast.makeText(ctx, "Allow notifications to receive bill reminders", Toast.LENGTH_SHORT).show()
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = repo.exportToJson()
                    ctx.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                }.onSuccess {
                    Toast.makeText(ctx, "Saved full Velo snapshot!", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(ctx, "Backup failed: ${it.localizedMessage ?: "error"}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val csv = repo.exportToCsv()
                    ctx.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray(Charsets.UTF_8)) }
                }.onSuccess {
                    Toast.makeText(ctx, "Exported CSV!", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(ctx, "Export failed: ${it.localizedMessage ?: "error"}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val raw = ctx.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: error("Unable to read file")
                    if (repo.isFullSnapshotJson(raw)) {
                        pendingRestoreRawJson = raw
                        null
                    } else {
                        repo.importFromMoneyLoverJson(raw, defaultWalletId, replaceExisting = false)
                    }
                }.onSuccess { count ->
                    if (count != null) {
                        Toast.makeText(ctx, "Imported $count new transaction(s)!", Toast.LENGTH_SHORT).show()
                    }
                }.onFailure {
                    Toast.makeText(ctx, "Invalid JSON backup file", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 72.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Spacer(Modifier.width(4.dp))
                Text("Preferences", style = MaterialTheme.typography.headlineMedium)
            }
        }

        // Luxury 6-Theme Picker
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader("Appearance · 6 Themes")
                VeloCard {
                    VeloThemes.forEachIndexed { idx, spec ->
                        val selected = state.settings.themeKey == spec.key
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectTheme(spec.key) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Dual-tone architectural swatch (surface + background + accent jewel dot)
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(if (!spec.isDark && !selected) spec.scheme.background.copy(alpha = 0.85f) else spec.scheme.background)
                                    .border(
                                        if (selected) 1.75.dp else 0.75.dp,
                                        if (selected) spec.scheme.primary else if (!spec.isDark) androidx.compose.ui.graphics.Color(0xFFC8C2B8) else theme.hairline,
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(spec.scheme.surface),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(spec.scheme.primary)
                                    )
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(spec.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text(spec.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (selected) {
                                Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            }
                        }
                        if (idx < VeloThemes.lastIndex) {
                            VeloHairline(insetStart = 58.dp)
                        }
                    }
                }
            }
        }

        // Dynamic Home Screen App Icon Picker
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader("App Icon")
                VeloCard {
                    Column(
                        modifier = Modifier.padding(vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(AppIconManager.options, key = { it.key }) { opt ->
                                val selected = state.settings.appIconKey == opt.key
                                Column(
                                    modifier = Modifier
                                        .width(76.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable {
                                            if (!selected) {
                                                onSelectAppIcon(opt.key)
                                                Toast.makeText(
                                                    ctx,
                                                    "App icon switched to ${opt.label}",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                        .padding(vertical = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(62.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(if (selected) theme.elevatedSurface else Color.Transparent)
                                            .border(
                                                width = if (selected) 1.5.dp else 0.75.dp,
                                                color = if (selected) MaterialTheme.colorScheme.primary else theme.hairline,
                                                shape = RoundedCornerShape(18.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        VeloBrandMark(size = 48.dp, iconKey = opt.key)
                                    }
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = opt.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(4.dp)
                                                .clip(CircleShape)
                                                .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            text = "Changes your Home screen & app drawer icon. Your launcher may take a second to refresh.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }

        // Bank & E-Wallet Notification Auto-Capture
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader("Bank & E-Wallet Auto-Capture")
                VeloCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Listener Status", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            Surface(
                                color = (if (notifAccessGranted) theme.incomeColor else theme.expenseColor).copy(alpha = 0.14f),
                                shape = CircleShape
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = if (notifAccessGranted) "Connected" else "Not enabled",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (notifAccessGranted) theme.incomeColor else theme.expenseColor
                                    )
                                    if (notifAccessGranted) {
                                        Icon(
                                            Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = theme.incomeColor,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            "Smartly filters out bank promos, merges duplicate QR + balance alerts, and auto-matches VCB / MB / MoMo accounts.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Auto-approve alerts", style = MaterialTheme.typography.bodyLarge)
                            Switch(
                                checked = state.settings.autoApproveNotifications,
                                onCheckedChange = onSetAutoApprove,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                                    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    uncheckedTrackColor = theme.elevatedSurface,
                                    uncheckedBorderColor = androidx.compose.ui.graphics.Color.Transparent
                                )
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (notifAccessGranted) {
                                VeloTonalButton(
                                    onClick = { runCatching { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) } }
                                ) { Text("Manage", style = MaterialTheme.typography.labelMedium) }
                            } else {
                                VeloTonalButton(
                                    onClick = { runCatching { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) } },
                                    accent = true
                                ) { Text("Grant Access", style = MaterialTheme.typography.labelMedium) }
                            }
                            VeloTonalButton(onClick = onSimulateNotif) {
                                Text("Test Alert", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }

        // Pending Captured Notifications Inbox
        if (state.pendingNotifications.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Pending Alerts (${state.pendingNotifications.size})",
                    actionLabel = "Clear all",
                    onAction = { showClearAlertsConfirm = true }
                )
            }
            items(state.pendingNotifications, key = { it.id }) { alert ->
                PendingAlertReviewCard(
                    alert = alert,
                    state = state,
                    initialWalletId = remember(alert.id, state.wallets) { matchWalletId(alert.appLabel) },
                    onApprove = onApproveNotif,
                    onEdit = onEditNotifInQuickEntry,
                    onDismiss = { onDismissNotif(alert) }
                )
            }
        }

        // Payday Cycle & Offline Reminders
        item {
            val pdEnabled = state.settings.paydayCycleEnabled
            val pdDay = state.settings.paydayDay
            val pdShift = state.settings.paydayShiftBusinessDay
            val nextPaydayPretty = runCatching {
                LocalDate.parse(state.nextPaydayIso).format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US))
            }.getOrDefault(state.nextPaydayIso)
            val chipColors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader("Cycle & Reminders")
                VeloCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text("Payday-to-Payday Cycle", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text(
                                    text = if (pdEnabled) {
                                        "${state.currentCycleTitle} · Next pay $nextPaydayPretty"
                                    } else {
                                        "Standard calendar month (1st – end of month)"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = pdEnabled,
                                onCheckedChange = { onSetPaydayCycle(it, pdDay, pdShift) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                                    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    uncheckedTrackColor = theme.elevatedSurface,
                                    uncheckedBorderColor = Color.Transparent
                                )
                            )
                        }

                        AnimatedVisibility(visible = pdEnabled) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("PAYDAY DAY OF MONTH", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    listOf(5, 10, 15, 20, 25, 28).forEach { d ->
                                        val suffix = when (d) {
                                            1, 21 -> "st"
                                            2, 22 -> "nd"
                                            3, 23 -> "rd"
                                            else -> "th"
                                        }
                                        FilterChip(
                                            selected = pdDay == d,
                                            onClick = { onSetPaydayCycle(true, d, pdShift) },
                                            colors = chipColors,
                                            label = { Text("$d$suffix") }
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                        Text("Shift weekends & VN holidays", style = MaterialTheme.typography.bodyLarge)
                                        Text(
                                            "Moves Sat/Sun/holiday payday to closest prior business day",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = pdShift,
                                        onCheckedChange = { onSetPaydayCycle(true, pdDay, it) },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                                            uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            uncheckedTrackColor = theme.elevatedSurface,
                                            uncheckedBorderColor = Color.Transparent
                                        )
                                    )
                                }
                            }
                        }

                        VeloHairline()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text("Bill & Maturity Reminders", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text(
                                    "Offline alerts 3d before bills & 7d before term maturity",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = state.settings.remindersEnabled,
                                onCheckedChange = { want ->
                                    if (want && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        !VeloReminderManager.hasNotificationPermission(ctx)
                                    ) {
                                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        onSetRemindersEnabled(want)
                                    }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                                    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    uncheckedTrackColor = theme.elevatedSurface,
                                    uncheckedBorderColor = Color.Transparent
                                )
                            )
                        }
                    }
                }
            }
        }

        // Categories Manager Card
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader("Categories · ${state.categories.size}")
                VeloCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showCategoryManager = true }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Manage Categories", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            Text(
                                "Edit names, icons, colors, or remove unused categories",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = "Manage Categories",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Security
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader("Security")
                VeloCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("App PIN Lock", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    if (state.settings.pinCode.isEmpty()) "Disabled" else "4-digit PIN active",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            VeloTonalButton(onClick = { showPinDialog = true }) {
                                Text(if (state.settings.pinCode.isEmpty()) "Set PIN" else "Change", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        VeloHairline()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Biometric Unlock", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    text = if (!canUseBiometrics) "No fingerprint or screen lock enrolled"
                                    else if (state.settings.biometricEnabled) "Active · Fingerprint / device lock"
                                    else "Works standalone — no PIN needed",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = state.settings.biometricEnabled && canUseBiometrics,
                                enabled = canUseBiometrics,
                                onCheckedChange = onSetBiometric,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                                    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    uncheckedTrackColor = theme.elevatedSurface,
                                    uncheckedBorderColor = androidx.compose.ui.graphics.Color.Transparent
                                )
                            )
                        }
                    }
                }
            }
        }

        // Full Snapshot Backup & Data
        item {
            val lastBackupStr = if (state.settings.lastBackupMillis > 0L) {
                val dt = Instant.ofEpochMilli(state.settings.lastBackupMillis)
                    .atZone(ZoneId.systemDefault()).toLocalDateTime()
                "Last snapshot: ${dt.format(DateTimeFormatter.ofPattern("MMM d, HH:mm", Locale.US))}"
            } else {
                "Saves accounts, categories, budgets, bills, goals & all transactions"
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader("Full Snapshot & Backup · ${state.transactions.size} Records")
                VeloCard {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = lastBackupStr,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VeloTonalButton(
                                onClick = { exportJsonLauncher.launch("velo_snapshot_${LocalDate.now()}.json") },
                                accent = true,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 11.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Save Backup", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                            }
                            VeloTonalButton(
                                onClick = {
                                    scope.launch {
                                        runCatching {
                                            val file = repo.writeFullBackupTempFile()
                                            val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
                                            val share = Intent(Intent.ACTION_SEND).apply {
                                                type = "application/json"
                                                putExtra(Intent.EXTRA_STREAM, uri)
                                                putExtra(Intent.EXTRA_SUBJECT, "Velo Full Backup (${LocalDate.now()})")
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            ctx.startActivity(Intent.createChooser(share, "Share Velo Full Snapshot"))
                                        }.onFailure {
                                            Toast.makeText(ctx, "Share failed: ${it.localizedMessage ?: "error"}", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 11.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Share", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VeloTonalButton(
                                onClick = { exportCsvLauncher.launch("velo_export_${LocalDate.now()}.csv") },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 11.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Export CSV", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                            }
                            VeloTonalButton(
                                onClick = { importJsonLauncher.launch(arrayOf("application/json", "*/*")) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 11.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Restore / Import", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }
    }

    if (pendingRestoreRawJson != null) {
        val rawSnapshot = pendingRestoreRawJson!!
        AlertDialog(
            onDismissRequest = { pendingRestoreRawJson = null },
            title = { Text("Velo Full Snapshot Detected") },
            text = {
                Text("Restore all accounts, categories, budgets, bills, goals, settings & transactions from this snapshot, or only merge new transactions?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingRestoreRawJson = null
                        scope.launch {
                            runCatching { repo.restoreFullSnapshotJson(rawSnapshot) }
                                .onSuccess { res ->
                                    Toast.makeText(
                                        ctx,
                                        "Restored ${res.wallets} accounts & ${res.transactions} transactions!",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                                .onFailure {
                                    Toast.makeText(ctx, "Restore failed: ${it.localizedMessage ?: "error"}", Toast.LENGTH_SHORT).show()
                                }
                        }
                    }
                ) { Text("Restore All") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            pendingRestoreRawJson = null
                            scope.launch {
                                runCatching { repo.importFromMoneyLoverJson(rawSnapshot, defaultWalletId, replaceExisting = false) }
                                    .onSuccess { c ->
                                        Toast.makeText(ctx, "Merged $c new transaction(s)!", Toast.LENGTH_SHORT).show()
                                    }
                            }
                        }
                    ) { Text("Merge Tx Only") }
                    TextButton(onClick = { pendingRestoreRawJson = null }) { Text("Cancel") }
                }
            }
        )
    }

    if (showCategoryManager) {
        var catTab by remember { mutableStateOf("expense") }
        val filteredCats = remember(state.categories, catTab) {
            state.categories.filter { it.type == catTab }.sortedBy { it.name }
        }
        ModalBottomSheet(
            onDismissRequest = { showCategoryManager = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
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
                    Text("Categories", style = MaterialTheme.typography.titleLarge)
                    VeloTonalButton(
                        onClick = { creatingNewCategory = true },
                        accent = true,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New", style = MaterialTheme.typography.labelMedium)
                    }
                }
                Spacer(Modifier.height(12.dp))
                VeloSegmentedControl(
                    options = listOf("expense" to "Expense", "income" to "Income"),
                    selectedKey = catTab,
                    onSelect = { catTab = it }
                )
                Spacer(Modifier.height(12.dp))
                LazyColumn(
                    modifier = Modifier.height(420.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(filteredCats, key = { it.id }) { cat ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { editingCategory = cat }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CategoryBadge(iconKey = cat.iconKey, colorHex = cat.colorHex, size = 34.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(cat.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = "Edit",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        VeloHairline(insetStart = 46.dp)
                    }
                }
            }
        }
    }

    if (editingCategory != null || creatingNewCategory) {
        val existing = editingCategory
        var catName by remember(existing) { mutableStateOf(existing?.name ?: "") }
        var catType by remember(existing) { mutableStateOf(existing?.type ?: "expense") }
        var pickedIcon by remember(existing) { mutableStateOf(existing?.iconKey ?: "receipt_long") }
        var pickedColor by remember(existing) { mutableStateOf(existing?.colorHex ?: 0xFF60A5FAL) }
        val iconChoices = listOf(
            "restaurant", "shopping_bag", "directions_car", "bolt",
            "subscriptions", "spa", "atm", "apartment",
            "sports_esports", "wifi", "phone_android", "card_giftcard",
            "family_restroom", "fitness_center", "flight", "payments"
        )
        val colorChoices = listOf(
            0xFF60A5FAL, 0xFF56D3A2L, 0xFFE5A93BL, 0xFFF08A92L,
            0xFFA78BFAL, 0xFF38BDF8L, 0xFFF472B6L, 0xFF94A3B8L
        )
        AlertDialog(
            onDismissRequest = {
                editingCategory = null
                creatingNewCategory = false
            },
            title = { Text(if (existing == null) "New Category" else "Edit Category") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (existing == null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = catType == "expense", onClick = { catType = "expense" }, label = { Text("Expense") })
                            FilterChip(selected = catType == "income", onClick = { catType = "income" }, label = { Text("Income") })
                        }
                    }
                    OutlinedTextField(
                        value = catName,
                        onValueChange = { catName = it },
                        label = { Text("Category name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                    .padding(3.dp)
                            ) {
                                CategoryBadge(iconKey = key, colorHex = pickedColor, size = 30.dp)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        colorChoices.forEach { hex ->
                            val active = pickedColor == hex
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(
                                        if (active) 2.dp else 0.dp,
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
                        onSaveCategory(
                            CategoryEntity(
                                id = existing?.id ?: 0L,
                                name = catName.trim(),
                                type = catType,
                                iconKey = pickedIcon,
                                colorHex = pickedColor,
                                isDefault = existing?.isDefault ?: false
                            ),
                            existing?.name
                        )
                        editingCategory = null
                        creatingNewCategory = false
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (existing != null && existing.name !in listOf("Other Expense", "Other Income")) {
                        TextButton(onClick = {
                            onDeleteCategory(existing)
                            editingCategory = null
                        }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                    }
                    TextButton(onClick = {
                        editingCategory = null
                        creatingNewCategory = false
                    }) { Text("Cancel") }
                }
            }
        )
    }

    if (showClearAlertsConfirm) {
        AlertDialog(
            onDismissRequest = { showClearAlertsConfirm = false },
            title = { Text("Clear all alerts?") },
            text = { Text("Dismiss all ${state.pendingNotifications.size} pending bank alerts without logging them?") },
            confirmButton = {
                Button(onClick = {
                    showClearAlertsConfirm = false
                    onDismissAllNotifs()
                }) { Text("Clear all") }
            },
            dismissButton = { TextButton(onClick = { showClearAlertsConfirm = false }) { Text("Cancel") } }
        )
    }

    if (showPinDialog) {
        var pin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("4-Digit App PIN") },
            text = {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 4) pin = it.filter(Char::isDigit) },
                    label = { Text("4 digits (leave blank to disable)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (pin.isEmpty() || pin.length == 4) {
                        onSetPin(pin)
                        if (pin.isEmpty()) onSetBiometric(false)
                        showPinDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text("Cancel") } }
        )
    }
}
