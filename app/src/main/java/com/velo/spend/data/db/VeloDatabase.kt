package com.velo.spend.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.velo.spend.data.model.BudgetEntity
import com.velo.spend.data.model.CategoryEntity
import com.velo.spend.data.model.DebtEntity
import com.velo.spend.data.model.PendingNotificationEntity
import com.velo.spend.data.model.RecurringEntity
import com.velo.spend.data.model.SavingsGoalEntity
import com.velo.spend.data.model.TransactionEntity
import com.velo.spend.data.model.WalletEntity

@Database(
    entities = [
        WalletEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        BudgetEntity::class,
        RecurringEntity::class,
        DebtEntity::class,
        SavingsGoalEntity::class,
        PendingNotificationEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class VeloDatabase : RoomDatabase() {
    abstract fun dao(): VeloDao

    companion object {
        @Volatile
        private var INSTANCE: VeloDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE wallets ADD COLUMN role TEXT NOT NULL DEFAULT 'spending'")
                db.execSQL("ALTER TABLE wallets ADD COLUMN maturityDateIso TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE wallets ADD COLUMN interestRatePct REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE wallets ADD COLUMN note TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE budgets ADD COLUMN excludedCategories TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE recurring ADD COLUMN isVariable INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE savings_goals ADD COLUMN linkedWalletIds TEXT NOT NULL DEFAULT ''")
            }
        }

        fun get(context: Context): VeloDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VeloDatabase::class.java,
                    "velo_spend.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
