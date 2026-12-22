package com.velo.spend

import com.velo.spend.data.model.TransactionEntity
import com.velo.spend.data.model.WalletEntity
import com.velo.spend.data.util.BalanceSyncHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BalanceSyncHelperTest {

    private val today = LocalDate.of(2026, 12, 17)

    private val vcb = WalletEntity(id = 1L, name = "VCB Main", type = "Bank", currency = "VND")
    private val cash = WalletEntity(id = 2L, name = "Cash", type = "Cash", currency = "VND")
    private val mb = WalletEntity(id = 3L, name = "MB Account", type = "Bank", currency = "VND")
    private val usd = WalletEntity(id = 4L, name = "USD Card", type = "Bank", currency = "USD")
    private val walletsById = listOf(vcb, cash, mb, usd).associateBy { it.id }

    private fun tx(
        id: Long,
        type: String,
        amount: Long,
        walletId: Long,
        toWalletId: Long? = null,
        note: String = "Gasoline",
        source: String = "manual",
        date: LocalDate = today,
        currency: String = "VND",
        ts: Long = 1_700_000_000_000L + id * 1000L
    ) = TransactionEntity(
        id = id,
        type = type,
        amount = amount,
        currency = currency,
        categoryName = if (type == "income") "Other Income" else "Transportation",
        walletId = walletId,
        toWalletId = toWalletId,
        dateIso = date.toString(),
        monthIso = date.toString().take(7),
        timestampMillis = ts,
        note = note,
        source = source
    )

    @Test
    fun findsMisplacedExpenseOnTargetWalletWhenDiffIsPositive() {
        val gas = tx(id = 10L, type = "expense", amount = 50_000L, walletId = vcb.id, note = "Gasoline")
        val coffee = tx(id = 11L, type = "expense", amount = 35_000L, walletId = vcb.id, note = "Coffee")

        val suspects = BalanceSyncHelper.findSuspectTransactionsForDiff(
            targetWallet = vcb,
            diff = 50_000L, // bank has +50k more than Velo thinks
            transactions = listOf(gas, coffee),
            walletsById = walletsById,
            today = today
        )

        assertEquals(1, suspects.size)
        assertEquals(10L, suspects[0].transaction.id)
        assertEquals(BalanceSyncHelper.SuspectAction.MOVE_OFF_WALLET_OR_DELETE, suspects[0].action)
    }

    @Test
    fun findsExpenseLoggedOnCashWhenVcbIs50kTooHigh() {
        val gasOnCash = tx(id = 20L, type = "expense", amount = 50_000L, walletId = cash.id, note = "Gasoline")

        val suspects = BalanceSyncHelper.findSuspectTransactionsForDiff(
            targetWallet = vcb,
            diff = -50_000L, // bank has -50k less than Velo thinks
            transactions = listOf(gasOnCash),
            walletsById = walletsById,
            today = today
        )

        assertEquals(1, suspects.size)
        assertEquals(20L, suspects[0].transaction.id)
        assertEquals(BalanceSyncHelper.SuspectAction.MOVE_TO_TARGET_WALLET, suspects[0].action)
        assertEquals("Cash", suspects[0].currentWalletName)
    }

    @Test
    fun prioritizesDeletingStaleOppositeBalanceAdjustmentOverOtherSuspects() {
        val oldAdj = tx(
            id = 30L,
            type = "income",
            amount = 50_000L,
            walletId = vcb.id,
            note = "Balance adjustment",
            source = BalanceSyncHelper.SOURCE_BALANCE_SYNC
        )
        val otherIncome = tx(id = 31L, type = "income", amount = 50_000L, walletId = vcb.id, note = "Refund", ts = oldAdj.timestampMillis + 5000L)

        val suspects = BalanceSyncHelper.findSuspectTransactionsForDiff(
            targetWallet = vcb,
            diff = -50_000L,
            transactions = listOf(oldAdj, otherIncome),
            walletsById = walletsById,
            today = today
        )

        assertEquals(2, suspects.size)
        assertEquals(30L, suspects[0].transaction.id)
        assertEquals(BalanceSyncHelper.SuspectAction.DELETE_OLD_ADJUSTMENT, suspects[0].action)
    }

    @Test
    fun ignoresOldTransactionsOutsideLookbackWindowAndForeignCurrencies() {
        val oldGas = tx(id = 40L, type = "expense", amount = 50_000L, walletId = vcb.id, date = today.minusDays(20))
        val usdTx = tx(id = 41L, type = "expense", amount = 50_000L, walletId = usd.id, currency = "USD")

        val suspects = BalanceSyncHelper.findSuspectTransactionsForDiff(
            targetWallet = vcb,
            diff = 50_000L,
            transactions = listOf(oldGas, usdTx),
            walletsById = walletsById,
            today = today
        )

        assertTrue(suspects.isEmpty())
    }

    @Test
    fun detectsStaleAdjustmentWhenUserMovesExpenseFromVcbToCashAfterSync() {
        val gasOnVcb = tx(id = 50L, type = "expense", amount = 50_000L, walletId = vcb.id, note = "Gasoline")
        val gasMovedToCash = gasOnVcb.copy(walletId = cash.id)
        val syncAdj = tx(
            id = 51L,
            type = "income",
            amount = 50_000L,
            walletId = vcb.id,
            note = "Balance adjustment",
            source = "manual" // backwards-compatible with existing pre-v1.3 adjustments!
        )

        val match = BalanceSyncHelper.findStaleAdjustmentAfterChange(
            oldTx = gasOnVcb,
            newTx = gasMovedToCash,
            allTransactions = listOf(gasMovedToCash, syncAdj),
            walletsById = walletsById,
            today = today
        )

        assertNotNull(match)
        assertEquals(51L, match!!.adjustment.id)
        assertEquals(vcb.id, match.walletId)
        assertEquals(50_000L, match.adjustmentSignedImpact)
    }

    @Test
    fun detectsStaleAdjustmentWhenUserDeletesDuplicateExpenseAfterSync() {
        val dupGas = tx(id = 60L, type = "expense", amount = 50_000L, walletId = vcb.id, note = "Gasoline")
        val syncAdj = tx(
            id = 61L,
            type = "income",
            amount = 50_000L,
            walletId = vcb.id,
            note = "Balance adjustment",
            source = BalanceSyncHelper.SOURCE_BALANCE_SYNC
        )

        val match = BalanceSyncHelper.findStaleAdjustmentAfterChange(
            oldTx = dupGas,
            newTx = null,
            allTransactions = listOf(syncAdj),
            walletsById = walletsById,
            today = today
        )

        assertNotNull(match)
        assertEquals(61L, match!!.adjustment.id)
    }

    @Test
    fun doesNotTriggerWhenEditingOrDeletingTheBalanceAdjustmentItself() {
        val adj1 = tx(id = 70L, type = "income", amount = 50_000L, walletId = vcb.id, note = "Balance adjustment", source = BalanceSyncHelper.SOURCE_BALANCE_SYNC)
        val adj2 = tx(id = 71L, type = "expense", amount = 50_000L, walletId = vcb.id, note = "Balance adjustment", source = BalanceSyncHelper.SOURCE_BALANCE_SYNC)

        assertNull(
            BalanceSyncHelper.findStaleAdjustmentAfterChange(
                oldTx = adj1,
                newTx = null,
                allTransactions = listOf(adj2),
                walletsById = walletsById,
                today = today
            )
        )
    }

    @Test
    fun doesNotTriggerWhenOppositeSignAdjustmentOrDifferentAmount() {
        val gasOnVcb = tx(id = 80L, type = "expense", amount = 50_000L, walletId = vcb.id)
        val gasMovedToCash = gasOnVcb.copy(walletId = cash.id)
        // An expense adjustment (-50k) would NOT cancel a +50k wallet delta; it would be the wrong sign
        val oppositeAdj = tx(id = 81L, type = "expense", amount = 50_000L, walletId = vcb.id, note = "Balance adjustment")
        // Larger +80k adjustment should not be touched automatically
        val largerAdj = tx(id = 82L, type = "income", amount = 80_000L, walletId = vcb.id, note = "Balance adjustment")

        val match = BalanceSyncHelper.findStaleAdjustmentAfterChange(
            oldTx = gasOnVcb,
            newTx = gasMovedToCash,
            allTransactions = listOf(gasMovedToCash, oppositeAdj, largerAdj),
            walletsById = walletsById,
            today = today
        )

        assertNull(match)
    }

    @Test
    fun walletEligibilityBlocksCashAndUnrelatedBanks() {
        assertTrue(BalanceSyncHelper.isWalletEligibleForBankBalanceSync(vcb, vcb.id, "Vietcombank"))
        assertFalse(BalanceSyncHelper.isWalletEligibleForBankBalanceSync(cash, vcb.id, "Vietcombank"))
        assertFalse(BalanceSyncHelper.isWalletEligibleForBankBalanceSync(mb, vcb.id, "Vietcombank"))
        assertFalse(BalanceSyncHelper.isWalletEligibleForBankBalanceSync(usd, usd.id, "Vietcombank"))
        // If user manually switches to VCB Main even when initial match was MB, VCB Main still matches Vietcombank
        assertTrue(BalanceSyncHelper.isWalletEligibleForBankBalanceSync(vcb, mb.id, "Vietcombank"))
    }

    @Test
    fun walletEligibilitySupportsInternationalCurrenciesAndBanks() {
        val chaseUsd = WalletEntity(id = 10L, name = "Chase Checking", type = "Bank", currency = "USD")
        val revolutEur = WalletEntity(id = 11L, name = "Revolut EUR", type = "Bank", currency = "EUR")
        val cashUsd = WalletEntity(id = 12L, name = "USD Cash", type = "Cash", currency = "USD")

        // Same-currency matched bank wallet is eligible
        assertTrue(BalanceSyncHelper.isWalletEligibleForBankBalanceSync(chaseUsd, chaseUsd.id, "Chase", "USD"))
        assertTrue(BalanceSyncHelper.isWalletEligibleForBankBalanceSync(revolutEur, revolutEur.id, "Revolut", "EUR"))
        // Manual switch to matching international bank wallet works when currency matches
        assertTrue(BalanceSyncHelper.isWalletEligibleForBankBalanceSync(chaseUsd, revolutEur.id, "Chase", "USD"))
        // Currency mismatch or Cash wallet is blocked
        assertFalse(BalanceSyncHelper.isWalletEligibleForBankBalanceSync(chaseUsd, chaseUsd.id, "Chase", "EUR"))
        assertFalse(BalanceSyncHelper.isWalletEligibleForBankBalanceSync(cashUsd, cashUsd.id, "Chase", "USD"))
    }
}
