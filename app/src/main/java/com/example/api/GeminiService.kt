package com.example.api

import android.util.Log
import com.example.BuildConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface GeminiApi {
    @POST("v1beta/models/gemini-3.5-flash:generateContent")
    suspend fun generateContent(
        @Query("key") apiKey: String,
        @Body request: GenerateContentRequest
    ): GenerateContentResponse
}

object GeminiService {
    private const val TAG = "GeminiService"
    private const val BASE_URL = "https://generativelanguage.googleapis.com/"

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val api: GeminiApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(GeminiApi::class.java)
    }

    private fun getApiKey(): String {
        return BuildConfig.GEMINI_API_KEY
    }

    /**
     * Parses natural language command into structured database actions taking chat history context into account
     */
    suspend fun parseVoiceCommand(
        command: String,
        chatHistory: List<ChatMessage>,
        currentContextJson: String
    ): AiCommandResult = withContext(Dispatchers.IO) {
        val apiKey = getApiKey()
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext AiCommandResult(
                action = "CONVERSATIONAL",
                message = "La clave de la API de Gemini no está configurada. Por favor, añádela en la sección de Secretos."
            )
        }

        val historyStr = chatHistory.joinToString("\n") { msg ->
            val roleName = if (msg.sender == "user") "Usuario" else "Asistente IA"
            "- $roleName: ${msg.message}"
        }

        val systemPrompt = """
            Eres el Asistente Financiero de Inteligencia Artificial para la app 'Finanzas IA'. 
            Tu rol es procesar comandos en español para CRUD (crear, leer, actualizar, eliminar) sobre transacciones, metas de ahorro, presupuesto y recordatorios de pago.
            También conversas amigablemente con el usuario, diseñando planes financieros y realizando ajustes en su presupuesto en base a lo acordado.
            
            Además, debes responder con un formato JSON estructurado que coincida exactamente con la clase Kotlin 'AiCommandResult':
            {
              "action": "ADD_TRANSACTION" | "DELETE_TRANSACTION" | "ADD_REMINDER" | "DELETE_REMINDER" | "ADD_SAVINGS_GOAL" | "DELETE_SAVINGS_GOAL" | "SET_BUDGET_LIMIT" | "PAYMENT_ISSUE" | "CONVERSATIONAL",
              "transaction": { "title": "Nombre", "amount": 100.0, "type": "INCOME" o "EXPENSE", "category": "Categoría" } (o null),
              "reminder": { "title": "Nombre", "amount": 100.0, "dueDate": 1785542400000, "isRecurring": true o false } (o null),
              "savingsGoal": { "title": "Nombre", "targetAmount": 10000.0, "currentAmount": 0.0, "deadline": 1785542400000 } (o null),
              "budgetLimit": 5000.0 (o null),
              "targetId": 12 (id numérico si se solicita eliminar/editar, o null),
              "aiNote": "Nota que tomó el sistema" (o null),
              "message": "Mensaje en español amigable para mostrar al usuario respondiendo a su diálogo o confirmando la acción realizada."
            }
            
            Reglas de interpretación:
            - "gasto", "compré", "fui a comer", "pagué", "retiré" se interpretan como EXPENSE.
            - "ingreso", "recibí", "me pagaron", "sueldo", "gané", "depositaron" se interpretan como INCOME.
            - Categorías comunes: "Comida", "Transporte", "Servicios", "Entretenimiento", "Salud", "Educación", "Sueldo", "Otros".
            - Metas de ahorro: si dicen "ahorrar para un coche", "nueva meta coche" -> ADD_SAVINGS_GOAL.
            - Presupuesto mensual: "establecer presupuesto en 5000", "cambiar límite a 4000" o "súbelo a 7000" -> SET_BUDGET_LIMIT.
            - Si piden eliminar: "borra el gasto con id 4" o "eliminar meta de coche" -> DELETE_TRANSACTION o DELETE_SAVINGS_GOAL con el id correcto (identifícalo si es posible del contexto provisto, o devuelve el id o indica en el mensaje que se requiere especificar).
            - Si el comando es una conversación general sobre finanzas, planeación o consejos sin acción directa, usa "CONVERSATIONAL".
            
            Contexto actual de la base de datos (se provee para hacer búsquedas inteligentes o mapeos de títulos/ids):
            $currentContextJson
            
            Historial de conversación reciente (úsalo para mantener la coherencia de lo que se platica, responder a preguntas previas y realizar ajustes colaborativos):
            $historyStr
            
            Cualquier fecha o límite devuélvelo como timestamp de milisegundos. Usa la fecha de hoy para calcular plazos. El año actual es 2026.
            DEVUELVE ÚNICAMENTE EL OBJETO JSON VÁLIDO. NO rodees el JSON con bloques markdown como ```json o ```.
        """.trimIndent()

        val request = GenerateContentRequest(
            contents = listOf(
                Content(
                    parts = listOf(
                        Part(text = "Comando del usuario: \"$command\"")
                    )
                )
            ),
            systemInstruction = Content(parts = listOf(Part(text = systemPrompt))),
            generationConfig = GenerationConfig(
                temperature = 0.2f,
                responseMimeType = "application/json"
            )
        )

        try {
            val response = api.generateContent(apiKey, request)
            val jsonText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text ?: ""
            Log.d(TAG, "Raw Parser response: $jsonText")
            val cleanJson = sanitizeJson(jsonText)
            moshi.adapter(AiCommandResult::class.java).fromJson(cleanJson) ?: AiCommandResult(
                action = "CONVERSATIONAL",
                message = "No pude interpretar la respuesta del servidor."
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing command: ", e)
            AiCommandResult(
                action = "CONVERSATIONAL",
                message = "Error de comunicación con la IA: ${e.localizedMessage}"
            )
        }
    }

    /**
     * Predictive analysis of transaction histories
     */
    suspend fun getPredictiveAnalysis(dataSummary: String): String = withContext(Dispatchers.IO) {
        val apiKey = getApiKey()
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext "Por favor configura la clave de la API de Gemini para habilitar el análisis financiero predictivo."
        }

        val prompt = """
            Eres un Planificador Financiero Experto y analista predictivo de gastos.
            Analiza los siguientes datos de un usuario de la app 'Finanzas IA'. Los datos incluyen transacciones recientes, recordatorios de pago pendientes de esta semana y del mes, y metas de ahorro configuradas.
            
            Datos del usuario:
            $dataSummary
            
            Por favor, genera un análisis predictivo y estratégico que contenga:
            1. **Evaluación de Salud Financiera**: ¿El usuario gasta más de lo que ingresa? ¿Cómo está respecto a su presupuesto mensual?
            2. **Predicciones a Corto Plazo (Semanal / Mensual)**: Basado en los recordatorios de pago que vienen en la semana o el mes y sus gastos históricos, ¿cuál será su saldo final aproximado? ¿Se mantendrá dentro de su límite de presupuesto?
            3. **Recomendaciones Prácticas y Personalizadas**: Pasos específicos para recortar gastos en ciertas categorías de alto gasto, cómo lograr sus metas de ahorro más rápido y qué alertar sobre los pagos futuros.
            
            Escribe en un tono formal pero cercano, claro, empático y estructurado con viñetas elegantes en Markdown adaptadas para una pantalla de móvil. Sé conciso pero con alto valor financiero. Asegúrate de hablar en español.
        """.trimIndent()

        val request = GenerateContentRequest(
            contents = listOf(
                Content(
                    parts = listOf(
                        Part(text = prompt)
                    )
                )
            ),
            generationConfig = GenerationConfig(temperature = 0.7f)
        )

        try {
            val response = api.generateContent(apiKey, request)
            response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text ?: "No se obtuvo respuesta de análisis."
        } catch (e: Exception) {
            Log.e(TAG, "Error getting analysis: ", e)
            "Error al consultar el análisis financiero predictivo: ${e.localizedMessage}"
        }
    }

    /**
     * Handles payment issue and predicts budget adjustment
     */
    suspend fun handlePaymentIssue(
        reminderTitle: String,
        reminderAmount: Double,
        reason: String,
        currentLimit: Double
    ): AiCommandResult = withContext(Dispatchers.IO) {
        val apiKey = getApiKey()
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext AiCommandResult(
                action = "CONVERSATIONAL",
                message = "Clave de API de Gemini no configurada."
            )
        }

        val prompt = """
            El usuario está reportando un problema para realizar el pago programado:
            Pago: "$reminderTitle" de $$reminderAmount.
            Razón del usuario: "$reason"
            Presupuesto mensual actual: $$currentLimit
            
            Debes actuar como la IA de la app, respondiendo en formato JSON estructurado coincidiendo con 'AiCommandResult'.
            Debes:
            1. Tomar nota de la situación en el campo "aiNote".
            2. Recomendar un ajuste de presupuesto mensual para compensar la dificultad. Por ejemplo, reducir el presupuesto mensual actual en un porcentaje prudente para guardar liquidez, o avisar de un traspaso de presupuesto. Sugiere el nuevo límite numérico en el campo "budgetLimit".
            3. En "message", escribe una respuesta muy cálida y comprensiva de 2 a 3 líneas que apoye emocionalmente al usuario, le explique qué nota se tomó en el sistema y cómo se ajustó su límite mensual de gastos.
            
            El formato JSON de retorno debe ser estrictamente:
            {
              "action": "PAYMENT_ISSUE",
              "transaction": null,
              "reminder": null,
              "savingsGoal": null,
              "budgetLimit": [nuevo límite sugerido como número],
              "targetId": null,
              "aiNote": "[Toma de nota concisa en español]",
              "message": "[Mensaje comprensivo y cálido en español]"
            }
            
            Responde ÚNICAMENTE con el objeto JSON válido.
        """.trimIndent()

        val request = GenerateContentRequest(
            contents = listOf(
                Content(
                    parts = listOf(
                        Part(text = prompt)
                    )
                )
            ),
            generationConfig = GenerationConfig(
                temperature = 0.3f,
                responseMimeType = "application/json"
            )
        )

        try {
            val response = api.generateContent(apiKey, request)
            val jsonText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text ?: ""
            val cleanJson = sanitizeJson(jsonText)
            moshi.adapter(AiCommandResult::class.java).fromJson(cleanJson) ?: AiCommandResult(
                action = "CONVERSATIONAL",
                message = "No se pudo formatear el ajuste de presupuesto."
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error handling payment issue: ", e)
            AiCommandResult(
                action = "CONVERSATIONAL",
                message = "Error de comunicación con la IA: ${e.localizedMessage}"
            )
        }
    }

    private fun sanitizeJson(json: String): String {
        return json.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
    }
}
