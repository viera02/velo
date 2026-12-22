package com.velo.spend.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.res.stringResource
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.velo.spend.R
import com.velo.spend.data.model.CategoryEntity
import com.velo.spend.data.model.DebtEntity
import com.velo.spend.data.model.PendingNotificationEntity
import com.velo.spend.data.model.RecurringEntity
import com.velo.spend.data.model.TransactionEntity
import com.velo.spend.data.model.WalletEntity
import com.velo.spend.data.repo.VeloRepository
import com.velo.spend.data.util.AppIconManager
import com.velo.spend.data.util.AppUpdateChecker
import com.velo.spend.data.util.AppUpdateManager
import com.velo.spend.data.util.BankCaptureLog
import com.velo.spend.data.util.BankCaptureLogEntry
import com.velo.spend.data.util.BankNotificationParser
import com.velo.spend.data.util.CsvImportPreview
import com.velo.spend.data.util.CurrencyRegistry
import com.velo.spend.data.util.HolidayCalendar
import com.velo.spend.data.util.InstalledAppOption
import com.velo.spend.data.util.InstalledAppsHelper
import com.velo.spend.data.util.LocaleHelper
import com.velo.spend.data.util.PaydayCycle
import com.velo.spend.data.util.UniversalCsvImporter
import com.velo.spend.data.util.UpdateErrorReason
import com.velo.spend.data.util.UpdateState
import com.velo.spend.data.util.localizedCategoryName
import com.velo.spend.service.BankNotificationListener
import com.velo.spend.service.VeloReminderManager
import com.velo.spend.ui.components.CategoryBadge
import com.velo.spend.ui.components.SectionHeader
import com.velo.spend.ui.components.VeloBrandMark
import com.velo.spend.ui.components.VeloCard
import com.velo.spend.ui.components.VeloHairline
import com.velo.spend.ui.components.VeloSegmentedControl
import com.velo.spend.ui.components.VeloTonalButton
import com.velo.spend.ui.components.formatFileSizeMb
import com.velo.spend.ui.components.formatMoney
import com.velo.spend.ui.components.launchApkInstallWithFeedback
import com.velo.spend.ui.theme.LocalVeloTheme
import com.velo.spend.ui.theme.VeloThemes
import com.velo.spend.ui.theme.themeByKey
import com.velo.spend.ui.viewmodel.VeloUiState
import kotlinx.coroutines.launch
import java.io.File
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
    matchWalletId: (String, String) -> Long,
    onBack: () -> Unit,
    onSelectTheme: (String) -> Unit,
    onSelectAppIcon: (String) -> Unit = {},
    onSelectCurrency: (String) -> Unit = {},
    onSelectLanguage: (String) -> Unit = {},
    onOpenSetupGuide: () -> Unit = {},
    onOpenFeatureGuide: () -> Unit = {},
    onSetPin: (String) -> Unit,
    onSetBiometric: (Boolean) -> Unit,
    onSetAutoApprove: (Boolean) -> Unit,
    onSetBankPackageEnabled: (String, Boolean) -> Unit = { _, _ -> },
    onAddCustomBankApp: (String, String) -> Unit = { _, _ -> },
    onRemoveCustomBankApp: (String) -> Unit = {},
    onAddLogEntryAsDraft: (BankCaptureLogEntry) -> Unit = {},
    onSetPaydayCycle: (Boolean, Int, Boolean) -> Unit = { _, _, _ -> },
    onSetPaydayHolidayRegion: (String) -> Unit = {},
    onSetRemindersEnabled: (Boolean) -> Unit = {},
    onSimulateNotif: () -> Unit,
    onApproveNotif: (PendingNotificationEntity, String, Long, String) -> Unit,
    onApproveNotifAsTransfer: (PendingNotificationEntity, Long, Long, String) -> Unit = { _, _, _, _ -> },
    onApproveNotifAsDebt: (PendingNotificationEntity, DebtEntity, Long) -> Unit = { _, _, _ -> },
    onApproveNotifAsBill: (PendingNotificationEntity, RecurringEntity, Long) -> Unit = { _, _, _ -> },
    onSyncWalletBalance: (WalletEntity, Long, Long) -> Unit = { _, _, _ -> },
    onMoveTransaction: (TransactionEntity, Long) -> Unit = { _, _ -> },
    onDeleteTransaction: (TransactionEntity) -> Unit = {},
    onEditNotifInQuickEntry: (PendingNotificationEntity, String, Long) -> Unit,
    onDismissNotif: (PendingNotificationEntity) -> Unit,
    onDismissAllNotifs: () -> Unit,
    onSaveCategory: (CategoryEntity, String?) -> Unit = { _, _ -> },
    onDeleteCategory: (CategoryEntity) -> Unit = {},
    updateState: UpdateState = UpdateState.Idle,
    onSetAutoCheckUpdates: (Boolean) -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    onOpenUpdateDialog: () -> Unit = {}
) {
    val ctx = LocalContext.current
    val locale = LocaleHelper.activeLocale(ctx)
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val theme = LocalVeloTheme.current
    val defaultWalletId = state.wallets.firstOrNull()?.wallet?.id ?: 1L
    fun checkNotifAccess(): Boolean = BankNotificationListener.isAccessGranted(ctx)
    fun checkBatteryUnrestricted(): Boolean {
        val pm = ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return pm.isIgnoringBatteryOptimizations(ctx.packageName)
    }
    var notifAccessGranted by remember { mutableStateOf(checkNotifAccess()) }
    var batteryUnrestricted by remember { mutableStateOf(checkBatteryUnrestricted()) }
    val listenerConnected by BankNotificationListener.isConnected.collectAsStateWithLifecycle()
    val appVersionName = remember(ctx) { AppUpdateManager.currentVersionName(ctx) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notifAccessGranted = checkNotifAccess()
                batteryUnrestricted = checkBatteryUnrestricted()
                if (notifAccessGranted) {
                    BankNotificationListener.ensureConnectedOrRecover(ctx)
                }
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
    var showCurrencyPicker by remember { mutableStateOf(false) }
    var showLanguagePicker by remember { mutableStateOf(false) }
    var showClearAlertsConfirm by remember { mutableStateOf(false) }
    var showCategoryManager by remember { mutableStateOf(false) }
    var showTrackedAppsSheet by remember { mutableStateOf(false) }
    var showPickInstalledAppSheet by remember { mutableStateOf(false) }
    var showCaptureLogSheet by remember { mutableStateOf(false) }
    var pendingCsvPreview by remember { mutableStateOf<CsvImportPreview?>(null) }
    val captureLogEntries by BankCaptureLog.entries.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { BankCaptureLog.ensureLoaded(ctx) }
    var openUpdateDialogOnFound by remember { mutableStateOf(false) }
    LaunchedEffect(updateState, openUpdateDialogOnFound) {
        if (openUpdateDialogOnFound) {
            when (updateState) {
                is UpdateState.Available,
                is UpdateState.ReadyToInstall -> {
                    openUpdateDialogOnFound = false
                    onOpenUpdateDialog()
                }
                is UpdateState.UpToDate,
                is UpdateState.Error -> {
                    openUpdateDialogOnFound = false
                }
                else -> Unit
            }
        }
    }
    var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var creatingNewCategory by remember { mutableStateOf(false) }
    var pendingRestoreRawJson by remember { mutableStateOf<String?>(null) }

    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            onSetRemindersEnabled(true)
            Toast.makeText(ctx, ctx.getString(R.string.toast_reminders_enabled), Toast.LENGTH_SHORT).show()
        } else {
            onSetRemindersEnabled(false)
            Toast.makeText(ctx, ctx.getString(R.string.toast_reminders_perm), Toast.LENGTH_SHORT).show()
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = repo.exportToJson()
                    ctx.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                }.onSuccess {
                    Toast.makeText(ctx, ctx.getString(R.string.toast_backup_saved), Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(ctx, ctx.getString(R.string.toast_backup_failed, it.localizedMessage ?: "error"), Toast.LENGTH_SHORT).show()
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
                    Toast.makeText(ctx, ctx.getString(R.string.toast_csv_exported), Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(ctx, ctx.getString(R.string.toast_export_failed, it.localizedMessage ?: "error"), Toast.LENGTH_SHORT).show()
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
                    when {
                        repo.isFullSnapshotJson(raw) -> {
                            pendingRestoreRawJson = raw
                            null
                        }
                        UniversalCsvImporter.looksLikeCsv(raw) -> {
                            val parsed = UniversalCsvImporter.parse(raw, state.settings.defaultCurrency)
                            if (parsed.rows.isEmpty()) {
                                Toast.makeText(ctx, ctx.getString(R.string.toast_csv_empty), Toast.LENGTH_SHORT).show()
                            } else {
                                pendingCsvPreview = parsed
                            }
                            null
                        }
                        else -> repo.importFromMoneyLoverJson(raw, defaultWalletId, replaceExisting = false)
                    }
                }.onSuccess { count ->
                    if (count != null) {
                        Toast.makeText(ctx, ctx.getString(R.string.toast_imported_txs, count), Toast.LENGTH_SHORT).show()
                    }
                }.onFailure {
                    Toast.makeText(ctx, ctx.getString(R.string.toast_invalid_json), Toast.LENGTH_SHORT).show()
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
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                }
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium)
            }
        }

        // Currency, Language & Setup Guide
        item {
            val activeCurrency = CurrencyRegistry.get(state.settings.defaultCurrency)
            val currentLangTag = state.settings.languageTag.ifBlank { LocaleHelper.getSavedTagSync(ctx) }
            val currentLangLabel = LocaleHelper.supportedLanguages
                .firstOrNull { it.tag == currentLangTag && it.nativeLabel.isNotBlank() }
                ?.nativeLabel
                ?: stringResource(R.string.settings_language_system)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(stringResource(R.string.settings_section_currency_lang))
                VeloCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showCurrencyPicker = true }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.settings_base_currency), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            Text(
                                stringResource(R.string.settings_base_currency_sub),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${activeCurrency.code} ${activeCurrency.symbol}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    VeloHairline(insetStart = 16.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showLanguagePicker = true }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            Text(
                                text = currentLangLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    VeloHairline(insetStart = 16.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenSetupGuide() }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.settings_rerun_intro), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            Text(
                                stringResource(R.string.settings_rerun_intro_sub),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    VeloHairline(insetStart = 16.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenFeatureGuide() }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.settings_feature_guide), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            Text(
                                stringResource(R.string.settings_feature_guide_sub),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Compact Appearance Card (Theme Swatch Bar + App Icon Strip)
        item {
            val activeThemeSpec = remember(state.settings.themeKey) { themeByKey(state.settings.themeKey) }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(stringResource(R.string.settings_section_appearance))
                VeloCard {
                    Column(
                        modifier = Modifier.padding(top = 14.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeThemeSpec.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = activeThemeSpec.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                color = theme.recessedSurface,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = stringResource(
                                        if (activeThemeSpec.isDark) R.string.settings_theme_mode_dark
                                        else R.string.settings_theme_mode_light
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            VeloThemes.forEach { spec ->
                                val selected = state.settings.themeKey == spec.key
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSelectTheme(spec.key) }
                                        .padding(vertical = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (!spec.isDark && !selected) spec.scheme.background.copy(alpha = 0.88f)
                                                else spec.scheme.background
                                            )
                                            .border(
                                                width = if (selected) 2.dp else 0.75.dp,
                                                color = if (selected) MaterialTheme.colorScheme.primary
                                                else if (!spec.isDark) Color(0xFFC8C2B8)
                                                else theme.hairline,
                                                shape = CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(spec.scheme.surface),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (selected) {
                                                Icon(
                                                    Icons.Rounded.Check,
                                                    contentDescription = stringResource(R.string.cd_selected),
                                                    tint = spec.scheme.primary,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            } else {
                                                Box(
                                                    modifier = Modifier
                                                        .size(9.dp)
                                                        .clip(CircleShape)
                                                        .background(spec.scheme.primary)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = spec.shortName,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }

                        VeloHairline(insetStart = 16.dp)

                        Text(
                            text = stringResource(R.string.settings_section_app_icon).uppercase(locale),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(AppIconManager.options, key = { it.key }) { opt ->
                                val selected = state.settings.appIconKey == opt.key
                                Column(
                                    modifier = Modifier
                                        .width(74.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            if (!selected) {
                                                onSelectAppIcon(opt.key)
                                                Toast.makeText(
                                                    ctx,
                                                    ctx.getString(R.string.toast_icon_switched, opt.label),
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                        .padding(vertical = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(RoundedCornerShape(15.dp))
                                            .background(if (selected) theme.elevatedSurface else Color.Transparent)
                                            .border(
                                                width = if (selected) 1.5.dp else 0.75.dp,
                                                color = if (selected) MaterialTheme.colorScheme.primary else theme.hairline,
                                                shape = RoundedCornerShape(15.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        VeloBrandMark(size = 40.dp, iconKey = opt.key)
                                    }
                                    Text(
                                        text = opt.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Text(
                            text = stringResource(R.string.settings_app_icon_hint),
                            style = MaterialTheme.typography.bodySmall,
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
                SectionHeader(stringResource(R.string.settings_section_autocapture))
                VeloCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(stringResource(R.string.settings_listener_status), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            val amberWarning = Color(0xFFF59E0B)
                            val statusColor = when {
                                notifAccessGranted && listenerConnected -> theme.incomeColor
                                notifAccessGranted -> amberWarning
                                else -> theme.expenseColor
                            }
                            val statusText = when {
                                notifAccessGranted && listenerConnected -> stringResource(R.string.settings_listener_connected)
                                notifAccessGranted -> stringResource(R.string.settings_listener_paused)
                                else -> stringResource(R.string.settings_listener_disabled)
                            }
                            Surface(
                                color = statusColor.copy(alpha = 0.14f),
                                shape = CircleShape
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = statusText,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = statusColor
                                    )
                                    if (notifAccessGranted && listenerConnected) {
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
                            text = when {
                                notifAccessGranted && !listenerConnected -> stringResource(R.string.settings_listener_paused_hint)
                                notifAccessGranted && !batteryUnrestricted -> stringResource(R.string.settings_battery_hint)
                                else -> stringResource(R.string.settings_autocapture_hint)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (notifAccessGranted && !listenerConnected) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(stringResource(R.string.settings_auto_approve), style = MaterialTheme.typography.bodyLarge)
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
                        VeloHairline()
                        val allTrackedPkgs = remember(state.settings.customBankApps) {
                            BankNotificationParser.knownFinancePackages.keys + state.settings.customBankApps.keys
                        }
                        val totalBankApps = allTrackedPkgs.size
                        val enabledBankApps = (totalBankApps - state.settings.disabledBankPackages.count {
                            it in allTrackedPkgs
                        }).coerceAtLeast(0)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showTrackedAppsSheet = true }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.settings_tracked_apps), style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    stringResource(R.string.settings_tracked_apps_sub, enabledBankApps, totalBankApps),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        VeloHairline()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    BankCaptureLog.ensureLoaded(ctx)
                                    showCaptureLogSheet = true
                                }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.settings_capture_log), style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    stringResource(R.string.settings_capture_log_sub, captureLogEntries.size),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (notifAccessGranted) {
                                if (!listenerConnected) {
                                    VeloTonalButton(
                                        onClick = {
                                            BankNotificationListener.forceReconnect(ctx)
                                            Toast.makeText(ctx, ctx.getString(R.string.toast_listener_reconnecting), Toast.LENGTH_SHORT).show()
                                        },
                                        accent = true
                                    ) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text(stringResource(R.string.settings_listener_reconnect), style = MaterialTheme.typography.labelMedium)
                                    }
                                } else {
                                    VeloTonalButton(
                                        onClick = {
                                            BankNotificationListener.syncActiveNow(ctx)
                                            Toast.makeText(ctx, ctx.getString(R.string.toast_listener_scanned), Toast.LENGTH_SHORT).show()
                                        }
                                    ) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text(stringResource(R.string.settings_listener_scan), style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                if (!batteryUnrestricted) {
                                    VeloTonalButton(
                                        onClick = {
                                            runCatching {
                                                ctx.startActivity(
                                                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                        data = Uri.parse("package:${ctx.packageName}")
                                                    }
                                                )
                                            }
                                        }
                                    ) {
                                        Text(stringResource(R.string.settings_battery_unrestricted), style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                VeloTonalButton(
                                    onClick = { runCatching { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) } }
                                ) { Text(stringResource(R.string.action_manage), style = MaterialTheme.typography.labelMedium) }
                            } else {
                                VeloTonalButton(
                                    onClick = { runCatching { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) } },
                                    accent = true
                                ) { Text(stringResource(R.string.settings_grant_access), style = MaterialTheme.typography.labelMedium) }
                            }
                            VeloTonalButton(onClick = onSimulateNotif) {
                                Text(stringResource(R.string.settings_test_alert), style = MaterialTheme.typography.labelMedium)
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
                    title = stringResource(R.string.settings_pending_alerts, state.pendingNotifications.size),
                    actionLabel = stringResource(R.string.inbox_clear_all),
                    onAction = { showClearAlertsConfirm = true }
                )
            }
            items(state.pendingNotifications, key = { it.id }) { alert ->
                PendingAlertReviewCard(
                    alert = alert,
                    state = state,
                    initialWalletId = remember(alert.id, state.wallets, state.settings.bankWalletOverrides) {
                        matchWalletId(alert.appLabel, alert.appPackage)
                    },
                    onApprove = onApproveNotif,
                    onApproveAsTransfer = onApproveNotifAsTransfer,
                    onApproveAsDebt = onApproveNotifAsDebt,
                    onApproveAsBill = onApproveNotifAsBill,
                    onSyncWalletBalance = onSyncWalletBalance,
                    onMoveTransaction = onMoveTransaction,
                    onDeleteTransaction = onDeleteTransaction,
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
            val nextPaydayPat = if (locale.language.equals("vi", ignoreCase = true)) "EEE, d MMM" else "EEE, MMM d"
            val nextPaydayPretty = runCatching {
                LocalDate.parse(state.nextPaydayIso).format(DateTimeFormatter.ofPattern(nextPaydayPat, locale))
            }.getOrDefault(state.nextPaydayIso)
            val chipColors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(stringResource(R.string.settings_section_cycle_reminders))
                VeloCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(stringResource(R.string.settings_payday_cycle), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text(
                                    text = if (pdEnabled) {
                                        val holidayCal = HolidayCalendar.fromCode(state.settings.paydayHolidayRegion)
                                        val curCycleLabel = PaydayCycle.formatCycleTitle(
                                            state.currentMonthIso,
                                            pdEnabled,
                                            pdDay,
                                            pdShift,
                                            locale,
                                            holidayCal
                                        )
                                        stringResource(R.string.settings_payday_sub_on, curCycleLabel, nextPaydayPretty)
                                    } else {
                                        stringResource(R.string.settings_payday_sub_off)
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
                                Text(stringResource(R.string.settings_payday_day_label), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    val lang = locale.language.lowercase(Locale.US)
                                    listOf(5, 10, 15, 20, 25, 28).forEach { d ->
                                        val lbl = when (lang) {
                                            "en" -> {
                                                val suffix = when (d) {
                                                    1, 21 -> "st"
                                                    2, 22 -> "nd"
                                                    3, 23 -> "rd"
                                                    else -> "th"
                                                }
                                                "$d$suffix"
                                            }
                                            "ja", "zh" -> "${d}日"
                                            "ko" -> "${d}일"
                                            else -> "$d"
                                        }
                                        FilterChip(
                                            selected = pdDay == d,
                                            onClick = { onSetPaydayCycle(true, d, pdShift) },
                                            colors = chipColors,
                                            label = { Text(lbl) }
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                        Text(stringResource(R.string.settings_payday_shift), style = MaterialTheme.typography.bodyLarge)
                                        Text(
                                            stringResource(R.string.settings_payday_shift_sub),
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
                                AnimatedVisibility(visible = pdShift) {
                                    val activeHoliday = HolidayCalendar.fromCode(state.settings.paydayHolidayRegion)
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            stringResource(R.string.settings_holiday_calendar_label),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            val holidayOptions = listOf(
                                                HolidayCalendar.WEEKENDS_ONLY to R.string.holiday_cal_none,
                                                HolidayCalendar.VIETNAM to R.string.holiday_cal_vn,
                                                HolidayCalendar.US to R.string.holiday_cal_us,
                                                HolidayCalendar.UK to R.string.holiday_cal_uk,
                                                HolidayCalendar.SINGAPORE to R.string.holiday_cal_sg,
                                                HolidayCalendar.JAPAN to R.string.holiday_cal_jp
                                            )
                                            holidayOptions.forEach { (cal, lblRes) ->
                                                FilterChip(
                                                    selected = activeHoliday == cal,
                                                    onClick = { onSetPaydayHolidayRegion(cal.code) },
                                                    colors = chipColors,
                                                    label = { Text(stringResource(lblRes)) }
                                                )
                                            }
                                        }
                                    }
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
                                Text(stringResource(R.string.settings_reminders), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text(
                                    stringResource(R.string.settings_reminders_sub),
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
                SectionHeader(stringResource(R.string.settings_section_categories, state.categories.size))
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
                            Text(stringResource(R.string.settings_manage_categories), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            Text(
                                stringResource(R.string.settings_manage_categories_sub),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = stringResource(R.string.settings_manage_categories),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Security
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(stringResource(R.string.settings_section_security))
                VeloCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(stringResource(R.string.settings_pin_lock), style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    stringResource(if (state.settings.pinCode.isEmpty()) R.string.settings_pin_disabled else R.string.settings_pin_active),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            VeloTonalButton(onClick = { showPinDialog = true }) {
                                Text(stringResource(if (state.settings.pinCode.isEmpty()) R.string.settings_set_pin else R.string.action_change), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        VeloHairline()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.settings_biometric_unlock), style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    text = stringResource(
                                        when {
                                            !canUseBiometrics -> R.string.settings_biometric_none
                                            state.settings.biometricEnabled -> R.string.settings_biometric_active
                                            else -> R.string.settings_biometric_standalone
                                        }
                                    ),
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
            val backupPat = if (locale.language.equals("vi", ignoreCase = true)) "dd/MM, HH:mm" else "MMM d, HH:mm"
            val lastBackupStr = if (state.settings.lastBackupMillis > 0L) {
                val dt = Instant.ofEpochMilli(state.settings.lastBackupMillis)
                    .atZone(ZoneId.systemDefault()).toLocalDateTime()
                stringResource(R.string.settings_last_snapshot, dt.format(DateTimeFormatter.ofPattern(backupPat, locale)))
            } else {
                stringResource(R.string.settings_backup_hint)
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(stringResource(R.string.settings_section_backup, state.transactions.size))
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
                                Text(stringResource(R.string.settings_save_backup), style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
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
                                            ctx.startActivity(Intent.createChooser(share, ctx.getString(R.string.share_snapshot_chooser)))
                                        }.onFailure {
                                            Toast.makeText(ctx, ctx.getString(R.string.toast_share_failed, it.localizedMessage ?: "error"), Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 11.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(stringResource(R.string.action_share), style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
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
                                Text(stringResource(R.string.settings_export_csv), style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                            }
                            VeloTonalButton(
                                onClick = { importJsonLauncher.launch(arrayOf("application/json", "*/*")) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 11.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(stringResource(R.string.settings_restore_import), style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }

        // Updates & About (in-app GitHub Releases auto-updater)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(stringResource(R.string.settings_section_updates))
                VeloCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.settings_version_label, appVersionName),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            val badgePair: Pair<String, Color>? = when (val us = updateState) {
                                is UpdateState.Checking -> stringResource(R.string.update_status_checking) to MaterialTheme.colorScheme.onSurfaceVariant
                                is UpdateState.UpToDate -> stringResource(R.string.update_status_uptodate) to theme.incomeColor
                                is UpdateState.Available -> stringResource(R.string.update_status_available, us.release.version) to MaterialTheme.colorScheme.primary
                                is UpdateState.Downloading -> {
                                    val p = us.progress
                                    val lbl = if (p != null) stringResource(R.string.update_downloading_pct, (p * 100).toInt())
                                    else stringResource(R.string.update_downloading)
                                    lbl to MaterialTheme.colorScheme.primary
                                }
                                is UpdateState.ReadyToInstall -> stringResource(R.string.update_status_ready) to theme.incomeColor
                                is UpdateState.Error -> stringResource(R.string.update_status_error) to theme.expenseColor
                                UpdateState.Idle -> null
                            }
                            if (badgePair != null) {
                                Surface(
                                    color = badgePair.second.copy(alpha = 0.14f),
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = badgePair.first,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = badgePair.second,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        if (updateState is UpdateState.Downloading) {
                            val prog = updateState.progress
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (prog != null) {
                                    LinearProgressIndicator(
                                        progress = { prog },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(CircleShape)
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.update_downloading_progress,
                                            (prog * 100).toInt(),
                                            formatFileSizeMb(updateState.downloadedBytes),
                                            formatFileSizeMb(updateState.totalBytes)
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(CircleShape)
                                    )
                                }
                            }
                        } else {
                            val subtitleText = when (val us = updateState) {
                                is UpdateState.Error -> when (us.reason) {
                                    UpdateErrorReason.CHECKSUM_MISMATCH -> stringResource(R.string.update_error_checksum)
                                    UpdateErrorReason.INVALID_APK -> stringResource(R.string.update_error_invalid_apk)
                                    UpdateErrorReason.NO_APK -> stringResource(R.string.update_error_no_apk)
                                    UpdateErrorReason.INSTALL_FAILED -> stringResource(R.string.update_install_failed)
                                    UpdateErrorReason.NETWORK -> stringResource(R.string.update_error_network)
                                }
                                is UpdateState.Available -> stringResource(R.string.update_available_hint, us.release.version)
                                is UpdateState.ReadyToInstall -> stringResource(R.string.update_ready_hint, us.release.version)
                                else -> stringResource(R.string.settings_updates_hint)
                            }
                            Text(
                                text = subtitleText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (updateState is UpdateState.Error) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(stringResource(R.string.settings_auto_check_updates), style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    text = stringResource(R.string.settings_auto_check_updates_sub),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = state.settings.autoCheckUpdates,
                                onCheckedChange = onSetAutoCheckUpdates,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                                    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    uncheckedTrackColor = theme.elevatedSurface,
                                    uncheckedBorderColor = Color.Transparent
                                )
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            when (val us = updateState) {
                                is UpdateState.Available -> {
                                    VeloTonalButton(
                                        onClick = onOpenUpdateDialog,
                                        accent = true,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 11.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.SystemUpdateAlt, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            stringResource(R.string.update_btn_update_to, us.release.version),
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    VeloTonalButton(
                                        onClick = onCheckForUpdates,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 11.dp)
                                    ) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.settings_check_updates_btn), modifier = Modifier.size(16.dp))
                                    }
                                }
                                is UpdateState.Downloading -> {
                                    VeloTonalButton(
                                        onClick = onOpenUpdateDialog,
                                        accent = true,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 11.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(stringResource(R.string.update_btn_details), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                    }
                                    VeloTonalButton(
                                        onClick = { AppUpdateManager.cancelDownload() },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 11.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(stringResource(R.string.action_cancel), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                    }
                                }
                                is UpdateState.ReadyToInstall -> {
                                    VeloTonalButton(
                                        onClick = {
                                            launchApkInstallWithFeedback(
                                                context = ctx,
                                                apkFile = File(us.apkPath),
                                                onNeedPermission = onOpenUpdateDialog
                                            )
                                        },
                                        accent = true,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 11.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.SystemUpdateAlt, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            stringResource(R.string.update_install_now),
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    VeloTonalButton(
                                        onClick = onOpenUpdateDialog,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 11.dp)
                                    ) {
                                        Text(stringResource(R.string.update_btn_details), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                    }
                                }
                                else -> {
                                    VeloTonalButton(
                                        onClick = {
                                            openUpdateDialogOnFound = true
                                            onCheckForUpdates()
                                        },
                                        enabled = updateState !is UpdateState.Checking,
                                        accent = true,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 11.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            stringResource(
                                                if (updateState is UpdateState.Checking) R.string.update_status_checking
                                                else R.string.settings_check_updates_btn
                                            ),
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    VeloTonalButton(
                                        onClick = {
                                            runCatching {
                                                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(AppUpdateChecker.RELEASES_WEB_URL)))
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp)
                                    ) {
                                        Text(stringResource(R.string.update_view_github), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTrackedAppsSheet) {
        var searchQuery by remember { mutableStateOf("") }
        var installedPkgSet by remember { mutableStateOf<Set<String>?>(null) }
        LaunchedEffect(Unit) {
            installedPkgSet = InstalledAppsHelper.loadLaunchablePackageSet(ctx)
            // Warm the full label cache in the background so "+ Add any app" opens instantly
            InstalledAppsHelper.loadLaunchableApps(ctx)
        }
        val q = searchQuery.trim().lowercase()
        val resolvedInstalled = installedPkgSet.orEmpty()
        val customEntries = remember(state.settings.customBankApps, q) {
            state.settings.customBankApps.entries
                .filter { q.isEmpty() || it.value.lowercase().contains(q) || it.key.lowercase().contains(q) }
                .sortedBy { it.value.lowercase() }
        }
        val installedBuiltIn = remember(installedPkgSet, q) {
            if (installedPkgSet == null) emptyList()
            else BankNotificationParser.knownFinancePackages.entries
                .filter { it.key in resolvedInstalled }
                .filter { q.isEmpty() || it.value.lowercase().contains(q) || it.key.lowercase().contains(q) }
        }
        val otherBuiltIn = remember(installedPkgSet, q) {
            if (installedPkgSet == null) emptyList()
            else BankNotificationParser.knownFinancePackages.entries
                .filter { it.key !in resolvedInstalled }
                .filter { q.isEmpty() || it.value.lowercase().contains(q) || it.key.lowercase().contains(q) }
        }
        ModalBottomSheet(
            onDismissRequest = { showTrackedAppsSheet = false },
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
                    Text(stringResource(R.string.settings_tracked_apps), style = MaterialTheme.typography.titleLarge)
                    VeloTonalButton(
                        onClick = { showPickInstalledAppSheet = true },
                        accent = true,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.settings_add_any_app), style = MaterialTheme.typography.labelMedium)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.settings_tracked_apps_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(stringResource(R.string.settings_search_apps_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier.height(420.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    if (customEntries.isNotEmpty()) {
                        item(key = "hdr_custom") {
                            Text(
                                text = stringResource(R.string.settings_custom_apps_section).uppercase(locale),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 4.dp, bottom = 6.dp)
                            )
                        }
                        items(customEntries, key = { "custom_${it.key}" }) { (pkg, label) ->
                            val enabled = pkg !in state.settings.disabledBankPackages
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSetBankPackageEnabled(pkg, !enabled) }
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                    Text(
                                        pkg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = {
                                    onRemoveCustomBankApp(pkg)
                                    Toast.makeText(ctx, ctx.getString(R.string.toast_removed_custom_app, label), Toast.LENGTH_SHORT).show()
                                }) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.action_delete),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Switch(
                                    checked = enabled,
                                    onCheckedChange = { onSetBankPackageEnabled(pkg, it) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                                        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        uncheckedTrackColor = theme.elevatedSurface,
                                        uncheckedBorderColor = Color.Transparent
                                    )
                                )
                            }
                            VeloHairline()
                        }
                    }

                    if (installedBuiltIn.isNotEmpty()) {
                        item(key = "hdr_installed") {
                            Text(
                                text = stringResource(R.string.settings_installed_banks_section).uppercase(locale),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 10.dp, bottom = 6.dp)
                            )
                        }
                        items(installedBuiltIn, key = { "inst_${it.key}" }) { (pkg, label) ->
                            val enabled = pkg !in state.settings.disabledBankPackages
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSetBankPackageEnabled(pkg, !enabled) }
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                    Text(
                                        pkg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Switch(
                                    checked = enabled,
                                    onCheckedChange = { onSetBankPackageEnabled(pkg, it) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                                        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        uncheckedTrackColor = theme.elevatedSurface,
                                        uncheckedBorderColor = Color.Transparent
                                    )
                                )
                            }
                            VeloHairline()
                        }
                    }

                    if (otherBuiltIn.isNotEmpty()) {
                        item(key = "hdr_other") {
                            Text(
                                text = stringResource(R.string.settings_other_banks_section).uppercase(locale),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 10.dp, bottom = 6.dp)
                            )
                        }
                        items(otherBuiltIn, key = { "other_${it.key}" }) { (pkg, label) ->
                            val enabled = pkg !in state.settings.disabledBankPackages
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSetBankPackageEnabled(pkg, !enabled) }
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                    Text(
                                        pkg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Switch(
                                    checked = enabled,
                                    onCheckedChange = { onSetBankPackageEnabled(pkg, it) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                                        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        uncheckedTrackColor = theme.elevatedSurface,
                                        uncheckedBorderColor = Color.Transparent
                                    )
                                )
                            }
                            VeloHairline()
                        }
                    }
                }
            }
        }
    }

    if (showPickInstalledAppSheet) {
        var appQuery by remember { mutableStateOf("") }
        var installedApps by remember { mutableStateOf<List<InstalledAppOption>?>(null) }
        LaunchedEffect(Unit) {
            installedApps = InstalledAppsHelper.loadLaunchableApps(ctx)
        }
        val alreadyTracked = remember(state.settings.customBankApps) {
            BankNotificationParser.knownFinancePackages.keys + state.settings.customBankApps.keys
        }
        val filteredApps = remember(installedApps, appQuery, alreadyTracked) {
            val q = appQuery.trim().lowercase()
            installedApps.orEmpty()
                .filter { it.packageName !in alreadyTracked }
                .filter { q.isEmpty() || it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
        }
        ModalBottomSheet(
            onDismissRequest = { showPickInstalledAppSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
            ) {
                Text(stringResource(R.string.settings_pick_app_title), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.settings_pick_app_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = appQuery,
                    onValueChange = { appQuery = it },
                    placeholder = { Text(stringResource(R.string.settings_search_apps_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                if (installedApps == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(420.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            stringResource(R.string.settings_pick_app_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.height(420.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(filteredApps, key = { it.packageName }) { appOpt ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onAddCustomBankApp(appOpt.packageName, appOpt.label)
                                        showPickInstalledAppSheet = false
                                        Toast.makeText(
                                            ctx,
                                            ctx.getString(R.string.toast_added_custom_app, appOpt.label),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(appOpt.label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                    Text(
                                        appOpt.packageName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            VeloHairline()
                        }
                    }
                }
            }
        }
    }

    if (pendingCsvPreview != null) {
        val preview = pendingCsvPreview!!
        var targetWalletId by remember(preview) { mutableStateOf(defaultWalletId) }
        var useCsvWallets by remember(preview) { mutableStateOf(preview.hasWalletColumn) }
        val dateRangeStr = if (preview.minDateIso.isNotBlank() && preview.maxDateIso.isNotBlank()) {
            if (preview.minDateIso == preview.maxDateIso) preview.minDateIso
            else "${preview.minDateIso} – ${preview.maxDateIso}"
        } else ""
        AlertDialog(
            onDismissRequest = { pendingCsvPreview = null },
            title = { Text(stringResource(R.string.csv_import_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(
                            R.string.csv_import_summary,
                            preview.rows.size,
                            dateRangeStr,
                            preview.detectedCurrency
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (preview.skippedRows > 0) {
                        Text(
                            text = stringResource(R.string.csv_import_skipped_note, preview.skippedRows),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (preview.hasWalletColumn) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.csv_import_use_csv_wallets),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            Switch(checked = useCsvWallets, onCheckedChange = { useCsvWallets = it })
                        }
                    }
                    if (!useCsvWallets && state.wallets.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.csv_import_wallet_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            state.wallets.forEach { wb ->
                                FilterChip(
                                    selected = wb.wallet.id == targetWalletId,
                                    onClick = { targetWalletId = wb.wallet.id },
                                    label = { Text(wb.wallet.name) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingCsvPreview = null
                        scope.launch {
                            runCatching {
                                repo.importUniversalCsv(preview, targetWalletId, useCsvWallets)
                            }.onSuccess { imported ->
                                Toast.makeText(
                                    ctx,
                                    ctx.getString(R.string.toast_csv_imported, imported),
                                    Toast.LENGTH_LONG
                                ).show()
                            }.onFailure {
                                Toast.makeText(
                                    ctx,
                                    ctx.getString(R.string.toast_restore_failed, it.localizedMessage ?: "error"),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                ) {
                    Text(stringResource(R.string.csv_import_action, preview.rows.size))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingCsvPreview = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showCaptureLogSheet) {
        val logTimeFmt = remember(locale) {
            DateTimeFormatter.ofPattern(
                if (locale.language.equals("vi", ignoreCase = true)) "dd/MM, HH:mm" else "MMM d, HH:mm",
                locale
            )
        }
        ModalBottomSheet(
            onDismissRequest = { showCaptureLogSheet = false },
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_capture_log), style = MaterialTheme.typography.titleLarge)
                        Text(
                            stringResource(R.string.settings_capture_log_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (captureLogEntries.isNotEmpty()) {
                        TextButton(onClick = { BankCaptureLog.clear(ctx) }) {
                            Text(stringResource(R.string.action_clear))
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (captureLogEntries.isEmpty()) {
                    VeloCard {
                        Text(
                            text = stringResource(R.string.settings_capture_log_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                    Spacer(Modifier.height(24.dp))
                } else {
                    LazyColumn(
                        modifier = Modifier.height(440.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(captureLogEntries, key = { it.id }) { entry ->
                            val isSkipped = entry.outcome.startsWith("skipped_")
                            val badgeColor = when (entry.outcome) {
                                "captured" -> theme.incomeColor
                                "merged" -> theme.transferColor
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            val outcomeLabel = when (entry.outcome) {
                                "captured" -> stringResource(R.string.log_outcome_captured)
                                "merged" -> stringResource(R.string.log_outcome_merged)
                                "skipped_promo" -> stringResource(R.string.log_outcome_promo)
                                "skipped_unsettled" -> stringResource(R.string.log_outcome_unsettled)
                                "skipped_no_amount" -> stringResource(R.string.log_outcome_no_amount)
                                "skipped_too_small" -> stringResource(R.string.log_outcome_too_small)
                                "skipped_disabled" -> stringResource(R.string.log_outcome_disabled)
                                else -> entry.outcome
                            }
                            val tsText = runCatching {
                                Instant.ofEpochMilli(entry.timestampMillis)
                                    .atZone(ZoneId.systemDefault())
                                    .toLocalDateTime()
                                    .format(logTimeFmt)
                            }.getOrDefault("")

                            VeloCard(cornerRadius = 14.dp) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (tsText.isNotEmpty()) "${entry.appLabel} · $tsText" else entry.appLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Surface(
                                            color = badgeColor.copy(alpha = 0.14f),
                                            shape = CircleShape
                                        ) {
                                            Text(
                                                text = outcomeLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = badgeColor,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    if (entry.rawTitle.isNotBlank()) {
                                        Text(
                                            text = entry.rawTitle,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (entry.rawText.isNotBlank()) {
                                        Text(
                                            text = entry.rawText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (isSkipped) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            VeloTonalButton(
                                                onClick = {
                                                    onAddLogEntryAsDraft(entry)
                                                    Toast.makeText(
                                                        ctx,
                                                        ctx.getString(R.string.toast_added_to_inbox),
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                            ) {
                                                Text(
                                                    stringResource(R.string.log_add_draft_btn),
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
            }
        }
    }

    if (showCurrencyPicker) {
        ModalBottomSheet(
            onDismissRequest = { showCurrencyPicker = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
            ) {
                Text(stringResource(R.string.settings_currency_picker_title), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.settings_currency_picker_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                LazyColumn(
                    modifier = Modifier.height(420.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(CurrencyRegistry.all, key = { it.code }) { spec ->
                        val selected = state.settings.defaultCurrency.equals(spec.code, ignoreCase = true)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectCurrency(spec.code)
                                    showCurrencyPicker = false
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else theme.recessedSurface,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = spec.symbol,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(spec.code, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                Text(
                                    spec.displayName(locale),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selected) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = stringResource(R.string.cd_selected),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        VeloHairline(insetStart = 50.dp)
                    }
                }
            }
        }
    }

    if (showLanguagePicker) {
        val currentTag = state.settings.languageTag.ifBlank { LocaleHelper.getSavedTagSync(ctx) }
        AlertDialog(
            onDismissRequest = { showLanguagePicker = false },
            title = { Text(stringResource(R.string.settings_language_picker_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    LocaleHelper.supportedLanguages.forEach { opt ->
                        val selected = currentTag == opt.tag
                        val label = opt.nativeLabel.ifBlank { stringResource(R.string.settings_language_system) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    showLanguagePicker = false
                                    onSelectLanguage(opt.tag)
                                }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            if (selected) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = stringResource(R.string.cd_selected),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguagePicker = false }) { Text(stringResource(R.string.action_close)) }
            }
        )
    }

    if (pendingRestoreRawJson != null) {
        val rawSnapshot = pendingRestoreRawJson!!
        AlertDialog(
            onDismissRequest = { pendingRestoreRawJson = null },
            title = { Text(stringResource(R.string.settings_snapshot_detected_title)) },
            text = {
                Text(stringResource(R.string.settings_snapshot_detected_body))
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
                                        ctx.getString(R.string.toast_restored_snapshot, res.wallets, res.transactions),
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                                .onFailure {
                                    Toast.makeText(ctx, ctx.getString(R.string.toast_restore_failed, it.localizedMessage ?: "error"), Toast.LENGTH_SHORT).show()
                                }
                        }
                    }
                ) { Text(stringResource(R.string.settings_restore_all)) }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            pendingRestoreRawJson = null
                            scope.launch {
                                runCatching { repo.importFromMoneyLoverJson(rawSnapshot, defaultWalletId, replaceExisting = false) }
                                    .onSuccess { c ->
                                        Toast.makeText(ctx, ctx.getString(R.string.toast_merged_txs, c), Toast.LENGTH_SHORT).show()
                                    }
                            }
                        }
                    ) { Text(stringResource(R.string.settings_merge_tx_only)) }
                    TextButton(onClick = { pendingRestoreRawJson = null }) { Text(stringResource(R.string.action_cancel)) }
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
                    Text(stringResource(R.string.settings_categories_sheet_title), style = MaterialTheme.typography.titleLarge)
                    VeloTonalButton(
                        onClick = { creatingNewCategory = true },
                        accent = true,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.action_new), style = MaterialTheme.typography.labelMedium)
                    }
                }
                Spacer(Modifier.height(12.dp))
                VeloSegmentedControl(
                    options = listOf(
                        "expense" to stringResource(R.string.type_expense),
                        "income" to stringResource(R.string.type_income)
                    ),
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
                            Text(localizedCategoryName(cat.name), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = stringResource(R.string.cd_edit),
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
            title = { Text(stringResource(if (existing == null) R.string.cat_dialog_new else R.string.cat_dialog_edit)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (existing == null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = catType == "expense", onClick = { catType = "expense" }, label = { Text(stringResource(R.string.type_expense)) })
                            FilterChip(selected = catType == "income", onClick = { catType = "income" }, label = { Text(stringResource(R.string.type_income)) })
                        }
                    }
                    OutlinedTextField(
                        value = catName,
                        onValueChange = { catName = it },
                        label = { Text(stringResource(R.string.cat_label_name)) },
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
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (existing != null && existing.name !in listOf("Other Expense", "Other Income")) {
                        TextButton(onClick = {
                            onDeleteCategory(existing)
                            editingCategory = null
                        }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
                    }
                    TextButton(onClick = {
                        editingCategory = null
                        creatingNewCategory = false
                    }) { Text(stringResource(R.string.action_cancel)) }
                }
            }
        )
    }

    if (showClearAlertsConfirm) {
        AlertDialog(
            onDismissRequest = { showClearAlertsConfirm = false },
            title = { Text(stringResource(R.string.inbox_clear_confirm_title)) },
            text = { Text(stringResource(R.string.inbox_clear_confirm_body, state.pendingNotifications.size)) },
            confirmButton = {
                Button(onClick = {
                    showClearAlertsConfirm = false
                    onDismissAllNotifs()
                }) { Text(stringResource(R.string.inbox_clear_all)) }
            },
            dismissButton = { TextButton(onClick = { showClearAlertsConfirm = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }

    if (showPinDialog) {
        var pin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text(stringResource(R.string.settings_pin_dialog_title)) },
            text = {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 4) pin = it.filter(Char::isDigit) },
                    label = { Text(stringResource(R.string.settings_pin_dialog_label)) },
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
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
}
