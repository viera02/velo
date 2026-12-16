package com.velo.spend.data.util

import androidx.compose.runtime.Immutable
import java.time.DayOfWeek
import kotlin.math.abs
import kotlin.math.roundToInt

enum class InsightTone {
    POSITIVE,
    NEUTRAL,
    WARNING
}

@Immutable
sealed interface HomePaceInsight {
    val tone: InsightTone

    @Immutable
    data object NoSpendingYet : HomePaceInsight {
        override val tone: InsightTone = InsightTone.NEUTRAL
    }

    @Immutable
    data class SpendingLower(
        val pctLower: Int,
        val savedMinor: Long
    ) : HomePaceInsight {
        override val tone: InsightTone = InsightTone.POSITIVE
    }

    @Immutable
    data class SpendingOnPace(
        val dailyAllowanceMinor: Long?,
        val daysLeft: Int
    ) : HomePaceInsight {
        override val tone: InsightTone = InsightTone.NEUTRAL
    }

    @Immutable
    data class SpendingHigher(
        val pctHigher: Int,
        val showFlatOnly: Boolean,
        val extraMinor: Long,
        val topCategory: String?
    ) : HomePaceInsight {
        override val tone: InsightTone = InsightTone.WARNING
    }

    @Immutable
    data class SafeDailyOnly(
        val dailyAllowanceMinor: Long,
        val daysLeft: Int
    ) : HomePaceInsight {
        override val tone: InsightTone = InsightTone.NEUTRAL
    }

    @Immutable
    data class OverBudget(
        val overMinor: Long,
        val daysLeft: Int
    ) : HomePaceInsight {
        override val tone: InsightTone = InsightTone.WARNING
    }
}

@Immutable
sealed interface MoversInsight {
    val tone: InsightTone

    @Immutable
    data class DropAndRise(
        val downCategory: String,
        val downMinor: Long,
        val upCategory: String,
        val upMinor: Long
    ) : MoversInsight {
        override val tone: InsightTone
            get() = if (downMinor >= upMinor) InsightTone.POSITIVE else InsightTone.NEUTRAL
    }

    @Immutable
    data class OnlyDrop(
        val downCategory: String,
        val downMinor: Long
    ) : MoversInsight {
        override val tone: InsightTone = InsightTone.POSITIVE
    }

    @Immutable
    data class OnlyRise(
        val upCategory: String,
        val upMinor: Long
    ) : MoversInsight {
        override val tone: InsightTone = InsightTone.WARNING
    }
}

@Immutable
sealed interface CashflowInsight {
    val tone: InsightTone

    @Immutable
    data class BestSavingsRate(
        val savingsRatePct: Int,
        val cycleCount: Int
    ) : CashflowInsight {
        override val tone: InsightTone = InsightTone.POSITIVE
    }

    @Immutable
    data class PositiveSavings(
        val savingsRatePct: Int,
        val keptMinor: Long
    ) : CashflowInsight {
        override val tone: InsightTone = InsightTone.POSITIVE
    }

    @Immutable
    data class OverIncome(
        val shortfallMinor: Long,
        val topCategory: String?
    ) : CashflowInsight {
        override val tone: InsightTone = InsightTone.WARNING
    }

    @Immutable
    data class SpendOnlyCycle(
        val spentMinor: Long
    ) : CashflowInsight {
        override val tone: InsightTone = InsightTone.NEUTRAL
    }
}

@Immutable
sealed interface NetWorthInsight {
    val tone: InsightTone

    @Immutable
    data class GrowthStreak(
        val streakCount: Int,
        val deltaMinor: Long
    ) : NetWorthInsight {
        override val tone: InsightTone = InsightTone.POSITIVE
    }

    @Immutable
    data class UpFromPrev(
        val deltaMinor: Long
    ) : NetWorthInsight {
        override val tone: InsightTone = InsightTone.POSITIVE
    }

    @Immutable
    data class DownFromPrev(
        val deltaMinor: Long
    ) : NetWorthInsight {
        override val tone: InsightTone = InsightTone.WARNING
    }

    @Immutable
    data object HeldSteady : NetWorthInsight {
        override val tone: InsightTone = InsightTone.NEUTRAL
    }
}

