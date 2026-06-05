package com.example.api

import android.content.Context
import android.util.Log
import com.example.data.FinanceRepository
import com.example.data.Transaction
import kotlinx.coroutines.runBlocking
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

object LanServerManager {
    private const val TAG = "LanServerManager"
    private var serverSocket: ServerSocket? = null
    private var clientExecutor: ExecutorService? = null
    private var activePort = 8080
    private var isRunning = false
    private var repository: FinanceRepository? = null
    private var listenerThread: Thread? = null

    fun isServerRunning(): Boolean = isRunning

    fun getActivePort(): Int = activePort

    fun getServerUrl(): String? {
        val ip = getLocalIpAddress() ?: return null
        return "http://$ip:$activePort"
    }

    @Synchronized
    fun startServer(context: Context, financeRepository: FinanceRepository, onStarted: (String) -> Unit, onError: (String) -> Unit) {
        if (isRunning) {
            val url = getServerUrl()
            if (url != null) {
                onStarted(url)
                return
            }
        }

        repository = financeRepository
        val startPorts = listOf(8080, 8081, 8082, 8085, 9000)
        var bindSuccess = false

        for (port in startPorts) {
            try {
                serverSocket = ServerSocket(port)
                activePort = port
                bindSuccess = true
                break
            } catch (e: Exception) {
                Log.e(TAG, "Failed binding port $port, trying next...", e)
            }
        }

        if (!bindSuccess || serverSocket == null) {
            onError("No se pudo iniciar el servidor (puertos ocupados)")
            return
        }

        try {
            clientExecutor = Executors.newFixedThreadPool(4)
            isRunning = true

            val serverSock = serverSocket!!
            listenerThread = Thread {
                while (isRunning) {
                    try {
                        val client = serverSock.accept()
                        clientExecutor?.execute {
                            handleClient(client)
                        }
                    } catch (e: Exception) {
                        // socket closed probably
                        break
                    }
                }
            }.apply {
                name = "LANServerListener"
                isDaemon = true
                start()
            }

            val url = getServerUrl() ?: "http://localhost:$activePort"
            Log.d(TAG, "Server started successfully on $url")
            onStarted(url)
        } catch (e: Exception) {
            Log.e(TAG, "Error during server setup", e)
            onError(e.localizedMessage ?: "Error desconocido")
        }
    }

    @Synchronized
    fun stopServer() {
        isRunning = false
        try {
            serverSocket?.close()
            serverSocket = null
        } catch (e: Exception) {
            Log.e(TAG, "Error closing server socket", e)
        }

        try {
            clientExecutor?.shutdownNow()
            clientExecutor = null
        } catch (e: Exception) {
            Log.e(TAG, "Error shutting down executor", e)
        }

        try {
            listenerThread?.interrupt()
            listenerThread = null
        } catch (e: Exception) {}

        Log.d(TAG, "Server stopped successfully")
    }

