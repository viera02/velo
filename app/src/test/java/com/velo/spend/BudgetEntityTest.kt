package com.velo.spend

import com.velo.spend.data.model.BudgetEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BudgetEntityTest {

    @Test
    fun excludedSet_blankOrEmpty_returnsEmptySet() {
        val defaultBudget = BudgetEntity(name = "Overall", limitAmount = 10_000_000L)
        assertTrue(defaultBudget.excludedSet().isEmpty())

        val whitespaceOnly = BudgetEntity(
            name = "Overall",
            limitAmount = 10_000_000L,
            excludedCategories = "   ,  , \t "
        )
        assertTrue(whitespaceOnly.excludedSet().isEmpty())
    }

    @Test
    fun excludedSet_singleCategory_returnsSingleTrimmedEntry() {
        val budget = BudgetEntity(
            name = "Overall",
            limitAmount = 10_000_000L,
            excludedCategories = "  Rent  "
        )
        assertEquals(setOf("Rent"), budget.excludedSet())
    }

    @Test
    fun excludedSet_multipleWithWhitespaceAndEmptyEntries_trimsAndDeduplicates() {
        val budget = BudgetEntity(
            name = "Overall",
            limitAmount = 10_000_000L,
            excludedCategories = " Rent , Utilities, , Insurance ,Rent,   ,  Internet  "
        )
        assertEquals(
            setOf("Rent", "Utilities", "Insurance", "Internet"),
            budget.excludedSet()
        )
    }
}
