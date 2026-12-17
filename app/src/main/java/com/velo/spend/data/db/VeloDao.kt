package com.velo.spend.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.velo.spend.data.model.BudgetEntity
import com.velo.spend.data.model.CategoryEntity
import com.velo.spend.data.model.DebtEntity
import com.velo.spend.data.model.PendingNotificationEntity
import com.velo.spend.data.model.RecurringEntity
import com.velo.spend.data.model.SavingsGoalEntity
import com.velo.spend.data.model.TransactionEntity
import com.velo.spend.data.model.WalletEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface VeloDao {

    // Wallets
    @Query("SELECT * FROM wallets ORDER BY id ASC")
    fun observeWallets(): Flow<List<WalletEntity>>

    @Query("SELECT * FROM wallets ORDER BY id ASC")
    suspend fun getWalletsOnce(): List<WalletEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWallet(wallet: WalletEntity): Long

    @Update
    suspend fun updateWallet(wallet: WalletEntity)

    @Delete
    suspend fun deleteWallet(wallet: WalletEntity)

    @Query("DELETE FROM wallets")
    suspend fun clearAllWallets()

    // Categories
    @Query("SELECT * FROM categories ORDER BY type ASC, name ASC")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY type ASC, name ASC")
    suspend fun getCategoriesOnce(): List<CategoryEntity>

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun countCategories(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity): Long

    @Update
    suspend fun updateCategory(category: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Delete
    suspend fun deleteCategory(category: CategoryEntity)

    @Query("DELETE FROM categories")
    suspend fun clearAllCategories()

    @Query("UPDATE transactions SET categoryName = :newName WHERE categoryName = :oldName")
    suspend fun renameCategoryInTransactions(oldName: String, newName: String)

    @Query("UPDATE budgets SET categoryName = :newName WHERE categoryName = :oldName")
    suspend fun renameCategoryInBudgets(oldName: String, newName: String)

    @Query("UPDATE recurring SET categoryName = :newName WHERE categoryName = :oldName")
    suspend fun renameCategoryInRecurring(oldName: String, newName: String)

    // Transactions
    @Query("SELECT * FROM transactions ORDER BY dateIso DESC, id DESC")
    fun observeAllTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY dateIso DESC, id DESC")
    suspend fun getAllTransactionsOnce(): List<TransactionEntity>

    @Query("SELECT COUNT(*) FROM transactions")
    suspend fun countTransactions(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(tx: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(txs: List<TransactionEntity>)

    @Update
    suspend fun updateTransaction(tx: TransactionEntity)

    @Delete
    suspend fun deleteTransaction(tx: TransactionEntity)

    @Query("UPDATE transactions SET walletId = :toWalletId WHERE walletId = :fromWalletId")
    suspend fun reassignWalletTransactions(fromWalletId: Long, toWalletId: Long)

    @Query("UPDATE transactions SET toWalletId = :toWalletId WHERE toWalletId = :fromWalletId")
    suspend fun reassignWalletToWalletTransactions(fromWalletId: Long, toWalletId: Long)

    @Query("DELETE FROM transactions WHERE type = 'transfer' AND walletId = toWalletId")
    suspend fun deleteSelfTransfers()

    @Query("UPDATE recurring SET walletId = :toWalletId WHERE walletId = :fromWalletId")
    suspend fun reassignRecurringWallet(fromWalletId: Long, toWalletId: Long)

    @Query("DELETE FROM transactions")
    suspend fun clearAllTransactions()

    // Budgets
    @Query("SELECT * FROM budgets ORDER BY active DESC, id ASC")
    fun observeBudgets(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets ORDER BY id ASC")
    suspend fun getBudgetsOnce(): List<BudgetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBudget(budget: BudgetEntity): Long

    @Update
    suspend fun updateBudget(budget: BudgetEntity)

    @Delete
    suspend fun deleteBudget(budget: BudgetEntity)

    @Query("DELETE FROM budgets")
    suspend fun clearAllBudgets()

    // Recurring
    @Query("SELECT * FROM recurring ORDER BY active DESC, nextDueDateIso ASC")
    fun observeRecurring(): Flow<List<RecurringEntity>>

    @Query("SELECT * FROM recurring ORDER BY id ASC")
    suspend fun getRecurringOnce(): List<RecurringEntity>

    @Query("SELECT * FROM recurring WHERE active = 1")
    suspend fun getActiveRecurringOnce(): List<RecurringEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecurring(item: RecurringEntity): Long

    @Update
    suspend fun updateRecurring(item: RecurringEntity)

    @Delete
    suspend fun deleteRecurring(item: RecurringEntity)

    @Query("DELETE FROM recurring")
    suspend fun clearAllRecurring()

    // Debts
    @Query("SELECT * FROM debts ORDER BY settled ASC, createdAt DESC")
    fun observeDebts(): Flow<List<DebtEntity>>

    @Query("SELECT * FROM debts ORDER BY id ASC")
    suspend fun getDebtsOnce(): List<DebtEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDebt(debt: DebtEntity): Long

    @Update
    suspend fun updateDebt(debt: DebtEntity)

    @Delete
    suspend fun deleteDebt(debt: DebtEntity)

    @Query("DELETE FROM debts")
    suspend fun clearAllDebts()

    // Savings Goals
    @Query("SELECT * FROM savings_goals ORDER BY id ASC")
    fun observeGoals(): Flow<List<SavingsGoalEntity>>

    @Query("SELECT * FROM savings_goals ORDER BY id ASC")
    suspend fun getGoalsOnce(): List<SavingsGoalEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoal(goal: SavingsGoalEntity): Long

    @Update
    suspend fun updateGoal(goal: SavingsGoalEntity)

    @Delete
    suspend fun deleteGoal(goal: SavingsGoalEntity)

    @Query("DELETE FROM savings_goals")
    suspend fun clearAllGoals()

    // Pending Notifications
    @Query("SELECT * FROM pending_notifications WHERE status = 'pending' ORDER BY timestampMillis DESC")
    fun observePendingNotifications(): Flow<List<PendingNotificationEntity>>

    @Query(
        "SELECT * FROM pending_notifications " +
            "WHERE appPackage = :pkg AND detectedAmount = :amount AND detectedType = :type " +
            "AND timestampMillis BETWEEN :fromMillis AND :toMillis " +
            "ORDER BY timestampMillis DESC LIMIT 1"
    )
    suspend fun findAnyNotificationInWindow(
        pkg: String,
        amount: Long,
        type: String,
        fromMillis: Long,
        toMillis: Long
    ): PendingNotificationEntity?

    @Query(
        "SELECT * FROM pending_notifications " +
            "WHERE status = 'pending' AND appPackage = :pkg AND detectedAmount = :amount AND detectedType = :type " +
            "AND timestampMillis BETWEEN :fromMillis AND :toMillis " +
            "ORDER BY timestampMillis DESC LIMIT 1"
    )
    suspend fun findRecentDuplicateNotification(
        pkg: String,
        amount: Long,
        type: String,
        fromMillis: Long,
        toMillis: Long
    ): PendingNotificationEntity?

    @Query(
        "SELECT * FROM pending_notifications " +
            "WHERE status = 'approved' AND appPackage = :pkg AND detectedAmount = :amount AND detectedType = :type " +
            "AND timestampMillis BETWEEN :fromMillis AND :toMillis " +
            "ORDER BY timestampMillis DESC LIMIT 1"
    )
    suspend fun findRecentApprovedNotification(
        pkg: String,
        amount: Long,
        type: String,
        fromMillis: Long,
        toMillis: Long
    ): PendingNotificationEntity?

    @Query(
        "SELECT * FROM pending_notifications " +
            "WHERE status = 'pending' AND appPackage != :excludePkg AND detectedAmount = :amount AND detectedType = :type " +
            "AND timestampMillis BETWEEN :fromMillis AND :toMillis " +
            "ORDER BY timestampMillis DESC LIMIT 1"
    )
    suspend fun findCrossAppPendingNotification(
        excludePkg: String,
        amount: Long,
        type: String,
        fromMillis: Long,
        toMillis: Long
    ): PendingNotificationEntity?

    @Query(
        "SELECT * FROM pending_notifications " +
            "WHERE status != 'pending' AND appPackage != :excludePkg AND detectedAmount = :amount AND detectedType = :type " +
            "AND timestampMillis BETWEEN :fromMillis AND :toMillis " +
            "ORDER BY timestampMillis DESC LIMIT 1"
    )
    suspend fun findCrossAppProcessedNotification(
        excludePkg: String,
        amount: Long,
        type: String,
        fromMillis: Long,
        toMillis: Long
    ): PendingNotificationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPendingNotification(item: PendingNotificationEntity): Long

    @Update
    suspend fun updatePendingNotification(item: PendingNotificationEntity)

    @Query("UPDATE pending_notifications SET status = 'dismissed' WHERE status = 'pending'")
    suspend fun dismissAllPendingNotifications()
}
