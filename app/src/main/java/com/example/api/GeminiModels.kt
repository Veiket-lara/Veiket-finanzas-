package com.example.api

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class Part(
    val text: String? = null
)

@JsonClass(generateAdapter = true)
data class Content(
    val parts: List<Part>
)

@JsonClass(generateAdapter = true)
data class ResponseFormat(
    val responseMimeType: String
)

@JsonClass(generateAdapter = true)
data class GenerationConfig(
    val temperature: Float = 0.2f,
    val responseMimeType: String? = null
)

@JsonClass(generateAdapter = true)
data class GenerateContentRequest(
    val contents: List<Content>,
    val systemInstruction: Content? = null,
    val generationConfig: GenerationConfig? = null
)

@JsonClass(generateAdapter = true)
data class Candidate(
    val content: Content
)

@JsonClass(generateAdapter = true)
data class GenerateContentResponse(
    val candidates: List<Candidate>?
)

// --- Our Custom Structured Output Models from Gemini ---

@JsonClass(generateAdapter = true)
data class TransactionData(
    val title: String,
    val amount: Double,
    val type: String, // "INCOME" or "EXPENSE"
    val category: String
)

@JsonClass(generateAdapter = true)
data class ReminderData(
    val title: String,
    val amount: Double,
    val dueDate: Long,
    val isRecurring: Boolean
)

@JsonClass(generateAdapter = true)
data class SavingsGoalData(
    val title: String,
    val targetAmount: Double,
    val currentAmount: Double = 0.0,
    val deadline: Long
)

@JsonClass(generateAdapter = true)
data class AiCommandResult(
    val action: String, // "ADD_TRANSACTION", "DELETE_TRANSACTION", "ADD_REMINDER", "DELETE_REMINDER", "ADD_SAVINGS_GOAL", "DELETE_SAVINGS_GOAL", "SET_BUDGET_LIMIT", "PAYMENT_ISSUE", "CONVERSATIONAL"
    val transaction: TransactionData? = null,
    val reminder: ReminderData? = null,
    val savingsGoal: SavingsGoalData? = null,
    val budgetLimit: Double? = null,
    val targetId: Int? = null,
    val aiNote: String? = null,
    val message: String
)

@JsonClass(generateAdapter = true)
data class ChatMessage(
    val sender: String, // "user" or "ai"
    val message: String,
    val timestamp: Long = System.currentTimeMillis()
)

