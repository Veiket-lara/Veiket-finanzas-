package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.AiNote
import com.example.data.PaymentReminder
import com.example.data.SavingsGoal
import com.example.data.Transaction
import com.example.api.ChatMessage
import com.example.ui.theme.*
import kotlinx.coroutines.*
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainLayout(viewModel: FinanceViewModel) {
    val context = LocalContext.current

    // Observe DB States
    val transactions by viewModel.transactions.collectAsState()
    val reminders by viewModel.reminders.collectAsState()
    val savingsGoals by viewModel.savingsGoals.collectAsState()
    val budgetLimit by viewModel.budgetLimit.collectAsState()
    val aiNotes by viewModel.aiNotes.collectAsState()

    // Observe Financial Sums
    val remainingMoney by viewModel.remainingMoney.collectAsState()
    val totalIncome by viewModel.totalIncome.collectAsState()
    val totalExpense by viewModel.totalExpense.collectAsState()
    val currentMonthExpense by viewModel.currentMonthExpense.collectAsState()

    // Observe AI response
    val aiResponse by viewModel.aiResponse.collectAsState()
    val chatMessages by viewModel.chatMessages.collectAsState()
    val isAiLoading by viewModel.isAiLoading.collectAsState()
    val predictiveAnalysis by viewModel.predictiveAnalysis.collectAsState()
    val isAnalyzing by viewModel.isAnalyzing.collectAsState()
    val notificationLogs by viewModel.notificationLogs.collectAsState()

    // Screen navigation state (Local tab switching)
    var activeTab by remember { mutableStateOf("home") }

    // Dialogs Visibility
    var showManualTransactionDialog by remember { mutableStateOf(false) }
    var showManualReminderDialog by remember { mutableStateOf(false) }
    var editingTransaction by remember { mutableStateOf<Transaction?>(null) }
    var showManualGoalDialog by remember { mutableStateOf(false) }
    var showBudgetLimitDialog by remember { mutableStateOf(false) }
    var activeReminderWithIssue by remember { mutableStateOf<PaymentReminder?>(null) }
    var showAiAssistantDialog by remember { mutableStateOf(false) }

    // Hoisted Speech Recognition states and safe onCreate registered launcher
    var aiQueryText by remember { mutableStateOf("") }
    var isListeningRealVoice by remember { mutableStateOf(false) }
    var speechErrorText by remember { mutableStateOf<String?>(null) }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        isListeningRealVoice = false
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val data = result.data
            val matches = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            if (!matches.isNullOrEmpty()) {
                aiQueryText = matches[0]
            }
        }
    }

    fun startListeningRealVoice() {
        speechErrorText = null
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "es-ES")
            putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, "es-ES")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Dicta tu consulta en español para la IA...")
        }
        try {
            isListeningRealVoice = true
            speechLauncher.launch(intent)
        } catch (e: Exception) {
            isListeningRealVoice = false
            speechErrorText = "🎤 El dictado por voz real no está disponible en este navegador o emulador. Por favor escribe abajo o usa una de las sugerencias rápidas."
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            bottomBar = {
            NavigationBar(
                containerColor = ItemSurface,
                tonalElevation = 8.dp,
                modifier = Modifier.testTag("main_navigation_bar")
            ) {
                NavigationBarItem(
                    selected = activeTab == "home",
                    onClick = { activeTab = "home" },
                    icon = { Icon(Icons.Filled.AccountBalanceWallet, contentDescription = "Balance") },
                    label = { Text("Balance", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = EmeraldPrimary,
                        selectedTextColor = EmeraldPrimary,
                        indicatorColor = DarkBorder,
                        unselectedIconColor = TextSecondary,
                        unselectedTextColor = TextSecondary
                    )
                )
                NavigationBarItem(
                    selected = activeTab == "reminders",
                    onClick = { activeTab = "reminders" },
                    icon = {
                        Icon(
                            imageVector = Icons.Filled.DateRange,
                            contentDescription = "Calendario"
                        )
                    },
                    label = { Text("Calendario", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = EmeraldPrimary,
                        selectedTextColor = EmeraldPrimary,
                        indicatorColor = DarkBorder,
                        unselectedIconColor = TextSecondary,
                        unselectedTextColor = TextSecondary
                    )
                )
                NavigationBarItem(
                    selected = false,
                    onClick = {
                        aiQueryText = ""
                        speechErrorText = null
                        showAiAssistantDialog = true
                    },
                    icon = {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(
                                    brush = Brush.linearGradient(listOf(PurpleAi, Color(0xFF60A5FA))),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = "Asistente IA",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    label = { Text("Asistente IA", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = PurpleAi,
                        selectedTextColor = PurpleAi,
                        indicatorColor = Color.Transparent,
                        unselectedIconColor = PurpleAi,
                        unselectedTextColor = PurpleAi
                    )
                )
                NavigationBarItem(
                    selected = activeTab == "savings",
                    onClick = { activeTab = "savings" },
                    icon = { Icon(Icons.Filled.TrendingUp, contentDescription = "Ahorros") },
                    label = { Text("Ahorros", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = EmeraldPrimary,
                        selectedTextColor = EmeraldPrimary,
                        indicatorColor = DarkBorder,
                        unselectedIconColor = TextSecondary,
                        unselectedTextColor = TextSecondary
                    )
                )
                NavigationBarItem(
                    selected = activeTab == "gestionar",
                    onClick = { activeTab = "gestionar" },
                    icon = { Icon(Icons.Filled.Assignment, contentDescription = "Gestión") },
                    label = { Text("Gestión", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = EmeraldPrimary,
                        selectedTextColor = EmeraldPrimary,
                        indicatorColor = DarkBorder,
                        unselectedIconColor = TextSecondary,
                        unselectedTextColor = TextSecondary
                    )
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(DarkBackground)
                .padding(innerPadding)
        ) {
            // MAIN PANELS SWITCHING
            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(220))
                },
                label = "ScreenTransition"
            ) { targetTab ->
                when (targetTab) {
                    "home" -> HomeScreen(
                        remainingMoney = remainingMoney,
                        totalIncome = totalIncome,
                        totalExpense = totalExpense,
                        currentMonthExpense = currentMonthExpense,
                        budgetLimit = budgetLimit,
                        transactions = transactions,
                        reminders = reminders,
                        onConfirmPayment = { viewModel.confirmPayment(it) },
                        onReportIssue = { activeReminderWithIssue = it },
                        onDeleteTx = { viewModel.deleteTransaction(it) },
                        onEditTx = { editingTransaction = it },
                        onRunPredictive = { viewModel.performPredictiveAnalysis() },
                        onAddTxClick = { showManualTransactionDialog = true },
                        onSetLimitClick = { showBudgetLimitDialog = true },
                        notificationLogs = notificationLogs
                    )
                    "reminders" -> RemindersScreen(
                        reminders = reminders,
                        onConfirmPayment = { viewModel.confirmPayment(it) },
                        onReportIssue = { activeReminderWithIssue = it },
                        onDeleteReminder = { viewModel.deleteReminder(it) },
                        onAddReminderClick = { showManualReminderDialog = true }
                    )
                    "savings" -> SavingsScreen(
                        goals = savingsGoals,
                        aiNotes = aiNotes,
                        onDeleteGoal = { viewModel.deleteGoal(it) },
                        onAddGoalClick = { showManualGoalDialog = true }
                    )
                    "gestionar" -> ManagementScreen(
                        viewModel = viewModel
                    )
                }
            }

            // GLOBAL DIALOGS & OVERLAYS

            // (1. Voice AI Console Dialog has been elevated to a full screen overlay outside the Scaffold for seamless immersive view)

            // 2. Predictive Analysis Full Overlay Sheet
            if (predictiveAnalysis != null) {
                PredictiveAnalysisSheet(
                    reportText = predictiveAnalysis!!,
                    isAnalyzing = isAnalyzing,
                    onDismiss = { viewModel.dismissPredictiveAnalysis() }
                )
            }

            // 3. Payment Issue Helper Dialog
            activeReminderWithIssue?.let { reminder ->
                PaymentIssueDialog(
                    reminder = reminder,
                    onDismiss = { activeReminderWithIssue = null },
                    onSubmitReason = { reason ->
                        viewModel.reportPaymentIssue(reminder, reason)
                        activeReminderWithIssue = null
                    }
                )
            }

            // 4. Create manual transactions
            if (showManualTransactionDialog) {
                AddTransactionDialog(
                    onDismiss = { showManualTransactionDialog = false },
                    onConfirm = { title, amount, type, category ->
                        viewModel.addManualTransaction(title, amount, type, category)
                        showManualTransactionDialog = false
                    }
                )
            }

            // Edit manual transactions
            editingTransaction?.let { tx ->
                EditTransactionDialog(
                    transaction = tx,
                    onDismiss = { editingTransaction = null },
                    onConfirm = { updatedTx ->
                        viewModel.updateManualTransaction(updatedTx)
                        editingTransaction = null
                    }
                )
            }

            // 5. Create manual Goal
            if (showManualGoalDialog) {
                AddGoalDialog(
                    onDismiss = { showManualGoalDialog = false },
                    onConfirm = { title, amount, monthsOffset ->
                        viewModel.addManualGoal(title, amount, 0.0, monthsOffset)
                        showManualGoalDialog = false
                    }
                )
            }

            // 6. Create manual Reminder
            if (showManualReminderDialog) {
                AddReminderDialog(
                    onDismiss = { showManualReminderDialog = false },
                    onConfirm = { title, amount, isRecurring, daysOffset ->
                        viewModel.addManualReminder(title, amount, isRecurring, daysOffset)
                        showManualReminderDialog = false
                    }
                )
            }

            // 7. Adjust budget limit manually
            if (showBudgetLimitDialog) {
                SetBudgetLimitDialog(
                    onDismiss = { showBudgetLimitDialog = false },
                    currentLimit = budgetLimit,
                    onConfirm = { limit ->
                        viewModel.updateBudgetLimit(limit)
                        showBudgetLimitDialog = false
                    }
                )
            }
        }
    }

        AnimatedVisibility(
            visible = showAiAssistantDialog,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
        ) {
            AiAssistantDialog(
                chatMessages = chatMessages,
                queryText = aiQueryText,
                onQueryTextChange = { aiQueryText = it },
                isListeningRealVoice = isListeningRealVoice,
                onIsListeningRealVoiceChange = { isListeningRealVoice = it },
                speechErrorText = speechErrorText,
                startListeningRealVoice = { startListeningRealVoice() },
                onDismiss = { showAiAssistantDialog = false },
                onSendCommand = { viewModel.processVoiceCommand(it) },
                aiResponse = aiResponse,
                isAiLoading = isAiLoading,
                onClearResponse = { viewModel.clearAiResponse() }
            )
        }
    }
}

// ==================== HOME COMPOSABLE ====================
@Composable
fun HomeScreen(
    remainingMoney: Double,
    totalIncome: Double,
    totalExpense: Double,
    currentMonthExpense: Double,
    budgetLimit: Double,
    transactions: List<Transaction>,
    reminders: List<PaymentReminder>,
    onConfirmPayment: (PaymentReminder) -> Unit,
    onReportIssue: (PaymentReminder) -> Unit,
    onDeleteTx: (Transaction) -> Unit,
    onEditTx: (Transaction) -> Unit,
    onRunPredictive: () -> Unit,
    onAddTxClick: () -> Unit,
    onSetLimitClick: () -> Unit,
    notificationLogs: List<String>
) {
    val currencyFormat = remember { NumberFormat.getCurrencyInstance(Locale("es", "MX")) }

    // Separate reminders in Week and Month
    val now = System.currentTimeMillis()
    val calendar = Calendar.getInstance()
    val endOfWeek = calendar.apply {
        add(Calendar.DAY_OF_YEAR, 7)
    }.timeInMillis

    val calendarMonth = Calendar.getInstance()
    val endOfMonth = calendarMonth.apply {
        add(Calendar.MONTH, 1)
    }.timeInMillis

    val weeklyReminders = reminders.filter { !it.isPaid && it.dueDate in now..endOfWeek }
    val monthlyReminders = reminders.filter { !it.isPaid && it.dueDate > endOfWeek && it.dueDate <= endOfMonth }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedKeepAlines()
    ) {
        // Aesthetic Header
        item {
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "FINANZAS IA",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = EmeraldPrimary,
                        letterSpacing = 1.5.sp
                    )
                    Text(
                        text = "Mis Finanzas",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                }

                // AI PREDECTIVE BUTTON
                IconButton(
                    onClick = onRunPredictive,
                    modifier = Modifier
                        .size(48.dp)
                        .background(
                            brush = Brush.linearGradient(
                                colors = listOf(PurpleAi, PurpleAiLight)
                            ),
                            shape = CircleShape
                        )
                        .testTag("predictive_analysis_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = "Análisis Predictivo",
                        tint = Color.White
                    )
                }
            }
        }

        // Net Remaining Balance Glassmorphic Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .testTag("net_balance_card"),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                border = BorderStroke(1.dp, Brush.linearGradient(listOf(DarkBorder, EmeraldPrimary.copy(alpha = 0.15f))))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "Balance Disponible",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextSecondary,
                            letterSpacing = 0.5.sp
                        )
                        Box(
                            modifier = Modifier
                                .background(color = EmeraldGlow, shape = RoundedCornerShape(100.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                "Predictivo: +4%",
                                color = EmeraldLight,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = currencyFormat.format(remainingMoney),
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Light,
                        color = TextPrimary
                    )
                    Text(
                        text = "Dinero disponible",
                        fontSize = 12.sp,
                        color = TextSecondary
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(8.0.dp)
                                        .background(color = EmeraldPrimary, shape = CircleShape)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Ingresos", fontSize = 11.sp, color = TextSecondary, fontWeight = FontWeight.Bold)
                            }
                            Text(currencyFormat.format(totalIncome), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                        }

                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(8.0.dp)
                                        .background(color = CrimsonExpense, shape = CircleShape)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Gastos", fontSize = 11.sp, color = TextSecondary, fontWeight = FontWeight.Bold)
                            }
                            Text(currencyFormat.format(totalExpense), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                        }
                    }
                }
            }
        }

        // Monthly Budget Progression Card (Notifica al 80% o superior)
        item {
            val ratio = if (budgetLimit > 0) currentMonthExpense / budgetLimit else 0.0
            val percentSpent = (ratio * 100).coerceIn(0.0..100.0)

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = ItemSurface),
                border = BorderStroke(1.dp, if (ratio >= 0.8) CrimsonExpense.copy(alpha = 0.4f) else DarkBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Gastos de este Mes", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${currencyFormat.format(currentMonthExpense)} / ${currencyFormat.format(budgetLimit)}",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (ratio >= 1.0) CrimsonExpense else if (ratio >= 0.8) Color(0xFFFFB300) else TextPrimary
                            )
                        }

                        IconButton(
                            onClick = onSetLimitClick,
                            colors = IconButtonDefaults.iconButtonColors(containerColor = DarkBorder)
                        ) {
                            Icon(Icons.Filled.Settings, contentDescription = "Ajustar límite", tint = TextPrimary, modifier = Modifier.size(16.dp))
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    LinearProgressIndicator(
                        progress = { percentSpent.toFloat() / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape),
                        color = if (ratio >= 1.0) CrimsonExpense else if (ratio >= 0.8) Color(0xFFFFB300) else EmeraldPrimary,
                        trackColor = DarkBorder
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${String.format("%.0f", percentSpent)}% gastado",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (ratio >= 0.8) CrimsonExpense else TextSecondary
                        )
                        if (ratio >= 0.8) {
                            Text(
                                text = if (ratio >= 1.0) "⚠️ ¡LÍMITE EXCEDIDO!" else "🚨 ¡Próximo al límite del 80%!",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (ratio >= 1.0) CrimsonExpense else Color(0xFFFFB300)
                            )
                        }
                    }
                }
            }
        }

        // PUSH NOTIFICATION SIMULATED FEED
        if (notificationLogs.isNotEmpty()) {
            item {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Campanas de Notificación Real (Push)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = PurpleAi
                        )
                        Icon(Icons.Filled.NotificationsActive, contentDescription = "Push logs", tint = PurpleAi, modifier = Modifier.size(14.dp))
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = PurpleAi.copy(alpha = 0.05f)),
                        border = BorderStroke(0.5.dp, PurpleAi.copy(alpha = 0.2f))
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            notificationLogs.take(2).forEach { log ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    val tempLog = log
                                    Text("🔵", fontSize = 8.sp, modifier = Modifier.padding(top = 4.dp, end = 6.dp))
                                    Text(
                                        text = tempLog,
                                        fontSize = 11.sp,
                                        color = TextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                        }
                    }
                }
            }
        }

        // PLAN DE AHORRO SEMANAL PARA PAGOS FUTUROS
        item {
            val pendingReminders = reminders.filter { !it.isPaid }
            if (pendingReminders.isNotEmpty()) {
                var totalWeeklyReserve = 0.0
                val breakdown = pendingReminders.map { rem ->
                    val daysLeftObj = ((rem.dueDate - now) / 86400000.0)
                    val weeksRemaining = kotlin.math.ceil(daysLeftObj / 7.0).coerceAtLeast(1.0).toInt()
                    val weeklySaving = rem.amount / weeksRemaining
                    totalWeeklyReserve += weeklySaving
                    Triple(rem, weeksRemaining, weeklySaving)
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .testTag("weekly_savings_plan_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    border = BorderStroke(1.5.dp, Brush.linearGradient(listOf(EmeraldPrimary.copy(alpha = 0.3f), PurpleAi.copy(alpha = 0.3f))))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DateRange,
                                    contentDescription = "Ahorro",
                                    tint = EmeraldPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Previsión Semanal",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .background(color = EmeraldLight, shape = RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "Ahorro",
                                    color = EmeraldPrimary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Por cada pago mensual pendiente, calculamos cuántas semanas quedan y dividimos el monto. Si apartas este total sugerido por semana, llegarás a la fecha de pago con el saldo listo:",
                            fontSize = 11.sp,
                            color = TextSecondary,
                            lineHeight = 15.sp
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ItemSurface.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Reserva Total Recomendada / Semana",
                                    fontSize = 11.sp,
                                    color = TextSecondary,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = currencyFormat.format(totalWeeklyReserve),
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Black,
                                    color = EmeraldPrimary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(DarkBorder)
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Desglose de ahorro para tus cuentas:",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            breakdown.forEach { (rem, weeks, weeklySaving) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(ItemSurface.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = rem.title,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = "Total a pagar: ${currencyFormat.format(rem.amount)} • Vence en $weeks ${if (weeks == 1) "semana" else "semanas"}",
                                            fontSize = 10.sp,
                                            color = TextSecondary
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "${currencyFormat.format(weeklySaving)}",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Black,
                                            color = EmeraldPrimary
                                        )
                                        Text(
                                            text = "por semana",
                                            fontSize = 9.sp,
                                            color = TextMuted
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // PAYMENT REMINDERS: WEEK & MONTH
        item {
            SectionHeader(title = "Pagos Próximos de esta Semana", actionLabel = "Ver todo") {}
            if (weeklyReminders.isEmpty()) {
                EmptyStateMini(msg = "No tienes pagos pendientes para esta semana.")
            }
        }

        items(weeklyReminders) { reminder ->
            ReminderActionRow(
                reminder = reminder,
                currencyFormat = currencyFormat,
                onConfirmPayment = { onConfirmPayment(reminder) },
                onReportIssue = { onReportIssue(reminder) }
            )
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            SectionHeader(title = "Pagos Próximos de este Mes", actionLabel = "Ver todo") {}
            if (monthlyReminders.isEmpty()) {
                EmptyStateMini(msg = "No tienes pagos pendientes programados para el mes.")
            }
        }

        items(monthlyReminders) { reminder ->
            ReminderActionRow(
                reminder = reminder,
                currencyFormat = currencyFormat,
                onConfirmPayment = { onConfirmPayment(reminder) },
                onReportIssue = { onReportIssue(reminder) }
            )
        }

        // TRANSACTIONS HISTORY
        item {
            SectionHeader(title = "Últimos Movimientos", actionLabel = "Agregar") {
                onAddTxClick()
            }
            if (transactions.isEmpty()) {
                EmptyStateMini(msg = "No hay registros de transacciones. Pídele a la IA 'agrega un gasto de comida por 100 pesos'.")
            }
        }

        items(transactions.take(15)) { tx ->
            TransactionRow(
                tx = tx,
                currencyFormat = currencyFormat,
                onEdit = { onEditTx(tx) },
                onDelete = { onDeleteTx(tx) }
            )
        }

        item {
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

// Helper arranging spaced list items
fun Arrangement.spacedKeepAlines() = Arrangement.spacedBy(8.dp)

// ==================== CALENDARIO / ALL REMINDERS SCREEN ====================
@Composable
fun RemindersScreen(
    reminders: List<PaymentReminder>,
    onConfirmPayment: (PaymentReminder) -> Unit,
    onReportIssue: (PaymentReminder) -> Unit,
    onDeleteReminder: (PaymentReminder) -> Unit,
    onAddReminderClick: () -> Unit
) {
    val currencyFormat = remember { NumberFormat.getCurrencyInstance(Locale("es", "MX")) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Cuentas & Recordatorios", fontSize = 23.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                Text("Planificación y recordatorios de pago", fontSize = 13.sp, color = TextSecondary)
            }
            IconButton(
                onClick = onAddReminderClick,
                colors = IconButtonDefaults.iconButtonColors(containerColor = DarkBorder)
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Añadir cuenta", tint = EmeraldPrimary)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (reminders.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Sin cobros registrados.\nPídele a la IA 'agrega pago de renta por $3200'", color = TextSecondary, textAlign = TextAlign.Center)
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(reminders) { reminder ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = ItemSurface),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(0.5.dp, if (reminder.isPaid) EmeraldPrimary.copy(alpha = 0.2f) else DarkBorder)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = reminder.title,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "#${reminder.id}",
                                            fontSize = 11.sp,
                                            color = TextMuted,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (reminder.isRecurring) Icons.Filled.Repeat else Icons.Filled.DateRange,
                                            contentDescription = "Frecuencia",
                                            tint = TextSecondary,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (reminder.isRecurring) "Fijo Mensual" else "Gasto Eventual",
                                            fontSize = 11.sp,
                                            color = TextSecondary
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Vence: ${SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(reminder.dueDate))}",
                                            fontSize = 11.sp,
                                            color = TextSecondary
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = currencyFormat.format(reminder.amount),
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Black,
                                        color = if (reminder.isPaid) EmeraldPrimary else TextPrimary
                                    )
                                    if (reminder.isPaid) {
                                        Text("PAGADO", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                                    }
                                }
                            }

                            if (reminder.issueNotes != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = CrimsonExpense.copy(alpha = 0.05f)),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = reminder.issueNotes,
                                        fontSize = 11.sp,
                                        color = TextSecondary,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }

                            if (!reminder.isPaid) {
                                val remDaysLeft = ((reminder.dueDate - System.currentTimeMillis()) / 86400000.0)
                                val remWeeksLeft = kotlin.math.ceil(remDaysLeft / 7.0).coerceAtLeast(1.0).toInt()
                                val remWeeklyAmt = reminder.amount / remWeeksLeft

                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(EmeraldLight.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                        .border(BorderStroke(0.5.dp, EmeraldPrimary.copy(alpha = 0.2f)), RoundedCornerShape(10.dp))
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Filled.DateRange,
                                            contentDescription = "Ahorro",
                                            tint = EmeraldPrimary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Ahorro Semanal Sugerido:",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TextSecondary
                                        )
                                    }
                                    Text(
                                        text = "${currencyFormat.format(remWeeklyAmt)}/sem (por $remWeeksLeft sem.)",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black,
                                        color = EmeraldPrimary
                                    )
                                }
                            }

                            if (!reminder.isPaid) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { onConfirmPayment(reminder) },
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary.copy(alpha = 0.15f)),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.Check, contentDescription = "Confirm", tint = EmeraldPrimary, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Pagar", color = EmeraldPrimary, fontSize = 12.sp)
                                    }

                                    Button(
                                        onClick = { onReportIssue(reminder) },
                                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonExpense.copy(alpha = 0.15f)),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.Warning, contentDescription = "Problem", tint = CrimsonExpense, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Problemas", color = CrimsonExpense, fontSize = 12.sp)
                                    }

                                    IconButton(
                                        onClick = { onDeleteReminder(reminder) },
                                        colors = IconButtonDefaults.iconButtonColors(containerColor = DarkBorder),
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = TextSecondary, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==================== SAVINGS & NOTES SCREEN ====================
@Composable
fun SavingsScreen(
    goals: List<SavingsGoal>,
    aiNotes: List<AiNote>,
    onDeleteGoal: (SavingsGoal) -> Unit,
    onAddGoalClick: () -> Unit
) {
    val currencyFormat = remember { NumberFormat.getCurrencyInstance(Locale("es", "MX")) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Metas de Ahorro", fontSize = 23.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                Text("Mi fondo financiero inteligente", fontSize = 13.sp, color = TextSecondary)
            }
            IconButton(
                onClick = onAddGoalClick,
                colors = IconButtonDefaults.iconButtonColors(containerColor = DarkBorder)
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Añadir Meta", tint = EmeraldPrimary)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (goals.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp)
            ) {
                Box(modifier = Modifier.padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Sin metas activas.\nPídele a la IA 'agrega una meta para un viaje con objetivo de 15000'",
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            goals.forEach { goal ->
                val ratio = if (goal.targetAmount > 0) goal.currentAmount / goal.targetAmount else 0.0
                val percent = (ratio * 100).coerceIn(0.0..100.0)

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    colors = CardDefaults.cardColors(containerColor = ItemSurface),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(0.5.dp, DarkBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(goal.title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "#${goal.id}",
                                        fontSize = 11.sp,
                                        color = TextMuted,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "Fecha planeada: ${SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(goal.deadline))}",
                                    fontSize = 11.sp,
                                    color = TextSecondary
                                )
                            }
                            IconButton(onClick = { onDeleteGoal(goal) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = TextSecondary, modifier = Modifier.size(16.dp))
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column {
                                Text("Guardado actual", fontSize = 10.sp, color = TextSecondary)
                                Text(currencyFormat.format(goal.currentAmount), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Monto objetivo", fontSize = 10.sp, color = TextSecondary)
                                Text(currencyFormat.format(goal.targetAmount), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        LinearProgressIndicator(
                            progress = { percent.toFloat() / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape),
                            color = EmeraldPrimary,
                            trackColor = DarkBorder
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "${String.format("%.1f", percent)}% completado",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldPrimary,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.End
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // AI NOTES & BUDGET AUTOMATION LOGS (Bitacora de la IA)
        Text("Bitácora & Notas Automáticas de la IA", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PurpleAi)
        Text("Ajustes realizados por la IA para optimizar tu presupuesto", fontSize = 12.sp, color = TextSecondary)
        Spacer(modifier = Modifier.height(8.dp))

        if (aiNotes.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(12.dp)
            ) {
                Box(modifier = Modifier.padding(24.dp), contentAlignment = Alignment.Center) {
                    Text("No hay ajustes registrados aún por la IA.", fontSize = 12.sp, color = TextSecondary)
                }
            }
        } else {
            aiNotes.forEach { note ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.5.dp, DarkBorder)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.SmartButton, contentDescription = "AI", tint = PurpleAi, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Ajuste de Inteligencia Artificial", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                            }
                            Text(
                                SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(note.timestamp)),
                                fontSize = 10.sp,
                                color = TextMuted
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(note.note, fontSize = 12.sp, color = TextPrimary)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(40.dp))
    }
}


// ==================== REMINDER ROW IN HOME ====================
@Composable
fun ReminderActionRow(
    reminder: PaymentReminder,
    currencyFormat: NumberFormat,
    onConfirmPayment: () -> Unit,
    onReportIssue: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = ItemSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.5.dp, DarkBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(reminder.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "#${reminder.id}",
                            fontSize = 10.sp,
                            color = TextMuted,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    val daysLeft = ((reminder.dueDate - System.currentTimeMillis()) / 86400000L).toInt()
                    Text(
                        text = if (daysLeft == 0) "Vence hoy" else if (daysLeft > 0) "Vence en $daysLeft días" else "Venció",
                        fontSize = 11.sp,
                        color = if (daysLeft <= 2) CrimsonExpense else TextSecondary,
                        fontWeight = if (daysLeft <= 2) FontWeight.Bold else FontWeight.Normal
                    )
                }

                Text(currencyFormat.format(reminder.amount), fontSize = 15.sp, fontWeight = FontWeight.Black, color = TextPrimary)
            }

            if (!reminder.isPaid) {
                val daysLeftObj = ((reminder.dueDate - System.currentTimeMillis()) / 86400000.0)
                val weeksRemaining = kotlin.math.ceil(daysLeftObj / 7.0).coerceAtLeast(1.0).toInt()
                val weeklySaving = reminder.amount / weeksRemaining

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(EmeraldLight.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .border(BorderStroke(0.5.dp, EmeraldPrimary.copy(alpha = 0.2f)), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.DateRange,
                            contentDescription = "Ahorro por semana",
                            tint = EmeraldPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Ahorro Semanal Sugerido:",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextSecondary
                        )
                    }
                    Text(
                        text = "${currencyFormat.format(weeklySaving)}/sem (por $weeksRemaining sem.)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = EmeraldPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onConfirmPayment,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary.copy(alpha = 0.15f)),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Check, contentDescription = "pagado", tint = EmeraldPrimary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Confirmar Pago", color = EmeraldPrimary, fontSize = 11.sp)
                }

                Button(
                    onClick = onReportIssue,
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonExpense.copy(alpha = 0.12f)),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Warning, contentDescription = "problema", tint = CrimsonExpense, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Problemas", color = CrimsonExpense, fontSize = 11.sp)
                }
            }
        }
    }
}

// ==================== TRANSACTION ROW ====================
@Composable
fun TransactionRow(
    tx: Transaction,
    currencyFormat: NumberFormat,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isGain = tx.type == "INCOME"

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        colors = CardDefaults.cardColors(containerColor = ItemSurface.copy(alpha = 0.75f)),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(0.5.dp, DarkBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(
                            color = if (isGain) EmeraldPrimary.copy(alpha = 0.1f) else CrimsonExpense.copy(alpha = 0.1f),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isGain) Icons.Filled.ArrowUpward else Icons.Filled.ArrowDownward,
                        contentDescription = tx.type,
                        tint = if (isGain) EmeraldPrimary else CrimsonExpense,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tx.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "#${tx.id}",
                            fontSize = 10.sp,
                            color = TextMuted,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "${tx.category} • ${SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(tx.date))}",
                        fontSize = 11.sp,
                        color = TextSecondary
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${if (isGain) "+" else "-"}${currencyFormat.format(tx.amount)}",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isGain) EmeraldPrimary else TextPrimary
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.Edit, contentDescription = "Editar", tint = TextMuted, modifier = Modifier.size(16.dp))
                }
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Borrar", tint = TextMuted, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

// ==================== WIDGETS & MINIS ====================
@Composable
fun SectionHeader(title: String, actionLabel: String, onAction: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Black, color = TextPrimary)
        TextButton(onClick = onAction) {
            Text(actionLabel, color = EmeraldPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun EmptyStateMini(msg: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = ItemSurface.copy(alpha = 0.4f)),
        border = BorderStroke(0.5.dp, DarkBorder)
    ) {
        Text(
            text = msg,
            fontSize = 12.sp,
            color = TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        )
    }
}

// ==================== DIALOGS & OVERLAYS IMPLS ====================

// A. AI Voice Assistant Screen (Full Screen Conversational Mode)
@OptIn(ExperimentalAnimationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AiAssistantDialog(
    chatMessages: List<ChatMessage>,
    queryText: String,
    onQueryTextChange: (String) -> Unit,
    isListeningRealVoice: Boolean,
    onIsListeningRealVoiceChange: (Boolean) -> Unit,
    speechErrorText: String?,
    startListeningRealVoice: () -> Unit,
    onDismiss: () -> Unit,
    onSendCommand: (String) -> Unit,
    aiResponse: String?,
    isAiLoading: Boolean,
    onClearResponse: () -> Unit
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberLazyListState()

    BackHandler {
        onDismiss()
    }

    // Auto scroll down when new messages arrive
    LaunchedEffect(chatMessages.size, isAiLoading) {
        if (chatMessages.isNotEmpty()) {
            scrollState.animateScrollToItem(chatMessages.size - 1)
        }
    }

    val isRecording = isListeningRealVoice

    val transition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("ai_assistant_full_screen"),
        color = DarkBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(PurpleAi.copy(alpha = 0.15f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.AutoAwesome,
                            contentDescription = "AI",
                            tint = PurpleAi,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            "Asistente Financiero",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(Color(0xFF2ECC71), CircleShape)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                "Modo Conversación Activo",
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onClearResponse() },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.Filled.DeleteSweep,
                            contentDescription = "Limpiar Chat",
                            tint = TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(
                        onClick = { onDismiss() },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "Cerrar",
                            tint = TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Speech Error Info
            if (speechErrorText != null) {
                Text(
                    text = speechErrorText,
                    fontSize = 11.sp,
                    color = CrimsonExpense,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                )
            }

            // Chat logs Area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(DarkSurface, RoundedCornerShape(16.dp))
                    .padding(12.dp)
            ) {
                LazyColumn(
                    state = scrollState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(chatMessages) { message ->
                        val isUser = message.sender == "user"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                        ) {
                            if (!isUser) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .background(PurpleAi.copy(alpha = 0.15f), CircleShape)
                                        .align(Alignment.Bottom),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = PurpleAi,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                            }

                            Card(
                                shape = RoundedCornerShape(
                                    topStart = 16.dp,
                                    topEnd = 16.dp,
                                    bottomStart = if (isUser) 16.dp else 4.dp,
                                    bottomEnd = if (isUser) 4.dp else 16.dp
                                ),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isUser) PurpleAi.copy(alpha = 0.85f) else DarkBorder.copy(alpha = 0.5f)
                                ),
                                modifier = Modifier.widthIn(max = 260.dp)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = message.message,
                                        color = Color.White,
                                        fontSize = 12.5.sp,
                                        lineHeight = 16.sp,
                                        fontWeight = if (isUser) FontWeight.Medium else FontWeight.Normal
                                    )
                                }
                            }

                            if (isUser) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .background(DarkBorder, CircleShape)
                                        .align(Alignment.Bottom),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Filled.Person,
                                        contentDescription = null,
                                        tint = TextPrimary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (isAiLoading) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Start,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .background(PurpleAi.copy(alpha = 0.15f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = PurpleAi,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Card(
                                    shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 4.dp),
                                    colors = CardDefaults.cardColors(containerColor = DarkBorder.copy(alpha = 0.3f)),
                                    modifier = Modifier.widthIn(max = 260.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(12.dp),
                                            strokeWidth = 1.5.dp,
                                            color = PurpleAi
                                        )
                                        Text(
                                            "Pensando...",
                                            color = TextSecondary,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Scrollable Suggestion Chips (Minimal list directly on top of keyboard input to make it quick, clean, and highly functional)
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val presets = listOf(
                    "🍔 Almuerzo 120",
                    "💼 Quincena 8500",
                    "📅 Presupuesto 6000",
                    "🧺 Meta Viaje 9500",
                    "💡 Luz 400"
                )
                val absolutePresets = listOf(
                    "Gasto almuerzo 120",
                    "Recibí quincena de 8500 pesos",
                    "Establecer presupuesto mensual en 6000 pesos",
                    "Meta de ahorro Viaje por 9500",
                    "Pago luz bimestral 400"
                )
                itemsIndexed(presets) { index, presetLabel ->
                    Card(
                        onClick = {
                            onQueryTextChange(absolutePresets[index])
                        },
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkBorder.copy(alpha = 0.5f)),
                        border = BorderStroke(0.5.dp, PurpleAi.copy(alpha = 0.2f))
                    ) {
                        Text(
                            text = presetLabel,
                            fontSize = 10.sp,
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Chat Input Bar (Sleek row setup for ultimate clean layout)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Voice Mic trigger
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .drawBehind {
                            if (isRecording) {
                                drawCircle(
                                    color = PurpleAi.copy(alpha = 0.2f),
                                    radius = size.minDimension / 2 * pulseScale
                                )
                            }
                        }
                        .background(
                            brush = if (isRecording) {
                                Brush.linearGradient(listOf(CrimsonExpense, PurpleAi))
                            } else {
                                Brush.linearGradient(listOf(PurpleAi, PurpleAiLight))
                            },
                            shape = CircleShape
                        )
                        .clip(CircleShape)
                        .clickable {
                            if (isRecording) {
                                onIsListeningRealVoiceChange(false)
                            } else {
                                startListeningRealVoice()
                            }
                        }
                        .testTag("ai_mic_recording_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                        contentDescription = "Dictar Voz",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Input Field
                OutlinedTextField(
                    value = queryText,
                    onValueChange = { onQueryTextChange(it) },
                    placeholder = { Text("Escribe o dicta...", fontSize = 13.sp, color = TextSecondary) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_manual_input_text_field"),
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = {
                        if (queryText.isNotBlank()) {
                            keyboardController?.hide()
                            onSendCommand(queryText)
                            onQueryTextChange("")
                            onIsListeningRealVoiceChange(false)
                        }
                    }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PurpleAi,
                        unfocusedBorderColor = DarkBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )

                // Send Button
                IconButton(
                    onClick = {
                        if (queryText.isNotBlank()) {
                            keyboardController?.hide()
                            onSendCommand(queryText)
                            onQueryTextChange("")
                            onIsListeningRealVoiceChange(false)
                        }
                    },
                    modifier = Modifier
                        .size(44.dp)
                        .background(if (queryText.isNotBlank()) PurpleAi else DarkBorder, CircleShape)
                        .testTag("ai_submit_command_button"),
                    enabled = queryText.isNotBlank()
                ) {
                    Icon(
                        imageVector = Icons.Filled.Send,
                        contentDescription = "Enviar",
                        tint = if (queryText.isNotBlank()) Color.White else TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

// B. Predictive Analysis display sheet
@Composable
fun PredictiveAnalysisSheet(
    reportText: String,
    isAnalyzing: Boolean,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            border = BorderStroke(1.dp, Brush.linearGradient(listOf(PurpleAi, DarkBorder)))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = "Predictive", tint = PurpleAi)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Análisis Financiero IA", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Cerrar", tint = TextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (isAnalyzing) {
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = PurpleAi)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Recopilando datos de gastos e ingresos...", fontSize = 13.sp, color = TextSecondary)
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                    ) {
                        // Light formatting parsing of simple markdown blocks
                        val lines = reportText.split("\n")
                        lines.forEach { line ->
                            val cleanLine = line.trim()
                            if (cleanLine.startsWith("##") || cleanLine.startsWith("**##")) {
                                val text = cleanLine.replace("#", "").replace("**", "").trim()
                                Text(
                                    text = text,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Black,
                                    color = PurpleAi,
                                    modifier = Modifier.padding(top = 14.dp, bottom = 4.dp)
                                )
                            } else if (cleanLine.startsWith("#") || cleanLine.startsWith("**#")) {
                                val text = cleanLine.replace("#", "").replace("**", "").trim()
                                Text(
                                    text = text,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldPrimary,
                                    modifier = Modifier.padding(top = 16.dp, bottom = 6.dp)
                                )
                            } else if (cleanLine.startsWith("**") && cleanLine.endsWith("**")) {
                                val text = cleanLine.replace("**", "").trim()
                                Text(
                                    text = text,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                                )
                            } else if (cleanLine.startsWith("*") || cleanLine.startsWith("-")) {
                                val bulletText = cleanLine.substring(1).trim()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Text("🎯", fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp, end = 8.dp))
                                    Text(bulletText, fontSize = 13.sp, color = TextSecondary)
                                }
                            } else if (cleanLine.isNotBlank()) {
                                Text(
                                    text = cleanLine,
                                    fontSize = 13.sp,
                                    color = TextSecondary,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                            } else {
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                        }
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Entendido", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// C. Payment Issue Report Dialog
@Composable
fun PaymentIssueDialog(
    reminder: PaymentReminder,
    onDismiss: () -> Unit,
    onSubmitReason: (String) -> Unit
) {
    var reasonText by remember { mutableStateOf("") }
    val presets = listOf(
        "Se cruzó un gasto imprevisto de salud este mes.",
        "Aún no me han depositado mi sueldo quincenal.",
        "Tuve que realizar la reparación de la computadora.",
        "El cobro aumentó y excede lo planeado provisionalmente."
    )

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            border = BorderStroke(1.dp, CrimsonExpense.copy(alpha = 0.3f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Text(
                    text = "Problemas en el Pago",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Black,
                    color = CrimsonExpense
                )
                Text(
                    text = "Dile a la IA qué pasó con el pago de '${reminder.title}' por $${reminder.amount}. Ella registrará el inconveniente y sugerirá adaptaciones a tu presupuesto.",
                    fontSize = 12.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(vertical = 6.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Input box
                OutlinedTextField(
                    value = reasonText,
                    onValueChange = { reasonText = it },
                    placeholder = { Text("Escribe tu situación aquí...", fontSize = 13.sp, color = TextMuted) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CrimsonExpense,
                        unfocusedBorderColor = DarkBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Presets quick clickable reasons
                Text("Causas Comunes (Toca para autocompletar):", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
                Spacer(modifier = Modifier.height(6.dp))

                presets.forEach { preset ->
                    Card(
                        onClick = { reasonText = preset },
                        colors = CardDefaults.cardColors(containerColor = DarkBorder),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                    ) {
                        Text(
                            preset,
                            fontSize = 11.sp,
                            color = TextPrimary,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = DarkBorder),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancelar", color = TextPrimary)
                    }

                    Button(
                        onClick = {
                            if (reasonText.isNotBlank()) {
                                onSubmitReason(reasonText)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonExpense),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Enviar a la IA", color = Color.White)
                    }
                }
            }
        }
    }
}

// D. Add manual transactions
@Composable
fun AddTransactionDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, Double, String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("EXPENSE") }
    var category by remember { mutableStateOf("Comida") }

    val categories = listOf("Comida", "Transporte", "Servicios", "Entretenimiento", "Salud", "Sueldo", "Freelance", "Otros")

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            border = BorderStroke(1.dp, DarkBorder)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("Añadir Movimiento", fontSize = 16.sp, fontWeight = FontWeight.Black)
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Concepto") },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Monto ($)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Selector Tipo Gasto / Ingreso
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Card(
                        onClick = { type = "EXPENSE" },
                        colors = CardDefaults.cardColors(
                            containerColor = if (type == "EXPENSE") CrimsonExpense.copy(alpha = 0.15f) else DarkBorder
                        ),
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, if (type == "EXPENSE") CrimsonExpense else Color.Transparent)
                    ) {
                        Text("Gasto", modifier = Modifier.padding(10.dp).fillMaxWidth(), textAlign = TextAlign.Center, color = TextPrimary)
                    }

                    Card(
                        onClick = { type = "INCOME" },
                        colors = CardDefaults.cardColors(
                            containerColor = if (type == "INCOME") EmeraldPrimary.copy(alpha = 0.15f) else DarkBorder
                        ),
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, if (type == "INCOME") EmeraldPrimary else Color.Transparent)
                    ) {
                        Text("Ingreso", modifier = Modifier.padding(10.dp).fillMaxWidth(), textAlign = TextAlign.Center, color = TextPrimary)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text("Categoría:", fontSize = 12.sp, color = TextSecondary)
                Spacer(modifier = Modifier.height(4.dp))
                // Categories grid row list scrollable
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = DarkBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancelar", color = TextPrimary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val amt = amountText.toDoubleOrNull() ?: 0.0
                            if (title.isNotBlank() && amt > 0) {
                                onConfirm(title, amt, type, category)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Guardar", color = Color.White)
                    }
                }
            }
        }
    }
}

// EditTransactionDialog Component
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditTransactionDialog(
    transaction: Transaction,
    onDismiss: () -> Unit,
    onConfirm: (Transaction) -> Unit
) {
    var title by remember(transaction) { mutableStateOf(transaction.title) }
    var amountText by remember(transaction) { mutableStateOf(transaction.amount.toString()) }
    var type by remember(transaction) { mutableStateOf(transaction.type) }
    var category by remember(transaction) { mutableStateOf(transaction.category) }

    val categories = listOf("Comida", "Transporte", "Servicios", "Entretenimiento", "Salud", "Sueldo", "Freelance", "Otros")

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            border = BorderStroke(1.dp, DarkBorder)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("Editar Movimiento", fontSize = 16.sp, fontWeight = FontWeight.Black)
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Concepto") },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Monto ($)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Selector Tipo Gasto / Ingreso
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Card(
                        onClick = { type = "EXPENSE" },
                        colors = CardDefaults.cardColors(
                            containerColor = if (type == "EXPENSE") CrimsonExpense.copy(alpha = 0.15f) else DarkBorder
                        ),
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, if (type == "EXPENSE") CrimsonExpense else Color.Transparent)
                    ) {
                        Text("Gasto", modifier = Modifier.padding(10.dp).fillMaxWidth(), textAlign = TextAlign.Center, color = TextPrimary)
                    }

                    Card(
                        onClick = { type = "INCOME" },
                        colors = CardDefaults.cardColors(
                            containerColor = if (type == "INCOME") EmeraldPrimary.copy(alpha = 0.15f) else DarkBorder
                        ),
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, if (type == "INCOME") EmeraldPrimary else Color.Transparent)
                    ) {
                        Text("Ingreso", modifier = Modifier.padding(10.dp).fillMaxWidth(), textAlign = TextAlign.Center, color = TextPrimary)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text("Categoría:", fontSize = 12.sp, color = TextSecondary)
                Spacer(modifier = Modifier.height(4.dp))
                // Categories grid row list scrollable
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = DarkBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancelar", color = TextPrimary)
                    }

                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val amt = amountText.toDoubleOrNull() ?: 0.0
                            if (title.isNotBlank() && amt > 0) {
                                onConfirm(
                                    transaction.copy(
                                        title = title,
                                        amount = amt,
                                        type = type,
                                        category = category
                                    )
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Guardar", color = Color.White)
                    }
                }
            }
        }
    }
}

// E. Add manual savings goals
@Composable
fun AddGoalDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, Double, Int) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var monthsOffset by remember { mutableStateOf(6) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            border = BorderStroke(1.dp, DarkBorder)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("Nueva Meta de Ahorro", fontSize = 16.sp, fontWeight = FontWeight.Black)
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("¿Qué deseas ahorrar?") },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Monto Objetivo ($)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text("Plazo aproximado: $monthsOffset meses", fontSize = 12.sp, color = TextSecondary)
                Slider(
                    value = monthsOffset.toFloat(),
                    onValueChange = { monthsOffset = it.toInt() },
                    valueRange = 1f..24f,
                    steps = 22,
                    colors = SliderDefaults.colors(thumbColor = EmeraldPrimary, activeTrackColor = EmeraldPrimary)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row {
                    Button(onDismiss, colors = ButtonDefaults.buttonColors(containerColor = DarkBorder), modifier = Modifier.weight(1f)) {
                        Text("Cancelar", color = TextPrimary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val amt = amountText.toDoubleOrNull() ?: 0.0
                            if (title.isNotBlank() && amt > 0) {
                                onConfirm(title, amt, monthsOffset)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Crear", color = Color.Black)
                    }
                }
            }
        }
    }
}

// F. Add manual payments reminder
@Composable
fun AddReminderDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, Double, Boolean, Int) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var isRecurring by remember { mutableStateOf(true) }
    var daysOffset by remember { mutableStateOf(5) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            border = BorderStroke(1.dp, DarkBorder)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("Nueva Cuenta / Recordatorio", fontSize = 16.sp, fontWeight = FontWeight.Black)
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nombre de la cuenta") },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Monto de pago ($)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = isRecurring,
                        onCheckedChange = { isRecurring = it },
                        colors = CheckboxDefaults.colors(checkedColor = EmeraldPrimary)
                    )
                    Text("Es un cobro recurrente (Fijo mensual)", fontSize = 13.sp)
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text("Vence en: $daysOffset días", fontSize = 12.sp, color = TextSecondary)
                Slider(
                    value = daysOffset.toFloat(),
                    onValueChange = { daysOffset = it.toInt() },
                    valueRange = 1f..31f,
                    steps = 29,
                    colors = SliderDefaults.colors(thumbColor = EmeraldPrimary, activeTrackColor = EmeraldPrimary)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row {
                    Button(onDismiss, colors = ButtonDefaults.buttonColors(containerColor = DarkBorder), modifier = Modifier.weight(1f)) {
                        Text("Cancelar", color = TextPrimary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val amt = amountText.toDoubleOrNull() ?: 0.0
                            if (title.isNotBlank() && amt > 0) {
                                onConfirm(title, amt, isRecurring, daysOffset)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Crear", color = Color.Black)
                    }
                }
            }
        }
    }
}

// G. Adust budget limit manually dialog
@Composable
fun SetBudgetLimitDialog(
    onDismiss: () -> Unit,
    currentLimit: Double,
    onConfirm: (Double) -> Unit
) {
    var limitText by remember { mutableStateOf(currentLimit.toInt().toString()) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            border = BorderStroke(1.dp, DarkBorder)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("Límite de Presupuesto Mensual", fontSize = 16.sp, fontWeight = FontWeight.Black)
                Text("Establece el tope de gastos deseado para recibir alertas automatizadas.", fontSize = 12.sp, color = TextSecondary)
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = limitText,
                    onValueChange = { limitText = it },
                    label = { Text("Límite Mensual ($)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row {
                    Button(onDismiss, colors = ButtonDefaults.buttonColors(containerColor = DarkBorder), modifier = Modifier.weight(1f)) {
                        Text("Cancelar", color = TextPrimary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val lim = limitText.toDoubleOrNull() ?: currentLimit
                            onConfirm(lim)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Confirmar", color = Color.Black)
                    }
                }
            }
        }
    }
}

@Composable
fun ManagementScreen(viewModel: FinanceViewModel) {
    val context = LocalContext.current
    val payrollConfig by viewModel.payrollConfig.collectAsState()
    val reminders by viewModel.reminders.collectAsState()
    val savingsGoals by viewModel.savingsGoals.collectAsState()
    val budgetLimit by viewModel.budgetLimit.collectAsState()
    val isLanServerRunning by viewModel.isLanServerRunning.collectAsState()
    val lanServerUrl by viewModel.lanServerUrl.collectAsState()

    val currencyFormat = remember { NumberFormat.getCurrencyInstance(Locale("es", "MX")) }
    val dateFormat = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }

    var showEditPayrollDialog by remember { mutableStateOf(false) }
    var showEditBudgetLimitDialog by remember { mutableStateOf(false) }
    var showAddFixedPaymentDialog by remember { mutableStateOf(false) }
    var showAddEventualPaymentDialog by remember { mutableStateOf(false) }
    var showAddGoalDialog by remember { mutableStateOf(false) }
    var activeGoalForDeposit by remember { mutableStateOf<SavingsGoal?>(null) }
    var editingReminder by remember { mutableStateOf<PaymentReminder?>(null) }
    var editingGoal by remember { mutableStateOf<SavingsGoal?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(16.dp))
            Column {
                Text(
                    text = "FINANZAS IA",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = EmeraldGlow,
                    letterSpacing = 1.5.sp
                )
                Text(
                    text = "Panel de Gestión",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                Text(
                    text = "Configura y registra de forma discreta tus finanzas recurrentes y objetivos.",
                    fontSize = 12.sp,
                    color = TextSecondary
                )
            }
        }

        // SERVIDOR LAN / CONSOLA PC CARD
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("lan_server_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = ItemSurface),
                border = BorderStroke(0.5.dp, DarkBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = "Consola PC LAN",
                                tint = PurpleAi,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Consola Web por LAN (PC)",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        }
                        Switch(
                            checked = isLanServerRunning,
                            onCheckedChange = { viewModel.toggleLanServer() },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.Black,
                                checkedTrackColor = EmeraldPrimary,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = DarkBorder
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (isLanServerRunning) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(color = EmeraldPrimary, shape = CircleShape)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Servidor Activo",
                                color = EmeraldPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        Text(
                            text = "Abre este enlace en el navegador de tu computadora en la misma red Wi-Fi:",
                            fontSize = 12.sp,
                            color = TextPrimary
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        lanServerUrl?.let { url ->
                            val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                    .border(0.5.dp, DarkBorder, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = url,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                    color = EmeraldPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                IconButton(
                                    onClick = {
                                        clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(url))
                                        android.widget.Toast.makeText(
                                            context,
                                            "Enlace copiado al portapapeles",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = "Copiar enlace",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(color = CrimsonExpense, shape = CircleShape)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Servidor Inactivo",
                                color = CrimsonExpense,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        
                        Spacer(modifier = Modifier.height(6.dp))
                        
                        Text(
                            text = "Activa el interruptor para abrir la consola de finanzas desde tu PC por red local (LAN) sin usar cables.",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        // 1. NÓMINA SEMANAL
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payroll_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = ItemSurface),
                border = BorderStroke(0.5.dp, DarkBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.AccountBalanceWallet,
                                contentDescription = "Nómina",
                                tint = PurpleAi,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Nómina Semanal",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .background(color = EmeraldPrimary.copy(alpha = 0.5f), shape = RoundedCornerShape(100.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "Activo",
                                color = TextPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = currencyFormat.format(payrollConfig.amount),
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Light,
                        color = TextPrimary
                    )

                    val weekdays = listOf("", "Domingo", "Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado")
                    val dayName = weekdays.getOrElse(payrollConfig.payDayOfWeek) { "Viernes" }
                    Text(
                        text = "Se registra los días: $dayName (Semanal)",
                        fontSize = 12.sp,
                        color = TextSecondary
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showEditPayrollDialog = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, DarkBorder)
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = "Modificar", modifier = Modifier.size(16.dp), tint = TextSecondary)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Modificar", color = TextPrimary, fontSize = 12.sp)
                        }

                        Button(
                            onClick = {
                                viewModel.registerPayrollIncome()
                                android.widget.Toast.makeText(
                                    context,
                                    "Ingreso de Nómina de ${currencyFormat.format(payrollConfig.amount)} registrado con éxito.",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            },
                            modifier = Modifier.weight(1.2f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Registrar", modifier = Modifier.size(16.dp), tint = Color.Black)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Registrar Ingreso", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }

        // 1.5 LÍMITE DE PRESUPUESTO MENSUAL
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("budget_limit_config_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = ItemSurface),
                border = BorderStroke(0.5.dp, DarkBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.AccountBalanceWallet,
                                contentDescription = "Límite de Presupuesto",
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Límite de Presupuesto Mensual",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    val currentLim = budgetLimit ?: 5000.0
                    Text(
                        text = currencyFormat.format(currentLim),
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Light,
                        color = TextPrimary
                    )

                    Text(
                        text = "Tope mensual establecido para control de gastos automáticos.",
                        fontSize = 12.sp,
                        color = TextSecondary
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedButton(
                        onClick = { showEditBudgetLimitDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, DarkBorder)
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = "Configurar", modifier = Modifier.size(16.dp), tint = TextSecondary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Configurar Límite", color = TextPrimary, fontSize = 12.sp)
                    }
                }
            }
        }

        // 2. PAGOS FIJOS
        item {
            val fixedPayments = reminders.filter { it.isRecurring }
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("fixed_payments_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                border = BorderStroke(0.5.dp, DarkBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Repeat,
                                contentDescription = "Pagos Fijos",
                                tint = PurpleAi,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Pagos Fijos Programados",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        }
                        IconButton(
                            onClick = { showAddFixedPaymentDialog = true },
                            modifier = Modifier.size(32.dp).background(EmeraldPrimary, CircleShape)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Añadir Pago Fijo", tint = Color.Black, modifier = Modifier.size(18.dp))
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (fixedPayments.isEmpty()) {
                        Text(
                            text = "No tienes pagos fijos programados. Registra uno como Casa o Gasolina.",
                            fontSize = 12.sp,
                            color = TextMuted,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        fixedPayments.forEach { payment ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp)
                                    .background(ItemSurface, RoundedCornerShape(12.dp))
                                    .border(0.5.dp, DarkBorder, RoundedCornerShape(12.dp))
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = payment.title,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "#${payment.id}",
                                            fontSize = 10.sp,
                                            color = TextMuted,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    
                                    val weekdaysList = listOf("", "Dom", "Lun", "Mar", "Mié", "Jue", "Vie", "Sáb")
                                    val scheduleDesc = if (payment.recurrenceType == "WEEKLY") {
                                        "Cada ${weekdaysList.getOrElse(payment.recurrenceDay) { "Semanal" }}"
                                    } else {
                                        "Cada ${payment.recurrenceDay} del mes"
                                    }
                                    Text(
                                        text = "$scheduleDesc • Próximo: ${dateFormat.format(Date(payment.dueDate))}",
                                        fontSize = 12.sp,
                                        color = TextSecondary
                                    )
                                }

                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = currencyFormat.format(payment.amount),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Black,
                                        color = TextPrimary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = { editingReminder = payment },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Edit,
                                                contentDescription = "Editar",
                                                tint = PurpleAi,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { viewModel.deleteReminder(payment) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Delete,
                                                contentDescription = "Borrar",
                                                tint = CrimsonExpense,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. PAGOS EVENTUALES
        item {
            val eventualPayments = reminders.filter { !it.isRecurring }
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("eventual_payments_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                border = BorderStroke(0.5.dp, DarkBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.DateRange,
                                contentDescription = "Pagos Eventuales",
                                tint = PurpleAi,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Pagos Eventuales (Únicos)",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        }
                        IconButton(
                            onClick = { showAddEventualPaymentDialog = true },
                            modifier = Modifier.size(32.dp).background(EmeraldPrimary, CircleShape)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Añadir Pago Eventual", tint = Color.Black, modifier = Modifier.size(18.dp))
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (eventualPayments.isEmpty()) {
                        Text(
                            text = "No tienes pagos eventuales asignados.",
                            fontSize = 12.sp,
                            color = TextMuted,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        eventualPayments.forEach { payment ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp)
                                    .background(ItemSurface, RoundedCornerShape(12.dp))
                                    .border(0.5.dp, DarkBorder, RoundedCornerShape(12.dp))
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = payment.title,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "#${payment.id}",
                                            fontSize = 10.sp,
                                            color = TextMuted,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = "Fecha pago: ${dateFormat.format(Date(payment.dueDate))}",
                                        fontSize = 12.sp,
                                        color = TextSecondary
                                    )
                                }

                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = currencyFormat.format(payment.amount),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Black,
                                        color = TextPrimary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = { editingReminder = payment },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Edit,
                                                contentDescription = "Editar",
                                                tint = PurpleAi,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { viewModel.deleteReminder(payment) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Delete,
                                                contentDescription = "Borrar",
                                                tint = CrimsonExpense,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. METAS DE AHORRO
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("savings_goals_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                border = BorderStroke(0.5.dp, DarkBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.TrendingUp,
                                contentDescription = "Metas de Ahorro",
                                tint = PurpleAi,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Metas de Ahorro",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        }
                        IconButton(
                            onClick = { showAddGoalDialog = true },
                            modifier = Modifier.size(32.dp).background(EmeraldPrimary, CircleShape)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Añadir Meta", tint = Color.Black, modifier = Modifier.size(18.dp))
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (savingsGoals.isEmpty()) {
                        Text(
                            text = "Configura tus metas de ahorro para adquirir tus bienes planeados.",
                            fontSize = 12.sp,
                            color = TextMuted,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        savingsGoals.forEach { goal ->
                            val progress = if (goal.targetAmount > 0) (goal.currentAmount / goal.targetAmount).toFloat().coerceIn(0f, 1f) else 0f
                            
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp)
                                    .background(ItemSurface, RoundedCornerShape(12.dp))
                                    .border(0.5.dp, DarkBorder, RoundedCornerShape(12.dp))
                                    .padding(12.dp)
                            ) {
                                // Top Row: Title, ID and percentage
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = goal.title,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "#${goal.id}",
                                                fontSize = 10.sp,
                                                color = TextMuted,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Text(
                                            text = "Plazo: ${dateFormat.format(Date(goal.deadline))}",
                                            fontSize = 11.sp,
                                            color = TextSecondary
                                        )
                                    }
                                    Text(
                                        text = "${(progress * 100).toInt()}%",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Black,
                                        color = PurpleAi
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                    color = PurpleAi,
                                    trackColor = DarkBorder
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                // Bottom Row: Amounts and action buttons
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${currencyFormat.format(goal.currentAmount)}\nde ${currencyFormat.format(goal.targetAmount)}",
                                        fontSize = 11.sp,
                                        color = TextSecondary,
                                        lineHeight = 14.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Button(
                                            onClick = { activeGoalForDeposit = goal },
                                            shape = RoundedCornerShape(8.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary.copy(alpha = 0.8f)),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            modifier = Modifier.height(28.dp)
                                        ) {
                                            Text("Abonar", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                        IconButton(
                                            onClick = { editingGoal = goal },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Edit,
                                                contentDescription = "Editar",
                                                tint = PurpleAi,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { viewModel.deleteGoal(goal) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Delete,
                                                contentDescription = "Borrar",
                                                tint = CrimsonExpense,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    // --- DIALOGS ---

    // Edit Payroll Settings Dialog
    if (showEditPayrollDialog) {
        var payrollText by remember { mutableStateOf(payrollConfig.amount.toString()) }
        var payrollDay by remember { mutableStateOf(payrollConfig.payDayOfWeek) }

        Dialog(onDismissRequest = { showEditPayrollDialog = false }) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                border = BorderStroke(1.dp, DarkBorder)
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text("Configurar Nómina Semanal", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = payrollText,
                        onValueChange = { payrollText = it },
                        label = { Text("Monto de Nómina Semanal ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text("Día de Pago de la semana:", fontSize = 12.sp, color = TextSecondary)
                    Spacer(modifier = Modifier.height(6.dp))

                    val weekdays = listOf(
                        Pair("Dom", Calendar.SUNDAY),
                        Pair("Lun", Calendar.MONDAY),
                        Pair("Mar", Calendar.TUESDAY),
                        Pair("Mié", Calendar.WEDNESDAY),
                        Pair("Jue", Calendar.THURSDAY),
                        Pair("Vie", Calendar.FRIDAY),
                        Pair("Sáb", Calendar.SATURDAY)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        weekdays.forEach { (name, calVal) ->
                            val isSelected = payrollDay == calVal
                            Box(
                                modifier = Modifier
                                    .background(
                                        color = if (isSelected) EmeraldPrimary else ItemSurface,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .border(
                                        1.dp,
                                        if (isSelected) PurpleAi else DarkBorder,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable { payrollDay = calVal }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = name,
                                    color = if (isSelected) Color.Black else TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { showEditPayrollDialog = false }) {
                            Text("Cancelar", color = TextSecondary)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val amt = payrollText.toDoubleOrNull() ?: 3500.0
                                viewModel.updatePayrollConfig(amt, payrollDay)
                                showEditPayrollDialog = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                        ) {
                            Text("Guardar", color = Color.Black)
                        }
                    }
                }
            }
        }
    }

    // Add Fixed Payment Dialog (Recurring)
    if (showAddFixedPaymentDialog) {
        var title by remember { mutableStateOf("") }
        var amountText by remember { mutableStateOf("") }
        var isWeeklyMode by remember { mutableStateOf(false) } // true = Sábado/Weekly, false = Month Date
        var selectedDayOfWeek by remember { mutableStateOf(Calendar.SATURDAY) }
        var selectedDayOfMonth by remember { mutableStateOf(28) }

        Dialog(onDismissRequest = { showAddFixedPaymentDialog = false }) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                border = BorderStroke(1.dp, DarkBorder)
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text("Programar Pago Fijo", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("¿Qué pago es? (Ej. Casa, Gasolina)") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Monto ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Mode Selection Tabs
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ItemSurface, RoundedCornerShape(12.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(
                                    color = if (!isWeeklyMode) DarkSurface else Color.Transparent,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { isWeeklyMode = false }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "Por Fecha del Mes",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (!isWeeklyMode) TextPrimary else TextSecondary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(
                                    color = if (isWeeklyMode) DarkSurface else Color.Transparent,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { isWeeklyMode = true }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "Semanal (Día)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isWeeklyMode) TextPrimary else TextSecondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    if (!isWeeklyMode) {
                        // Monthly date specification (e.g. Casa 3500 cada 28)
                        Column {
                            Text("Día del mes programado: Cada $selectedDayOfMonth del mes", fontSize = 12.sp, color = TextPrimary)
                            Slider(
                                value = selectedDayOfMonth.toFloat(),
                                onValueChange = { selectedDayOfMonth = it.toInt() },
                                valueRange = 1f..31f,
                                steps = 29,
                                colors = SliderDefaults.colors(thumbColor = EmeraldPrimary, activeTrackColor = EmeraldPrimary)
                            )
                        }
                    } else {
                        // Weekly day specification (e.g. Gasolina 600 cada sábado)
                        Column {
                            Text("Día de la semana asignado:", fontSize = 12.sp, color = TextSecondary)
                            Spacer(modifier = Modifier.height(6.dp))

                            val days = listOf(
                                Pair("Lun", Calendar.MONDAY),
                                Pair("Mar", Calendar.TUESDAY),
                                Pair("Mié", Calendar.WEDNESDAY),
                                Pair("Jue", Calendar.THURSDAY),
                                Pair("Vie", Calendar.FRIDAY),
                                Pair("Sáb", Calendar.SATURDAY),
                                Pair("Dom", Calendar.SUNDAY)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                days.forEach { (name, calVal) ->
                                    val isSelected = selectedDayOfWeek == calVal
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .background(
                                                color = if (isSelected) EmeraldPrimary else ItemSurface,
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                            .border(
                                                1.dp,
                                                if (isSelected) PurpleAi else DarkBorder,
                                                RoundedCornerShape(8.dp)
                                            )
                                            .clickable { selectedDayOfWeek = calVal }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            name,
                                            color = if (isSelected) Color.Black else TextPrimary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { showAddFixedPaymentDialog = false }) {
                            Text("Cancelar", color = TextSecondary)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val amt = amountText.toDoubleOrNull() ?: 0.0
                                if (title.isNotBlank() && amt > 0) {
                                    val rType = if (isWeeklyMode) "WEEKLY" else "MONTHLY"
                                    val rDay = if (isWeeklyMode) selectedDayOfWeek else selectedDayOfMonth
                                    viewModel.addScheduledReminder(title, amt, rType, rDay)
                                    showAddFixedPaymentDialog = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                        ) {
                            Text("Guardar", color = Color.Black)
                        }
                    }
                }
            }
        }
    }

    // Add Eventual Payment Dialog
    if (showAddEventualPaymentDialog) {
        var title by remember { mutableStateOf("") }
        var amountText by remember { mutableStateOf("") }
        val calendarSelected = remember { Calendar.getInstance() }
        var selectedDateText by remember { mutableStateOf(dateFormat.format(calendarSelected.time)) }

        val datePickerDialog = android.app.DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                calendarSelected.set(year, month, dayOfMonth)
                selectedDateText = dateFormat.format(calendarSelected.time)
            },
            calendarSelected.get(Calendar.YEAR),
            calendarSelected.get(Calendar.MONTH),
            calendarSelected.get(Calendar.DAY_OF_MONTH)
        )

        Dialog(onDismissRequest = { showAddEventualPaymentDialog = false }) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                border = BorderStroke(1.dp, DarkBorder)
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text("Registrar Pago Eventual", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Nombre del pago") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Monto ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text("Fecha de vencimiento/pago:", fontSize = 12.sp, color = TextSecondary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { datePickerDialog.show() }
                            .background(ItemSurface, RoundedCornerShape(12.dp))
                            .border(1.dp, DarkBorder, RoundedCornerShape(12.dp))
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(selectedDateText, fontSize = 14.sp, color = TextPrimary)
                        Icon(Icons.Filled.DateRange, contentDescription = "Elegir Fecha", tint = PurpleAi)
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { showAddEventualPaymentDialog = false }) {
                            Text("Cancelar", color = TextSecondary)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val amt = amountText.toDoubleOrNull() ?: 0.0
                                if (title.isNotBlank() && amt > 0) {
                                    viewModel.addManualReminderWithDate(title, amt, calendarSelected.timeInMillis)
                                    showAddEventualPaymentDialog = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                        ) {
                            Text("Crear", color = Color.Black)
                        }
                    }
                }
            }
        }
    }

    // Deposit to Goal dialog
    activeGoalForDeposit?.let { goal ->
        var depText by remember { mutableStateOf("") }
        Dialog(onDismissRequest = { activeGoalForDeposit = null }) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                border = BorderStroke(1.dp, DarkBorder)
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text("Abonar a la Meta", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    Text(goal.title, fontSize = 13.sp, color = TextSecondary)
                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = depText,
                        onValueChange = { depText = it },
                        label = { Text("Cantidad a abonar ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { activeGoalForDeposit = null }) {
                            Text("Cancelar", color = TextSecondary)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val deposit = depText.toDoubleOrNull() ?: 0.0
                                if (deposit > 0) {
                                    viewModel.updateGoalAmount(goal, goal.currentAmount + deposit)
                                    activeGoalForDeposit = null
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                        ) {
                            Text("Abonar", color = Color.Black)
                        }
                    }
                }
            }
        }
    }

    // Add Saving Goal Dialog (Standard)
    if (showAddGoalDialog) {
        var goalTitle by remember { mutableStateOf("") }
        var goalAmtText by remember { mutableStateOf("") }
        var monthsOffset by remember { mutableStateOf(6) }

        Dialog(onDismissRequest = { showAddGoalDialog = false }) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                border = BorderStroke(1.dp, DarkBorder)
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text("Nueva Meta de Ahorro", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = goalTitle,
                        onValueChange = { goalTitle = it },
                        label = { Text("¿Para qué estás ahorrando?") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = goalAmtText,
                        onValueChange = { goalAmtText = it },
                        label = { Text("Monto Objetivo ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text("Plazo previsto: $monthsOffset meses", fontSize = 12.sp, color = TextSecondary)
                    Slider(
                        value = monthsOffset.toFloat(),
                        onValueChange = { monthsOffset = it.toInt() },
                        valueRange = 1f..24f,
                        steps = 22,
                        colors = SliderDefaults.colors(thumbColor = EmeraldPrimary, activeTrackColor = EmeraldPrimary)
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { showAddGoalDialog = false }) {
                            Text("Cancelar", color = TextSecondary)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val targetAmt = goalAmtText.toDoubleOrNull() ?: 0.0
                                if (goalTitle.isNotBlank() && targetAmt > 0) {
                                    viewModel.addManualGoal(goalTitle, targetAmt, 0.0, monthsOffset)
                                    showAddGoalDialog = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                        ) {
                            Text("Crear", color = Color.Black)
                        }
                    }
                }
            }
        }
    }

    // Edit Budget Limit Dialog
    if (showEditBudgetLimitDialog) {
        val currentLim = budgetLimit ?: 5000.0
        var limitText by remember { mutableStateOf(currentLim.toInt().toString()) }

        Dialog(onDismissRequest = { showEditBudgetLimitDialog = false }) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                border = BorderStroke(1.dp, DarkBorder)
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text("Configurar Límite Mensual", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = limitText,
                        onValueChange = { limitText = it },
                        label = { Text("Tope mensual ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { showEditBudgetLimitDialog = false }) {
                            Text("Cancelar", color = TextSecondary)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val lim = limitText.toDoubleOrNull() ?: currentLim
                                viewModel.updateBudgetLimit(lim)
                                showEditBudgetLimitDialog = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                        ) {
                            Text("Guardar", color = Color.Black)
                        }
                    }
                }
            }
        }
    }

    // Edit Reminder Dialog
    editingReminder?.let { reminder ->
        var remTitle by remember(reminder) { mutableStateOf(reminder.title) }
        var remAmountText by remember(reminder) { mutableStateOf(reminder.amount.toString()) }
        var remDueDate by remember(reminder) { mutableStateOf(reminder.dueDate) }
        var remIsRecurring by remember(reminder) { mutableStateOf(reminder.isRecurring) }
        var remRecurrenceType by remember(reminder) { mutableStateOf(reminder.recurrenceType) }
        var remRecurrenceDay by remember(reminder) { mutableStateOf(reminder.recurrenceDay) }

        val calendarSelected = remember(reminder) { Calendar.getInstance().apply { timeInMillis = reminder.dueDate } }
        var selectedDateText by remember(reminder) { mutableStateOf(dateFormat.format(calendarSelected.time)) }

        val datePickerDialog = android.app.DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                calendarSelected.set(year, month, dayOfMonth)
                remDueDate = calendarSelected.timeInMillis
                selectedDateText = dateFormat.format(calendarSelected.time)
            },
            calendarSelected.get(Calendar.YEAR),
            calendarSelected.get(Calendar.MONTH),
            calendarSelected.get(Calendar.DAY_OF_MONTH)
        )

        Dialog(onDismissRequest = { editingReminder = null }) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                border = BorderStroke(1.dp, DarkBorder)
            ) {
                Column(
                    modifier = Modifier
                        .padding(24.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text("Editar Gasto/Pago", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = remTitle,
                        onValueChange = { remTitle = it },
                        label = { Text("Nombre del Pago") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = remAmountText,
                        onValueChange = { remAmountText = it },
                        label = { Text("Monto ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    if (!remIsRecurring) {
                        Text("Fecha de vencimiento:", fontSize = 12.sp, color = TextSecondary)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { datePickerDialog.show() }
                                .background(ItemSurface, RoundedCornerShape(12.dp))
                                .border(1.dp, DarkBorder, RoundedCornerShape(12.dp))
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(selectedDateText, fontSize = 14.sp, color = TextPrimary)
                            Icon(Icons.Filled.DateRange, contentDescription = "Elegir Fecha", tint = PurpleAi)
                        }
                    } else {
                        // Slider for month date recurrence
                        Text("Configuración de Recurrencia", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                        Spacer(modifier = Modifier.height(6.dp))

                        // Recurrence Tabs
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ItemSurface, RoundedCornerShape(12.dp))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(
                                        color = if (remRecurrenceType == "MONTHLY") DarkSurface else Color.Transparent,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { remRecurrenceType = "MONTHLY" }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Por Fecha del Mes", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (remRecurrenceType == "MONTHLY") TextPrimary else TextSecondary)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(
                                        color = if (remRecurrenceType == "WEEKLY") DarkSurface else Color.Transparent,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { remRecurrenceType = "WEEKLY" }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Semanal (Día)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (remRecurrenceType == "WEEKLY") TextPrimary else TextSecondary)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        if (remRecurrenceType == "MONTHLY") {
                            Text("Día del mes programado: Cada $remRecurrenceDay del mes", fontSize = 12.sp, color = TextPrimary)
                            Slider(
                                value = remRecurrenceDay.toFloat().coerceIn(1f, 31f),
                                onValueChange = { remRecurrenceDay = it.toInt() },
                                valueRange = 1f..31f,
                                steps = 29,
                                colors = SliderDefaults.colors(thumbColor = EmeraldPrimary, activeTrackColor = EmeraldPrimary)
                            )
                        } else {
                            Text("Día de la semana asignado:", fontSize = 12.sp, color = TextSecondary)
                            Spacer(modifier = Modifier.height(6.dp))

                            val days = listOf(
                                Pair("Lun", Calendar.MONDAY),
                                Pair("Mar", Calendar.TUESDAY),
                                Pair("Mié", Calendar.WEDNESDAY),
                                Pair("Jue", Calendar.THURSDAY),
                                Pair("Vie", Calendar.FRIDAY),
                                Pair("Sáb", Calendar.SATURDAY),
                                Pair("Dom", Calendar.SUNDAY)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                days.forEach { (name, calVal) ->
                                    val isSelected = remRecurrenceDay == calVal
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .background(
                                                color = if (isSelected) EmeraldPrimary else ItemSurface,
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                            .border(
                                                1.dp,
                                                if (isSelected) PurpleAi else DarkBorder,
                                                RoundedCornerShape(8.dp)
                                            )
                                            .clickable { remRecurrenceDay = calVal }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            name,
                                            color = if (isSelected) Color.Black else TextPrimary,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { editingReminder = null }) {
                            Text("Cancelar", color = TextSecondary)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val amtValue = remAmountText.toDoubleOrNull() ?: 0.0
                                if (remTitle.isNotBlank() && amtValue > 0) {
                                    val updated = reminder.copy(
                                        title = remTitle,
                                        amount = amtValue,
                                        dueDate = remDueDate,
                                        isRecurring = remIsRecurring,
                                        recurrenceType = remRecurrenceType,
                                        recurrenceDay = remRecurrenceDay
                                    )
                                    viewModel.updateReminder(updated)
                                    editingReminder = null
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                        ) {
                            Text("Guardar", color = Color.Black)
                        }
                    }
                }
            }
        }
    }

    // Edit Savings Goal Dialog
    editingGoal?.let { goal ->
        var goalTitle by remember(goal) { mutableStateOf(goal.title) }
        var goalTargetAmtText by remember(goal) { mutableStateOf(goal.targetAmount.toString()) }
        var goalCurrentAmtText by remember(goal) { mutableStateOf(goal.currentAmount.toString()) }
        var monthsOffset by remember(goal) { mutableStateOf(6) }

        Dialog(onDismissRequest = { editingGoal = null }) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                border = BorderStroke(1.dp, DarkBorder)
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text("Editar Meta de Ahorro", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = goalTitle,
                        onValueChange = { goalTitle = it },
                        label = { Text("¿Para qué estás ahorrando?") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = goalTargetAmtText,
                        onValueChange = { goalTargetAmtText = it },
                        label = { Text("Monto Objetivo ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = goalCurrentAmtText,
                        onValueChange = { goalCurrentAmtText = it },
                        label = { Text("Ahorro Acumulado Actual ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text("Reajustar Plazo: $monthsOffset meses", fontSize = 12.sp, color = TextSecondary)
                    Slider(
                        value = monthsOffset.toFloat(),
                        onValueChange = { monthsOffset = it.toInt() },
                        valueRange = 1f..24f,
                        steps = 22,
                        colors = SliderDefaults.colors(thumbColor = EmeraldPrimary, activeTrackColor = EmeraldPrimary)
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { editingGoal = null }) {
                            Text("Cancelar", color = TextSecondary)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val targetAmt = goalTargetAmtText.toDoubleOrNull() ?: 0.0
                                val curAmt = goalCurrentAmtText.toDoubleOrNull() ?: 0.0
                                if (goalTitle.isNotBlank() && targetAmt > 0) {
                                    val calendarFuture = Calendar.getInstance().apply {
                                        add(Calendar.MONTH, monthsOffset)
                                    }
                                    val updated = goal.copy(
                                        title = goalTitle,
                                        targetAmount = targetAmt,
                                        currentAmount = curAmt,
                                        deadline = calendarFuture.timeInMillis
                                    )
                                    viewModel.updateGoal(updated)
                                    editingGoal = null
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                        ) {
                            Text("Guardar", color = Color.Black)
                        }
                    }
                }
            }
        }
    }
}
