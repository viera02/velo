package com.velo.spend.data.util

import androidx.compose.runtime.Immutable
import com.velo.spend.data.model.DebtEntity
import com.velo.spend.data.model.PendingNotificationEntity
import com.velo.spend.data.model.RecurringEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs

@Immutable
sealed interface AlertPlanMatch {
    data class DebtMatch(val debt: DebtEntity) : AlertPlanMatch
    data class BillMatch(val bill: RecurringEntity) : AlertPlanMatch
}

/**
 * Matches incoming bank alerts against active Debts (e.g. SPayLater, Samsung Finance)
 * and Recurring Bills so users can record them cleanly in one tap without double-counting.
 */
object AlertPlanMatcher {

    private val stopwords = setOf(
        "thanh", "toan", "tra", "tien", "phi", "bill", "pay", "payment", "the", "for", "and", "hoa", "don"
    )

    fun match(
        alert: PendingNotificationEntity,
        debts: List<DebtEntity>,
        recurringBills: List<RecurringEntity>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): AlertPlanMatch? {
        val alertFolded = MerchantMemoryIndex.toAsciiFold(
            MerchantMemoryIndex.normalizeKey("${alert.rawTitle} ${alert.rawText}")
        )
        val alertTokens = tokenize(alertFolded)

        // 1. Check unsettled debts whose direction aligns with alert type
        val expectedDirection = if (alert.detectedType == "income") "owe_me" else "i_owe"
        val activeDebts = debts.filter { !it.settled && it.direction == expectedDirection && it.paidAmount < it.totalAmount }
        val debtHit = activeDebts
            .mapNotNull { debt ->
                val score = keywordScore(debt.personName, alertFolded, alertTokens)
                if (score > 0) debt to score else null
            }
            .maxByOrNull { it.second }
            ?.first
        if (debtHit != null) return AlertPlanMatch.DebtMatch(debtHit)

        // 2. Check active recurring bills with matching type
        val alertDate = runCatching {
            Instant.ofEpochMilli(alert.timestampMillis).atZone(zoneId).toLocalDate()
        }.getOrDefault(LocalDate.now())

        val activeBills = recurringBills.filter { it.active && it.type == alert.detectedType }
        val billHit = activeBills
            .mapNotNull { bill ->
                val kwScore = keywordScore(bill.title, alertFolded, alertTokens)
                val exactAmount = bill.amount == alert.detectedAmount
                val nearDueDate = runCatching {
                    abs(ChronoUnit.DAYS.between(LocalDate.parse(bill.nextDueDateIso), alertDate)) <= 5L
                }.getOrDefault(false)
                val sameCategory = bill.categoryName.equals(alert.suggestedCategory, ignoreCase = true) &&
                    bill.categoryName != "Other Expense"

                val totalScore = when {
                    kwScore > 0 && exactAmount -> kwScore + 50
                    kwScore > 0 -> kwScore + 20
                    exactAmount && (nearDueDate || sameCategory) && bill.amount >= 20_000L -> 15
                    else -> 0
                }
                if (totalScore > 0) bill to totalScore else null
            }
            .maxByOrNull { it.second }
            ?.first
        if (billHit != null) return AlertPlanMatch.BillMatch(billHit)

        return null
    }

    private fun tokenize(folded: String): Set<String> =
        folded.split(' ')
            .filter { it.length >= 2 && it !in stopwords }
            .toSet()

    private fun keywordScore(targetName: String, alertFolded: String, alertTokens: Set<String>): Int {
        val foldedName = MerchantMemoryIndex.toAsciiFold(MerchantMemoryIndex.normalizeKey(targetName))
        if (foldedName.length < 3) return 0
        if (alertFolded.contains(foldedName)) return 100 + foldedName.length
        // Compact match without spaces (e.g. "SPay Later" matches "SPAYLATER")
        val compactTarget = foldedName.replace(" ", "")
        val compactAlert = alertFolded.replace(" ", "")
        if (compactTarget.length >= 5 && compactAlert.contains(compactTarget)) {
            return 90 + compactTarget.length
        }
        val targetTokens = tokenize(foldedName)
        if (targetTokens.isEmpty()) return 0
        if (targetTokens.size >= 2 && targetTokens.all { it in alertTokens }) {
            return 70 + targetTokens.size * 5
        }
        return 0
    }
}
