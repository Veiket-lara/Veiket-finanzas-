package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        Transaction::class,
        PaymentReminder::class,
        SavingsGoal::class,
        BudgetLimit::class,
        AiNote::class,
        PayrollConfig::class
    ],
    version = 2,
    exportSchema = false
)
abstract class FinanceDatabase : RoomDatabase() {
    abstract val transactionDao: TransactionDao
    abstract val paymentReminderDao: PaymentReminderDao
    abstract val savingsGoalDao: SavingsGoalDao
    abstract val budgetLimitDao: BudgetLimitDao
    abstract val aiNoteDao: AiNoteDao
    abstract val payrollConfigDao: PayrollConfigDao

    companion object {
        @Volatile
        private var INSTANCE: FinanceDatabase? = null

        fun getDatabase(context: Context): FinanceDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    FinanceDatabase::class.java,
                    "finance_database"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
