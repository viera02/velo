package com.velo.spend

import com.velo.spend.data.model.SavingsGoalEntity
import com.velo.spend.data.util.BudgetInsight
import com.velo.spend.data.util.BudgetStatusInput
import com.velo.spend.data.util.CashflowCycleInput
import com.velo.spend.data.util.CashflowInsight
import com.velo.spend.data.util.CategoryDeltaInput
import com.velo.spend.data.util.CycleExpenseItem
import com.velo.spend.data.util.DayExpenseInput
import com.velo.spend.data.util.HeatmapInsight
import com.velo.spend.data.util.HomePaceInsight
import com.velo.spend.data.util.InsightEngine
import com.velo.spend.data.util.InsightTone
import com.velo.spend.data.util.MoversInsight
import com.velo.spend.data.util.NetWorthInsight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class InsightEngineTest {

    @Test
    fun homePace_noSpendingYet_returnsNeutralPrompt() {
        val result = InsightEngine.computeHomePace(
            currentCycleSpendMinor = 0L,
            prevCycleSpendToSameDayMinor = 5_000_000L,
            cycleDayIndex = 10,
            daysLeftInCycle = 20,
            safeToSpendDailyMinor = 250_000L,
            topCategoryName = null,
            topCategoryShare = 0f
        )
        assertEquals(HomePaceInsight.NoSpendingYet, result)
        assertEquals(InsightTone.NEUTRAL, result?.tone)
    }

    @Test
    fun homePace_earlyCycleDays1To3_skipsPercentComparison() {
        val result = InsightEngine.computeHomePace(
            currentCycleSpendMinor = 1_000_000L,
            prevCycleSpendToSameDayMinor = 100_000L,
            cycleDayIndex = 2,
            daysLeftInCycle = 28,
            safeToSpendDailyMinor = 300_000L,
            topCategoryName = "Food & Beverage",
            topCategoryShare = 0.8f
        )
        assertEquals(HomePaceInsight.SafeDailyOnly(300_000L, 28), result)
    }

    @Test
    fun homePace_lowerThanLastCycle_reportsPercentAndSavings() {
        val result = InsightEngine.computeHomePace(
            currentCycleSpendMinor = 4_100_000L,
            prevCycleSpendToSameDayMinor = 5_000_000L,
            cycleDayIndex = 12,
            daysLeftInCycle = 18,
            safeToSpendDailyMinor = 200_000L,
            topCategoryName = "Food & Beverage",
            topCategoryShare = 0.4f
        )
        assertEquals(HomePaceInsight.SpendingLower(18, 900_000L), result)
        assertEquals(InsightTone.POSITIVE, result?.tone)
    }

    @Test
    fun homePace_higherWithTinyBaseline_usesFlatDeltaFlagAndDominantCategory() {
        val result = InsightEngine.computeHomePace(
            currentCycleSpendMinor = 3_000_000L,
            prevCycleSpendToSameDayMinor = 500_000L,
            cycleDayIndex = 8,
            daysLeftInCycle = 22,
            safeToSpendDailyMinor = 150_000L,
            topCategoryName = "Shopping",
            topCategoryShare = 0.55f
        )
        assertTrue(result is HomePaceInsight.SpendingHigher)
        val higher = result as HomePaceInsight.SpendingHigher
        assertTrue(higher.showFlatOnly)
        assertEquals(2_500_000L, higher.extraMinor)
        assertEquals("Shopping", higher.topCategory)
    }

    @Test
    fun homePace_within7Percent_reportsOnPace() {
        val result = InsightEngine.computeHomePace(
            currentCycleSpendMinor = 5_200_000L,
            prevCycleSpendToSameDayMinor = 5_000_000L,
            cycleDayIndex = 15,
            daysLeftInCycle = 15,
            safeToSpendDailyMinor = 210_000L,
            topCategoryName = "Food & Beverage",
            topCategoryShare = 0.4f
        )
        assertEquals(HomePaceInsight.SpendingOnPace(210_000L, 15), result)
    }

    @Test
    fun homePace_overActiveBudget_prioritizesOverBudgetWarning() {
        val result = InsightEngine.computeHomePace(
            currentCycleSpendMinor = 15_594_166L,
            prevCycleSpendToSameDayMinor = 15_400_000L,
            cycleDayIndex = 22,
            daysLeftInCycle = 9,
            safeToSpendDailyMinor = 0L,
            topCategoryName = "Food & Beverage",
            topCategoryShare = 0.25f,
            budgetLimitMinor = 15_000_000L
        )
        assertEquals(HomePaceInsight.OverBudget(594_166L, 9), result)
        assertEquals(InsightTone.WARNING, result?.tone)
    }

    @Test
    fun movers_mixedDropAndRise_picksLargestEach() {
        val result = InsightEngine.computeMovers(
            deltas = listOf(
                CategoryDeltaInput("Food & Beverage", 1_500_000L, 2_000_000L),
                CategoryDeltaInput("Shopping", 1_200_000L, 900_000L),
                CategoryDeltaInput("Transportation", 300_000L, 250_000L)
            ),
            prevCycleTotalSpendMinor = 3_150_000L
        )
        assertEquals(
            MoversInsight.DropAndRise("Food & Beverage", 500_000L, "Shopping", 300_000L),
            result
        )
        assertEquals(InsightTone.POSITIVE, result?.tone)
    }

    @Test
    fun movers_noPrevCycleSpend_returnsNull() {
        assertNull(
            InsightEngine.computeMovers(
                deltas = listOf(CategoryDeltaInput("Shopping", 500_000L, 0L)),
                prevCycleTotalSpendMinor = 0L
            )
        )
    }

    @Test
    fun cashflow_bestSavingsRateAcrossAtLeastThreeCycles() {
        val cycles = listOf(
            CashflowCycleInput("2026-09", 20_000_000L, 17_000_000L),
            CashflowCycleInput("2026-10", 20_000_000L, 16_000_000L),
            CashflowCycleInput("2026-11", 20_000_000L, 14_000_000L)
        )
        val result = InsightEngine.computeCashflow(cycles, "2026-11", "Food & Beverage")
        assertEquals(CashflowInsight.BestSavingsRate(30, 3), result)
    }

    @Test
    fun cashflow_spendingOverIncome_reportsShortfallAndLeadCategory() {
        val cycles = listOf(
            CashflowCycleInput("2026-11", 10_000_000L, 11_200_000L)
        )
        val result = InsightEngine.computeCashflow(cycles, "2026-11", "Shopping")
        assertEquals(CashflowInsight.OverIncome(1_200_000L, "Shopping"), result)
    }

    @Test
    fun cashflow_zeroIncome_returnsSpendOnlyCycle() {
        val cycles = listOf(CashflowCycleInput("2026-11", 0L, 2_500_000L))
        val result = InsightEngine.computeCashflow(cycles, "2026-11", "Food & Beverage")
        assertEquals(CashflowInsight.SpendOnlyCycle(2_500_000L), result)
    }

    @Test
    fun netWorth_threeConsecutiveIncreases_reportsGrowthStreak() {
        val result = InsightEngine.computeNetWorth(listOf(10_000_000L, 12_000_000L, 15_000_000L, 20_000_000L))
        assertEquals(NetWorthInsight.GrowthStreak(3, 5_000_000L), result)
    }

    @Test
    fun netWorth_withinOnePercent_reportsHeldSteady() {
        val result = InsightEngine.computeNetWorth(listOf(20_000_000L, 20_100_000L))
        assertEquals(NetWorthInsight.HeldSteady, result)
    }

    @Test
    fun netWorth_drop_reportsDownFromPrev() {
        val result = InsightEngine.computeNetWorth(listOf(20_000_000L, 18_500_000L))
        assertEquals(NetWorthInsight.DownFromPrev(1_500_000L), result)
    }

    @Test
    fun heatmap_underFiveTransactions_returnsNull() {
        val items = List(4) { DayExpenseInput(DayOfWeek.SATURDAY, 100_000L) }
        assertNull(InsightEngine.computeHeatmap(items))
    }

    @Test
    fun heatmap_weekendHeavy_detectsWeekendShare() {
        val items = listOf(
            DayExpenseInput(DayOfWeek.MONDAY, 100_000L),
            DayExpenseInput(DayOfWeek.TUESDAY, 100_000L),
            DayExpenseInput(DayOfWeek.WEDNESDAY, 100_000L),
            DayExpenseInput(DayOfWeek.SATURDAY, 300_000L),
            DayExpenseInput(DayOfWeek.SUNDAY, 300_000L)
        )
        assertEquals(HeatmapInsight.WeekendHeavy(67), InsightEngine.computeHeatmap(items))
    }

    @Test
    fun heatmap_balancedWeek_reportsPeakWeekday() {
        val items = listOf(
            DayExpenseInput(DayOfWeek.MONDAY, 100_000L),
            DayExpenseInput(DayOfWeek.WEDNESDAY, 400_000L),
            DayExpenseInput(DayOfWeek.THURSDAY, 100_000L),
            DayExpenseInput(DayOfWeek.SATURDAY, 200_000L),
            DayExpenseInput(DayOfWeek.SUNDAY, 150_000L)
        )
        assertEquals(HeatmapInsight.PeakWeekday(DayOfWeek.WEDNESDAY), InsightEngine.computeHeatmap(items))
    }

    @Test
    fun budgets_tightPace_computesDailyRoom() {
        val budgets = listOf(
            BudgetStatusInput("Dining", "Food & Beverage", 5_000_000L, 4_100_000L),
            BudgetStatusInput("Transport", "Transportation", 2_000_000L, 800_000L)
        )
        val result = InsightEngine.computeBudgets(
            budgets = budgets,
            cycleElapsedFraction = 0.65f,
            daysLeftInCycle = 9,
            isCurrentCycle = true
        )
        assertEquals(BudgetInsight.TightPace("Dining", "Food & Beverage", 82, 9, 100_000L), result)
    }

    @Test
    fun budgets_multipleOverLimit_reportsCountAndLead() {
        val budgets = listOf(
            BudgetStatusInput("Dining", "Food & Beverage", 3_000_000L, 3_900_000L),
            BudgetStatusInput("Shopping", "Shopping", 2_000_000L, 2_200_000L)
        )
        val result = InsightEngine.computeBudgets(
            budgets = budgets,
            cycleElapsedFraction = 0.8f,
            daysLeftInCycle = 6,
            isCurrentCycle = true
        )
        assertEquals(BudgetInsight.OverLimitMultiple(2, "Dining", "Food & Beverage"), result)
    }

    @Test
    fun budgets_allHealthy_reportsAllOnPace() {
        val budgets = listOf(
            BudgetStatusInput("Monthly Budget", null, 10_000_000L, 4_000_000L),
            BudgetStatusInput("Dining", "Food & Beverage", 3_000_000L, 1_200_000L)
        )
        val result = InsightEngine.computeBudgets(
            budgets = budgets,
            cycleElapsedFraction = 0.5f,
            daysLeftInCycle = 15,
            isCurrentCycle = true
        )
        assertEquals(BudgetInsight.AllOnPace(2), result)
    }

    @Test
    fun weeklyPace_detectsFrontLoadedSpending() {
        val start = LocalDate.of(2026, 11, 25)
        val end = LocalDate.of(2026, 12, 24)
        val expenses = listOf(
            CycleExpenseItem(LocalDate.of(2026, 11, 26), "Food & Beverage", 2_600_000L),
            CycleExpenseItem(LocalDate.of(2026, 12, 2), "Gifts & Donations", 3_800_000L),
            CycleExpenseItem(LocalDate.of(2026, 12, 10), "Food & Beverage", 1_500_000L),
            CycleExpenseItem(LocalDate.of(2026, 12, 20), "Food & Beverage", 1_200_000L),
            // Excluded fixed category should be ignored
            CycleExpenseItem(LocalDate.of(2026, 11, 25), "Family", 5_000_000L)
        )
        val pace = InsightEngine.computeWeeklyPace(
            cycleStart = start,
            cycleEnd = end,
            today = LocalDate.of(2026, 12, 25),
            expenses = expenses,
            cycleTargetMinor = 10_000_000L,
            excludedCategories = setOf("Family", "Repayment")
        )
        assertEquals(4, pace.weeks.size)
        assertEquals(2_600_000L, pace.weeks[0].spentMinor)
        assertEquals(3_800_000L, pace.weeks[1].spentMinor)
        assertTrue(pace.isFrontLoaded)
        assertTrue(pace.firstHalfDailyMinor > pace.secondHalfDailyMinor)
    }

    @Test
    fun cycleRecap_findsBudgetBreachDayAndCategoryOutliers() {
        val start = LocalDate.of(2026, 11, 25)
        val end = LocalDate.of(2026, 12, 24)
        val expenses = mutableListOf(
            CycleExpenseItem(LocalDate.of(2026, 11, 25), "Family", 5_000_000L),
            CycleExpenseItem(LocalDate.of(2026, 11, 26), "Food & Beverage", 460_000L),
            CycleExpenseItem(LocalDate.of(2026, 12, 2), "Gifts & Donations", 5_000_000L),
            CycleExpenseItem(LocalDate.of(2026, 12, 8), "Rentals", 4_500_000L),
            CycleExpenseItem(LocalDate.of(2026, 12, 11), "Food & Beverage", 450_000L)
        )
        // Add 10 normal meals of 60k each -> median 60k; two 450k+ dinners are >= 2x median and > 50% of F&B
        for (d in 1..10) {
            expenses.add(CycleExpenseItem(LocalDate.of(2026, 12, d), "Food & Beverage", 60_000L))
        }
        val recap = InsightEngine.computeCycleRecap(
            cycleKey = "2026-12",
            cycleStart = start,
            cycleEnd = end,
            incomeMinor = 27_000_000L,
            expenseMinor = expenses.sumOf { it.amountMinor },
            expenses = expenses,
            budgetLimitMinor = 10_000_000L,
            excludedCategories = setOf("Family"),
            prev3CategoryAvgMinor = mapOf("Food & Beverage" to 1_000_000L, "Shopping" to 2_000_000L),
            prev3AvgSavingsRatePct = 20,
            activeDebtRemainingMinor = 7_500_000L
        )
        assertNotNull(recap)
        assertEquals(14, recap!!.budgetBreachDay) // Dec 8 is day 14 (cumulative crosses 10M on Dec 8)
        assertEquals("Gifts & Donations", recap.topRisingCategory)
        assertEquals("Shopping", recap.topDroppingCategory)
        assertNotNull(recap.outlier)
        assertEquals("Food & Beverage", recap.outlier!!.categoryName)
        assertEquals(2, recap.outlier!!.itemCount)
        assertTrue(recap.outlier!!.sharePct >= 50)
        assertEquals(7_500_000L, recap.activeDebtRemainingMinor)
    }

    @Test
    fun savingsGoal_linkedWalletIdSet_parsesCleanly() {
        val g = SavingsGoalEntity(name = "Saving", targetAmount = 50_000_000L, linkedWalletIds = "2, 3, 6, bad, 0")
        assertEquals(setOf(2L, 3L, 6L), g.linkedWalletIdSet())
        val unlinked = SavingsGoalEntity(name = "Manual", targetAmount = 10_000_000L, linkedWalletIds = "")
        assertFalse(unlinked.linkedWalletIdSet().isNotEmpty())
    }
}
