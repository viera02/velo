package com.velo.spend.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.velo.spend.R
import com.velo.spend.data.prefs.AppSettings
import com.velo.spend.data.util.CurrencyRegistry
import com.velo.spend.data.util.LocaleHelper
import com.velo.spend.ui.components.VeloBrandMark
import com.velo.spend.ui.components.VeloCard
import com.velo.spend.ui.components.VeloSegmentedControl
import com.velo.spend.ui.theme.LocalVeloTheme
import com.velo.spend.ui.theme.VeloThemes
import java.util.Locale

private fun suggestedCurrencyForLocale(locale: Locale): String {
    val country = locale.country.uppercase(Locale.US)
    val lang = locale.language.lowercase(Locale.US)
    return when {
        country == "VN" || lang == "vi" -> "VND"
        country == "JP" || lang == "ja" -> "JPY"
        country == "KR" || lang == "ko" -> "KRW"
        country == "GB" -> "GBP"
        country == "SG" -> "SGD"
        country == "AU" -> "AUD"
        country == "CA" -> "CAD"
        country == "TH" || lang == "th" -> "THB"
        country == "CN" -> "CNY"
        country == "ID" || lang == "id" -> "IDR"
        country in setOf("DE", "FR", "IT", "ES", "NL", "BE", "AT", "PT", "IE", "FI", "GR") -> "EUR"
        country == "US" -> "USD"
        else -> "USD"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    settings: AppSettings,
    isRevisit: Boolean = false,
    onPreviewTheme: (String) -> Unit,
    onPreviewLanguage: (String) -> Unit,
    onComplete: (currency: String, languageTag: String, themeKey: String, paydayEnabled: Boolean, paydayDay: Int) -> Unit,
    onDismissRevisit: () -> Unit = {}
) {
    val theme = LocalVeloTheme.current
    val haptic = LocalHapticFeedback.current
    val ctx = LocalContext.current
    val activeLocale = LocaleHelper.activeLocale(ctx)

    var selectedLang by rememberSaveable { mutableStateOf(settings.languageTag) }
    var selectedCurrency by rememberSaveable {
        mutableStateOf(
            if (isRevisit) settings.defaultCurrency
            else suggestedCurrencyForLocale(Locale.getDefault())
        )
    }
    var selectedTheme by rememberSaveable { mutableStateOf(settings.themeKey) }
    var paydayEnabled by rememberSaveable {
        mutableStateOf(if (isRevisit) settings.paydayCycleEnabled else false)
    }
    var paydayDay by rememberSaveable { mutableIntStateOf(settings.paydayDay) }

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
    )
    val selectedSpec = remember(selectedCurrency) { CurrencyRegistry.get(selectedCurrency) }

    BackHandler(enabled = isRevisit) {
        onDismissRevisit()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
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
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                item(key = "header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VeloBrandMark(
                            size = 44.dp,
                            iconKey = settings.appIconKey,
                            useAppTheme = true
                        )
                        TextButton(
                            onClick = {
                                if (isRevisit) {
                                    onDismissRevisit()
                                } else {
                                    onComplete(selectedCurrency, selectedLang, selectedTheme, paydayEnabled, paydayDay)
                                }
                            }
                        ) {
                            Text(
                                text = stringResource(if (isRevisit) R.string.action_close else R.string.onboarding_skip),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.onboarding_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.onboarding_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // 1. Language
                item(key = "lang") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.onboarding_step_language),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        VeloSegmentedControl(
                            options = listOf(
                                "" to stringResource(R.string.settings_language_system),
                                "en" to "English",
                                "vi" to "Tiếng Việt"
                            ),
                            selectedKey = selectedLang,
                            onSelect = { tag ->
                                selectedLang = tag
                                onPreviewLanguage(tag)
                            }
                        )
                    }
                }

                // 2. Base Currency
                item(key = "currency") {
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
                                                selectedCurrency = spec.code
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

                // 3. Appearance (live theme preview)
                item(key = "theme") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.onboarding_step_theme),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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

                // 4. Budget Cycle
                item(key = "cycle") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.onboarding_step_cycle),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        VeloCard {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        val isVi = activeLocale.language.equals("vi", ignoreCase = true)
                                        listOf(5, 10, 15, 20, 25, 28).forEach { d ->
                                            val lbl = if (isVi) {
                                                "$d"
                                            } else {
                                                val sfx = when (d) {
                                                    1, 21 -> "st"
                                                    2, 22 -> "nd"
                                                    3, 23 -> "rd"
                                                    else -> "th"
                                                }
                                                "$d$sfx"
                                            }
                                            FilterChip(
                                                selected = paydayDay == d,
                                                onClick = { paydayDay = d },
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
            }

            // Sticky Bottom CTA
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onComplete(selectedCurrency, selectedLang, selectedTheme, paydayEnabled, paydayDay)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    Text(
                        text = stringResource(if (isRevisit) R.string.action_save else R.string.onboarding_get_started),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = stringResource(R.string.onboarding_privacy_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
