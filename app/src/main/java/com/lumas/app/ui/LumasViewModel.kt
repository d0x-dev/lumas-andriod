package com.lumas.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lumas.app.data.AppSettings
import com.lumas.app.data.ChatMessage
import com.lumas.app.data.ChatRole
import com.lumas.app.data.Conversation
import com.lumas.app.data.ImageAttachment
import com.lumas.app.data.LinkAttachment
import com.lumas.app.data.LumasStore
import com.lumas.app.data.ModelOption
import com.lumas.app.data.ProviderCategory
import com.lumas.app.data.ProviderProtocol
import com.lumas.app.data.ProviderRecord
import com.lumas.app.data.SshExecutionLog
import com.lumas.app.data.SshServerRecord
import com.lumas.app.network.LumasAiClient
import com.lumas.app.network.SshClientManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import okhttp3.Call
import java.util.UUID

enum class AppPage {
    CHAT,
    PROVIDERS,
    SSH
}

data class LumasUiState(
    val page: AppPage = AppPage.CHAT,
    val providers: List<ProviderRecord> = emptyList(),
    val sshServers: List<SshServerRecord> = emptyList(),
    val conversations: List<Conversation> = emptyList(),
    val activeConversationId: String? = null,
    val settings: AppSettings = AppSettings(),
    val isGenerating: Boolean = false,
    val fetchingProviderIds: Set<String> = emptySet(),
    val testingSshIds: Set<String> = emptySet(),
    val providerNotice: String? = null,
    val sshNotice: String? = null
) {
    val activeConversation: Conversation?
        get() = conversations.firstOrNull { it.id == activeConversationId }

    val enabledProviders: List<ProviderRecord>
        get() = providers.filter { it.enabled }

    val enabledSshServers: List<SshServerRecord>
        get() = sshServers.filter { it.enabled }

    val availableModels: List<ModelOption>
        get() = enabledProviders.flatMap { provider ->
            val ids = (listOf(provider.modelId) + provider.cachedModels)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
            ids.map { modelId ->
                ModelOption(
                    providerId = provider.id,
                    providerName = provider.name,
                    modelId = modelId
                )
            }
        }

    val activeModel: ModelOption?
        get() {
            val conv = activeConversation
            val targetProviderId = conv?.providerId ?: settings.activeProviderId
            val targetModelId = conv?.modelId ?: settings.activeModelId
            if (targetProviderId != null && targetModelId != null) {
                availableModels.firstOrNull {
                    it.providerId == targetProviderId && it.modelId == targetModelId
                }?.let { return it }
            }
            return availableModels.firstOrNull()
        }
}

class LumasViewModel(application: Application) : AndroidViewModel(application) {
    private val store = LumasStore(application)
    private val aiClient = LumasAiClient()
    private val sshManager = SshClientManager()

    private val _page = MutableStateFlow(AppPage.CHAT)
    private val _providers = MutableStateFlow(store.loadProviders())
    private val _sshServers = MutableStateFlow(store.loadSshServers())
    private val _conversations = MutableStateFlow(store.loadConversations())
    private val _activeConversationId = MutableStateFlow<String?>(null)
    private val _settings = MutableStateFlow(store.loadSettings())
    private val _isGenerating = MutableStateFlow(false)
    private val _fetchingProviderIds = MutableStateFlow<Set<String>>(emptySet())
    private val _testingSshIds = MutableStateFlow<Set<String>>(emptySet())
    private val _providerNotice = MutableStateFlow<String?>(null)
    private val _sshNotice = MutableStateFlow<String?>(null)

    private var activeCall: Call? = null
    private var generationCancelled = false

