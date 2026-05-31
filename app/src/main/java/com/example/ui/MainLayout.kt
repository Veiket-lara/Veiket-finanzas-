package com.example.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.example.ui.theme.*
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
    val isAiLoading by viewModel.isAiLoading.collectAsState()
    val predictiveAnalysis by viewModel.predictiveAnalysis.collectAsState()
    val isAnalyzing by viewModel.isAnalyzing.collectAsState()
    val notificationLogs by viewModel.notificationLogs.collectAsState()

    // Screen navigation state (Local tab switching)
    var activeTab by remember { mutableStateOf("home") }

    // Dialogs Visibility
    var showManualTransactionDialog by remember { mutableStateOf(false) }
    var showManualReminderDialog by remember { mutableStateOf(false) }
    var showManualGoalDialog by remember { mutableStateOf(false) }
    var showBudgetLimitDialog by remember { mutableStateOf(false) }
    var activeReminderWithIssue by remember { mutableStateOf<PaymentReminder?>(null) }
    var showAiAssistantDialog by remember { mutableStateOf(false) }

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
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAiAssistantDialog = true },
                containerColor = PurpleAi,
                contentColor = Color.White,
                shape = CircleShape,
                modifier = Modifier
                    .offset(y = (-8).dp)
                    .testTag("ai_voice_assistant_fab")
            ) {
                Icon(Icons.Filled.Mic, contentDescription = "Asistente de Voz", modifier = Modifier.size(30.dp))
            }
        },
        floatingActionButtonPosition = FabPosition.End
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
                }
            }

            // GLOBAL DIALOGS & OVERLAYS

            // 1. Voice AI Console Dialog
            if (showAiAssistantDialog) {
                AiAssistantDialog(
                    onDismiss = { showAiAssistantDialog = false },
                    onSendCommand = { viewModel.processVoiceCommand(it) },
                    aiResponse = aiResponse,
                    isAiLoading = isAiLoading,
                    onClearResponse = { viewModel.clearAiResponse() }
                )
            }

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
                            color = PurpleAiLight
                        )
                        Icon(Icons.Filled.NotificationsActive, contentDescription = "Push logs", tint = PurpleAiLight, modifier = Modifier.size(14.dp))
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
            TransactionRow(tx = tx, currencyFormat = currencyFormat, onDelete = { onDeleteTx(tx) })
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
                                    Text(
                                        text = reminder.title,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
                                    )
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
                                        color = PurpleAiLight,
                                        modifier = Modifier.padding(8.dp)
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
                                Text(goal.title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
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
                            fontWeight = FontWeight.Medium,
                            color = EmeraldLight,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.End
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // AI NOTES & BUDGET AUTOMATION LOGS (Bitacora de la IA)
        Text("Bitácora & Notas Automáticas de la IA", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PurpleAiLight)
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
                                Icon(Icons.Filled.SmartButton, contentDescription = "AI", tint = PurpleAiLight, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Ajuste de Inteligencia Artificial", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PurpleAiLight)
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
                    Text(reminder.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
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
            Row(verticalAlignment = Alignment.CenterVertically) {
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
                    Text(tx.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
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

// A. AI Voice Assistant Dialog Console
@OptIn(ExperimentalAnimationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AiAssistantDialog(
    onDismiss: () -> Unit,
    onSendCommand: (String) -> Unit,
    aiResponse: String?,
    isAiLoading: Boolean,
    onClearResponse: () -> Unit
) {
    var queryText by remember { mutableStateOf("") }
    val keyboardController = LocalSoftwareKeyboardController.current

    // Microphones Recording Simulation
    var isRecordingSimulated by remember { mutableStateOf(false) }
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

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
                .testTag("ai_assistant_dialog_card"),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            border = BorderStroke(1.dp, Brush.radialGradient(listOf(PurpleAi.copy(alpha = 0.5f), DarkBorder)))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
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
                                .size(30.dp)
                                .background(PurpleAi.copy(alpha = 0.15f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = "AI", tint = PurpleAiLight, modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Asistente de Voz IA", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Cerrar", tint = TextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Microphone pulsating element
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .padding(10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isRecordingSimulated) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .drawBehind {
                                    drawCircle(
                                        color = PurpleAi.copy(alpha = 0.2f),
                                        radius = size.minDimension / 2 * pulseScale
                                    )
                                }
                        )
                    }

                    IconButton(
                        onClick = {
                            isRecordingSimulated = !isRecordingSimulated
                            if (isRecordingSimulated) {
                                // Provide simple transcription simulation
                                val presets = listOf(
                                    "Agrega un gasto de comida de 120 pesos",
                                    "Registrar sueldo de 10000",
                                    "Establecer mi presupuesto mensual en 5500",
                                    "Agregar meta comprar lavadora por 8500",
                                    "Crear pago fijo mensual de internet por 389 pesos"
                                )
                                queryText = presets.random()
                            }
                        },
                        modifier = Modifier
                            .size(76.dp)
                            .background(
                                brush = if (isRecordingSimulated) {
                                    Brush.linearGradient(listOf(CrimsonExpense, PurpleAi))
                                } else {
                                    Brush.linearGradient(listOf(PurpleAi, PurpleAiLight))
                                },
                                shape = CircleShape
                            )
                            .testTag("ai_mic_recording_button")
                    ) {
                        Icon(
                            imageVector = if (isRecordingSimulated) Icons.Filled.Stop else Icons.Filled.Mic,
                            contentDescription = "Pulsar Micrófono",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }

                Text(
                    text = if (isRecordingSimulated) "Escuchando... Di un comando o edita abajo" else "Pulsa el micrófono para hablar con la IA",
                    fontSize = 12.sp,
                    color = if (isRecordingSimulated) PurpleAiLight else TextSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Custom Voice transcription edit bar
                OutlinedTextField(
                    value = queryText,
                    onValueChange = { queryText = it },
                    placeholder = { Text("O escribe tu comando en español...", fontSize = 13.sp, color = TextSecondary) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_manual_input_text_field"),
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = {
                        if (queryText.isNotBlank()) {
                            keyboardController?.hide()
                            onSendCommand(queryText)
                            isRecordingSimulated = false
                        }
                    }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PurpleAi,
                        unfocusedBorderColor = DarkBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            if (queryText.isNotBlank()) {
                                keyboardController?.hide()
                                onSendCommand(queryText)
                                isRecordingSimulated = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PurpleAi),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("ai_submit_command_button")
                    ) {
                        Text("Enviar Comando", color = Color.White)
                    }

                    Button(
                        onClick = {
                            queryText = ""
                            onClearResponse()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DarkBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(0.5f)
                            .height(44.dp)
                    ) {
                        Text("Limpiar", color = TextPrimary)
                    }
                }

                // AI Response screen (speech feedback)
                if (isAiLoading || aiResponse != null) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = DarkBackground),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(0.5.dp, DarkBorder)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Respuesta de la IA:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PurpleAiLight)
                            Spacer(modifier = Modifier.height(6.dp))
                            if (isAiLoading) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = PurpleAiLight)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("La IA está procesando y organizando tus finanzas...", fontSize = 12.sp, color = TextSecondary)
                                }
                            } else {
                                Text(aiResponse ?: "", fontSize = 13.sp, color = TextPrimary)
                            }
                        }
                    }
                }

                // Presets quick helpers labels
                Spacer(modifier = Modifier.height(14.dp))
                Text("Comandos de Ejemplo (Toca para probar):", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
                Spacer(modifier = Modifier.height(6.dp))

                val examples = listOf(
                    "Gasto de súper 450",
                    "Ingreso extra de 600",
                    "Ahorrar 5000 para Vacaciones",
                    "Presupuesto mensual 10000"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    examples.take(2).forEach { ex ->
                        Card(
                            onClick = { queryText = ex },
                            colors = CardDefaults.cardColors(containerColor = DarkBorder),
                            shape = CircleShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                ex,
                                fontSize = 10.sp,
                                modifier = Modifier
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                    .fillMaxWidth(),
                                color = TextPrimary,
                                textAlign = TextAlign.Center,
                                overflow = TextOverflow.Ellipsis,
                                maxLines = 1
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    examples.drop(2).forEach { ex ->
                        Card(
                            onClick = { queryText = ex },
                            colors = CardDefaults.cardColors(containerColor = DarkBorder),
                            shape = CircleShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                ex,
                                fontSize = 10.sp,
                                modifier = Modifier
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                    .fillMaxWidth(),
                                color = TextPrimary,
                                textAlign = TextAlign.Center,
                                overflow = TextOverflow.Ellipsis,
                                maxLines = 1
                            )
                        }
                    }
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
                        Icon(Icons.Filled.AutoAwesome, contentDescription = "Predictive", tint = PurpleAiLight)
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
                                    color = PurpleAiLight,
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
                        Text("Guardar", color = Color.Black)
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
