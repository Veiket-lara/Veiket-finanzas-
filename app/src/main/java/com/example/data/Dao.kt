package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY date DESC")
    fun getAllTransactionsFlow(): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions")
    suspend fun getAllTransactions(): List<Transaction>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: Transaction)

    @Update
    suspend fun updateTransaction(transaction: Transaction)

    @Delete
    suspend fun deleteTransaction(transaction: Transaction)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Int)

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()
}

@Dao
interface PaymentReminderDao {
    @Query("SELECT * FROM payment_reminders ORDER BY dueDate ASC")
    fun getAllRemindersFlow(): Flow<List<PaymentReminder>>

    @Query("SELECT * FROM payment_reminders")
    suspend fun getAllReminders(): List<PaymentReminder>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminder(reminder: PaymentReminder)

    @Update
    suspend fun updateReminder(reminder: PaymentReminder)

    @Delete
    suspend fun deleteReminder(reminder: PaymentReminder)

    @Query("DELETE FROM payment_reminders WHERE id = :id")
    suspend fun deleteById(id: Int)
}

@Dao
interface SavingsGoalDao {
    @Query("SELECT * FROM savings_goals ORDER BY deadline ASC")
    fun getAllGoalsFlow(): Flow<List<SavingsGoal>>

    @Query("SELECT * FROM savings_goals")
    suspend fun getAllGoals(): List<SavingsGoal>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoal(goal: SavingsGoal)

    @Update
    suspend fun updateGoal(goal: SavingsGoal)

    @Delete
    suspend fun deleteGoal(goal: SavingsGoal)

    @Query("DELETE FROM savings_goals WHERE id = :id")
    suspend fun deleteById(id: Int)
}

@Dao
interface BudgetLimitDao {
    @Query("SELECT * FROM budget_limits WHERE id = 1")
    fun getBudgetLimitFlow(): Flow<BudgetLimit?>

    @Query("SELECT * FROM budget_limits WHERE id = 1")
    suspend fun getBudgetLimit(): BudgetLimit?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBudgetLimit(limit: BudgetLimit)
}

@Dao
interface AiNoteDao {
    @Query("SELECT * FROM ai_notes ORDER BY timestamp DESC")
    fun getAllNotesFlow(): Flow<List<AiNote>>

    @Query("SELECT * FROM ai_notes")
    suspend fun getAllNotes(): List<AiNote>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: AiNote)

    @Query("DELETE FROM ai_notes")
    suspend fun deleteAll()
}

@Dao
interface PayrollConfigDao {
    @Query("SELECT * FROM payroll_configs WHERE id = 1")
    fun getPayrollFlow(): Flow<PayrollConfig?>

    @Query("SELECT * FROM payroll_configs WHERE id = 1")
    suspend fun getPayroll(): PayrollConfig?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayroll(payroll: PayrollConfig)
}