    val uiState: StateFlow<LumasUiState> = combine(
        _page,
        _providers,
        _sshServers,
        _conversations,
        _activeConversationId,
        _settings,
        _isGenerating,
        _fetchingProviderIds,
        _testingSshIds,
        _providerNotice,
        _sshNotice
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        LumasUiState(
            page = values[0] as AppPage,
            providers = values[1] as List<ProviderRecord>,
            sshServers = values[2] as List<SshServerRecord>,
            conversations = values[3] as List<Conversation>,
            activeConversationId = values[4] as String?,
            settings = values[5] as AppSettings,
            isGenerating = values[6] as Boolean,
            fetchingProviderIds = values[7] as Set<String>,
            testingSshIds = values[8] as Set<String>,
            providerNotice = values[9] as String?,
            sshNotice = values[10] as String?
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, LumasUiState())

    fun navigateTo(page: AppPage) {
        _page.value = page
    }

    fun clearNotice() {
        _providerNotice.value = null
    }

    fun clearSshNotice() {
        _sshNotice.value = null
    }

    fun newChat() {
        stopGeneration()
        _activeConversationId.value = null
        _page.value = AppPage.CHAT
    }

    fun selectConversation(id: String) {
        if (_activeConversationId.value != id) {
            stopGeneration()
            _activeConversationId.value = id
        }
        _page.value = AppPage.CHAT
    }

    fun deleteConversation(id: String) {
        if (_activeConversationId.value == id) {
            stopGeneration()
            _activeConversationId.value = null
        }
        val updated = _conversations.value.filterNot { it.id == id }
        _conversations.value = updated
        store.saveConversations(updated)
    }

    fun selectModel(providerId: String, modelId: String) {
        val newSettings = _settings.value.copy(
            activeProviderId = providerId,
            activeModelId = modelId
        )
        _settings.value = newSettings
        store.saveSettings(newSettings)

        val activeId = _activeConversationId.value
        if (activeId != null) {
            val updated = _conversations.value.map {
                if (it.id == activeId) it.copy(providerId = providerId, modelId = modelId) else it
            }
            _conversations.value = updated
            store.saveConversations(updated)
        }
    }

    fun sendMessage(
        rawText: String,
        images: List<ImageAttachment> = emptyList(),
        links: List<LinkAttachment> = emptyList()
    ) {
        val text = rawText.trim()
        if ((text.isEmpty() && images.isEmpty() && links.isEmpty()) || _isGenerating.value) return

        val state = uiState.value
        val modelOption = state.activeModel ?: run {
            _providerNotice.value = "Enable a provider and select a model first."
            _page.value = AppPage.PROVIDERS
            return
        }
        val provider = state.providers.firstOrNull { it.id == modelOption.providerId } ?: return

        val userMessage = ChatMessage(
            id = UUID.randomUUID().toString(),
            role = ChatRole.USER,
            content = text,
            images = images,
            links = links
        )
        val assistantMessageId = UUID.randomUUID().toString()
        val assistantPlaceholder = ChatMessage(
            id = assistantMessageId,
            role = ChatRole.ASSISTANT,
            content = "",
            modelLabel = "${provider.name} · ${modelOption.modelId}"
        )

        val existingConv = state.activeConversation
        val convId = existingConv?.id ?: UUID.randomUUID().toString()
        val titleSource = text.ifEmpty {
            links.firstOrNull()?.url ?: images.firstOrNull()?.fileName ?: "New chat"
        }
        val convTitle = existingConv?.title ?: titleSource.take(42).let {
            if (titleSource.length > 42) "$it…" else it
        }
        val historyForRequest = (existingConv?.messages ?: emptyList()) + userMessage
        val updatedConv = Conversation(
            id = convId,
            title = convTitle,
            messages = historyForRequest + assistantPlaceholder,
            providerId = provider.id,
            modelId = modelOption.modelId,
            updatedAt = System.currentTimeMillis()
        )

        val updatedList = listOf(updatedConv) + _conversations.value.filterNot { it.id == convId }
        _conversations.value = updatedList
        _activeConversationId.value = convId
        _isGenerating.value = true
        generationCancelled = false
        store.saveConversations(updatedList)

        val effectiveSystemPrompt = buildEffectiveSystemPrompt(
            userName = state.settings.userName,
            sshServers = state.enabledSshServers
        )

        runModelTurn(
            convId = convId,
            assistantMessageId = assistantMessageId,
            provider = provider,
            modelId = modelOption.modelId,
            requestMessages = historyForRequest,
            systemPrompt = effectiveSystemPrompt,
            sshServers = state.enabledSshServers,
            step = 0
        )
    }

    private fun buildEffectiveSystemPrompt(
        userName: String,
        sshServers: List<SshServerRecord>
    ): String {
        val userSection = if (userName.isNotBlank()) {
            "The user's name is $userName."
        } else {
            ""
        }

        val sshSection = if (sshServers.isEmpty()) {
            """
            ## SSH Server Access (Currently None Enabled)
            You CAN execute commands on remote SSH servers in Lumas Android once the user adds and enables at least one SSH server.
            Currently, no SSH servers are enabled. If the user asks you to run commands or connect to a server, let them know they can tap the SSH Servers icon (terminal >_ icon in the top bar or navigation drawer) to add a server using a Password or SSH Key Pair, and enable "Allow AI Access".
            """.trimIndent()
        } else {
            val serverList = sshServers.joinToString("\n") { s ->
                "- ${s.name}: ${s.username}@${s.host}:${s.port} (auth: ${s.authType.label})"
            }
            """
            ## SSH Server Access (Active)
            You have direct SSH command execution access to the following enabled server(s):
            $serverList

            To execute a shell command on any of these servers, include an XML tag in your response:
            <ssh_exec server="SERVER_NAME">command to run</ssh_exec>

            Rules for SSH control:
            - Replace SERVER_NAME with the exact server name from the list above.
            - You will automatically receive the command's stdout, stderr, and exit code in a <ssh_result> message, and you can run follow-up commands to inspect files, check logs, manage services, or deploy code.
            - Prefer non-interactive commands (use `-y`, `--no-pager`, etc.) and never invent or guess command output.
            """.trimIndent()
        }

        return """
            You are Lumas, a fast, local-first Android AI assistant created by DxV Studio (https://github.com/d0x-dev) and owned by Dark (https://darkboy.pro).
            $userSection

            ## Operating Rules
            1. Be direct, accurate, and concise. Never fabricate command outputs or capabilities.
            2. Format responses cleanly in Markdown: use fenced code blocks with language tags (e.g. ```bash, ```kotlin), headings, bullet lists, and clickable links.
            3. You know everything about this Lumas Android app and can guide the user on its features:
               - **Providers & Models**: Users can add/configure OpenAI, Anthropic, Google Gemini, OpenRouter, Groq, NVIDIA NIM, DeepSeek, xAI, Together AI, Mistral, Ollama, LM Studio, or custom endpoints in the **Providers** screen (hub icon in top bar or drawer) and switch models using the model pill in the composer.
               - **Attachments**: Users can attach screenshots/images (image icon in the composer) and links/URLs (link icon in the composer).
               - **SSH Servers**: Users can add multiple SSH servers with Password or SSH Key Pair auth in the **SSH Servers** screen (terminal >_ icon in the top bar or drawer) so you can run commands directly.
               - **Settings & Theme**: Users can change their name and toggle Dark/Light mode in Settings.

            $sshSection
        """.trimIndent()
    }

    private fun runModelTurn(
        convId: String,
        assistantMessageId: String,
        provider: ProviderRecord,
        modelId: String,
        requestMessages: List<ChatMessage>,
        systemPrompt: String,
        sshServers: List<SshServerRecord>,
        step: Int
    ) {
        if (generationCancelled) {
            _isGenerating.value = false
            return
        }

        val turnBuffer = StringBuilder()
        activeCall = aiClient.startStreamChat(
            provider = provider,
            modelId = modelId,
            messages = requestMessages,
            systemPrompt = systemPrompt,
            onDelta = { contentDelta, reasoningDelta ->
                turnBuffer.append(contentDelta)
                appendAssistantDelta(convId, assistantMessageId, contentDelta, reasoningDelta)
            },
            onComplete = {
                activeCall = null
                val turnText = turnBuffer.toString()
                val commands = parseSshCommands(turnText)
                if (!generationCancelled && commands.isNotEmpty() && sshServers.isNotEmpty() && step < 6) {
                    viewModelScope.launch {
                        val logs = mutableListOf<SshExecutionLog>()
                        for ((serverName, cmd) in commands) {
                            if (generationCancelled) break
                            val target = sshServers.firstOrNull {
                                it.name.equals(serverName, ignoreCase = true)
                            } ?: sshServers.first()
                            val logId = UUID.randomUUID().toString()
                            val runningLog = SshExecutionLog(
                                id = logId,
                                serverName = target.name,
                                command = cmd,
                                output = "",
                                exitCode = 0,
                                isRunning = true
                            )
                            appendSshLog(convId, assistantMessageId, runningLog)
                            val finished = sshManager.executeCommand(target, cmd).copy(
                                id = logId,
                                isRunning = false
                            )
                            logs.add(finished)
                            updateSshLog(convId, assistantMessageId, finished)
                        }
                        if (generationCancelled) {
                            _isGenerating.value = false
                            store.saveConversations(_conversations.value)
                            return@launch
                        }
                        val resultText = logs.joinToString("\n\n") { log ->
                            "<ssh_result server=\"${log.serverName}\" exit_code=\"${log.exitCode}\">\n${log.output}\n</ssh_result>"
                        }
                        val nextMessages = requestMessages +
                            ChatMessage(id = UUID.randomUUID().toString(), role = ChatRole.ASSISTANT, content = turnText) +
                            ChatMessage(id = UUID.randomUUID().toString(), role = ChatRole.USER, content = resultText)

                        appendAssistantDelta(convId, assistantMessageId, "\n\n", "")
                        runModelTurn(
                            convId = convId,
                            assistantMessageId = assistantMessageId,
                            provider = provider,
                            modelId = modelId,
                            requestMessages = nextMessages,
                            systemPrompt = systemPrompt,
                            sshServers = sshServers,
                            step = step + 1
                        )
                    }
                } else {
                    _isGenerating.value = false
                    store.saveConversations(_conversations.value)
                }
            },
            onError = { errMsg ->
                setAssistantError(convId, assistantMessageId, errMsg)
                _isGenerating.value = false
                activeCall = null
                store.saveConversations(_conversations.value)
            }
        )
    }

    private fun parseSshCommands(text: String): List<Pair<String, String>> {
        val regex = Regex("""<ssh_exec(?:\s+server=["']([^"']+)["'])?\s*>(.*?)</ssh_exec>""", RegexOption.DOT_MATCHES_ALL)
        return regex.findAll(text).mapNotNull { match ->
            val server = match.groupValues[1].trim()
            val cmd = match.groupValues[2].trim()
            if (cmd.isNotEmpty()) server to cmd else null
        }.toList()
    }

    fun stopGeneration() {
        generationCancelled = true
        activeCall?.cancel()
        activeCall = null
        _isGenerating.value = false
    }

    private fun appendAssistantDelta(
        convId: String,
        messageId: String,
        contentDelta: String,
        reasoningDelta: String
    ) {
        _conversations.value = _conversations.value.map { conv ->
            if (conv.id != convId) conv
            else conv.copy(
                updatedAt = System.currentTimeMillis(),
                messages = conv.messages.map { msg ->
                    if (msg.id != messageId) msg
                    else msg.copy(
                        content = msg.content + contentDelta,
                        reasoning = msg.reasoning + reasoningDelta
                    )
                }
            )
        }
    }

    private fun appendSshLog(convId: String, messageId: String, log: SshExecutionLog) {
        _conversations.value = _conversations.value.map { conv ->
            if (conv.id != convId) conv
            else conv.copy(
                messages = conv.messages.map { msg ->
                    if (msg.id != messageId) msg
                    else msg.copy(sshLogs = msg.sshLogs + log)
                }
            )
        }
    }

    private fun updateSshLog(convId: String, messageId: String, log: SshExecutionLog) {
        _conversations.value = _conversations.value.map { conv ->
            if (conv.id != convId) conv
            else conv.copy(
                messages = conv.messages.map { msg ->
                    if (msg.id != messageId) msg
                    else msg.copy(
                        sshLogs = msg.sshLogs.map { existing ->
                            if (existing.id == log.id) log else existing
                        }
                    )
                }
            )
        }
    }

    private fun setAssistantError(convId: String, messageId: String, errorText: String) {
        _conversations.value = _conversations.value.map { conv ->
            if (conv.id != convId) conv
            else conv.copy(
                messages = conv.messages.map { msg ->
                    if (msg.id != messageId) msg
                    else msg.copy(error = errorText)
                }
            )
        }
    }

    fun saveProvider(record: ProviderRecord) {
        val exists = _providers.value.any { it.id == record.id }
        val updated = if (exists) {
            _providers.value.map { if (it.id == record.id) record else it }
        } else {
            _providers.value + record
        }
        _providers.value = updated
        store.saveProviders(updated)

        if (record.enabled && _settings.value.activeProviderId == null) {
            selectModel(record.id, record.modelId.ifBlank { record.cachedModels.firstOrNull().orEmpty() })
        }
    }

    fun addCustomProvider(
        name: String,
        protocol: ProviderProtocol,
        baseUrl: String,
        apiKey: String,
        modelId: String
    ) {
        val record = ProviderRecord(
            id = "custom-${UUID.randomUUID().toString().take(8)}",
            kind = "custom",
            name = name.trim().ifEmpty { "Custom Provider" },
            category = ProviderCategory.CUSTOM,
            protocol = protocol,
            baseUrl = baseUrl.trim(),
            apiKey = apiKey.trim(),
            modelId = modelId.trim(),
            enabled = true,
            requiresApiKey = apiKey.isNotBlank(),
            summary = baseUrl.trim(),
            cachedModels = if (modelId.isNotBlank()) listOf(modelId.trim()) else emptyList()
        )
        saveProvider(record)
        _providerNotice.value = "Added ${record.name}"
    }

    fun removeProvider(id: String) {
        val updated = _providers.value.filterNot { it.id == id }
        _providers.value = updated
        store.saveProviders(updated)
    }

    fun fetchModels(provider: ProviderRecord) {
        if (provider.id in _fetchingProviderIds.value) return
        _fetchingProviderIds.value = _fetchingProviderIds.value + provider.id
        _providerNotice.value = null

        viewModelScope.launch {
            val result = aiClient.fetchModels(provider)
            result.onSuccess { models ->
                val updatedRecord = provider.copy(
                    cachedModels = models,
                    modelId = provider.modelId.ifBlank { models.firstOrNull().orEmpty() }
                )
                saveProvider(updatedRecord)
                _providerNotice.value = "Fetched ${models.size} models from ${provider.name}"
            }.onFailure { err ->
                _providerNotice.value = "Failed to fetch ${provider.name} models: ${err.message}"
            }
            _fetchingProviderIds.value = _fetchingProviderIds.value - provider.id
        }
    }

    fun saveSshServer(record: SshServerRecord) {
        val exists = _sshServers.value.any { it.id == record.id }
        val updated = if (exists) {
            _sshServers.value.map { if (it.id == record.id) record else it }
        } else {
            _sshServers.value + record
        }
        _sshServers.value = updated
        store.saveSshServers(updated)
    }

    fun removeSshServer(id: String) {
        val updated = _sshServers.value.filterNot { it.id == id }
        _sshServers.value = updated
        store.saveSshServers(updated)
    }

    fun testSshServer(server: SshServerRecord) {
        if (server.id in _testingSshIds.value) return
        _testingSshIds.value = _testingSshIds.value + server.id
        _sshNotice.value = null

        viewModelScope.launch {
            val result = sshManager.testConnection(server)
            result.onSuccess { info ->
                _sshNotice.value = "Connected to ${server.name}: $info"
            }.onFailure { err ->
                _sshNotice.value = "SSH test failed (${server.name}): ${err.message}"
            }
            _testingSshIds.value = _testingSshIds.value - server.id
        }
    }

    fun updateSettings(userName: String, darkTheme: Boolean) {
        val updated = _settings.value.copy(
            userName = userName.trim(),
            hasCompletedOnboarding = true,
            darkTheme = darkTheme
        )
        _settings.value = updated
        store.saveSettings(updated)
    }

    fun completeOnboarding(userName: String) {
        val updated = _settings.value.copy(
            userName = userName.trim(),
            hasCompletedOnboarding = true
        )
        _settings.value = updated
        store.saveSettings(updated)
    }

    fun toggleTheme() {
        val current = _settings.value
        updateSettings(current.userName, !current.darkTheme)
    }
}