@Immutable
sealed interface HeatmapInsight {
    val tone: InsightTone

    @Immutable
    data class WeekendHeavy(
        val weekendPct: Int
    ) : HeatmapInsight {
        override val tone: InsightTone = InsightTone.NEUTRAL
    }

    @Immutable
    data class WeekdayHeavy(
        val weekdayPct: Int
    ) : HeatmapInsight {
        override val tone: InsightTone = InsightTone.NEUTRAL
    }

    @Immutable
    data class PeakWeekday(
        val dayOfWeek: DayOfWeek
    ) : HeatmapInsight {
        override val tone: InsightTone = InsightTone.NEUTRAL
    }
}

@Immutable
sealed interface BudgetInsight {
    val tone: InsightTone

    @Immutable
    data class OverLimitSingle(
        val budgetName: String,
        val categoryName: String?,
        val overMinor: Long
    ) : BudgetInsight {
        override val tone: InsightTone = InsightTone.WARNING
    }

    @Immutable
    data class OverLimitMultiple(
        val overCount: Int,
        val leadBudgetName: String,
        val leadCategoryName: String?
    ) : BudgetInsight {
        override val tone: InsightTone = InsightTone.WARNING
    }

    @Immutable
    data class TightPace(
        val budgetName: String,
        val categoryName: String?,
        val pctUsed: Int,
        val daysLeft: Int,
        val dailyRoomMinor: Long
    ) : BudgetInsight {
        override val tone: InsightTone = InsightTone.WARNING
    }

    @Immutable
    data class AllOnPace(
        val count: Int
    ) : BudgetInsight {
        override val tone: InsightTone = InsightTone.POSITIVE
    }
}

@Immutable
data class VeloInsights(
    val homePace: HomePaceInsight? = null,
    val movers: MoversInsight? = null,
    val cashflow: CashflowInsight? = null,
    val netWorth: NetWorthInsight? = null,
    val heatmap: HeatmapInsight? = null,
    val budgets: BudgetInsight? = null
)

data class CategoryDeltaInput(
    val categoryName: String,
    val currentMinor: Long,
    val prevMinor: Long
) {
    val deltaMinor: Long get() = currentMinor - prevMinor
}

data class CashflowCycleInput(
    val monthIso: String,
    val incomeMinor: Long,
    val expenseMinor: Long
) {
    val netMinor: Long get() = incomeMinor - expenseMinor
}

data class BudgetStatusInput(
    val name: String,
    val categoryName: String?,
    val limitMinor: Long,
    val spentMinor: Long
)

data class DayExpenseInput(
    val dayOfWeek: DayOfWeek,
    val amountMinor: Long
)

/**
 * Pure-Kotlin local financial insight calculator.
 * All rules are deterministic, bounded with minimum-data guardrails,
 * and return typed models mapped to localized string resources in UI.
 */
object InsightEngine {

    fun computeHomePace(
        currentCycleSpendMinor: Long,
        prevCycleSpendToSameDayMinor: Long,
        cycleDayIndex: Int,
        daysLeftInCycle: Int,
        safeToSpendDailyMinor: Long?,
        topCategoryName: String?,
        topCategoryShare: Float,
        budgetLimitMinor: Long? = null
    ): HomePaceInsight? {
        if (currentCycleSpendMinor <= 0L) {
            return HomePaceInsight.NoSpendingYet
        }

        if (budgetLimitMinor != null && budgetLimitMinor > 0L && currentCycleSpendMinor > budgetLimitMinor) {
            return HomePaceInsight.OverBudget(
                overMinor = currentCycleSpendMinor - budgetLimitMinor,
                daysLeft = daysLeftInCycle.coerceAtLeast(1)
            )
        }

        // Only compare against the prior cycle once at least 4 days have elapsed and prior baseline > 0
        if (cycleDayIndex >= 4 && prevCycleSpendToSameDayMinor > 0L) {
            val delta = currentCycleSpendMinor - prevCycleSpendToSameDayMinor
            val pctDiff = ((delta.toDouble() / prevCycleSpendToSameDayMinor.toDouble()) * 100.0).roundToInt()

            return when {
                pctDiff <= -8 -> HomePaceInsight.SpendingLower(
                    pctLower = abs(pctDiff).coerceAtMost(99),
                    savedMinor = abs(delta)
                )
                pctDiff >= 8 -> HomePaceInsight.SpendingHigher(
                    pctHigher = pctDiff,
                    showFlatOnly = pctDiff > 150,
                    extraMinor = delta,
                    topCategory = topCategoryName?.takeIf { topCategoryShare >= 0.35f }
                )
                else -> HomePaceInsight.SpendingOnPace(
                    dailyAllowanceMinor = safeToSpendDailyMinor?.takeIf { it > 0L },
                    daysLeft = daysLeftInCycle.coerceAtLeast(1)
                )
            }
        }

        val daily = safeToSpendDailyMinor?.takeIf { it > 0L } ?: return null
        return HomePaceInsight.SafeDailyOnly(
            dailyAllowanceMinor = daily,
            daysLeft = daysLeftInCycle.coerceAtLeast(1)
        )
    }

