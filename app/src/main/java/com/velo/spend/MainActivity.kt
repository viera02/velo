package com.velo.spend

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.velo.spend.data.model.PendingNotificationEntity
import com.velo.spend.data.model.TransactionEntity
import com.velo.spend.data.util.AppUpdateManager
import com.velo.spend.data.util.BalanceSyncHelper
import com.velo.spend.data.util.LocaleHelper
import com.velo.spend.data.util.UpdateState
import com.velo.spend.service.BankNotificationListener
import com.velo.spend.ui.components.AppUpdateDialog
import com.velo.spend.ui.components.FeatureGuideSheet
import com.velo.spend.ui.components.GuideSection
import com.velo.spend.ui.components.formatMoney
import com.velo.spend.ui.screens.AddTransactionSheet
import com.velo.spend.ui.screens.AnalyticsScreen
import com.velo.spend.ui.screens.CycleRecapSheet
import com.velo.spend.ui.screens.DashboardScreen
import com.velo.spend.ui.screens.LockScreen
import com.velo.spend.ui.screens.OnboardingScreen
import com.velo.spend.ui.screens.PaydaySplitSheet
import com.velo.spend.ui.screens.PendingAlertsSheet
import com.velo.spend.ui.screens.PlanningScreen
import com.velo.spend.ui.screens.SettingsScreen
import com.velo.spend.ui.screens.TransactionsScreen
import com.velo.spend.ui.theme.LocalVeloTheme
import com.velo.spend.ui.theme.VeloTheme
import com.velo.spend.ui.viewmodel.VeloViewModel

class MainActivity : FragmentActivity() {

    private val viewModel: VeloViewModel by viewModels()
    private val openAddSignal = mutableStateOf(false)
    private val relockEpoch = mutableStateOf(0)
    private var lastBackgroundMillis: Long = 0L

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(newBase))
    }

    override fun onStop() {
        super.onStop()
        lastBackgroundMillis = System.currentTimeMillis()
    }

    override fun onStart() {
        super.onStart()
        if (lastBackgroundMillis > 0L && System.currentTimeMillis() - lastBackgroundMillis > 60_000L) {
            relockEpoch.value += 1
        }
        BankNotificationListener.ensureConnectedOrRecover(this)
    }

    override fun onResume() {
        super.onResume()
        AppUpdateManager.resumePendingInstallIfAllowed(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppUpdateManager.cleanupStaleApks(this)
        enableEdgeToEdge()
        if (intent?.getBooleanExtra(EXTRA_OPEN_ADD, false) == true) {
            openAddSignal.value = true
        }

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            var unlocked by rememberSaveable { mutableStateOf(false) }
            var showSetupGuideRevisit by rememberSaveable { mutableStateOf(false) }
            var previewThemeOverride by rememberSaveable { mutableStateOf<String?>(null) }

            LaunchedEffect(relockEpoch.value) {
                if (relockEpoch.value > 0 && (state.settings.pinCode.isNotEmpty() || state.settings.biometricEnabled)) {
                    unlocked = false
                }
            }

            val activeThemeKey = previewThemeOverride ?: state.settings.themeKey
            VeloTheme(themeKey = activeThemeKey) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.onBackground
                ) {
                    if (!state.settingsLoaded) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background)
                        )
                    } else if (!state.settings.onboardingCompleted || showSetupGuideRevisit) {
                        val isRevisit = state.settings.onboardingCompleted && showSetupGuideRevisit
                        OnboardingScreen(
                            settings = state.settings,
                            isRevisit = isRevisit,
                            onPreviewTheme = { key -> previewThemeOverride = key },
                            onPreviewLanguage = { tag ->
                                viewModel.setLanguageTag(tag)
                                LocaleHelper.applyLanguage(this@MainActivity, tag, this@MainActivity)
                            },
                            onComplete = { currency, languageTag, themeKey, paydayEnabled, paydayDay, initialBank, initialCash ->
                                previewThemeOverride = null
                                showSetupGuideRevisit = false
                                viewModel.completeOnboarding(
                                    currency = currency,
                                    languageTag = languageTag,
                                    themeKey = themeKey,
                                    paydayEnabled = paydayEnabled,
                                    paydayDay = paydayDay,
                                    initialBankBalance = initialBank,
                                    initialCashBalance = initialCash
                                )
                                LocaleHelper.applyLanguage(this@MainActivity, languageTag, this@MainActivity)
                            },
                            onDismissRevisit = {
                                previewThemeOverride = null
                                showSetupGuideRevisit = false
                            }
                        )
                    } else {
                        val hasSecurityLock = state.settings.pinCode.isNotEmpty() || state.settings.biometricEnabled
                        val requiresLock = hasSecurityLock && !unlocked

                        if (requiresLock) {
                            LaunchedEffect(state.settings.biometricEnabled, state.settings.pinCode) {
                                if (state.settings.biometricEnabled) {
                                    triggerBiometricPrompt(
                                        allowDeviceCredential = state.settings.pinCode.isEmpty(),
                                        onSuccess = { unlocked = true }
                                    )
                                }
                            }
                            LockScreen(
                                expectedPin = state.settings.pinCode,
                                biometricEnabled = state.settings.biometricEnabled,
                                onRequestBiometric = {
                                    triggerBiometricPrompt(
                                        allowDeviceCredential = state.settings.pinCode.isEmpty(),
                                        onSuccess = { unlocked = true }
                                    )
                                },
                                onUnlocked = { unlocked = true }
                            )
                        } else {
                            VeloMainScaffold(
                                viewModel = viewModel,
                                openAddImmediately = openAddSignal.value,
                                onConsumedOpenAdd = { openAddSignal.value = false },
                                onSecurityConfigured = { unlocked = true },
                                onOpenSetupGuide = { showSetupGuideRevisit = true },
                                onApplyLanguage = { tag ->
                                    viewModel.setLanguageTag(tag)
                                    LocaleHelper.applyLanguage(this@MainActivity, tag, this@MainActivity)
                                },
                                onVerifyBiometricForEnable = { onVerified ->
                                    triggerBiometricPrompt(
                                        allowDeviceCredential = true,
                                        onSuccess = onVerified
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_ADD, false)) {
            openAddSignal.value = true
        }
    }

    private fun triggerBiometricPrompt(
        allowDeviceCredential: Boolean,
        onSuccess: () -> Unit
    ) {
        runCatching {
            val executor = ContextCompat.getMainExecutor(this)
            val prompt = BiometricPrompt(
                this,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        onSuccess()
                    }
                }
            )
            val builder = BiometricPrompt.PromptInfo.Builder()
                .setTitle(getString(R.string.biometric_title))
                .setSubtitle(getString(R.string.biometric_subtitle))
            if (allowDeviceCredential && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
            } else {
                builder.setNegativeButtonText(
                    getString(if (allowDeviceCredential) R.string.action_cancel else R.string.biometric_use_pin)
                )
            }
            prompt.authenticate(builder.build())
        }
    }

    companion object {
        const val EXTRA_OPEN_ADD = "extra_open_add"
    }
}

