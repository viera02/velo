package com.velo.spend.data.util

import androidx.compose.runtime.Immutable
import com.velo.spend.data.model.TransactionEntity
import com.velo.spend.data.model.WalletEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/**
 * Pure-Kotlin helper that makes Bank Balance Sync defensive against real-world user mistakes:
 * 1. Before adding a Balance adjustment, scans recent transactions to spot the likely culprit
 *    (a transaction logged on the wrong account, a duplicate entry, or a stale opposite Balance adjustment).
 * 2. After editing or deleting a transaction (e.g. moving a 50k expense from VCB Main -> Cash),
 *    detects any recent Balance adjustment on the affected wallet that was offsetting that exact change
 *    so the user can remove it in one tap instead of ending up double-counted.
 */
object BalanceSyncHelper {

    const val SOURCE_BALANCE_SYNC = "balance_sync"
    const val ADJUSTMENT_NOTE = "Balance adjustment"
    const val DEFAULT_LOOKBACK_DAYS = 14L

    enum class SuspectAction {
        /** A stale opposite Balance adjustment on the target wallet -> delete it. */
        DELETE_OLD_ADJUSTMENT,
        /** An expense/income on the target wallet -> move it to another wallet or delete it. */
        MOVE_OFF_WALLET_OR_DELETE,
        /** An expense/income on another same-currency wallet -> move it onto the target wallet. */
        MOVE_TO_TARGET_WALLET
    }

    @Immutable
    data class SyncSuspect(
        val transaction: TransactionEntity,
        val action: SuspectAction,
        val currentWalletName: String
    )

    @Immutable
    data class StaleAdjustmentMatch(
        val adjustment: TransactionEntity,
        val walletId: Long,
        val walletName: String,
        /** Signed impact of the adjustment (e.g. +50_000 for income adjustment, -50_000 for expense adjustment). */
        val adjustmentSignedImpact: Long
    )

    fun isBalanceAdjustment(tx: TransactionEntity): Boolean =
        tx.source.equals(SOURCE_BALANCE_SYNC, ignoreCase = true) ||
            tx.note.trim().equals(ADJUSTMENT_NOTE, ignoreCase = true)

    /**
     * Exact signed balance impact of [tx] on [walletId] in the wallet's own currency.
     * Note: for cross-currency transfers where [tx.currency] != destination wallet currency,
     * callers should guard with matching currency before comparing amounts.
     */
    fun walletSignedImpact(tx: TransactionEntity, walletId: Long): Long = when (tx.type) {
        "income" -> if (tx.walletId == walletId) tx.amount else 0L
        "expense" -> if (tx.walletId == walletId) -tx.amount else 0L
        "transfer" -> {
            var delta = 0L
            if (tx.walletId == walletId) delta -= tx.amount
            if (tx.toWalletId == walletId) delta += tx.amount
            delta
        }
        else -> 0L
    }

    /**
     * Checks whether a wallet is safe to compare against a bank notification's reported balance.
     * Never sync physical Cash against a bank's reported balance, require matching currency between
     * wallet and alert, and require same-bank match if the user switched away from the auto-matched wallet.
     */
    fun isWalletEligibleForBankBalanceSync(
        wallet: WalletEntity,
        initialMatchedWalletId: Long,
        appLabel: String,
        alertCurrency: String = "VND"
    ): Boolean {
        if (!wallet.currency.equals(alertCurrency, ignoreCase = true)) return false
        if (wallet.type.equals("Cash", ignoreCase = true)) return false
        if (wallet.id == initialMatchedWalletId) return true
        val bankKey = appLabel.lowercase()
        val wn = wallet.name.lowercase()
        val keywords = when {
            bankKey.contains("vietcombank") || bankKey.contains("vcb") -> listOf("vcb", "vietcombank")
            bankKey.contains("mb") -> listOf("mb")
            bankKey.contains("techcombank") || bankKey.contains("tcb") -> listOf("tcb", "techcombank")
            bankKey.contains("tpbank") || bankKey.contains("tpb") -> listOf("tpb", "tpbank")
            bankKey.contains("momo") -> listOf("momo")
            bankKey.contains("zalopay") || bankKey.contains("zalo") -> listOf("zalo")
            bankKey.contains("shopeepay") -> listOf("shopee")
            bankKey.contains("bidv") -> listOf("bidv")
            bankKey.contains("acb") -> listOf("acb")
            bankKey.contains("vpbank") || bankKey.contains("vpb") -> listOf("vpbank", "vpb")
            bankKey.contains("revolut") -> listOf("revolut")
            bankKey.contains("wise") -> listOf("wise")
            bankKey.contains("monzo") -> listOf("monzo")
            bankKey.contains("starling") -> listOf("starling")
            bankKey.contains("n26") -> listOf("n26")
            bankKey.contains("chase") -> listOf("chase")
            bankKey.contains("bank of america") || bankKey.contains("bofa") -> listOf("bank of america", "bofa")
            bankKey.contains("wells fargo") -> listOf("wells fargo")
            bankKey.contains("citi") -> listOf("citi")
            bankKey.contains("capital one") -> listOf("capital one")
            bankKey.contains("amex") || bankKey.contains("american express") -> listOf("amex", "american express")
            bankKey.contains("paypal") -> listOf("paypal")
            bankKey.contains("venmo") -> listOf("venmo")
            bankKey.contains("cash app") -> listOf("cash app")
            bankKey.contains("dbs") -> listOf("dbs")
            bankKey.contains("ocbc") -> listOf("ocbc")
            bankKey.contains("uob") -> listOf("uob")
            bankKey.contains("grab") -> listOf("grab")
            bankKey.contains("touch 'n go") || bankKey.contains("tng") -> listOf("touch 'n go", "tng")
            bankKey.contains("gcash") -> listOf("gcash")
            bankKey.contains("paypay") -> listOf("paypay")
            bankKey.contains("kakao") -> listOf("kakao")
            bankKey.contains("gopay") -> listOf("gopay")
            else -> listOf(bankKey.replace("(test)", "").trim()).filter { it.length >= 3 }
        }
        return keywords.any { kw ->
            if (kw.length <= 2) {
                Regex("""(?<![a-z])${Regex.escape(kw)}(?![a-z])""").containsMatchIn(wn)
            } else {
                wn.contains(kw)
            }
        }
    }

