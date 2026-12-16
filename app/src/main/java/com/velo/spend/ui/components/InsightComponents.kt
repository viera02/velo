package com.velo.spend.ui.components

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.velo.spend.R
import com.velo.spend.data.util.BudgetInsight
import com.velo.spend.data.util.CashflowInsight
import com.velo.spend.data.util.CategoryLocalization
import com.velo.spend.data.util.HeatmapInsight
import com.velo.spend.data.util.HomePaceInsight
import com.velo.spend.data.util.InsightTone
import com.velo.spend.data.util.LocaleHelper
import com.velo.spend.data.util.MoversInsight
import com.velo.spend.data.util.NetWorthInsight
import com.velo.spend.ui.theme.LocalVeloTheme
import java.time.DayOfWeek
import java.time.format.TextStyle

@Composable
fun InsightStrip(
    text: String,
    tone: InsightTone,
    modifier: Modifier = Modifier
) {
    val theme = LocalVeloTheme.current
    val warningColor = if (theme.isDark) Color(0xFFE5A93B) else Color(0xFFC27A14)
    val accentColor = when (tone) {
        InsightTone.POSITIVE -> theme.incomeColor
        InsightTone.WARNING -> warningColor
        InsightTone.NEUTRAL -> MaterialTheme.colorScheme.primary
    }
    val icon = when (tone) {
        InsightTone.POSITIVE -> Icons.Rounded.CheckCircleOutline
        InsightTone.WARNING -> Icons.AutoMirrored.Rounded.TrendingUp
        InsightTone.NEUTRAL -> Icons.Rounded.Info
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(theme.recessedSurface.copy(alpha = if (theme.isDark) 0.9f else 0.95f))
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(15.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            lineHeight = 17.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun GuideIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    IconButton(
        onClick = onClick,
        modifier = modifier.size(34.dp)
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
            contentDescription = stringResource(R.string.cd_feature_guide),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
fun DismissibleTipBanner(
    text: String,
    onOpenGuide: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalVeloTheme.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (theme.isDark) 0.52f else 0.72f))
            .clickable { onOpenGuide() }
            .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Lightbulb,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            lineHeight = 16.sp,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = stringResource(R.string.guide_tip_learn_more),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .clip(CircleShape)
                .clickable { onOpenGuide() }
                .padding(horizontal = 6.dp, vertical = 4.dp)
        )
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.size(28.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.action_close),
                tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.65f),
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    body: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    VeloCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(14.dp))
                VeloTonalButton(onClick = onAction) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@Composable
fun resolveHomePaceText(
    insight: HomePaceInsight,
    currency: String,
    hide: Boolean
): String {
    val ctx = LocalContext.current
    fun amt(v: Long): String = if (hide) "••••" else formatCompactMoney(v, currency)
    return when (insight) {
        is HomePaceInsight.NoSpendingYet ->
            ctx.getString(R.string.insight_home_no_spend)
        is HomePaceInsight.SpendingLower ->
            if (hide) ctx.getString(R.string.insight_home_lower_hidden, insight.pctLower)
            else ctx.getString(R.string.insight_home_lower, insight.pctLower, amt(insight.savedMinor))
        is HomePaceInsight.SpendingOnPace ->
            if (insight.dailyAllowanceMinor != null && !hide) {
                ctx.getString(R.string.insight_home_on_pace_daily, amt(insight.dailyAllowanceMinor), insight.daysLeft)
            } else {
                ctx.getString(R.string.insight_home_on_pace, insight.daysLeft)
            }
        is HomePaceInsight.SpendingHigher -> {
            val catLabel = insight.topCategory?.let { CategoryLocalization.display(ctx, it) }
            when {
                hide && catLabel != null ->
                    ctx.getString(R.string.insight_home_higher_hidden_cat, catLabel)
                hide ->
                    ctx.getString(R.string.insight_home_higher_hidden)
                insight.showFlatOnly && catLabel != null ->
                    ctx.getString(R.string.insight_home_higher_flat_cat, amt(insight.extraMinor), catLabel)
                insight.showFlatOnly ->
                    ctx.getString(R.string.insight_home_higher_flat, amt(insight.extraMinor))
                catLabel != null ->
                    ctx.getString(R.string.insight_home_higher_pct_cat, insight.pctHigher, catLabel)
                else ->
                    ctx.getString(R.string.insight_home_higher_pct, insight.pctHigher, amt(insight.extraMinor))
            }
        }
        is HomePaceInsight.SafeDailyOnly ->
            if (hide) ctx.getString(R.string.insight_home_daily_hidden, insight.daysLeft)
            else ctx.getString(R.string.insight_home_daily, amt(insight.dailyAllowanceMinor), insight.daysLeft)
        is HomePaceInsight.OverBudget ->
            if (hide) ctx.getString(R.string.insight_home_over_budget_hidden, insight.daysLeft)
            else ctx.getString(R.string.insight_home_over_budget, amt(insight.overMinor), insight.daysLeft)
    }
}

