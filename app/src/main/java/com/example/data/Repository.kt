package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull

class FinanceRepository(private val database: FinanceDatabase) {
    val transactions: Flow<List<Transaction>> = database.transactionDao.getAllTransactionsFlow()
    val reminders: Flow<List<PaymentReminder>> = database.paymentReminderDao.getAllRemindersFlow()
    val savingsGoals: Flow<List<SavingsGoal>> = database.savingsGoalDao.getAllGoalsFlow()
    val budgetLimit: Flow<BudgetLimit?> = database.budgetLimitDao.getBudgetLimitFlow()
    val aiNotes: Flow<List<AiNote>> = database.aiNoteDao.getAllNotesFlow()
    val payrollConfig: Flow<PayrollConfig?> = database.payrollConfigDao.getPayrollFlow()

    // Non-flow suspended methods for direct fetching (often needed for Gemini summaries)
    suspend fun getAllTransactions() = database.transactionDao.getAllTransactions()
    suspend fun getAllReminders() = database.paymentReminderDao.getAllReminders()
    suspend fun getAllGoals() = database.savingsGoalDao.getAllGoals()
    suspend fun getBudgetLimitValue() = database.budgetLimitDao.getBudgetLimit()?.monthlyLimit ?: 5000.0
    suspend fun getAllNotes() = database.aiNoteDao.getAllNotes()
    suspend fun getPayrollConfigValue() = database.payrollConfigDao.getPayroll() ?: PayrollConfig()

    // Transaction mutations
    suspend fun insertTransaction(transaction: Transaction) {
        database.transactionDao.insertTransaction(transaction)
    }

    suspend fun updateTransaction(transaction: Transaction) {
        database.transactionDao.updateTransaction(transaction)
    }

    suspend fun deleteTransaction(transaction: Transaction) {
        database.transactionDao.deleteTransaction(transaction)
    }

    suspend fun deleteTransactionById(id: Int) {
        database.transactionDao.deleteById(id)
    }

    suspend fun clearAllTransactions() {
        database.transactionDao.deleteAll()
    }

    // Reminder mutations
    suspend fun insertReminder(reminder: PaymentReminder) {
        database.paymentReminderDao.insertReminder(reminder)
    }

    suspend fun updateReminder(reminder: PaymentReminder) {
        database.paymentReminderDao.updateReminder(reminder)
    }

    suspend fun deleteReminder(reminder: PaymentReminder) {
        database.paymentReminderDao.deleteReminder(reminder)
    }

    suspend fun deleteReminderById(id: Int) {
        database.paymentReminderDao.deleteById(id)
    }

    // Savings goal mutations
    suspend fun insertGoal(goal: SavingsGoal) {
        database.savingsGoalDao.insertGoal(goal)
    }

    suspend fun updateGoal(goal: SavingsGoal) {
        database.savingsGoalDao.updateGoal(goal)
    }

    suspend fun deleteGoal(goal: SavingsGoal) {
        database.savingsGoalDao.deleteGoal(goal)
    }

    suspend fun deleteGoalById(id: Int) {
        database.savingsGoalDao.deleteById(id)
    }

    // Budget limit mutations
    suspend fun setBudgetLimit(limit: Double) {
        database.budgetLimitDao.insertBudgetLimit(BudgetLimit(monthlyLimit = limit))
    }

    // AI notes mutations
    suspend fun insertAiNote(noteText: String) {
        database.aiNoteDao.insertNote(AiNote(note = noteText))
    }

    suspend fun clearAllNotes() {
        database.aiNoteDao.deleteAll()
    }

    // Payroll mutations
    suspend fun updatePayrollConfig(amount: Double, payDayOfWeek: Int) {
        database.payrollConfigDao.insertPayroll(PayrollConfig(amount = amount, payDayOfWeek = payDayOfWeek))
    }
}
