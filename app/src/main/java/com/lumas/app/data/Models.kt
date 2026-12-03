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
enum class SshAuthType(val label: String) {
    PASSWORD("Password"),
    PRIVATE_KEY("SSH Key Pair")
}

@Serializable
data class SshServerRecord(
    val id: String,
    val name: String,
    val host: String,
    val port: Int = 22,
    val username: String,
    val authType: SshAuthType = SshAuthType.PASSWORD,
    val password: String = "",
    val privateKey: String = "",
    val passphrase: String = "",
    val enabled: Boolean = true
)

@Serializable
data class ImageAttachment(
    val id: String,
    val mimeType: String = "image/jpeg",
    val base64Data: String,
    val fileName: String = "image.jpg"
)

@Serializable
data class LinkAttachment(
    val id: String,
    val url: String,
    val title: String = ""
)

@Serializable
data class SshExecutionLog(
    val id: String = "",
    val serverName: String,
    val command: String,
    val output: String,
    val exitCode: Int,
    val isRunning: Boolean = false
)

@Serializable
data class SkillRecord(
    val id: String,
    val name: String,
    val description: String = "",
    val instructions: String,
    val enabled: Boolean = true
)

@Serializable
data class McpToolInfo(
    val name: String,
    val description: String = ""
)

@Serializable
data class McpServerRecord(
    val id: String,
    val name: String,
    val url: String,
    val authHeader: String = "",
    val enabled: Boolean = true,
    val cachedTools: List<McpToolInfo> = emptyList()
)

@Serializable
data class ToolExecutionLog(
    val id: String = "",
    val kind: String,
    val title: String,
    val output: String,
    val isError: Boolean = false,
    val isRunning: Boolean = false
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
    val images: List<ImageAttachment> = emptyList(),
    val links: List<LinkAttachment> = emptyList(),
    val sshLogs: List<SshExecutionLog> = emptyList(),
    val toolLogs: List<ToolExecutionLog> = emptyList(),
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
    val hasCompletedOnboarding: Boolean = false,
    val systemPrompt: String = "",
    val darkTheme: Boolean = true,
    val activeProviderId: String? = null,
    val activeModelId: String? = null
)
