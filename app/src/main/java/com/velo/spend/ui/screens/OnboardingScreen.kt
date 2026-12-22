package com.velo.spend.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.velo.spend.R
import com.velo.spend.data.prefs.AppSettings
import com.velo.spend.data.util.CurrencyRegistry
import com.velo.spend.data.util.HolidayCalendar
import com.velo.spend.data.util.LocaleHelper
import com.velo.spend.data.util.PaydayCycle
import com.velo.spend.ui.components.VeloBrandMark
import com.velo.spend.ui.components.VeloCard
import com.velo.spend.ui.components.VeloMoneyOutlinedField
import com.velo.spend.ui.components.VeloSegmentedControl
import com.velo.spend.ui.components.VeloTonalButton
import com.velo.spend.ui.theme.LocalVeloTheme
import com.velo.spend.ui.theme.VeloThemes
import java.time.LocalDate
import java.util.Locale

private const val TOTAL_STEPS = 4

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    settings: AppSettings,
    isRevisit: Boolean = false,
    onPreviewTheme: (String) -> Unit,
    onPreviewLanguage: (String) -> Unit,
    onComplete: (
        currency: String,
        languageTag: String,
        themeKey: String,
        paydayEnabled: Boolean,
        paydayDay: Int,
        initialBankBalance: Long,
        initialCashBalance: Long
    ) -> Unit,
    onDismissRevisit: () -> Unit = {}
) {
    val theme = LocalVeloTheme.current
    val haptic = LocalHapticFeedback.current
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val activeLocale = LocaleHelper.activeLocale(ctx)

    var step by rememberSaveable { mutableIntStateOf(0) }
    var selectedLang by rememberSaveable { mutableStateOf(settings.languageTag) }
    var selectedCurrency by rememberSaveable {
        mutableStateOf(
            if (isRevisit) settings.defaultCurrency
            else CurrencyRegistry.suggestedCurrencyForLocale(Locale.getDefault())
        )
    }
    var selectedTheme by rememberSaveable { mutableStateOf(settings.themeKey) }
    var paydayEnabled by rememberSaveable {
        mutableStateOf(if (isRevisit) settings.paydayCycleEnabled else false)
    }
    var paydayDay by rememberSaveable { mutableIntStateOf(settings.paydayDay) }
    var bankBalanceInput by rememberSaveable { mutableStateOf("") }
    var cashBalanceInput by rememberSaveable { mutableStateOf("") }
    var showNotifDisclosure by remember { mutableStateOf(false) }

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

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
    )
    val selectedSpec = remember(selectedCurrency) { CurrencyRegistry.get(selectedCurrency) }
    val progressAnim by animateFloatAsState(
        targetValue = (step + 1).toFloat() / TOTAL_STEPS.toFloat(),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "onboarding_progress"
    )

    fun finishSetup() {
        val bankMinor = if (isRevisit) 0L else (CurrencyRegistry.parseInputToMinor(bankBalanceInput, selectedCurrency) ?: 0L)
        val cashMinor = if (isRevisit) 0L else (CurrencyRegistry.parseInputToMinor(cashBalanceInput, selectedCurrency) ?: 0L)
        onComplete(
            selectedCurrency,
            selectedLang,
            selectedTheme,
            paydayEnabled,
            paydayDay,
            bankMinor,
            cashMinor
        )
    }

    BackHandler(enabled = step > 0 || isRevisit) {
        if (step > 0) {
            step -= 1
        } else if (isRevisit) {
            onDismissRevisit()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Subtle editorial top glow
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            theme.ambientGlow.copy(alpha = if (theme.isDark) 0.10f else 0.16f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(modifier = Modifier.fillMaxSize()) {
            // Fixed Top Bar + Animated Step Progress
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        VeloBrandMark(
                            size = 36.dp,
                            iconKey = settings.appIconKey,
                            useAppTheme = true
                        )
                        Surface(
                            color = theme.recessedSurface,
                            shape = CircleShape
                        ) {
                            Text(
                                text = stringResource(R.string.onboarding_step_counter, step + 1, TOTAL_STEPS),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    TextButton(
                        onClick = {
                            if (isRevisit) onDismissRevisit() else finishSetup()
                        }
                    ) {
                        Text(
                            text = stringResource(if (isRevisit) R.string.action_close else R.string.onboarding_skip),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.5.dp)
                        .clip(CircleShape)
                        .background(theme.recessedSurface)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progressAnim)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }

            // Animated Step Body
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    val forward = targetState > initialState
                    (slideInHorizontally(tween(240)) { if (forward) it / 4 else -it / 4 } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(180)) { if (forward) -it / 5 else it / 5 } + fadeOut(tween(160)))
                },
                label = "onboarding_step_content",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { currentStep ->
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    when (currentStep) {
                        // STEP 1: Language & Look
                        0 -> {
                            item(key = "s0_hdr") {
                                StepHeader(
                                    title = stringResource(R.string.onboarding_title),
                                    subtitle = stringResource(R.string.onboarding_s1_subtitle)
                                )
                            }
                            item(key = "s0_lang") {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = stringResource(R.string.onboarding_step_language),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        LocaleHelper.supportedLanguages.forEach { opt ->
                                            val label = opt.nativeLabel.ifBlank { stringResource(R.string.settings_language_system) }
                                            FilterChip(
                                                selected = selectedLang == opt.tag,
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    selectedLang = opt.tag
                                                    onPreviewLanguage(opt.tag)
                                                },
                                                colors = chipColors,
                                                label = { Text(label) }
                                            )
                                        }
                                    }
                                }
                            }
                            item(key = "s0_theme") {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = stringResource(R.string.onboarding_step_theme),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    val themeListState = rememberLazyListState(
                                        initialFirstVisibleItemIndex = VeloThemes.indexOfFirst { it.key == selectedTheme }.coerceAtLeast(0)
                                    )
                                    LazyRow(
                                        state = themeListState,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        items(VeloThemes, key = { it.key }) { spec ->
                                            val active = selectedTheme == spec.key
                                            Surface(
                                                modifier = Modifier
                                                    .width(148.dp)
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .border(
                                                        width = if (active) 1.5.dp else 0.75.dp,
                                                        color = if (active) MaterialTheme.colorScheme.primary else theme.hairline,
                                                        shape = RoundedCornerShape(16.dp)
                                                    )
                                                    .clickable {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        selectedTheme = spec.key
                                                        onPreviewTheme(spec.key)
                                                    },
                                                color = spec.scheme.surface,
                                                shape = RoundedCornerShape(16.dp)
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(12.dp),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(22.dp)
                                                                .clip(CircleShape)
                                                                .background(spec.scheme.background)
                                                                .border(1.dp, spec.scheme.primary, CircleShape),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(8.dp)
                                                                    .clip(CircleShape)
                                                                    .background(spec.scheme.primary)
                                                            )
                                                        }
                                                        if (active) {
                                                            Icon(
                                                                Icons.Rounded.Check,
                                                                contentDescription = stringResource(R.string.cd_selected),
                                                                tint = spec.scheme.primary,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        text = spec.name,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = spec.scheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            item(key = "s0_privacy") {
                                Surface(
                                    color = theme.recessedSurface,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Shield,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.onboarding_privacy_detail),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        // STEP 2: Currency & Optional Starting Balances
                        1 -> {
                            item(key = "s1_hdr") {
                                StepHeader(
                                    title = stringResource(
                                        if (isRevisit) R.string.onboarding_s2_title_revisit
                                        else R.string.onboarding_s2_title
                                    ),
                                    subtitle = stringResource(
                                        if (isRevisit) R.string.onboarding_s2_subtitle_revisit
                                        else R.string.onboarding_s2_subtitle
                                    )
                                )
                            }
                            item(key = "s1_currency") {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = stringResource(R.string.onboarding_step_currency),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "${selectedSpec.code} · ${selectedSpec.displayName(activeLocale)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    VeloCard {
                                        FlowRow(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            CurrencyRegistry.all.forEach { spec ->
                                                val active = selectedCurrency == spec.code
                                                Surface(
                                                    modifier = Modifier
                                                        .clip(CircleShape)
                                                        .border(
                                                            width = if (active) 1.25.dp else 0.6.dp,
                                                            color = if (active) MaterialTheme.colorScheme.primary else theme.hairline,
                                                            shape = CircleShape
                                                        )
                                                        .clickable {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            if (selectedCurrency != spec.code) {
                                                                selectedCurrency = spec.code
                                                                bankBalanceInput = ""
                                                                cashBalanceInput = ""
                                                            }
                                                        },
                                                    color = if (active) MaterialTheme.colorScheme.primaryContainer else theme.recessedSurface,
                                                    shape = CircleShape
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                    ) {
                                                        Text(
                                                            text = spec.code,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                                            color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                                        )
                                                        Text(
                                                            text = spec.symbol,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            if (!isRevisit) {
                                item(key = "s1_balances") {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = stringResource(R.string.onboarding_s2_balances_hdr),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        VeloCard {
                                            Column(
                                                modifier = Modifier.padding(16.dp),
                                                verticalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.onboarding_s2_balances_hint),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                VeloMoneyOutlinedField(
                                                    value = bankBalanceInput,
                                                    onValueChange = { bankBalanceInput = it },
                                                    label = stringResource(R.string.onboarding_s2_bank_label),
                                                    currency = selectedCurrency
                                                )
                                                VeloMoneyOutlinedField(
                                                    value = cashBalanceInput,
                                                    onValueChange = { cashBalanceInput = it },
                                                    label = stringResource(R.string.onboarding_s2_cash_label),
                                                    currency = selectedCurrency
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // STEP 3: Budget Cycle with Live Window Preview
                        2 -> {
                            item(key = "s2_hdr") {
                                StepHeader(
                                    title = stringResource(R.string.onboarding_s3_title),
                                    subtitle = stringResource(R.string.onboarding_s3_subtitle)
                                )
                            }
                            item(key = "s2_cycle") {
                                VeloCard {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        VeloSegmentedControl(
                                            options = listOf(
                                                "calendar" to stringResource(R.string.onboarding_cycle_calendar),
                                                "payday" to stringResource(R.string.onboarding_cycle_payday)
                                            ),
                                            selectedKey = if (paydayEnabled) "payday" else "calendar",
                                            onSelect = { paydayEnabled = (it == "payday") }
                                        )
                                        Text(
                                            text = stringResource(
                                                if (paydayEnabled) R.string.onboarding_cycle_hint_payday
                                                else R.string.onboarding_cycle_hint_calendar
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        AnimatedVisibility(visible = paydayEnabled) {
                                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(
                                                    text = stringResource(R.string.onboarding_s3_payday_label),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    val lang = activeLocale.language.lowercase(Locale.US)
                                                    listOf(5, 10, 15, 20, 25, 28).forEach { d ->
                                                        val lbl = when (lang) {
                                                            "en" -> {
                                                                val sfx = when (d) {
                                                                    1, 21 -> "st"
                                                                    2, 22 -> "nd"
                                                                    3, 23 -> "rd"
                                                                    else -> "th"
                                                                }
                                                                "$d$sfx"
                                                            }
                                                            "ja", "zh" -> "${d}日"
                                                            "ko" -> "${d}일"
                                                            else -> "$d"
                                                        }
                                                        FilterChip(
                                                            selected = paydayDay == d,
                                                            onClick = {
                                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                paydayDay = d
                                                            },
                                                            colors = chipColors,
                                                            label = { Text(lbl) }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            item(key = "s2_preview") {
                                val today = remember { LocalDate.now() }
                                val previewCal = remember(selectedCurrency) {
                                    if (selectedCurrency.equals("VND", ignoreCase = true)) HolidayCalendar.VIETNAM
                                    else HolidayCalendar.suggestedForLocale(Locale.getDefault())
                                }
                                val previewKey = remember(today, paydayEnabled, paydayDay, previewCal) {
                                    PaydayCycle.cycleKeyForDate(today, paydayEnabled, paydayDay, shiftBusinessDay = true, calendar = previewCal)
                                }
                                val previewWindow = remember(previewKey, paydayEnabled, paydayDay, previewCal) {
                                    PaydayCycle.windowForKey(previewKey, paydayEnabled, paydayDay, shiftBusinessDay = true, calendar = previewCal)
                                }
                                val previewTitle = remember(previewKey, paydayEnabled, paydayDay, activeLocale, previewCal) {
                                    PaydayCycle.formatCycleTitle(previewKey, paydayEnabled, paydayDay, shiftBusinessDay = true, locale = activeLocale, calendar = previewCal)
                                }
                                val previewDaysLeft = remember(today, previewWindow) {
                                    PaydayCycle.daysLeftInWindow(today, previewWindow)
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (theme.isDark) 0.55f else 0.72f),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Rounded.CalendarMonth,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = stringResource(R.string.onboarding_s3_preview_label),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = stringResource(R.string.onboarding_s3_preview_value, previewTitle, previewDaysLeft),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // STEP 4: Everyday Shortcuts & Optional Bank Capture
                        3 -> {
                            item(key = "s3_hdr") {
                                StepHeader(
                                    title = stringResource(R.string.onboarding_s4_title),
                                    subtitle = stringResource(R.string.onboarding_s4_subtitle)
                                )
                            }
                            item(key = "s3_quick") {
                                ShortcutInfoCard(
                                    icon = Icons.Rounded.Bolt,
                                    title = stringResource(R.string.onboarding_s4_quick_title),
                                    body = stringResource(R.string.onboarding_s4_quick_body)
                                )
                            }
                            item(key = "s3_bank") {
                                val isVnd = selectedCurrency.equals("VND", ignoreCase = true)
                                VeloCard {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .clip(RoundedCornerShape(11.dp))
                                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    Icons.Rounded.NotificationsActive,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.onboarding_s4_bank_title),
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    if (notifAccessGranted) {
                                                        Surface(
                                                            color = theme.incomeColor.copy(alpha = 0.14f),
                                                            shape = CircleShape
                                                        ) {
                                                            Row(
                                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                            ) {
                                                                Icon(
                                                                    Icons.Rounded.CheckCircle,
                                                                    contentDescription = null,
                                                                    tint = theme.incomeColor,
                                                                    modifier = Modifier.size(12.dp)
                                                                )
                                                                Text(
                                                                    text = stringResource(R.string.onboarding_s4_bank_enabled),
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = theme.incomeColor
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                                Spacer(Modifier.height(2.dp))
                                                Text(
                                                    text = stringResource(
                                                        if (isVnd) R.string.onboarding_s4_bank_body_vnd
                                                        else R.string.onboarding_s4_bank_body_other
                                                    ),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        if (!notifAccessGranted) {
                                            VeloTonalButton(
                                                onClick = { showNotifDisclosure = true },
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.onboarding_s4_bank_cta),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold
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

            // Sticky Bottom Navigation Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (step > 0) {
                    OutlinedButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            step -= 1
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.onboarding_back))
                    }
                }
                Button(
                    onClick = {
                        if (step < TOTAL_STEPS - 1) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            step += 1
                        } else {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            finishSetup()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                ) {
                    val ctaText = when {
                        step < TOTAL_STEPS - 1 -> stringResource(R.string.onboarding_next)
                        isRevisit -> stringResource(R.string.action_save)
                        else -> stringResource(R.string.onboarding_get_started)
                    }
                    Text(
                        text = ctaText,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (step < TOTAL_STEPS - 1) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    if (showNotifDisclosure) {
        AlertDialog(
            onDismissRequest = { showNotifDisclosure = false },
            title = { Text(stringResource(R.string.notif_disclosure_title)) },
            text = {
                Text(
                    text = stringResource(R.string.notif_disclosure_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showNotifDisclosure = false
                        runCatching {
                            ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                        }
                    }
                ) {
                    Text(stringResource(R.string.notif_disclosure_open))
                }
            },
            dismissButton = {
                TextButton(onClick = { showNotifDisclosure = false }) {
                    Text(stringResource(R.string.onboarding_later))
                }
            }
        )
    }
}

@Composable
private fun StepHeader(
    title: String,
    subtitle: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ShortcutInfoCard(
    icon: ImageVector,
    title: String,
    body: String
) {
    VeloCard {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