    /**
     * Scans recent transactions (last [lookbackDays] days) to find plausible single-transaction
     * explanations for `diff = reportedBankBalance - projectedVeloBalance` on [targetWallet].
     *
     * Priority order:
     * 1. Stale opposite Balance adjustment on [targetWallet] (e.g. +50k adj when diff is -50k)
     * 2. Manual expense/income on [targetWallet] whose removal/move fixes [diff] exactly
     * 3. Manual expense/income on another same-currency wallet whose move onto [targetWallet] fixes [diff]
     * 4. Notification/other expense/income on [targetWallet] matching [diff]
     */
    fun findSuspectTransactionsForDiff(
        targetWallet: WalletEntity,
        diff: Long,
        transactions: List<TransactionEntity>,
        walletsById: Map<Long, WalletEntity>,
        today: LocalDate = LocalDate.now(),
        lookbackDays: Long = DEFAULT_LOOKBACK_DAYS,
        maxResults: Int = 3
    ): List<SyncSuspect> {
        if (diff == 0L || transactions.isEmpty()) return emptyList()
        val absDiff = abs(diff)
        val cutoffDate = today.minusDays(lookbackDays)

        data class RankedSuspect(val priority: Int, val timestamp: Long, val suspect: SyncSuspect)

        val candidates = ArrayList<RankedSuspect>()

        for (tx in transactions) {
            if (tx.type != "expense" && tx.type != "income") continue
            if (tx.amount != absDiff) continue
            if (!tx.currency.equals(targetWallet.currency, ignoreCase = true)) continue

            val txDate = parseTxDate(tx) ?: continue
            if (txDate.isBefore(cutoffDate)) continue

            val isAdj = isBalanceAdjustment(tx)
            val txWallet = walletsById[tx.walletId]
            val txWalletName = txWallet?.name ?: ""
            val impactOnTarget = walletSignedImpact(tx, targetWallet.id)

            if (tx.walletId == targetWallet.id) {
                // Removing/moving this tx changes targetWallet by (-impactOnTarget).
                // It fixes `diff` iff -impactOnTarget == diff  <=>  impactOnTarget == -diff.
                if (impactOnTarget == -diff) {
                    if (isAdj) {
                        candidates.add(
                            RankedSuspect(
                                priority = 0,
                                timestamp = tx.timestampMillis,
                                suspect = SyncSuspect(
                                    transaction = tx,
                                    action = SuspectAction.DELETE_OLD_ADJUSTMENT,
                                    currentWalletName = txWalletName
                                )
                            )
                        )
                    } else {
                        val prio = if (tx.source == "manual") 1 else 3
                        candidates.add(
                            RankedSuspect(
                                priority = prio,
                                timestamp = tx.timestampMillis,
                                suspect = SyncSuspect(
                                    transaction = tx,
                                    action = SuspectAction.MOVE_OFF_WALLET_OR_DELETE,
                                    currentWalletName = txWalletName
                                )
                            )
                        )
                    }
                }
            } else if (!isAdj && txWallet != null && txWallet.currency.equals(targetWallet.currency, ignoreCase = true)) {
                // Moving this tx FROM txWallet TO targetWallet changes targetWallet by (+signedAmount).
                val signedAmount = if (tx.type == "income") tx.amount else -tx.amount
                if (signedAmount == diff && tx.source == "manual") {
                    candidates.add(
                        RankedSuspect(
                            priority = 2,
                            timestamp = tx.timestampMillis,
                            suspect = SyncSuspect(
                                transaction = tx,
                                action = SuspectAction.MOVE_TO_TARGET_WALLET,
                                currentWalletName = txWalletName
                            )
                        )
                    )
                }
            }
        }

        return candidates
            .sortedWith(compareBy<RankedSuspect> { it.priority }.thenByDescending { it.timestamp })
            .take(maxResults)
            .map { it.suspect }
    }

