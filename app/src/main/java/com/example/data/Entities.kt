package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transactions")
data class Transaction(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val amount: Double,
    val type: String, // "INCOME" or "EXPENSE"
    val category: String,
    val date: Long = System.currentTimeMillis()
)

@Entity(tableName = "payment_reminders")
data class PaymentReminder(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val amount: Double,
    val dueDate: Long,
    val isRecurring: Boolean, // true for monthly, false for eventual/one-off
    val isPaid: Boolean = false,
    val issueNotes: String? = null, // AI note explaining if there was a payment problem
    val recurrenceType: String = "ONCE", // "MONTHLY" by day of month, "WEEKLY" by day of week, "ONCE" for non-recurring/eventual
    val recurrenceDay: Int = 1 // Day of month (1-31) or Day of week (1=Sunday... 7=Saturday like Calendar)
)

@Entity(tableName = "savings_goals")
data class SavingsGoal(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val targetAmount: Double,
    val currentAmount: Double = 0.0,
    val deadline: Long
)

@Entity(tableName = "budget_limits")
data class BudgetLimit(
    @PrimaryKey val id: Int = 1, // Only 1 active limit row
    val monthlyLimit: Double = 5000.0
)

@Entity(tableName = "ai_notes")
data class AiNote(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val note: String
)

@Entity(tableName = "payroll_configs")
data class PayrollConfig(
    @PrimaryKey val id: Int = 1, // Only 1 active payroll configuration
    val amount: Double = 3500.0,
    val payDayOfWeek: Int = 6 // Default 6 = Friday (or selectable)
)
