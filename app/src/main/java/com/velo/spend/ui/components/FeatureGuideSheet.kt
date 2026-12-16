package com.velo.spend.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PieChartOutline
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.velo.spend.R
import com.velo.spend.ui.theme.LocalVeloTheme

enum class GuideSection(val key: String) {
    HOME("home"),
    LOGGING("entry"),
    LEDGER("ledger"),
    REPORTS("reports"),
    PLAN("plan"),
    MORE("more")
}

private data class GuideItemSpec(
    val icon: ImageVector,
    val titleRes: Int,
    val bodyRes: Int
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeatureGuideSheet(
    initialSection: GuideSection,
    onDismiss: () -> Unit,
    onQuickAction: ((GuideSection) -> Unit)? = null
) {
    val theme = LocalVeloTheme.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeSectionKey by rememberSaveable(initialSection) { mutableStateOf(initialSection.key) }
    val activeSection = GuideSection.entries.firstOrNull { it.key == activeSectionKey } ?: GuideSection.HOME
    val tabListState = rememberLazyListState()

    LaunchedEffect(activeSection) {
        val idx = GuideSection.entries.indexOf(activeSection).coerceAtLeast(0)
        tabListState.animateScrollToItem((idx - 1).coerceAtLeast(0))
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
                .padding(bottom = 18.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.guide_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.guide_sheet_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Horizontal Section Pills
            LazyRow(
                state = tabListState,
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(GuideSection.entries, key = { it.key }) { sec ->
                    val selected = sec == activeSection
                    Surface(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { activeSectionKey = sec.key },
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else theme.recessedSurface,
                        shape = CircleShape
                    ) {
                        Text(
                            text = stringResource(sectionTabLabel(sec)),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Scrollable Cards for Active Section
            val items = sectionItems(activeSection)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items.forEach { item ->
                    Surface(
                        color = theme.recessedSurface,
                        shape = RoundedCornerShape(15.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = stringResource(item.titleRes),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(item.bodyRes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                val actionLabelRes = if (activeSection == initialSection) null else sectionActionLabel(activeSection)
                if (actionLabelRes != null && onQuickAction != null) {
                    Spacer(Modifier.height(4.dp))
                    VeloTonalButton(
                        onClick = {
                            onDismiss()
                            onQuickAction(activeSection)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(actionLabelRes),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

private fun sectionTabLabel(section: GuideSection): Int = when (section) {
    GuideSection.HOME -> R.string.nav_home
    GuideSection.LOGGING -> R.string.guide_tab_logging
    GuideSection.LEDGER -> R.string.nav_ledger
    GuideSection.REPORTS -> R.string.nav_reports
    GuideSection.PLAN -> R.string.nav_plan
    GuideSection.MORE -> R.string.guide_tab_more
}

private fun sectionActionLabel(section: GuideSection): Int? = when (section) {
    GuideSection.LOGGING -> R.string.action_log_tx
    GuideSection.REPORTS -> R.string.guide_cta_open_reports
    GuideSection.PLAN -> R.string.guide_cta_open_plan
    GuideSection.MORE -> R.string.guide_cta_open_prefs
    else -> null
}

private fun sectionItems(section: GuideSection): List<GuideItemSpec> = when (section) {
    GuideSection.HOME -> listOf(
        GuideItemSpec(Icons.Rounded.Home, R.string.guide_home_hero_title, R.string.guide_home_hero_body),
        GuideItemSpec(Icons.Rounded.AccountBalanceWallet, R.string.guide_home_accounts_title, R.string.guide_home_accounts_body),
        GuideItemSpec(Icons.Rounded.Speed, R.string.guide_home_pace_title, R.string.guide_home_pace_body),
        GuideItemSpec(Icons.Rounded.NotificationsActive, R.string.guide_home_topbar_title, R.string.guide_home_topbar_body)
    )
    GuideSection.LOGGING -> listOf(
        GuideItemSpec(Icons.Rounded.Bolt, R.string.guide_log_calc_title, R.string.guide_log_calc_body),
        GuideItemSpec(Icons.Rounded.AutoAwesome, R.string.guide_log_habits_title, R.string.guide_log_habits_body),
        GuideItemSpec(Icons.Rounded.SwapHoriz, R.string.guide_log_transfer_title, R.string.guide_log_transfer_body),
        GuideItemSpec(Icons.AutoMirrored.Rounded.ReceiptLong, R.string.guide_log_meta_title, R.string.guide_log_meta_body)
    )
    GuideSection.LEDGER -> listOf(
        GuideItemSpec(Icons.Rounded.Search, R.string.guide_ledger_search_title, R.string.guide_ledger_search_body),
        GuideItemSpec(Icons.Rounded.CalendarMonth, R.string.guide_ledger_cycles_title, R.string.guide_ledger_cycles_body),
        GuideItemSpec(Icons.Rounded.FilterList, R.string.guide_ledger_filters_title, R.string.guide_ledger_filters_body),
        GuideItemSpec(Icons.Rounded.Edit, R.string.guide_ledger_edit_title, R.string.guide_ledger_edit_body)
    )
    GuideSection.REPORTS -> listOf(
        GuideItemSpec(Icons.Rounded.Speed, R.string.guide_rep_metrics_title, R.string.guide_rep_metrics_body),
        GuideItemSpec(Icons.Rounded.BarChart, R.string.guide_rep_movers_title, R.string.guide_rep_movers_body),
        GuideItemSpec(Icons.Rounded.CalendarMonth, R.string.guide_rep_heatmap_title, R.string.guide_rep_heatmap_body),
        GuideItemSpec(Icons.Rounded.PieChartOutline, R.string.guide_rep_donut_title, R.string.guide_rep_donut_body),
        GuideItemSpec(Icons.AutoMirrored.Rounded.ShowChart, R.string.guide_rep_trends_title, R.string.guide_rep_trends_body)
    )
    GuideSection.PLAN -> listOf(
        GuideItemSpec(Icons.Rounded.PieChartOutline, R.string.guide_plan_budgets_title, R.string.guide_plan_budgets_body),
        GuideItemSpec(Icons.Rounded.Repeat, R.string.guide_plan_bills_title, R.string.guide_plan_bills_body),
        GuideItemSpec(Icons.Rounded.Handshake, R.string.guide_plan_debts_title, R.string.guide_plan_debts_body),
        GuideItemSpec(Icons.Rounded.Flag, R.string.guide_plan_goals_title, R.string.guide_plan_goals_body)
    )
    GuideSection.MORE -> listOf(
        GuideItemSpec(Icons.Rounded.NotificationsActive, R.string.guide_more_bank_title, R.string.guide_more_bank_body),
        GuideItemSpec(Icons.Rounded.CurrencyExchange, R.string.guide_more_fx_title, R.string.guide_more_fx_body),
        GuideItemSpec(Icons.Rounded.Widgets, R.string.guide_more_widget_title, R.string.guide_more_widget_body),
        GuideItemSpec(Icons.Rounded.Lock, R.string.guide_more_backup_title, R.string.guide_more_backup_body)
    )
}