    fun getLocalIpAddress(): String? {
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val networkInterface = interfaces.nextElement()
                val addresses = networkInterface.inetAddresses
                while (addresses.hasMoreElements()) {
                    val address = addresses.nextElement()
                    if (!address.isLoopbackAddress && address is Inet4Address) {
                        val host = address.hostAddress
                        if (host != null && !host.startsWith("127.")) {
                            return host
                        }
                    }
                }
            }
        } catch (ex: Exception) {
            Log.e(TAG, "Error getting IP addresses", ex)
        }
        return null
    }

    private fun handleClient(socket: Socket) {
        var outputStream: OutputStream? = null
        var reader: BufferedReader? = null
        try {
            socket.soTimeout = 10000 // 10 seconds timeout for safety
            val inputStream = socket.getInputStream()
            outputStream = socket.getOutputStream()
            reader = BufferedReader(InputStreamReader(inputStream, "UTF-8"))

            val firstLine = reader.readLine() ?: return
            val tokens = firstLine.split(" ")
            if (tokens.size < 2) return

            val method = tokens[0]
            val fullPath = tokens[1]

            // Read headers to find Content-Length
            var contentLength = 0
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                if (line.isNullOrBlank()) break
                val lower = line!!.lowercase()
                if (lower.startsWith("content-length:")) {
                    contentLength = lower.substring(15).trim().toIntOrNull() ?: 0
                }
            }

            // Read request body if Content-Length specified
            val bodyBuilder = java.lang.StringBuilder()
            if (contentLength > 0) {
                val buffer = CharArray(1024)
                var bytesRead = 0
                while (bytesRead < contentLength) {
                    val remaining = contentLength - bytesRead
                    val toRead = if (remaining > buffer.size) buffer.size else remaining
                    val read = reader.read(buffer, 0, toRead)
                    if (read == -1) break
                    bodyBuilder.append(buffer, 0, read)
                    bytesRead += read
                }
            }
            val body = bodyBuilder.toString()

            // Route execution
            if (method == "OPTIONS") {
                val header = "HTTP/1.1 204 No Content\r\n" +
                        "Access-Control-Allow-Origin: *\r\n" +
                        "Access-Control-Allow-Headers: Content-Type\r\n" +
                        "Access-Control-Allow-Methods: GET, POST, OPTIONS\r\n" +
                        "Connection: close\r\n\r\n"
                outputStream.write(header.toByteArray(Charsets.UTF_8))
                outputStream.flush()
                return
            }

            val pathParts = fullPath.split("?", limit = 2)
            val path = pathParts[0]
            val query = if (pathParts.size > 1) pathParts[1] else null

            dispatch(method, path, query, body, outputStream)
        } catch (e: Exception) {
            Log.e(TAG, "Error handling LAN server client connection", e)
        } finally {
            try {
                reader?.close()
            } catch (e: Exception) {}
            try {
                outputStream?.close()
            } catch (e: Exception) {}
            try {
                socket.close()
            } catch (e: Exception) {}
        }
    }

    private fun dispatch(method: String, path: String, query: String?, body: String, out: OutputStream) {
        val repo = repository
        if (repo == null) {
            sendResponse(out, 500, "Internal Server Error", "application/json", """{"error": "Repository not initialized"}""")
            return
        }

        when {
            path == "/" && method == "GET" -> {
                sendResponse(out, 200, "OK", "text/html; charset=utf-8", getHtmlContent())
            }
            path == "/api/summary" && method == "GET" -> {
                try {
                    runBlocking {
                        val txs = repo.getAllTransactions()
                        val limit = repo.getBudgetLimitValue()

                        val totalIncome = txs.filter { it.type == "INCOME" }.sumOf { it.amount }
                        val totalExpense = txs.filter { it.type == "EXPENSE" }.sumOf { it.amount }
                        val balance = totalIncome - totalExpense

                        val calendar = java.util.Calendar.getInstance()
                        val currentMonth = calendar.get(java.util.Calendar.MONTH)
                        val currentYear = calendar.get(java.util.Calendar.YEAR)

                        val currentMonthExpense = txs.filter {
                            it.type == "EXPENSE" && {
                                val txCal = java.util.Calendar.getInstance().apply { timeInMillis = it.date }
                                txCal.get(java.util.Calendar.MONTH) == currentMonth && txCal.get(java.util.Calendar.YEAR) == currentYear
                            }()
                        }.sumOf { it.amount }

                        val resJson = """{
                            "totalIncome": $totalIncome,
                            "totalExpense": $totalExpense,
                            "balance": $balance,
                            "budgetLimit": $limit,
                            "currentMonthExpense": $currentMonthExpense
                        }""".trimIndent()

                        sendResponse(out, 200, "OK", "application/json; charset=utf-8", resJson)
                    }
                } catch (e: Exception) {
                    sendResponse(out, 500, "Internal Server Error", "application/json", """{"error": "${escapeJson(e.localizedMessage ?: "Unknown error")}"}""")
                }
            }
            path == "/api/transactions" && method == "GET" -> {
                try {
                    runBlocking {
                        val txs = repo.getAllTransactions().sortedByDescending { it.date }
                        val jsonList = txs.joinToString(",") { transactionToJson(it) }
                        sendResponse(out, 200, "OK", "application/json; charset=utf-8", "[$jsonList]")
                    }
                } catch (e: Exception) {
                    sendResponse(out, 500, "Internal Server Error", "application/json", """{"error": "${escapeJson(e.localizedMessage ?: "Unknown error")}"}""")
                }
            }
            path == "/api/add_transaction" && method == "POST" -> {
                try {
                    val params = parseQueryParams(body)
                    val title = params["title"]
                    val amountStr = params["amount"]
                    val type = params["type"] ?: "EXPENSE"
                    val category = params["category"] ?: "Otros"

                    if (title.isNullOrBlank() || amountStr.isNullOrBlank()) {
                        sendResponse(out, 400, "Bad Request", "application/json", """{"error": "Title and amount parameters are required"}""")
                        return
                    }

                    val amount = amountStr.toDoubleOrNull()
                    if (amount == null || amount <= 0.0) {
                        sendResponse(out, 400, "Bad Request", "application/json", """{"error": "Amount must be a positive number"}""")
                        return
                    }

                    runBlocking {
                        val newTx = Transaction(
                            title = title,
                            amount = amount,
                            type = type,
                            category = category,
                            date = System.currentTimeMillis()
                        )
                        repo.insertTransaction(newTx)
                        sendResponse(out, 200, "OK", "application/json", """{"success": true, "message": "Transaction recorded successfully"}""")
                    }
                } catch (e: Exception) {
                    sendResponse(out, 500, "Internal Server Error", "application/json", """{"error": "${escapeJson(e.localizedMessage ?: "Unknown error")}"}""")
                }
            }
            path == "/api/delete_transaction" && method == "POST" -> {
                try {
                    val params = parseQueryParams(body)
                    val idStr = params["id"]

                    if (idStr.isNullOrBlank()) {
                        sendResponse(out, 400, "Bad Request", "application/json", """{"error": "No ID specified"}""")
                        return
                    }

                    val id = idStr.toIntOrNull()
                    if (id == null) {
                        sendResponse(out, 400, "Bad Request", "application/json", """{"error": "Invalid ID format"}""")
                        return
                    }

                    runBlocking {
                        repo.deleteTransactionById(id)
                        sendResponse(out, 200, "OK", "application/json", """{"success": true, "message": "Transaction deleted successfully"}""")
                    }
                } catch (e: Exception) {
                    sendResponse(out, 500, "Internal Server Error", "application/json", """{"error": "${escapeJson(e.localizedMessage ?: "Unknown error")}"}""")
                }
            }
            else -> {
                sendResponse(out, 404, "Not Found", "text/plain", "Not Found")
            }
        }
    }

    private fun sendResponse(out: OutputStream, status: Int, statusMsg: String, contentType: String, content: String) {
        try {
            val bytes = content.toByteArray(Charsets.UTF_8)
            val header = "HTTP/1.1 $status $statusMsg\r\n" +
                    "Content-Type: $contentType\r\n" +
                    "Content-Length: ${bytes.size}\r\n" +
                    "Access-Control-Allow-Origin: *\r\n" +
                    "Access-Control-Allow-Headers: Content-Type\r\n" +
                    "Access-Control-Allow-Methods: GET, POST, OPTIONS\r\n" +
                    "Connection: close\r\n\r\n"
            out.write(header.toByteArray(Charsets.UTF_8))
            out.write(bytes)
            out.flush()
        } catch (e: Exception) {
            Log.e(TAG, "Error writing output response", e)
        }
    }

    private fun escapeJson(str: String): String {
        return str.replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
    }

    private fun transactionToJson(tx: Transaction): String {
        return """{
            "id": ${tx.id},
            "title": "${escapeJson(tx.title)}",
            "amount": ${tx.amount},
            "type": "${tx.type}",
            "category": "${escapeJson(tx.category)}",
            "date": ${tx.date}
        }""".trimIndent()
    }

    private fun parseQueryParams(query: String?): Map<String, String> {
        if (query.isNullOrBlank()) return emptyMap()
        val map = HashMap<String, String>()
        val pairs = query.split("&")
        for (pair in pairs) {
            val idx = pair.indexOf("=")
            try {
                if (idx > 0) {
                    val key = URLDecoder.decode(pair.substring(0, idx), "UTF-8")
                    val value = URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                    map[key] = value
                } else if (idx == -1 && pair.isNotEmpty()) {
                    map[URLDecoder.decode(pair, "UTF-8")] = ""
                }
            } catch (e: Exception) {
                // ignore invalid param encoding
            }
        }
        return map
    }

    private fun getHtmlContent(): String {
        return """
            <!DOCTYPE html>
            <html lang="es">
            <head>
                <meta charset="UTF-8">
                <meta name="viewport" content="width=device-width, initial-scale=1.0">
                <title>Asistente Financiero - Consola LAN 💻</title>
                <script src="https://cdn.tailwindcss.com"></script>
                <link href="https://fonts.googleapis.com/css2?family=Plus+Jakarta+Sans:wght@300;400;500;600;700;800&display=swap" rel="stylesheet">
                <style>
                    body {
                        font-family: 'Plus Jakarta Sans', sans-serif;
                        background-color: #0b0c10;
                        color: #c5c6c7;
                    }
                </style>
            </head>
            <body class="p-4 md:p-8">
                <!-- Nav Bar -->
                <nav class="max-w-6xl mx-auto flex items-center justify-between border-b border-gray-800 pb-4 mb-8">
                    <div class="flex items-center gap-3">
                        <div class="w-10 h-10 bg-purple-600 rounded-full flex items-center justify-center shadow-[0_0_15px_rgba(147,51,234,0.4)]">
                            <span class="text-white text-lg font-bold">💎</span>
                        </div>
                        <div>
                            <h1 class="text-xl font-extrabold text-transparent bg-clip-text bg-gradient-to-r from-purple-400 to-indigo-300">Asistente Financiero</h1>
                            <p class="text-xs text-gray-500">Consola LAN en Vivo</p>
                        </div>
                    </div>
                    <div class="flex items-center gap-2 bg-emerald-950/40 text-emerald-400 border border-emerald-800/60 px-3 py-1.5 rounded-full text-xs font-semibold">
                        <span class="w-2.5 h-2.5 rounded-full bg-emerald-500 animate-pulse"></span>
                        Conexión LAN Activa
                    </div>
                </nav>

                <div class="max-w-6xl mx-auto">
                    <!-- Summary Cards Panel -->
                    <div class="grid grid-cols-1 md:grid-cols-4 gap-4 mb-8">
                        <!-- Card: Balance -->
                        <div class="bg-gray-900 border border-gray-800 rounded-2xl p-5 flex flex-col justify-between shadow-md">
                            <div class="text-sm font-semibold text-gray-400">Balance Disponible</div>
                            <div class="text-2xl font-extrabold text-white mt-1" id="balance_lbl">$0.00</div>
                            <div class="text-xs text-gray-500 mt-2">Diferencia neta total</div>
                        </div>
                        <!-- Card: Income -->
                        <div class="bg-gray-900 border border-gray-800 rounded-2xl p-5 flex flex-col justify-between shadow-md">
                            <div class="text-sm font-semibold text-emerald-400">Ingresos Totales</div>
                            <div class="text-2xl font-extrabold text-emerald-400 mt-1" id="income_lbl">$0.00</div>
                            <div class="text-xs text-gray-500 mt-2">Dinero ingresado</div>
                        </div>
                        <!-- Card: Expense -->
                        <div class="bg-gray-900 border border-gray-800 rounded-2xl p-5 flex flex-col justify-between shadow-md">
                            <div class="text-sm font-semibold text-rose-400">Gastos Totales</div>
                            <div class="text-2xl font-extrabold text-rose-400 mt-1" id="expense_lbl">$0.00</div>
                            <div class="text-xs text-gray-500 mt-2">Dinero egresado</div>
                        </div>
                        <!-- Card: Budget -->
                        <div class="bg-gray-900 border border-gray-800 rounded-2xl p-5 shadow-md flex flex-col justify-between">
                            <div class="flex justify-between items-center text-xs">
                                <span class="font-semibold text-purple-400">Mensual: <span id="budget_limit_lbl">$0.00</span></span>
                                <span class="text-gray-400 font-bold" id="budget_pct_lbl">0%</span>
                            </div>
                            <div class="text-lg font-bold text-white mt-1 truncate" id="bugdet_state_lbl">Cumpliendo Presupuesto</div>
                            <div class="w-full bg-gray-800 rounded-full h-2 mt-2">
                                <div class="bg-purple-600 h-2 rounded-full transition-all duration-500" id="budget_progress_bar" style="width: 0%"></div>
                            </div>
                        </div>
                    </div>

                    <!-- Split Screens Grid -->
                    <div class="grid grid-cols-1 lg:grid-cols-3 gap-8">
                        <!-- Left: Create Transaction Form -->
                        <div class="bg-gray-900 border border-gray-800 rounded-3xl p-6 shadow-xl h-fit">
                            <h2 class="text-lg font-extrabold text-white mb-6 flex items-center gap-2">
                                <span class="p-1.5 bg-gradient-to-r from-purple-500 to-indigo-500 rounded-lg text-sm">✍️</span> 
                                Registrar Transacción
                            </h2>
                            
                            <form id="transaction_form" class="space-y-4">
                                <div>
                                    <label class="block text-xs font-semibold text-gray-400 uppercase tracking-widest mb-1.5">Título / Concepto</label>
                                    <input type="text" id="title" required placeholder="Ej. Pago de Internet" class="w-full bg-gray-950 border border-gray-800 focus:border-purple-500 focus:ring-1 focus:ring-purple-500 rounded-xl px-4 py-2.5 outline-none text-white text-sm transition-all">
                                </div>
                                <div class="grid grid-cols-2 gap-4">
                                    <div>
                                        <label class="block text-xs font-semibold text-gray-400 uppercase tracking-widest mb-1.5">Tipo</label>
                                        <select id="type" class="w-full bg-gray-950 border border-gray-800 focus:border-purple-500 rounded-xl px-3 py-2.5 outline-none text-white text-sm transition-all">
                                            <option value="EXPENSE">Gasto 🚨</option>
                                            <option value="INCOME">Ingreso 💼</option>
                                        </select>
                                    </div>
                                    <div>
                                        <label class="block text-xs font-semibold text-gray-400 uppercase tracking-widest mb-1.5">Cantidad ($)</label>
                                        <input type="number" step="0.01" min="0.05" id="amount" required placeholder="0.00" class="w-full bg-gray-950 border border-gray-800 focus:border-purple-500 focus:ring-1 focus:ring-purple-500 rounded-xl px-4 py-2.5 outline-none text-white text-sm transition-all font-mono">
                                    </div>
                                </div>
                                <div>
                                    <label class="block text-xs font-semibold text-gray-400 uppercase tracking-widest mb-1.5">Categoría</label>
                                    <select id="category" class="w-full bg-gray-950 border border-gray-800 focus:border-purple-500 rounded-xl px-3 py-2.5 outline-none text-white text-sm transition-all mb-4">
                                        <option value="Comida">Comida 🍔</option>
                                        <option value="Servicios">Servicios 💡</option>
                                        <option value="Transporte">Transporte 🚗</option>
                                        <option value="Entretenimiento">Entretenimiento 🍿</option>
                                        <option value="Sueldo">Sueldo / Nómina 💼</option>
                                        <option value="Freelance">Trabajo Freelance 💻</option>
                                        <option value="Otros">Otros / Diversos 📌</option>
                                    </select>
                                </div>

                                <button type="submit" class="w-full bg-gradient-to-r from-purple-600 to-indigo-600 hover:from-purple-700 hover:to-indigo-700 font-bold text-white py-3 px-4 rounded-xl shadow-lg shadow-purple-900/40 transition-all flex items-center justify-center gap-2">
                                    Añadir Transacción
                                </button>
                            </form>
                        </div>

                        <!-- Right: Recent Transactions List -->
                        <div class="bg-gray-900 border border-gray-800 rounded-3xl p-6 shadow-xl lg:col-span-2">
                            <div class="flex justify-between items-center mb-6">
                                <h2 class="text-lg font-extrabold text-white flex items-center gap-2">
                                    <span class="p-1.5 bg-gradient-to-r from-teal-500 to-emerald-500 rounded-lg text-sm">📊</span> 
                                    Historial de Transacciones
                                </h2>
                                <button onclick="loadDashboardData()" class="p-2 border border-gray-800 hover:border-purple-500 hover:text-white rounded-lg text-xs transition-all">
                                    🔄 Actualizar
                                </button>
                            </div>

                            <div class="overflow-x-auto">
                                <table class="w-full text-left border-collapse">
                                    <thead>
                                        <tr class="border-b border-gray-800 text-xs font-semibold uppercase tracking-widest text-gray-400">
                                            <th class="py-3 px-3">Título</th>
                                            <th class="py-3 px-3">Categoría</th>
                                            <th class="py-3 px-3 text-right">Cantidad</th>
                                            <th class="py-3 px-3 text-center">Acciones</th>
                                        </tr>
                                    </thead>
                                    <tbody id="transactions_tbody">
                                        <!-- To be populated via JS -->
                                    </tbody>
                                </table>
                            </div>
                        </div>
                    </div>
                </div>

                <footer class="max-w-6xl mx-auto mt-16 text-center text-xs text-gray-600 border-t border-gray-900 pt-6">
                    Asistente Financiero Android App • Sincronización en tiempo real por LAN
                </footer>

                <script>
                    async function loadDashboardData() {
                        try {
                            // 1. Load Summary
                            const summaryRes = await fetch('/api/summary');
                            const summary = await summaryRes.json();
                            
                            document.getElementById('balance_lbl').textContent = '$' + summary.balance.toFixed(2);
                            document.getElementById('income_lbl').textContent = '$' + summary.totalIncome.toFixed(2);
                            document.getElementById('expense_lbl').textContent = '$' + summary.totalExpense.toFixed(2);
                            document.getElementById('budget_limit_lbl').textContent = '$' + summary.budgetLimit.toFixed(2);
                            
                            // Set Budget Percentage
                            let budgetPercent = 0;
                            if (summary.budgetLimit > 0) {
                                budgetPercent = (summary.currentMonthExpense / summary.budgetLimit) * 100;
                            }
                            document.getElementById('budget_pct_lbl').textContent = budgetPercent.toFixed(0) + '%';
                            document.getElementById('budget_progress_bar').style.width = Math.min(budgetPercent, 100) + '%';
                            
                            const stateLbl = document.getElementById('bugdet_state_lbl');
                            if (budgetPercent >= 100) {
                                stateLbl.textContent = '❌ Límite Excedido';
                                stateLbl.className = 'text-lg font-bold text-rose-500 mt-1 truncate';
                                document.getElementById('budget_progress_bar').className = 'bg-rose-500 h-2 rounded-full transition-all duration-500';
                            } else if (budgetPercent >= 80) {
                                stateLbl.textContent = '🚨 Alerta de Gastos 80%+';
                                stateLbl.className = 'text-lg font-bold text-amber-500 mt-1 truncate';
                                document.getElementById('budget_progress_bar').className = 'bg-amber-500 h-2 rounded-full transition-all duration-500';
                            } else {
                                stateLbl.textContent = '✅ Presupuesto Saludable';
                                stateLbl.className = 'text-lg font-bold text-emerald-400 mt-1 truncate';
                                document.getElementById('budget_progress_bar').className = 'bg-purple-600 h-2 rounded-full transition-all duration-500';
                            }

                            // 2. Load Transactions
                            const txsRes = await fetch('/api/transactions');
                            const transactions = await txsRes.json();
                            
                            const tbody = document.getElementById('transactions_tbody');
                            tbody.innerHTML = '';
                            
                            if (transactions.length === 0) {
                                tbody.innerHTML = `
                                    <tr>
                                        <td colspan="4" class="text-center text-gray-500 py-8 text-sm">Ninguna transacción guardada todavía. Registra una nueva a la izquierda.</td>
                                    </tr>
                                `;
                                return;
                            }

                            transactions.forEach(tx => {
                                const isIncome = tx.type === 'INCOME';
                                const amountClass = isIncome ? 'text-emerald-400 font-bold' : 'text-rose-400 font-bold';
                                const typeSymbol = isIncome ? '+' : '-';
                                
                                const tr = document.createElement('tr');
                                tr.className = 'border-b border-gray-800 text-sm hover:bg-gray-800/30 transition-all';
                                tr.innerHTML = '<td class="py-3.5 px-3 font-semibold text-white">' + tx.title + '</td>' +
                                    '<td class="py-3.5 px-3"><span class="bg-gray-800 text-gray-300 font-medium text-xs px-2.5 py-1 rounded-full">' + tx.category + '</span></td>' +
                                    '<td class="py-3.5 px-3 text-right font-mono ' + amountClass + '">' + typeSymbol + ' $' + tx.amount.toFixed(2) + '</td>' +
                                    '<td class="py-3.5 px-3 text-center">' +
                                        '<button onclick="deleteTransaction(' + tx.id + ')" class="text-rose-500 hover:text-rose-300 hover:bg-rose-950/40 px-3 py-1 rounded-lg text-xs font-semibold transition-all">' +
                                            'Eliminar' +
                                        '</button>' +
                                    '</td>';
                                tbody.appendChild(tr);
                            });
                        } catch (e) {
                            console.error('Error loading console data:', e);
                        }
                    }

                    // Form submit
                    document.getElementById('transaction_form').addEventListener('submit', async (e) => {
                        e.preventDefault();
                        
                        const title = document.getElementById('title').value;
                        const amount = parseFloat(document.getElementById('amount').value);
                        const type = document.getElementById('type').value;
                        const category = document.getElementById('category').value;
                        
                        try {
                            const response = await fetch('/api/add_transaction', {
                                method: 'POST',
                                headers: {
                                    'Content-Type': 'application/x-www-form-urlencoded'
                                },
                                body: new URLSearchParams({
                                    title: title,
                                    amount: amount,
                                    type: type,
                                    category: category
                                })
                            });
                            
                            if (response.ok) {
                                document.getElementById('title').value = '';
                                document.getElementById('amount').value = '';
                                loadDashboardData();
                            } else {
                                alert('Error al registrar transacción en la app');
                            }
                        } catch(err) {
                            alert('Error al contactar con la app en LAN');
                        }
                    });

                    // Delete action
                    async function deleteTransaction(id) {
                        if (!confirm('¿Seguro que deseas eliminar esta transacción?')) return;
                        
                        try {
                            const response = await fetch('/api/delete_transaction', {
                                method: 'POST',
                                headers: {
                                    'Content-Type': 'application/x-www-form-urlencoded'
                                },
                                body: new URLSearchParams({
                                    id: id
                                })
                            });
                            
                            if (response.ok) {
                                loadDashboardData();
                            } else {
                                alert('Error al eliminar transacción');
                            }
                        } catch (err) {
                            alert('Error al contactar con la app');
                        }
                    }

                    // Initial load
                    loadDashboardData();
                </script>
            </body>
            </html>
        """.trimIndent()
    }
}