    fun computeMovers(
        deltas: List<CategoryDeltaInput>,
        prevCycleTotalSpendMinor: Long
    ): MoversInsight? {
        if (prevCycleTotalSpendMinor <= 0L || deltas.isEmpty()) return null
        val biggestDrop = deltas.filter { it.deltaMinor < 0L }.minByOrNull { it.deltaMinor }
        val biggestRise = deltas.filter { it.deltaMinor > 0L }.maxByOrNull { it.deltaMinor }

        return when {
            biggestDrop != null && biggestRise != null -> MoversInsight.DropAndRise(
                downCategory = biggestDrop.categoryName,
                downMinor = abs(biggestDrop.deltaMinor),
                upCategory = biggestRise.categoryName,
                upMinor = biggestRise.deltaMinor
            )
            biggestDrop != null -> MoversInsight.OnlyDrop(
                downCategory = biggestDrop.categoryName,
                downMinor = abs(biggestDrop.deltaMinor)
            )
            biggestRise != null -> MoversInsight.OnlyRise(
                upCategory = biggestRise.categoryName,
                upMinor = biggestRise.deltaMinor
            )
            else -> null
        }
    }

    fun computeCashflow(
        sixMonthCycles: List<CashflowCycleInput>,
        selectedMonthIso: String,
        topExpenseCategory: String?
    ): CashflowInsight? {
        val selected = sixMonthCycles.firstOrNull { it.monthIso == selectedMonthIso }
            ?: sixMonthCycles.lastOrNull()
            ?: return null

        if (selected.incomeMinor <= 0L && selected.expenseMinor <= 0L) return null

        if (selected.incomeMinor <= 0L) {
            return CashflowInsight.SpendOnlyCycle(spentMinor = selected.expenseMinor)
        }

        if (selected.netMinor < 0L) {
            return CashflowInsight.OverIncome(
                shortfallMinor = abs(selected.netMinor),
                topCategory = topExpenseCategory
            )
        }

        val savingsPct = ((selected.netMinor.toDouble() / selected.incomeMinor.toDouble()) * 100.0)
            .roundToInt()
            .coerceIn(0, 100)

        val comparable = sixMonthCycles.filter { it.incomeMinor > 0L && (it.incomeMinor > 0L || it.expenseMinor > 0L) }
        if (comparable.size >= 3 && savingsPct > 0) {
            val selectedRate = selected.netMinor.toDouble() / selected.incomeMinor.toDouble()
            val otherRates = comparable.filter { it.monthIso != selected.monthIso }
                .map { it.netMinor.toDouble() / it.incomeMinor.toDouble() }
            if (otherRates.isNotEmpty() && otherRates.all { selectedRate > it + 0.005 }) {
                return CashflowInsight.BestSavingsRate(
                    savingsRatePct = savingsPct,
                    cycleCount = comparable.size
                )
            }
        }

        return CashflowInsight.PositiveSavings(
            savingsRatePct = savingsPct,
            keptMinor = selected.netMinor
        )
    }

