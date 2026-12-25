package com.velo.spend.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "wallets")
data class WalletEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String = "Cash", // Cash, Bank, Card, E-Wallet, Savings, Investment
    val role: String = "spending", // spending, bills, reserve, savings
    val currency: String = "VND",
    val initialBalance: Long = 0L,
    val exchangeRateToVnd: Double = 1.0,
    val colorHex: Long = 0xFF10B981,
    val iconKey: String = "wallet",
    val includeInTotal: Boolean = true,
    val maturityDateIso: String = "", // optional YYYY-MM-DD for term savings
    val interestRatePct: Double = 0.0, // optional APY % for savings
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String = "expense", // expense, income
    val iconKey: String = "category",
    val colorHex: Long = 0xFF64748B,
    val isDefault: Boolean = false
)

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String, // expense, income, transfer
    val amount: Long,
    val currency: String = "VND",
    val categoryName: String,
    val walletId: Long,
    val toWalletId: Long? = null,
    val dateIso: String, // YYYY-MM-DD
    val monthIso: String, // YYYY-MM
    val timestampMillis: Long = System.currentTimeMillis(),
    val note: String = "",
    val tags: String = "", // comma-separated
    val receiptUri: String? = null,
    val source: String = "manual" // manual, money_lover, notification, recurring
)

@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val categoryName: String? = null, // null = overall budget
    val limitAmount: Long,
    val period: String = "monthly", // monthly, weekly
    val alertThresholdPct: Int = 80,
    val active: Boolean = true,
    val excludedCategories: String = "" // comma-separated fixed categories excluded from overall budget & pace
) {
    fun excludedSet(): Set<String> =
        excludedCategories.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
}

@Entity(tableName = "recurring")
data class RecurringEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val type: String = "expense", // expense, income
    val amount: Long,
    val categoryName: String,
    val walletId: Long,
    val frequency: String = "monthly", // daily, weekly, monthly, yearly
    val nextDueDateIso: String, // YYYY-MM-DD
    val autoLog: Boolean = false,
    val note: String = "",
    val active: Boolean = true,
    val isVariable: Boolean = false
)

@Entity(tableName = "debts")
data class DebtEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personName: String,
    val direction: String = "i_owe", // i_owe, owe_me
    val totalAmount: Long,
    val paidAmount: Long = 0L,
    val dueDateIso: String = "",
    val note: String = "",
    val settled: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val targetAmount: Long,
    val savedAmount: Long = 0L,
    val targetDateIso: String = "",
    val iconKey: String = "savings",
    val colorHex: Long = 0xFF38BDF8,
    val note: String = "",
    val linkedWalletIds: String = ""
) {
    fun linkedWalletIdSet(): Set<Long> =
        linkedWalletIds.split(",").mapNotNull { it.trim().toLongOrNull() }.filter { it > 0L }.toSet()
}

@Entity(tableName = "pending_notifications")
data class PendingNotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val appPackage: String,
    val appLabel: String,
    val rawTitle: String,
    val rawText: String,
    val detectedType: String, // expense, income
    val detectedAmount: Long,
    val suggestedCategory: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val status: String = "pending" // pending, approved, dismissed
)