    /**
     * Called when an existing non-adjustment transaction [oldTx] is edited into [newTx]
     * or deleted ([newTx] == null).
     *
     * Computes the net balance delta applied to each affected wallet, and checks whether any
     * affected wallet has a recent Balance adjustment with the EXACT same signed impact.
     *
     * Example:
     * - User synced VCB Main (+50,000 income adjustment) while Gasoline (-50,000) was mistakenly on VCB Main.
     * - Later, user moves Gasoline from VCB Main -> Cash.
     * - delta(VCB Main) = 0 - (-50,000) = +50,000.
     * - VCB Main has a recent Balance adjustment with signedImpact = +50,000.
     * - Same sign & magnitude => double-counted! Returns that adjustment so UI can offer 1-tap removal.
     */
    fun findStaleAdjustmentAfterChange(
        oldTx: TransactionEntity,
        newTx: TransactionEntity?,
        allTransactions: List<TransactionEntity>,
        walletsById: Map<Long, WalletEntity>,
        today: LocalDate = LocalDate.now(),
        lookbackDays: Long = DEFAULT_LOOKBACK_DAYS
    ): StaleAdjustmentMatch? {
        // Never trigger when editing/deleting a Balance adjustment itself
        if (isBalanceAdjustment(oldTx)) return null
        if (newTx != null && isBalanceAdjustment(newTx)) return null

        val affectedWalletIds = linkedSetOf<Long>()
        affectedWalletIds.add(oldTx.walletId)
        oldTx.toWalletId?.let { affectedWalletIds.add(it) }
        if (newTx != null) {
            affectedWalletIds.add(newTx.walletId)
            newTx.toWalletId?.let { affectedWalletIds.add(it) }
        }

        val cutoffDate = today.minusDays(lookbackDays)
        val matches = ArrayList<StaleAdjustmentMatch>()

        for (wId in affectedWalletIds) {
            val wallet = walletsById[wId] ?: continue
            // Skip cross-currency transfer destination edge cases where amount isn't in wallet currency
            val oldRelevant = (oldTx.walletId == wId || oldTx.toWalletId == wId)
            val newRelevant = newTx != null && (newTx.walletId == wId || newTx.toWalletId == wId)
            if (oldRelevant && !oldTx.currency.equals(wallet.currency, ignoreCase = true)) continue
            if (newRelevant && !newTx!!.currency.equals(wallet.currency, ignoreCase = true)) continue

            val oldImpact = walletSignedImpact(oldTx, wId)
            val newImpact = if (newTx != null) walletSignedImpact(newTx, wId) else 0L
            val delta = newImpact - oldImpact
            if (delta == 0L) continue

            // Find most recent Balance adjustment on this wallet with signedImpact == delta
            val matchingAdj = allTransactions
                .asSequence()
                .filter { adj ->
                    adj.id != oldTx.id &&
                        adj.walletId == wId &&
                        isBalanceAdjustment(adj) &&
                        walletSignedImpact(adj, wId) == delta
                }
                .filter { adj ->
                    val d = parseTxDate(adj) ?: return@filter false
                    !d.isBefore(cutoffDate)
                }
                .maxByOrNull { it.timestampMillis }

            if (matchingAdj != null) {
                matches.add(
                    StaleAdjustmentMatch(
                        adjustment = matchingAdj,
                        walletId = wId,
                        walletName = wallet.name,
                        adjustmentSignedImpact = delta
                    )
                )
            }
        }

        // Prefer the wallet the transaction was moved OFF of (oldTx.walletId) if both matched, else newest adjustment
        return matches.maxWithOrNull(
            compareBy<StaleAdjustmentMatch> { it.walletId == oldTx.walletId }
                .thenBy { it.adjustment.timestampMillis }
        )
    }

    private fun parseTxDate(tx: TransactionEntity): LocalDate? {
        runCatching { LocalDate.parse(tx.dateIso) }.getOrNull()?.let { return it }
        if (tx.timestampMillis > 0L) {
            return runCatching {
                Instant.ofEpochMilli(tx.timestampMillis).atZone(ZoneId.systemDefault()).toLocalDate()
            }.getOrNull()
        }
        return null
    }
}
