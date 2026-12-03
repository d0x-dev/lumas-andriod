package com.lumas.app.data

import kotlinx.serialization.Serializable

@Serializable
enum class ProviderProtocol(val label: String) {
    OPENAI("OpenAI Compatible"),
    ANTHROPIC("Anthropic"),
    GEMINI("Google Gemini")
}

@Serializable
enum class ProviderCategory(val label: String) {
    CLOUD("Cloud"),
    LOCAL("Local"),
    CUSTOM("Custom")
}

@Serializable
data class ProviderRecord(
    val id: String,
    val kind: String,
    val name: String,
    val category: ProviderCategory,
    val protocol: ProviderProtocol,
    val baseUrl: String,
    val apiKey: String = "",
    val modelId: String = "",
    val enabled: Boolean = false,
    val requiresApiKey: Boolean = true,
    val summary: String = "",
    val cachedModels: List<String> = emptyList()
)

@Serializable
data class ModelOption(
    val providerId: String,
    val providerName: String,
    val modelId: String
)

@Serializable
enum class ChatRole {
    USER,
    ASSISTANT
}

@Serializable
data class ChatMessage(
    val id: String,
    val role: ChatRole,
    val content: String,
    val reasoning: String = "",
    val modelLabel: String = "",
    val error: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

@Serializable
data class Conversation(
    val id: String,
    val title: String = "New chat",
    val messages: List<ChatMessage> = emptyList(),
    val providerId: String? = null,
    val modelId: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
data class AppSettings(
    val userName: String = "",
    val systemPrompt: String = "You are Lumas, a helpful, concise, and capable AI assistant.",
    val darkTheme: Boolean = true,
    val activeProviderId: String? = null,
    val activeModelId: String? = null
)