@Composable
fun resolveMoversText(
    insight: MoversInsight,
    currency: String,
    hide: Boolean
): String {
    val ctx = LocalContext.current
    fun amt(v: Long): String = if (hide) "••••" else formatCompactMoney(v, currency)
    fun cat(c: String): String = CategoryLocalization.display(ctx, c)
    return when (insight) {
        is MoversInsight.DropAndRise ->
            if (hide) ctx.getString(R.string.insight_movers_both_hidden, cat(insight.downCategory), cat(insight.upCategory))
            else ctx.getString(
                R.string.insight_movers_both,
                amt(insight.downMinor),
                cat(insight.downCategory),
                amt(insight.upMinor),
                cat(insight.upCategory)
            )
        is MoversInsight.OnlyDrop ->
            if (hide) ctx.getString(R.string.insight_movers_drop_hidden, cat(insight.downCategory))
            else ctx.getString(R.string.insight_movers_drop, amt(insight.downMinor), cat(insight.downCategory))
        is MoversInsight.OnlyRise ->
            if (hide) ctx.getString(R.string.insight_movers_rise_hidden, cat(insight.upCategory))
            else ctx.getString(R.string.insight_movers_rise, cat(insight.upCategory), amt(insight.upMinor))
    }
}

@Composable
fun resolveCashflowText(
    insight: CashflowInsight,
    currency: String,
    hide: Boolean
): String {
    val ctx = LocalContext.current
    fun amt(v: Long): String = if (hide) "••••" else formatCompactMoney(v, currency)
    return when (insight) {
        is CashflowInsight.BestSavingsRate ->
            ctx.getString(R.string.insight_cashflow_best, insight.savingsRatePct, insight.cycleCount)
        is CashflowInsight.PositiveSavings ->
            if (hide) ctx.getString(R.string.insight_cashflow_saved_hidden, insight.savingsRatePct)
            else ctx.getString(R.string.insight_cashflow_saved, insight.savingsRatePct, amt(insight.keptMinor))
        is CashflowInsight.OverIncome -> {
            val catLabel = insight.topCategory?.let { CategoryLocalization.display(ctx, it) }
            when {
                hide && catLabel != null -> ctx.getString(R.string.insight_cashflow_over_hidden_cat, catLabel)
                hide -> ctx.getString(R.string.insight_cashflow_over_hidden)
                catLabel != null -> ctx.getString(R.string.insight_cashflow_over_cat, amt(insight.shortfallMinor), catLabel)
                else -> ctx.getString(R.string.insight_cashflow_over, amt(insight.shortfallMinor))
            }
        }
        is CashflowInsight.SpendOnlyCycle ->
            if (hide) ctx.getString(R.string.insight_cashflow_spend_only_hidden)
            else ctx.getString(R.string.insight_cashflow_spend_only, amt(insight.spentMinor))
    }
}