    fun computeNetWorth(balancesChronological: List<Long>): NetWorthInsight? {
        if (balancesChronological.size < 2) return null
        val latest = balancesChronological.last()
        val prev = balancesChronological[balancesChronological.lastIndex - 1]
        val delta = latest - prev

        val baseline = maxOf(abs(prev), abs(latest), 1L)
        val pctMove = abs(delta).toDouble() / baseline.toDouble()
        if (delta == 0L || pctMove < 0.01) {
            return NetWorthInsight.HeldSteady
        }

        if (delta > 0L) {
            var streak = 0
            for (i in balancesChronological.lastIndex downTo 1) {
                if (balancesChronological[i] > balancesChronological[i - 1]) {
                    streak++
                } else {
                    break
                }
            }
            return if (streak >= 3) {
                NetWorthInsight.GrowthStreak(streakCount = streak, deltaMinor = delta)
            } else {
                NetWorthInsight.UpFromPrev(deltaMinor = delta)
            }
        }

        return NetWorthInsight.DownFromPrev(deltaMinor = abs(delta))
    }

    fun computeHeatmap(expenses: List<DayExpenseInput>): HeatmapInsight? {
        val valid = expenses.filter { it.amountMinor > 0L }
        if (valid.size < 5) return null
        val total = valid.sumOf { it.amountMinor }
        if (total <= 0L) return null

        val weekendSum = valid
            .filter { it.dayOfWeek == DayOfWeek.SATURDAY || it.dayOfWeek == DayOfWeek.SUNDAY }
            .sumOf { it.amountMinor }
        val weekendPct = ((weekendSum.toDouble() / total.toDouble()) * 100.0).roundToInt()
        val weekdayPct = 100 - weekendPct

        return when {
            weekendPct >= 45 -> HeatmapInsight.WeekendHeavy(weekendPct = weekendPct)
            weekdayPct >= 75 -> HeatmapInsight.WeekdayHeavy(weekdayPct = weekdayPct)
            else -> {
                val peakDay = valid
                    .groupBy { it.dayOfWeek }
                    .maxByOrNull { (_, list) -> list.sumOf { it.amountMinor } }
                    ?.key ?: return null
                HeatmapInsight.PeakWeekday(dayOfWeek = peakDay)
            }
        }
    }

    fun computeBudgets(
        budgets: List<BudgetStatusInput>,
        cycleElapsedFraction: Float,
        daysLeftInCycle: Int,
        isCurrentCycle: Boolean
    ): BudgetInsight? {
        val active = budgets.filter { it.limitMinor > 0L }
        if (active.isEmpty()) return null

        val overList = active
            .filter { it.spentMinor > it.limitMinor }
            .sortedByDescending { it.spentMinor - it.limitMinor }

        if (overList.size == 1) {
            val lead = overList.first()
            return BudgetInsight.OverLimitSingle(
                budgetName = lead.name,
                categoryName = lead.categoryName,
                overMinor = lead.spentMinor - lead.limitMinor
            )
        }
        if (overList.size > 1) {
            val lead = overList.first()
            return BudgetInsight.OverLimitMultiple(
                overCount = overList.size,
                leadBudgetName = lead.name,
                leadCategoryName = lead.categoryName
            )
        }

        if (isCurrentCycle && cycleElapsedFraction < 0.85f && daysLeftInCycle > 1) {
            val tight = active
                .map { b ->
                    val ratio = b.spentMinor.toDouble() / b.limitMinor.toDouble()
                    b to ratio
                }
                .filter { (_, ratio) -> ratio >= 0.75 }
                .maxByOrNull { it.second }

            if (tight != null) {
                val (b, ratio) = tight
                val remaining = (b.limitMinor - b.spentMinor).coerceAtLeast(0L)
                val dailyRoom = (remaining / daysLeftInCycle.toLong()).coerceAtLeast(0L)
                return BudgetInsight.TightPace(
                    budgetName = b.name,
                    categoryName = b.categoryName,
                    pctUsed = (ratio * 100.0).roundToInt().coerceIn(75, 100),
                    daysLeft = daysLeftInCycle,
                    dailyRoomMinor = dailyRoom
                )
            }
        }

        return BudgetInsight.AllOnPace(count = active.size)
    }
}
