package com.velo.spend.data.util

import androidx.compose.runtime.Immutable
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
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
data class WeekSliceStat(
    val weekIndex: Int, // 1..4
    val days: Int,
    val spentMinor: Long,
    val targetMinor: Long,
    val isCurrent: Boolean,
    val isFuture: Boolean
)

@Immutable
data class WeeklyPaceSummary(
    val weeks: List<WeekSliceStat>,
    val currentWeekIndex: Int,
    val firstHalfDailyMinor: Long,
    val secondHalfDailyMinor: Long,
    val isFrontLoaded: Boolean
)

@Immutable
data class CategoryOutlierInsight(
    val categoryName: String,
    val itemCount: Int,
    val itemsTotalMinor: Long,
    val sharePct: Int
)

@Immutable
data class CycleRecapSummary(
    val cycleKey: String,
    val incomeMinor: Long,
    val expenseMinor: Long,
    val netMinor: Long,
    val savingsRatePct: Int?,
    val prev3AvgSavingsRatePct: Int?,
    val budgetSpentMinor: Long,
    val budgetLimitMinor: Long?,
    val budgetBreachDay: Int?,
    val weeklyPace: WeeklyPaceSummary,
    val topRisingCategory: String?,
    val topRisingDeltaMinor: Long,
    val topDroppingCategory: String?,
    val topDroppingDeltaMinor: Long,
    val outlier: CategoryOutlierInsight?,
    val activeDebtRemainingMinor: Long,
    val txCount: Int
)

