package com.example.ui

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.api.AiCommandResult
import com.example.api.GeminiService
import com.example.api.ChatMessage
import com.example.api.LanServerManager
import com.example.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class FinanceViewModel(application: Application) : AndroidViewModel(application) {
    private val TAG = "FinanceViewModel"
    private val context = application.applicationContext
    private val database = FinanceDatabase.getDatabase(context)
    val repository = FinanceRepository(database)

    // LAN Server States
    private val _isLanServerRunning = MutableStateFlow(LanServerManager.isServerRunning())
    val isLanServerRunning: StateFlow<Boolean> = _isLanServerRunning.asStateFlow()

    private val _lanServerUrl = MutableStateFlow(LanServerManager.getServerUrl())
    val lanServerUrl: StateFlow<String?> = _lanServerUrl.asStateFlow()

    fun toggleLanServer() {
        viewModelScope.launch(Dispatchers.IO) {
            if (LanServerManager.isServerRunning()) {
                LanServerManager.stopServer()
                _isLanServerRunning.value = false
                _lanServerUrl.value = null
            } else {
                LanServerManager.startServer(
                    context = context,
                    financeRepository = repository,
                    onStarted = { url ->
                        _isLanServerRunning.value = true
                        _lanServerUrl.value = url
                    },
                    onError = { err ->
                        _isLanServerRunning.value = false
                        _lanServerUrl.value = null
                    }
                )
            }
        }
    }

    // UI States
    val transactions = repository.transactions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val reminders = repository.reminders.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val savingsGoals = repository.savingsGoals.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val budgetLimit = repository.budgetLimit.map { it?.monthlyLimit ?: 5000.0 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 5000.0)
    val aiNotes = repository.aiNotes.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val payrollConfig = repository.payrollConfig.map { it ?: PayrollConfig() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PayrollConfig())

    // Financial calculations
    val totalIncome = transactions.map { list ->
        list.filter { it.type == "INCOME" }.sumOf { it.amount }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val totalExpense = transactions.map { list ->
        list.filter { it.type == "EXPENSE" }.sumOf { it.amount }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val remainingMoney = combine(totalIncome, totalExpense) { income, expense ->
        income - expense
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    // Current month expenses (for budget checking)
    val currentMonthExpense = transactions.map { list ->
        val calendar = Calendar.getInstance()
        val currentMonth = calendar.get(Calendar.MONTH)
        val currentYear = calendar.get(Calendar.YEAR)

        list.filter {
            it.type == "EXPENSE" && {
                val txCal = Calendar.getInstance().apply { timeInMillis = it.date }
                txCal.get(Calendar.MONTH) == currentMonth && txCal.get(Calendar.YEAR) == currentYear
            }()
        }.sumOf { it.amount }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    // AI speech transcription and response states
    private val _aiResponse = MutableStateFlow<String?>(null)
    val aiResponse: StateFlow<String?> = _aiResponse.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(
        listOf(
            ChatMessage(
                sender = "ai",
                message = "¡Hola! Soy tu Asistente Financiero Inteligente IA. ¿En qué podemos trabajar hoy? Puedes pedirme agregar gastos, programar recordatorios de pago, planear metas de ahorro, o hacerme preguntas para planificar tus finanzas y presupuesto."
            )
        )
    )
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _isAiLoading = MutableStateFlow(false)
    val isAiLoading: StateFlow<Boolean> = _isAiLoading.asStateFlow()

    private val _predictiveAnalysis = MutableStateFlow<String?>(null)
    val predictiveAnalysis: StateFlow<String?> = _predictiveAnalysis.asStateFlow()

    private val _isAnalyzing = MutableStateFlow(false)
    val isAnalyzing: StateFlow<Boolean> = _isAnalyzing.asStateFlow()

    // Real and simulated push notification tracker to show on screen as logs too
    private val _notificationLogs = MutableStateFlow<List<String>>(emptyList())
    val notificationLogs: StateFlow<List<String>> = _notificationLogs.asStateFlow()

    // Alerts triggers to prevent multiple duplicate notifications in a single run
    private var limit80Notified = false
    private var limit100Notified = false

    init {
        createNotificationChannel()
        setupSeedDataIfEmpty()
        observeBudgetThresholds()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "Alertas de Presupuesto"
            val descriptionText = "Notificaciones de aviso cuando los gastos se acercan al límite"
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel("BUDGET_ALERTS", name, importance).apply {
                description = descriptionText
            }
            val notificationManager: NotificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun setupSeedDataIfEmpty() {
        viewModelScope.launch {
            // Seed transactions if empty
            val currentTxs = repository.getAllTransactions()
            if (currentTxs.isEmpty()) {
                repository.insertTransaction(Transaction(title = "Sueldo Quincenal", amount = 8500.0, type = "INCOME", category = "Sueldo"))
                repository.insertTransaction(Transaction(title = "Freelance Diseño", amount = 1500.0, type = "INCOME", category = "Freelance"))
                repository.insertTransaction(Transaction(title = "Súper del Mes", amount = 1200.0, type = "EXPENSE", category = "Comida"))
                repository.insertTransaction(Transaction(title = "Gasolina", amount = 450.0, type = "EXPENSE", category = "Transporte"))
                repository.insertTransaction(Transaction(title = "Cine y Pizza", amount = 350.0, type = "EXPENSE", category = "Entretenimiento"))

                // Budget limit seed
                repository.setBudgetLimit(4000.0)

                // Reminders seed (due dates in days ahead)
                val cal = Calendar.getInstance()
                cal.add(Calendar.DAY_OF_YEAR, 3) // In 3 days (This week)
                repository.insertReminder(PaymentReminder(title = "Pago Plan de Celular", amount = 499.0, dueDate = cal.timeInMillis, isRecurring = true))

                cal.add(Calendar.DAY_OF_YEAR, 8) // In 11 days (This month)
                repository.insertReminder(PaymentReminder(title = "Suscripción Netflix", amount = 249.0, dueDate = cal.timeInMillis, isRecurring = true))

                cal.add(Calendar.DAY_OF_YEAR, 10) // In 21 days
                repository.insertReminder(PaymentReminder(title = "Pago de Luz CFE", amount = 850.0, dueDate = cal.timeInMillis, isRecurring = false))

                // Goals seed
                cal.time = Date()
                cal.add(Calendar.MONTH, 6)
                repository.insertGoal(SavingsGoal(title = "Fondo de Emergencias", targetAmount = 15000.0, currentAmount = 5200.0, deadline = cal.timeInMillis))
                cal.add(Calendar.MONTH, 12)
                repository.insertGoal(SavingsGoal(title = "Viaje de Fin de Año", targetAmount = 25000.0, currentAmount = 3000.0, deadline = cal.timeInMillis))
            }
        }
    }

    /**
     * Reactively checks if expenses cross 80% or 100% of budget limit and launches local native notification
     */
    private fun observeBudgetThresholds() {
        viewModelScope.launch {
            combine(currentMonthExpense, budgetLimit) { expense, limit ->
                Pair(expense, limit)
            }.collect { (expense, limit) ->
                if (limit <= 0) return@collect
                val ratio = expense / limit
                Log.d(TAG, "Balance updated: Expense=$$expense, Limit=$$limit, Ratio=$ratio")

                if (ratio >= 1.0 && !limit100Notified) {
                    triggerBudgetNotification(
                        title = "⚠️ Límite Excedido (100%+)",
                        message = "¡Alerta! Has gastado $${String.format("%.2f", expense)} de tu presupuesto de $${String.format("%.2f", limit)}."
                    )
                    limit100Notified = true
                    limit80Notified = true // Prevents back-to-back 80% signals
                } else if (ratio >= 0.8 && ratio < 1.0 && !limit80Notified) {
                    triggerBudgetNotification(
                        title = "🚨 Presupuesto al 80%",
                        message = "Cuidado, tus gastos mensuales ($${String.format("%.2f", expense)}) se están acercando al límite establecido de $${String.format("%.2f", limit)}."
                    )
                    limit80Notified = true
                } else if (ratio < 0.8) {
                    // Reset notifications if they decrease transactions
                    limit80Notified = false
                    limit100Notified = false
                }
            }
        }
    }

    private fun triggerBudgetNotification(title: String, message: String) {
        val timestamp = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        _notificationLogs.update { logs ->
            listOf("[$timestamp] $title: $message") + logs
        }

        // Native android notification
        try {
            val builder = NotificationCompat.Builder(context, "BUDGET_ALERTS")
                .setSmallIcon(android.R.drawable.stat_notify_chat)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)

            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.notify((System.currentTimeMillis() % 100000).toInt(), builder.build())
        } catch (e: Exception) {
            Log.e(TAG, "Notification trigger failed: ", e)
        }
    }

    /**
     * Executes the direct actions parsed from Gemini AI with Chat Context
     */
    fun processVoiceCommand(command: String) {
        if (command.isBlank()) return
        
        // Add user command to chat messages list
        val userMsg = ChatMessage(sender = "user", message = command)
        _chatMessages.value = _chatMessages.value + userMsg

        _isAiLoading.value = true
        _aiResponse.value = null

        viewModelScope.launch {
            try {
                // Construct a light string summary of the current DB state as context for Gemini parser mapping
                val currentTxs = repository.getAllTransactions().take(15)
                val currentGoals = repository.getAllGoals()
                val currentReminders = repository.getAllReminders()
                val limit = repository.getBudgetLimitValue()

                val contextSummary = """
                    {
                      "budgetLimit": $limit,
                      "transactions": [${currentTxs.joinToString(",") { """{"id": ${it.id}, "title": "${it.title}", "amount": ${it.amount}, "type": "${it.type}", "category": "${it.category}"}""" }}],
                      "reminders": [${currentReminders.joinToString(",") { """{"id": ${it.id}, "title": "${it.title}", "amount": ${it.amount}}""" }}],
                      "savingsGoals": [${currentGoals.joinToString(",") { """{"id": ${it.id}, "title": "${it.title}"}""" }}]
                    }
                """.trimIndent()

                // Call GeminiService with command, history (excluding current user command to avoid repetition, or including it), and context
                val historyToPass = _chatMessages.value.dropLast(1)
                val result = GeminiService.parseVoiceCommand(command, historyToPass, contextSummary)
                applyAiActionResult(result)
                
                // Add AI response to chat messages list
                val aiMsg = ChatMessage(sender = "ai", message = result.message)
                _chatMessages.value = _chatMessages.value + aiMsg
            } catch (e: Exception) {
                val errMsg = "Error al procesar el comando: ${e.localizedMessage}"
                _aiResponse.value = errMsg
                _chatMessages.value = _chatMessages.value + ChatMessage(sender = "ai", message = errMsg)
            } finally {
                _isAiLoading.value = false
            }
        }
    }

    private suspend fun applyAiActionResult(result: AiCommandResult) {
        Log.d(TAG, "Action result parsed: $result")

        when (result.action) {
            "ADD_TRANSACTION" -> {
                result.transaction?.let { tx ->
                    repository.insertTransaction(
                        Transaction(
                            title = tx.title,
                            amount = tx.amount,
                            type = tx.type,
                            category = tx.category
                        )
                    )
                }
            }
            "DELETE_TRANSACTION" -> {
                result.targetId?.let { id ->
                    repository.deleteTransactionById(id)
                } ?: run {
                    // Try parsing by title or delete last
                    val last = repository.getAllTransactions().firstOrNull()
                    if (last != null) {
                        repository.deleteTransaction(last)
                    }
                }
            }
            "ADD_REMINDER" -> {
                result.reminder?.let { rem ->
                    repository.insertReminder(
                        PaymentReminder(
                            title = rem.title,
                            amount = rem.amount,
                            dueDate = if (rem.dueDate == 0L) System.currentTimeMillis() + 604800000L else rem.dueDate,
                            isRecurring = rem.isRecurring
                        )
                    )
                }
            }
            "DELETE_REMINDER" -> {
                result.targetId?.let { id ->
                    repository.deleteReminderById(id)
                }
            }
            "ADD_SAVINGS_GOAL" -> {
                result.savingsGoal?.let { goal ->
                    repository.insertGoal(
                        SavingsGoal(
                            title = goal.title,
                            targetAmount = goal.targetAmount,
                            currentAmount = goal.currentAmount,
                            deadline = if (goal.deadline == 0L) System.currentTimeMillis() + 15552000000L else goal.deadline
                        )
                    )
                }
            }
            "DELETE_SAVINGS_GOAL" -> {
                result.targetId?.let { id ->
                    repository.deleteGoalById(id)
                }
            }
            "SET_BUDGET_LIMIT" -> {
                result.budgetLimit?.let { limit ->
                    repository.setBudgetLimit(limit)
                }
            }
            "PAYMENT_ISSUE" -> {
                result.budgetLimit?.let { limit ->
                    repository.setBudgetLimit(limit)
                }
                result.aiNote?.let { note ->
                    repository.insertAiNote(note)
                }
            }
        }
        _aiResponse.value = result.message
    }

    /**
     * Executes predictive analysis
     */
    fun performPredictiveAnalysis() {
        _isAnalyzing.value = true
        _predictiveAnalysis.value = null

        viewModelScope.launch {
            try {
                val currentTxs = repository.getAllTransactions()
                val currentReminders = repository.getAllReminders()
                val currentGoals = repository.getAllGoals()
                val limit = repository.getBudgetLimitValue()

                val summary = """
                    - Presupuesto Mensual Fijado: $limit
                    - Gasto Total del Mes Actual: ${currentMonthExpense.value}
                    - Dinero Disponible (Saldo Neto): ${remainingMoney.value}
                    - Transacciones Recientes (${currentTxs.size}):
                      ${currentTxs.take(20).joinToString("\n") { "  * [${it.type}] ${it.title} - $${it.amount} (${it.category})" }}
                    - Recordatorios de Próximos Pagos (${currentReminders.size}):
                      ${currentReminders.joinToString("\n") { "  * ${it.title} - $${it.amount} - Pagado: ${it.isPaid} (Útiles/Notas extra: ${it.issueNotes ?: "Ninguno"})" }}
                    - Metas de Ahorro (${currentGoals.size}):
                      ${currentGoals.joinToString("\n") { "  * ${it.title}: Meta $${it.targetAmount}, Ahorrado actual: $${it.currentAmount}" }}
                """.trimIndent()

                val analysis = GeminiService.getPredictiveAnalysis(summary)
                _predictiveAnalysis.value = analysis
            } catch (e: Exception) {
                _predictiveAnalysis.value = "Error al compilar el análisis predictivo: ${e.localizedMessage}"
            } finally {
                _isAnalyzing.value = false
            }
        }
    }

    /**
     * Reports an issue with a payment reminder.
     * Takes note in DB, adjusts budget limit automatically through Gemini
     */
    fun reportPaymentIssue(reminder: PaymentReminder, reason: String) {
        _isAiLoading.value = true
        viewModelScope.launch {
            try {
                val currentLimit = repository.getBudgetLimitValue()
                val result = GeminiService.handlePaymentIssue(
                    reminderTitle = reminder.title,
                    reminderAmount = reminder.amount,
                    reason = reason,
                    currentLimit = currentLimit
                )

                _aiResponse.value = result.message

                // Put the reminder note directly:
                val updatedReminder = reminder.copy(issueNotes = "Problema reportado: $reason. IA sugirió: ${result.aiNote}")
                repository.updateReminder(updatedReminder)

                // Save to general AI Notes DB
                repository.insertAiNote("Problema con '${reminder.title}': $reason. Ajustes hechos: ${result.aiNote}")

                // Auto apply limit adjustment from AI suggestion
                result.budgetLimit?.let { newLimit ->
                    repository.setBudgetLimit(newLimit)
                }

            } catch (e: Exception) {
                _aiResponse.value = "Error reportando el problema: ${e.localizedMessage}"
            } finally {
                _isAiLoading.value = false
            }
        }
    }

    fun confirmPayment(reminder: PaymentReminder) {
        viewModelScope.launch {
            val updated = reminder.copy(isPaid = true, issueNotes = "Pago confirmado como realizado")
            repository.updateReminder(updated)

            // Auto log the payment as an EXPENSE! So it deducts from balance
            repository.insertTransaction(
                Transaction(
                    title = "Pago: ${reminder.title}",
                    amount = reminder.amount,
                    type = "EXPENSE",
                    category = "Servicios"
                )
            )

            _aiResponse.value = "¡Finanzas actualizadas! Confirmaste el pago de '${reminder.title}' de $${reminder.amount}. Se registró automáticamente como un Gasto."
        }
    }

    fun addManualTransaction(title: String, amount: Double, type: String, category: String) {
        viewModelScope.launch {
            repository.insertTransaction(
                Transaction(
                    title = title,
                    amount = amount,
                    type = type,
                    category = category
                )
            )
        }
    }

    fun updateManualTransaction(transaction: Transaction) {
        viewModelScope.launch {
            repository.updateTransaction(transaction)
        }
    }

    fun updateBudgetLimit(limit: Double) {
        viewModelScope.launch {
            repository.setBudgetLimit(limit)
        }
    }

    fun addManualReminder(title: String, amount: Double, isRecurring: Boolean, daysOffset: Int) {
        viewModelScope.launch {
            val cal = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, daysOffset)
            }
            repository.insertReminder(
                PaymentReminder(
                    title = title,
                    amount = amount,
                    dueDate = cal.timeInMillis,
                    isRecurring = isRecurring
                )
            )
        }
    }

    fun addManualGoal(title: String, target: Double, current: Double, monthsOffset: Int) {
        viewModelScope.launch {
            val cal = Calendar.getInstance().apply {
                add(Calendar.MONTH, monthsOffset)
            }
            repository.insertGoal(
                SavingsGoal(
                    title = title,
                    targetAmount = target,
                    currentAmount = current,
                    deadline = cal.timeInMillis
                )
            )
        }
    }

    fun updatePayrollConfig(amount: Double, payDayOfWeek: Int) {
        viewModelScope.launch {
            repository.updatePayrollConfig(amount, payDayOfWeek)
        }
    }

    fun registerPayrollIncome() {
        viewModelScope.launch {
            val config = repository.getPayrollConfigValue()
            repository.insertTransaction(
                Transaction(
                    title = "Sueldo de Nómina Semanal",
                    amount = config.amount,
                    type = "INCOME",
                    category = "Nómina",
                    date = System.currentTimeMillis()
                )
            )
        }
    }

    fun addScheduledReminder(title: String, amount: Double, recurrenceType: String, recurrenceDay: Int) {
        viewModelScope.launch {
            val cal = Calendar.getInstance()
            if (recurrenceType == "MONTHLY") {
                val todayDay = cal.get(Calendar.DAY_OF_MONTH)
                if (todayDay > recurrenceDay) {
                    cal.add(Calendar.MONTH, 1)
                }
                val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                cal.set(Calendar.DAY_OF_MONTH, minOf(recurrenceDay, maxDay))
                cal.set(Calendar.HOUR_OF_DAY, 12)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
            } else if (recurrenceType == "WEEKLY") {
                val currentDayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
                var daysToWait = recurrenceDay - currentDayOfWeek
                if (daysToWait < 0) {
                    daysToWait += 7
                }
                cal.add(Calendar.DAY_OF_YEAR, daysToWait)
                cal.set(Calendar.HOUR_OF_DAY, 12)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
            } else {
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
            repository.insertReminder(
                PaymentReminder(
                    title = title,
                    amount = amount,
                    dueDate = cal.timeInMillis,
                    isRecurring = recurrenceType != "ONCE",
                    recurrenceType = recurrenceType,
                    recurrenceDay = recurrenceDay
                )
            )
        }
    }

    fun addManualReminderWithDate(title: String, amount: Double, timestamp: Long) {
        viewModelScope.launch {
            repository.insertReminder(
                PaymentReminder(
                    title = title,
                    amount = amount,
                    dueDate = timestamp,
                    isRecurring = false,
                    recurrenceType = "ONCE",
                    recurrenceDay = 1
                )
            )
        }
    }

    fun updateGoalAmount(goal: SavingsGoal, newAmount: Double) {
        viewModelScope.launch {
            repository.updateGoal(goal.copy(currentAmount = newAmount))
        }
    }

    fun clearAiResponse() {
        _aiResponse.value = null
        _chatMessages.value = listOf(
            ChatMessage(
                sender = "ai",
                message = "¡Hola! Soy tu Asistente Financiero Inteligente IA. ¿En qué podemos trabajar hoy? Puedes pedirme agregar gastos, programar recordatorios de pago, planear metas de ahorro, o hacerme preguntas para planificar tus finanzas y presupuesto."
            )
        )
    }

    fun dismissPredictiveAnalysis() {
        _predictiveAnalysis.value = null
    }

    fun deleteTransaction(tx: Transaction) {
        viewModelScope.launch {
            repository.deleteTransaction(tx)
        }
    }

    fun deleteReminder(reminder: PaymentReminder) {
        viewModelScope.launch {
            repository.deleteReminder(reminder)
        }
    }

    fun updateReminder(reminder: PaymentReminder) {
        viewModelScope.launch {
            repository.updateReminder(reminder)
        }
    }

    fun updateGoal(goal: SavingsGoal) {
        viewModelScope.launch {
            repository.updateGoal(goal)
        }
    }

    fun deleteGoal(goal: SavingsGoal) {
        viewModelScope.launch {
            repository.deleteGoal(goal)
        }
    }
}