@Composable
private fun VeloMainScaffold(
    viewModel: VeloViewModel,
    openAddImmediately: Boolean,
    onConsumedOpenAdd: () -> Unit,
    onSecurityConfigured: () -> Unit,
    onOpenSetupGuide: () -> Unit,
    onApplyLanguage: (String) -> Unit,
    onVerifyBiometricForEnable: (() -> Unit) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val updateState by AppUpdateManager.state.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val theme = LocalVeloTheme.current
    val haptic = LocalHapticFeedback.current
    var currentTab by rememberSaveable { mutableStateOf("home") }
    var previousTab by rememberSaveable { mutableStateOf("home") }
    var ledgerCategoryFilter by remember { mutableStateOf<String?>(null) }
    var showAddSheet by remember { mutableStateOf(false) }
    var showInboxSheet by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var addInitialType by remember { mutableStateOf("expense") }
    var editingTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var prefillAlert by remember { mutableStateOf<PendingNotificationEntity?>(null) }
    var prefillCategory by remember { mutableStateOf<String?>(null) }
    var prefillWalletId by remember { mutableStateOf<Long?>(null) }
    var activeGuideSection by remember { mutableStateOf<GuideSection?>(null) }
    var pendingStaleAdjCleanup by remember { mutableStateOf<BalanceSyncHelper.StaleAdjustmentMatch?>(null) }
    var activeRecap by remember { mutableStateOf<com.velo.spend.data.util.CycleRecapSummary?>(null) }
    var showPaydaySplitSheet by remember { mutableStateOf(false) }

    LaunchedEffect(state.settingsLoaded, state.settings.autoCheckUpdates) {
        if (state.settingsLoaded && state.settings.autoCheckUpdates) {
            viewModel.maybeAutoCheckUpdates()
        }
    }

    fun resetAddSheetState() {
        editingTx = null
        prefillAlert = null
        prefillCategory = null
        prefillWalletId = null
    }

    BackHandler(enabled = currentTab != "home") {
        currentTab = if (currentTab == "settings") previousTab else "home"
    }

    LaunchedEffect(openAddImmediately) {
        if (openAddImmediately) {
            resetAddSheetState()
            addInitialType = "expense"
            showAddSheet = true
            onConsumedOpenAdd()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        AnimatedContent(
            targetState = currentTab,
            transitionSpec = {
                fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(130))
            },
            label = "tab_transition",
            modifier = Modifier.fillMaxSize()
        ) { tab ->
            when (tab) {
                "home" -> DashboardScreen(
                    state = state,
                    onToggleHide = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.toggleHideBalances()
                    },
                    onToggleSpendableHero = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.toggleSpendableHero()
                    },
                    onOpenSettings = {
                        previousTab = currentTab
                        currentTab = "settings"
                    },
                    onOpenInbox = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showInboxSheet = true
                    },
                    onOpenTransactions = {
                        ledgerCategoryFilter = null
                        currentTab = "tx"
                    },
                    onInspectCategory = { catName ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.selectMonth(state.currentMonthIso)
                        ledgerCategoryFilter = catName
                        currentTab = "tx"
                    },
                    onOpenAnalytics = { currentTab = "analytics" },
                    onOpenPlanning = { currentTab = "planning" },
                    onQuickAdd = { initialType ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        resetAddSheetState()
                        addInitialType = initialType
                        showAddSheet = true
                    },
                    onEditTransaction = {
                        resetAddSheetState()
                        editingTx = it
                        showAddSheet = true
                    },
                    onSaveWallet = viewModel::saveWallet,
                    onReconcileWallet = viewModel::reconcileWalletBalance,
                    onDeleteWallet = viewModel::deleteWallet,
                    onDismissStarterChecklist = viewModel::dismissStarterChecklist,
                    onOpenGuide = { activeGuideSection = GuideSection.HOME },
                    updateState = updateState,
                    onOpenUpdateDialog = { showUpdateDialog = true },
                    onDismissUpdateBanner = viewModel::dismissUpdateBanner,
                    onOpenCycleRecap = { activeRecap = state.lastCompletedCycleRecap },
                    onDismissCycleRecap = viewModel::dismissCycleRecap,
                    onOpenPaydaySplit = { showPaydaySplitSheet = true }
                )
                "tx" -> TransactionsScreen(
                    state = state,
                    categoryFilter = ledgerCategoryFilter,
                    onClearCategoryFilter = { ledgerCategoryFilter = null },
                    onSelectMonth = { ym ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.selectMonth(ym)
                    },
                    onShiftMonth = { delta ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.shiftMonth(delta)
                    },
                    onEditTransaction = {
                        resetAddSheetState()
                        editingTx = it
                        showAddSheet = true
                    },
                    onQuickAdd = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        resetAddSheetState()
                        addInitialType = "expense"
                        showAddSheet = true
                    },
                    onOpenGuide = { activeGuideSection = GuideSection.LEDGER },
                    onDismissTip = { viewModel.dismissFeatureTip("ledger") }
                )
                "analytics" -> AnalyticsScreen(
                    state = state,
                    onSelectMonth = { ym ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.selectMonth(ym)
                    },
                    onShiftMonth = { delta ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.shiftMonth(delta)
                    },
                    onInspectCategory = { catName ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        ledgerCategoryFilter = catName
                        currentTab = "tx"
                    },
                    onQuickAdd = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        resetAddSheetState()
                        addInitialType = "expense"
                        showAddSheet = true
                    },
                    onOpenCycleRecap = { activeRecap = state.selectedCycleRecap },
                    onOpenGuide = { activeGuideSection = GuideSection.REPORTS },
                    onDismissTip = { viewModel.dismissFeatureTip("reports") }
                )
                "planning" -> PlanningScreen(
                    state = state,
                    onSelectMonth = { ym ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.selectMonth(ym)
                    },
                    onShiftMonth = { delta ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.shiftMonth(delta)
                    },
                    onSaveBudget = viewModel::saveBudget,
                    onDeleteBudget = viewModel::deleteBudget,
                    onSaveRecurring = viewModel::saveRecurring,
                    onDeleteRecurring = viewModel::deleteRecurring,
                    onLogRecurring = viewModel::logRecurringNow,
                    onSaveDebt = viewModel::saveDebt,
                    onDeleteDebt = viewModel::deleteDebt,
                    onPayDebt = { debt, amount, walletId, dateIso ->
                        viewModel.recordDebtPayment(debt, amount, walletId, dateIso)
                    },
                    onSaveGoal = viewModel::saveGoal,
                    onDeleteGoal = viewModel::deleteGoal,
                    onContributeGoal = viewModel::contributeGoal,
                    onOpenPaydaySplit = { showPaydaySplitSheet = true },
                    onOpenGuide = { activeGuideSection = GuideSection.PLAN },
                    onDismissTip = { viewModel.dismissFeatureTip("plan") }
                )
                "settings" -> SettingsScreen(
                    state = state,
                    repo = viewModel.repo,
                    matchWalletId = viewModel::matchWalletIdForBank,
                    onBack = { currentTab = previousTab },
                    onSelectTheme = { key ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.setTheme(key)
                    },
                    onSelectAppIcon = { key ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.setAppIcon(key)
                    },
                    onSelectCurrency = { code ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.setDefaultCurrency(code)
                    },
                    onSelectLanguage = { tag ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onApplyLanguage(tag)
                    },
                    onOpenSetupGuide = onOpenSetupGuide,
                    onOpenFeatureGuide = { activeGuideSection = GuideSection.MORE },
                    onSetPin = { pin ->
                        if (pin.isNotEmpty()) onSecurityConfigured()
                        viewModel.setPinCode(pin)
                    },
                    onSetBiometric = { enabled ->
                        if (enabled) {
                            onVerifyBiometricForEnable {
                                onSecurityConfigured()
                                viewModel.setBiometricEnabled(true)
                            }
                        } else {
                            viewModel.setBiometricEnabled(false)
                        }
                    },
                    onSetAutoApprove = viewModel::setAutoApproveNotif,
                    onSetBankPackageEnabled = viewModel::setBankPackageEnabled,
                    onAddCustomBankApp = viewModel::addCustomBankApp,
                    onRemoveCustomBankApp = viewModel::removeCustomBankApp,
                    onAddLogEntryAsDraft = viewModel::addCaptureLogEntryAsDraft,
                    onSetPaydayCycle = viewModel::setPaydayCycle,
                    onSetPaydayHolidayRegion = viewModel::setPaydayHolidayRegion,
                    onSetRemindersEnabled = viewModel::setRemindersEnabled,
                    onSimulateNotif = viewModel::simulateBankNotification,
                    onApproveNotif = viewModel::approveNotification,
                    onApproveNotifAsTransfer = viewModel::approveNotificationAsTransfer,
                    onApproveNotifAsDebt = viewModel::approveNotificationAsDebt,
                    onApproveNotifAsBill = viewModel::approveNotificationAsBill,
                    onSyncWalletBalance = viewModel::reconcileWalletBalance,
                    onMoveTransaction = viewModel::moveTransactionToWallet,
                    onDeleteTransaction = viewModel::deleteTransaction,
                    onEditNotifInQuickEntry = { alert, cat, wId ->
                        editingTx = null
                        prefillAlert = alert
                        prefillCategory = cat
                        prefillWalletId = wId
                        addInitialType = alert.detectedType
                        showAddSheet = true
                    },
                    onDismissNotif = viewModel::dismissNotification,
                    onDismissAllNotifs = viewModel::dismissAllNotifications,
                    onSaveCategory = viewModel::saveCategory,
                    onDeleteCategory = viewModel::deleteCategory,
                    updateState = updateState,
                    onSetAutoCheckUpdates = viewModel::setAutoCheckUpdates,
                    onCheckForUpdates = { viewModel.checkForUpdates(silent = false) },
                    onOpenUpdateDialog = { showUpdateDialog = true }
                )
            }
        }

        // Bottom Scrim + Floating Minimalist Dock (Zero text-bleed!)
        if (currentTab != "settings") {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.36f to MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
                            0.72f to MaterialTheme.colorScheme.background,
                            1.0f to MaterialTheme.colorScheme.background
                        )
                    )
                    .navigationBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 12.dp)
            ) {
                val addInteraction = remember { MutableInteractionSource() }
                val addPressed by addInteraction.collectIsPressedAsState()
                val addScale by animateFloatAsState(
                    targetValue = if (addPressed) 0.9f else 1f,
                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                    label = "add_orb_scale"
                )

                val dockShape = RoundedCornerShape(32.dp)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .then(
                            if (theme.isDark) {
                                Modifier.border(
                                    0.75.dp,
                                    Brush.verticalGradient(listOf(theme.specularTop, theme.specularBottom)),
                                    dockShape
                                )
                            } else {
                                Modifier.border(0.75.dp, theme.hairline, dockShape)
                            }
                        ),
                    color = MaterialTheme.colorScheme.surface,
                    shape = dockShape,
                    shadowElevation = if (theme.isDark) 0.dp else 4.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DockItem(
                            icon = Icons.Rounded.Home,
                            label = stringResource(R.string.nav_home),
                            selected = currentTab == "home",
                            onClick = {
                                if (currentTab != "home") {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    currentTab = "home"
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        DockItem(
                            icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                            label = stringResource(R.string.nav_ledger),
                            selected = currentTab == "tx",
                            onClick = {
                                if (currentTab != "tx") {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    currentTab = "tx"
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        // Center tactile jewel Add orb
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .graphicsLayer {
                                    scaleX = addScale
                                    scaleY = addScale
                                }
                                .clip(CircleShape)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            MaterialTheme.colorScheme.primary,
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.86f)
                                        )
                                    )
                                )
                                .border(
                                    0.75.dp,
                                    Brush.verticalGradient(
                                        listOf(Color.White.copy(alpha = 0.28f), Color.Transparent)
                                    ),
                                    CircleShape
                                )
                                .clickable(
                                    interactionSource = addInteraction,
                                    indication = null
                                ) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    resetAddSheetState()
                                    addInitialType = "expense"
                                    showAddSheet = true
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.cd_add_transaction),
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                        DockItem(
                            icon = Icons.Rounded.BarChart,
                            label = stringResource(R.string.nav_reports),
                            selected = currentTab == "analytics",
                            onClick = {
                                if (currentTab != "analytics") {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    currentTab = "analytics"
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        DockItem(
                            icon = Icons.Rounded.AccountBalanceWallet,
                            label = stringResource(R.string.nav_plan),
                            selected = currentTab == "planning",
                            onClick = {
                                if (currentTab != "planning") {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    currentTab = "planning"
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    if (showInboxSheet) {
        PendingAlertsSheet(
            state = state,
            matchWalletId = viewModel::matchWalletIdForBank,
            onDismiss = { showInboxSheet = false },
            onApprove = { alert, cat, wId, cleanNote ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.approveNotification(alert, cat, wId, cleanNote)
            },
            onApproveAsTransfer = { alert, fromId, toId, cleanNote ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.approveNotificationAsTransfer(alert, fromId, toId, cleanNote)
            },
            onLinkTransferPair = { out, inc, fromId, toId, note ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.linkNotificationsAsTransfer(out, inc, fromId, toId, note)
            },
            onApproveAsDebt = { alert, debt, wId ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.approveNotificationAsDebt(alert, debt, wId)
            },
            onApproveAsBill = { alert, bill, wId ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.approveNotificationAsBill(alert, bill, wId)
            },
            onApproveAll = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.approveAllPendingNotifications()
            },
            onSyncWalletBalance = viewModel::reconcileWalletBalance,
            onMoveTransaction = viewModel::moveTransactionToWallet,
            onDeleteTransaction = viewModel::deleteTransaction,
            onEditInQuickEntry = { alert, cat, wId ->
                showInboxSheet = false
                editingTx = null
                prefillAlert = alert
                prefillCategory = cat
                prefillWalletId = wId
                addInitialType = alert.detectedType
                showAddSheet = true
            },
            onDismissItem = viewModel::dismissNotification,
            onRestoreItem = viewModel::restoreNotification,
            onDismissAll = viewModel::dismissAllNotifications
        )
    }

    if (showAddSheet) {
        AddTransactionSheet(
            state = state,
            editing = editingTx,
            initialType = addInitialType,
            prefillAlert = prefillAlert,
            prefillCategory = prefillCategory,
            prefillWalletId = prefillWalletId,
            onDismiss = {
                showAddSheet = false
                resetAddSheetState()
            },
            onSave = { tx, feeAmount ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                val priorTx = editingTx
                if (tx.type == "transfer" && feeAmount > 0L) {
                    val feeCat = state.categories.firstOrNull {
                        it.name.contains("fee", ignoreCase = true)
                    }?.name ?: "Bills & Utilities"
                    viewModel.saveTransferWithFee(tx, feeAmount, feeCat)
                } else {
                    viewModel.saveTransaction(tx)
                }
                if (priorTx != null) {
                    val staleMatch = BalanceSyncHelper.findStaleAdjustmentAfterChange(
                        oldTx = priorTx,
                        newTx = tx,
                        allTransactions = state.transactions,
                        walletsById = state.walletsById
                    )
                    if (staleMatch != null) {
                        pendingStaleAdjCleanup = staleMatch
                    }
                }
                prefillAlert?.let { viewModel.dismissNotification(it) }
                resetAddSheetState()
                showAddSheet = false
            },
            onDelete = { tx ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.deleteTransaction(tx)
                val staleMatch = BalanceSyncHelper.findStaleAdjustmentAfterChange(
                    oldTx = tx,
                    newTx = null,
                    allTransactions = state.transactions,
                    walletsById = state.walletsById
                )
                if (staleMatch != null) {
                    pendingStaleAdjCleanup = staleMatch
                }
                resetAddSheetState()
                showAddSheet = false
            },
            onDuplicate = { tx ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                viewModel.duplicateTransaction(tx)
                resetAddSheetState()
                showAddSheet = false
            },
            onAddCategory = viewModel::addCategory,
            onOpenGuide = { activeGuideSection = GuideSection.LOGGING },
            onDismissTip = { viewModel.dismissFeatureTip("entry") }
        )
    }

    pendingStaleAdjCleanup?.let { match ->
        val stillExists = state.transactions.any { it.id == match.adjustment.id }
        if (!stillExists) {
            pendingStaleAdjCleanup = null
        } else {
            val signedAmt = formatMoney(
                match.adjustmentSignedImpact,
                match.adjustment.currency,
                showSign = true
            )
            AlertDialog(
                onDismissRequest = { pendingStaleAdjCleanup = null },
                title = { Text(stringResource(R.string.sync_cleanup_dialog_title)) },
                text = {
                    Text(
                        stringResource(
                            R.string.sync_cleanup_dialog_body,
                            signedAmt,
                            match.walletName,
                            match.adjustment.dateIso
                        )
                    )
                },
                confirmButton = {
                    Button(onClick = {
                        viewModel.deleteTransaction(match.adjustment)
                        pendingStaleAdjCleanup = null
                        Toast.makeText(
                            ctx,
                            ctx.getString(R.string.toast_removed_old_adjustment),
                            Toast.LENGTH_SHORT
                        ).show()
                    }) {
                        Text(stringResource(R.string.sync_cleanup_remove_btn))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingStaleAdjCleanup = null }) {
                        Text(stringResource(R.string.sync_cleanup_keep_btn))
                    }
                }
            )
        }
    }

    activeRecap?.let { recap ->
        CycleRecapSheet(
            recap = recap,
            state = state,
            onDismiss = { activeRecap = null }
        )
    }

    if (showPaydaySplitSheet) {
        PaydaySplitSheet(
            state = state,
            onDismiss = { showPaydaySplitSheet = false },
            onTransferNow = { fromId, toId, amount, note ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.logPaydayTransfer(fromId, toId, amount, note)
                Toast.makeText(ctx, ctx.getString(R.string.toast_payday_transfer_logged), Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (showUpdateDialog) {
        val activeRelease = when (val us = updateState) {
            is UpdateState.Available -> us.release
            is UpdateState.Downloading -> us.release
            is UpdateState.ReadyToInstall -> us.release
            is UpdateState.Error -> us.release
            else -> null
        }
        if (activeRelease != null) {
            AppUpdateDialog(
                updateState = updateState,
                release = activeRelease,
                onDismiss = { showUpdateDialog = false }
            )
        } else {
            showUpdateDialog = false
        }
    }

    activeGuideSection?.let { section ->
        FeatureGuideSheet(
            initialSection = section,
            onDismiss = { activeGuideSection = null },
            onQuickAction = { target ->
                when (target) {
                    GuideSection.LOGGING -> {
                        if (!showAddSheet) {
                            resetAddSheetState()
                            addInitialType = "expense"
                            showAddSheet = true
                        }
                    }
                    GuideSection.REPORTS -> {
                        showAddSheet = false
                        currentTab = "analytics"
                    }
                    GuideSection.PLAN -> {
                        showAddSheet = false
                        currentTab = "planning"
                    }
                    GuideSection.MORE -> {
                        showAddSheet = false
                        if (currentTab != "settings") {
                            previousTab = currentTab
                            currentTab = "settings"
                        }
                    }
                    else -> Unit
                }
            }
        )
    }
}

@Composable
private fun DockItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.58f)
    Column(
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Normal,
            color = tint
        )
        Spacer(Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .size(if (selected) 3.5.dp else 0.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
        )
    }
}