data class CycleExpenseItem(
    val date: LocalDate,
    val categoryName: String,
    val amountMinor: Long
)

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

    fun computeWeeklyPace(
        cycleStart: LocalDate,
        cycleEnd: LocalDate,
        today: LocalDate,
        expenses: List<CycleExpenseItem>,
        cycleTargetMinor: Long,
        excludedCategories: Set<String> = emptySet()
    ): WeeklyPaceSummary {
        val totalDays = (ChronoUnit.DAYS.between(cycleStart, cycleEnd).toInt() + 1).coerceAtLeast(1)
        val controllable = expenses.filter { it.amountMinor > 0L && it.categoryName !in excludedCategories }
        val ranges = listOf(
            1 to minOf(7, totalDays),
            8 to minOf(14, totalDays),
            15 to minOf(21, totalDays),
            22 to totalDays
        )
        val elapsedDay = when {
            today.isBefore(cycleStart) -> 0
            today.isAfter(cycleEnd) -> totalDays + 1
            else -> ChronoUnit.DAYS.between(cycleStart, today).toInt() + 1
        }

        val weekStats = ranges.mapIndexed { idx, (startDay, endDay) ->
            val days = (endDay - startDay + 1).coerceAtLeast(1)
            val spent = controllable.filter { item ->
                val dayNum = ChronoUnit.DAYS.between(cycleStart, item.date).toInt() + 1
                dayNum in startDay..endDay
            }.sumOf { it.amountMinor }
            val target = if (cycleTargetMinor > 0L) {
                (cycleTargetMinor * days.toLong()) / totalDays.toLong()
            } else 0L
            WeekSliceStat(
                weekIndex = idx + 1,
                days = days,
                spentMinor = spent,
                targetMinor = target,
                isCurrent = elapsedDay in startDay..endDay,
                isFuture = elapsedDay < startDay
            )
        }

        val curIdx = weekStats.firstOrNull { it.isCurrent }?.weekIndex
            ?: if (elapsedDay > totalDays) 4 else 1

        val firstHalfDays = (weekStats[0].days + weekStats[1].days).coerceAtLeast(1)
        val secondHalfDays = (weekStats[2].days + weekStats[3].days).coerceAtLeast(1)
        val firstHalfSpent = weekStats[0].spentMinor + weekStats[1].spentMinor
        val secondHalfSpent = weekStats[2].spentMinor + weekStats[3].spentMinor
        val firstHalfDaily = firstHalfSpent / firstHalfDays.toLong()
        val secondHalfDaily = secondHalfSpent / secondHalfDays.toLong()
        val firstHalfTarget = weekStats[0].targetMinor + weekStats[1].targetMinor

        val frontLoaded = when {
            elapsedDay > totalDays && secondHalfDaily > 0L -> firstHalfDaily * 100L >= secondHalfDaily * 135L
            elapsedDay >= 10 && firstHalfTarget > 0L -> firstHalfSpent * 100L >= firstHalfTarget * 125L
            else -> false
        }

        return WeeklyPaceSummary(
            weeks = weekStats,
            currentWeekIndex = curIdx,
            firstHalfDailyMinor = firstHalfDaily,
            secondHalfDailyMinor = secondHalfDaily,
            isFrontLoaded = frontLoaded
        )
    }

    fun computeCycleRecap(
        cycleKey: String,
        cycleStart: LocalDate,
        cycleEnd: LocalDate,
        incomeMinor: Long,
        expenseMinor: Long,
        expenses: List<CycleExpenseItem>,
        budgetLimitMinor: Long?,
        excludedCategories: Set<String>,
        prev3CategoryAvgMinor: Map<String, Long>,
        prev3AvgSavingsRatePct: Int?,
        activeDebtRemainingMinor: Long
    ): CycleRecapSummary? {
        if (expenses.size < 3 && incomeMinor <= 0L) return null
        val net = incomeMinor - expenseMinor
        val savingsRate = if (incomeMinor > 0L && incomeMinor >= expenseMinor * 0.25) {
            ((net.toDouble() / incomeMinor.toDouble()) * 100.0).roundToInt().coerceIn(-100, 100)
        } else null

        val controllable = expenses
            .filter { it.amountMinor > 0L && it.categoryName !in excludedCategories }
            .sortedBy { it.date }
        val budgetSpent = controllable.sumOf { it.amountMinor }

        var breachDay: Int? = null
        if (budgetLimitMinor != null && budgetLimitMinor > 0L && budgetSpent > budgetLimitMinor) {
            var running = 0L
            for (item in controllable) {
                running += item.amountMinor
                if (running > budgetLimitMinor) {
                    breachDay = (ChronoUnit.DAYS.between(cycleStart, item.date).toInt() + 1).coerceAtLeast(1)
                    break
                }
            }
        }

        val weekly = computeWeeklyPace(
            cycleStart = cycleStart,
            cycleEnd = cycleEnd,
            today = cycleEnd.plusDays(1),
            expenses = expenses,
            cycleTargetMinor = budgetLimitMinor ?: budgetSpent,
            excludedCategories = excludedCategories
        )

        val curByCat = expenses.groupBy { it.categoryName }.mapValues { (_, l) -> l.sumOf { it.amountMinor } }
        val allCats = curByCat.keys + prev3CategoryAvgMinor.keys
        val deltas = allCats.map { cat ->
            val cur = curByCat[cat] ?: 0L
            val avg = prev3CategoryAvgMinor[cat] ?: 0L
            cat to (cur - avg)
        }
        val topRise = deltas.filter { it.second > 0L && it.first !in excludedCategories }
            .maxByOrNull { it.second }
            ?: deltas.filter { it.second > 0L }.maxByOrNull { it.second }
        val topDrop = deltas.filter { it.second < 0L && it.first !in excludedCategories }
            .minByOrNull { it.second }
            ?: deltas.filter { it.second < 0L }.minByOrNull { it.second }

        // Detect concentrated outlier transactions in the top discretionary category (or any category with >= 6 tx)
        val outlier = controllable
            .groupBy { it.categoryName }
            .entries
            .sortedByDescending { (_, list) -> list.sumOf { it.amountMinor } }
            .firstNotNullOfOrNull { (cat, list) ->
                if (list.size < 6) return@firstNotNullOfOrNull null
                val catTotal = list.sumOf { it.amountMinor }
                if (catTotal <= 0L) return@firstNotNullOfOrNull null
                val sortedAmts = list.map { it.amountMinor }.sorted()
                val median = sortedAmts[sortedAmts.size / 2].coerceAtLeast(1L)
                val bigItems = list.filter { it.amountMinor >= median * 2L }.sortedByDescending { it.amountMinor }
                if (bigItems.isEmpty() || bigItems.size > 5) return@firstNotNullOfOrNull null
                val bigSum = bigItems.sumOf { it.amountMinor }
                val share = ((bigSum.toDouble() / catTotal.toDouble()) * 100.0).roundToInt()
                if (share < 25) return@firstNotNullOfOrNull null
                CategoryOutlierInsight(
                    categoryName = cat,
                    itemCount = bigItems.size,
                    itemsTotalMinor = bigSum,
                    sharePct = share
                )
            }

        return CycleRecapSummary(
            cycleKey = cycleKey,
            incomeMinor = incomeMinor,
            expenseMinor = expenseMinor,
            netMinor = net,
            savingsRatePct = savingsRate,
            prev3AvgSavingsRatePct = prev3AvgSavingsRatePct,
            budgetSpentMinor = budgetSpent,
            budgetLimitMinor = budgetLimitMinor,
            budgetBreachDay = breachDay,
            weeklyPace = weekly,
            topRisingCategory = topRise?.first,
            topRisingDeltaMinor = topRise?.second ?: 0L,
            topDroppingCategory = topDrop?.first,
            topDroppingDeltaMinor = abs(topDrop?.second ?: 0L),
            outlier = outlier,
            activeDebtRemainingMinor = activeDebtRemainingMinor.coerceAtLeast(0L),
            txCount = expenses.size
        )
    }
}
