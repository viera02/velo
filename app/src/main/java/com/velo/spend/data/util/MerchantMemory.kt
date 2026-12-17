package com.velo.spend.data.util

import androidx.compose.runtime.Immutable
import com.velo.spend.data.model.TransactionEntity
import java.text.Normalizer

@Immutable
data class MerchantSuggestion(
    val categoryName: String,
    val walletId: Long?,
    val hits: Int
)

/**
 * Pure-Kotlin merchant memory engine learned from the user's own transaction history.
 * Used by both Bank Notification Capture and Quick Entry to suggest categories and wallets
 * for repeat merchants without needing extra database tables.
 */
@Immutable
class MerchantMemoryIndex private constructor(
    private val exactByType: Map<String, Map<String, MerchantSuggestion>>,
    private val asciiByType: Map<String, Map<String, MerchantSuggestion>>
) {
    fun suggest(query: String, type: String): MerchantSuggestion? {
        if (type == "transfer") return null
        val exactKey = normalizeKey(query)
        if (exactKey.length < 2) return null

        val exactMap = exactByType[type].orEmpty()
        exactMap[exactKey]?.let { return it }

        val asciiKey = toAsciiFold(exactKey)
        val asciiMap = asciiByType[type].orEmpty()
        asciiMap[asciiKey]?.let { return it }

        // Substring fallback: e.g. "GS25 THE METT" matches past history for "GS25"
        if (asciiKey.length >= 4) {
            val bestContained = asciiMap.entries
                .filter { (k, _) ->
                    k.length >= 4 && (asciiKey.contains(k) || k.contains(asciiKey))
                }
                .maxWithOrNull(
                    compareBy<Map.Entry<String, MerchantSuggestion>> { it.key.length }
                        .thenBy { it.value.hits }
                )
            if (bestContained != null) return bestContained.value
        }

        return null
    }

    companion object {
        val EMPTY = MerchantMemoryIndex(emptyMap(), emptyMap())

        private val STRIP_NOISE_REGEX = Regex("""(?i)\b(?:ref|txn|order|ma gd|mã gd|hd|hđ)\b.*$""")
        private val NON_ALNUM_REGEX = Regex("""[^\p{L}\p{N}\s]+""")
        private val DIACRITICS_REGEX = Regex("""\p{InCombiningDiacriticalMarks}+""")

        fun normalizeKey(raw: String): String {
            val nfc = Normalizer.normalize(raw.trim(), Normalizer.Form.NFC)
            val withoutNoise = STRIP_NOISE_REGEX.replace(nfc, "")
            return NON_ALNUM_REGEX.replace(withoutNoise, " ")
                .lowercase()
                .replace(Regex("""\s+"""), " ")
                .trim()
        }

        fun toAsciiFold(normalized: String): String {
            val nfd = Normalizer.normalize(normalized, Normalizer.Form.NFD)
            return DIACRITICS_REGEX.replace(nfd, "")
                .replace('đ', 'd')
                .replace('Đ', 'd')
        }

        fun build(
            transactions: List<TransactionEntity>,
            validCategories: Set<String> = emptySet()
        ): MerchantMemoryIndex {
            if (transactions.isEmpty()) return EMPTY

            // Group by (type, normalizedKey) -> list of transactions
            val exactGrouped = HashMap<String, HashMap<String, MutableList<TransactionEntity>>>()
            val asciiGrouped = HashMap<String, HashMap<String, MutableList<TransactionEntity>>>()

            for (tx in transactions) {
                if (tx.type != "expense" && tx.type != "income") continue
                if (BalanceSyncHelper.isBalanceAdjustment(tx)) continue
                if (tx.note.isBlank()) continue
                if (validCategories.isNotEmpty() && tx.categoryName !in validCategories) continue

                val exactKey = normalizeKey(tx.note)
                if (exactKey.length < 2) continue
                val asciiKey = toAsciiFold(exactKey)

                exactGrouped.getOrPut(tx.type) { HashMap() }
                    .getOrPut(exactKey) { ArrayList() }
                    .add(tx)
                asciiGrouped.getOrPut(tx.type) { HashMap() }
                    .getOrPut(asciiKey) { ArrayList() }
                    .add(tx)
            }

            fun resolveMap(
                grouped: Map<String, Map<String, List<TransactionEntity>>>
            ): Map<String, Map<String, MerchantSuggestion>> {
                return grouped.mapValues { (_, byKey) ->
                    byKey.mapValues { (_, list) ->
                        val bestCat = list.groupBy { it.categoryName }
                            .entries
                            .maxWith(
                                compareBy<Map.Entry<String, List<TransactionEntity>>> { it.value.size }
                                    .thenBy { e -> e.value.maxOf { it.timestampMillis } }
                            )
                        val bestWallet = list.groupBy { it.walletId }
                            .entries
                            .maxWithOrNull(
                                compareBy<Map.Entry<Long, List<TransactionEntity>>> { it.value.size }
                                    .thenBy { e -> e.value.maxOf { it.timestampMillis } }
                            )?.key
                        MerchantSuggestion(
                            categoryName = bestCat.key,
                            walletId = bestWallet,
                            hits = bestCat.value.size
                        )
                    }
                }
            }

            return MerchantMemoryIndex(
                exactByType = resolveMap(exactGrouped),
                asciiByType = resolveMap(asciiGrouped)
            )
        }
    }
}
