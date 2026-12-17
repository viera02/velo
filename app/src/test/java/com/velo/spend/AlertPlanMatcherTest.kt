package com.velo.spend

import com.velo.spend.data.model.DebtEntity
import com.velo.spend.data.model.PendingNotificationEntity
import com.velo.spend.data.model.RecurringEntity
import com.velo.spend.data.util.AlertPlanMatch
import com.velo.spend.data.util.AlertPlanMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class AlertPlanMatcherTest {

    private fun alert(
        title: String,
        text: String,
        amount: Long,
        type: String = "expense",
        category: String = "Other Expense",
        dateIso: String = "2026-12-17"
    ) = PendingNotificationEntity(
        appPackage = "com.VCB",
        appLabel = "Vietcombank",
        rawTitle = title,
        rawText = text,
        detectedType = type,
        detectedAmount = amount,
        suggestedCategory = category,
        timestampMillis = LocalDate.parse(dateIso).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    )

    @Test
    fun matchesActiveInstallmentDebtLikeSpayLaterAndSamsungFinance() {
        val debts = listOf(
            DebtEntity(id = 1L, personName = "SPayLater", direction = "i_owe", totalAmount = 4_500_000L, paidAmount = 1_500_000L),
            DebtEntity(id = 2L, personName = "Samsung Finance", direction = "i_owe", totalAmount = 12_000_000L, paidAmount = 0L),
            DebtEntity(id = 3L, personName = "Old Settled Debt", direction = "i_owe", totalAmount = 500_000L, paidAmount = 500_000L, settled = true)
        )

        val match1 = AlertPlanMatcher.match(
            alert("SPayLater Payment", "TK VCB -750,000 VND. ND: Thanh toan SPayLater thang 12", 750_000L),
            debts,
            emptyList(),
            ZoneOffset.UTC
        )
        assertTrue(match1 is AlertPlanMatch.DebtMatch)
        assertEquals("SPayLater", (match1 as AlertPlanMatch.DebtMatch).debt.personName)

        val match2 = AlertPlanMatcher.match(
            alert("Samsung Finance", "TK VCB -1,200,000 VND. ND: Samsung Finance installment", 1_200_000L),
            debts,
            emptyList(),
            ZoneOffset.UTC
        )
        assertTrue(match2 is AlertPlanMatch.DebtMatch)
        assertEquals("Samsung Finance", (match2 as AlertPlanMatch.DebtMatch).debt.personName)

        // Settled debt should never match
        val noMatch = AlertPlanMatcher.match(
            alert("Old Settled Debt", "TK VCB -500,000 VND", 500_000L),
            debts,
            emptyList(),
            ZoneOffset.UTC
        )
        assertNull(noMatch)
    }

    @Test
    fun matchesRecurringBillByKeywordOrExactAmountNearDueDate() {
        val bills = listOf(
            RecurringEntity(
                id = 10L,
                title = "Spotify Premium",
                type = "expense",
                amount = 59_000L,
                categoryName = "Subscriptions",
                walletId = 1L,
                nextDueDateIso = "2026-12-18"
            )
        )

        val byAmountAndDue = AlertPlanMatcher.match(
            alert("Card Charge", "TK VCB -59,000 VND lúc 17-12-2026", 59_000L, dateIso = "2026-12-17"),
            emptyList(),
            bills,
            ZoneOffset.UTC
        )
        assertTrue(byAmountAndDue is AlertPlanMatch.BillMatch)
        assertEquals("Spotify Premium", (byAmountAndDue as AlertPlanMatch.BillMatch).bill.title)
    }
}
