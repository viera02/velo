package com.velo.spend

import com.velo.spend.data.model.TransactionEntity
import com.velo.spend.data.util.MerchantMemoryIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class MerchantMemoryTest {

    private fun tx(
        note: String,
        cat: String,
        type: String = "expense",
        walletId: Long = 1L,
        ts: Long = 1000L
    ) = TransactionEntity(
        type = type,
        amount = 50_000L,
        categoryName = cat,
        walletId = walletId,
        dateIso = "2026-12-17",
        monthIso = "2026-12",
        timestampMillis = ts,
        note = note
    )

    @Test
    fun learnsMostFrequentCategoryAndWalletWithRecencyTieBreak() {
        val index = MerchantMemoryIndex.build(
            listOf(
                tx("MoMo Cash-in", "Shopping", walletId = 2L, ts = 100L),
                tx("MoMo Cash-in", "Food & Beverage", walletId = 1L, ts = 200L),
                tx("MoMo Cash-in", "Food & Beverage", walletId = 1L, ts = 300L),
                tx("Cơm tấm Ba Ghiền", "Food & Beverage", walletId = 1L, ts = 400L)
            )
        )

        val momo = index.suggest("momo cash-in", "expense")
        assertNotNull(momo)
        assertEquals("Food & Beverage", momo!!.categoryName)
        assertEquals(1L, momo.walletId)
        assertEquals(2, momo.hits)

        // Accent-insensitive fallback
        val comTam = index.suggest("Com tam Ba Ghien", "expense")
        assertNotNull(comTam)
        assertEquals("Food & Beverage", comTam!!.categoryName)

        // Type isolation: income shouldn't match expense history
        assertNull(index.suggest("MoMo Cash-in", "income"))
    }

    @Test
    fun matchesSubstringMerchantsLikeStoreBranches() {
        val index = MerchantMemoryIndex.build(
            listOf(
                tx("GS25", "Food & Beverage", walletId = 1L, ts = 500L),
                tx("Phúc Long", "Food & Beverage", walletId = 1L, ts = 600L)
            )
        )

        val branch = index.suggest("GS25 THE METT", "expense")
        assertNotNull(branch)
        assertEquals("Food & Beverage", branch!!.categoryName)
    }
}