@Composable
fun resolveNetWorthText(
    insight: NetWorthInsight,
    currency: String,
    hide: Boolean
): String {
    val ctx = LocalContext.current
    fun amt(v: Long): String = if (hide) "••••" else formatCompactMoney(v, currency)
    return when (insight) {
        is NetWorthInsight.GrowthStreak ->
            if (hide) ctx.getString(R.string.insight_nw_streak_hidden, insight.streakCount)
            else ctx.getString(R.string.insight_nw_streak, insight.streakCount, amt(insight.deltaMinor))
        is NetWorthInsight.UpFromPrev ->
            if (hide) ctx.getString(R.string.insight_nw_up_hidden)
            else ctx.getString(R.string.insight_nw_up, amt(insight.deltaMinor))
        is NetWorthInsight.DownFromPrev ->
            if (hide) ctx.getString(R.string.insight_nw_down_hidden)
            else ctx.getString(R.string.insight_nw_down, amt(insight.deltaMinor))
        is NetWorthInsight.HeldSteady ->
            ctx.getString(R.string.insight_nw_steady)
    }
}

@Composable
fun resolveHeatmapText(insight: HeatmapInsight): String {
    val ctx = LocalContext.current
    val locale = LocaleHelper.activeLocale(ctx)
    return when (insight) {
        is HeatmapInsight.WeekendHeavy ->
            ctx.getString(R.string.insight_heatmap_weekend, insight.weekendPct)
        is HeatmapInsight.WeekdayHeavy ->
            ctx.getString(R.string.insight_heatmap_weekday, insight.weekdayPct)
        is HeatmapInsight.PeakWeekday ->
            ctx.getString(R.string.insight_heatmap_peak_day, localizedDayOfWeekName(ctx, insight.dayOfWeek, locale))
    }
}

private fun localizedDayOfWeekName(ctx: Context, dow: DayOfWeek, locale: java.util.Locale): String {
    if (locale.language.equals("vi", ignoreCase = true)) {
        return when (dow) {
            DayOfWeek.MONDAY -> "Thứ Hai"
            DayOfWeek.TUESDAY -> "Thứ Ba"
            DayOfWeek.WEDNESDAY -> "Thứ Tư"
            DayOfWeek.THURSDAY -> "Thứ Năm"
            DayOfWeek.FRIDAY -> "Thứ Sáu"
            DayOfWeek.SATURDAY -> "Thứ Bảy"
            DayOfWeek.SUNDAY -> "Chủ Nhật"
        }
    }
    return dow.getDisplayName(TextStyle.FULL, locale)
}

@Composable
fun resolveBudgetText(
    insight: BudgetInsight,
    currency: String,
    hide: Boolean
): String {
    val ctx = LocalContext.current
    fun amt(v: Long): String = if (hide) "••••" else formatCompactMoney(v, currency)
    fun displayName(name: String, cat: String?): String =
        if (cat != null && name.equals(cat, ignoreCase = true)) CategoryLocalization.display(ctx, cat) else name
    return when (insight) {
        is BudgetInsight.OverLimitSingle -> {
            val lbl = displayName(insight.budgetName, insight.categoryName)
            if (hide) ctx.getString(R.string.insight_budget_over_single_hidden, lbl)
            else ctx.getString(R.string.insight_budget_over_single, lbl, amt(insight.overMinor))
        }
        is BudgetInsight.OverLimitMultiple -> {
            val lbl = displayName(insight.leadBudgetName, insight.leadCategoryName)
            ctx.getString(R.string.insight_budget_over_multi, insight.overCount, lbl)
        }
        is BudgetInsight.TightPace -> {
            val lbl = displayName(insight.budgetName, insight.categoryName)
            if (hide) ctx.getString(R.string.insight_budget_tight_hidden, lbl, insight.pctUsed, insight.daysLeft)
            else ctx.getString(R.string.insight_budget_tight, lbl, insight.pctUsed, insight.daysLeft, amt(insight.dailyRoomMinor))
        }
        is BudgetInsight.AllOnPace ->
            if (insight.count == 1) ctx.getString(R.string.insight_budget_all_ok_one)
            else ctx.getString(R.string.insight_budget_all_ok_many, insight.count)
    }
}
