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
import com.lumas.app.data.McpServerRecord
import com.lumas.app.data.ModelOption
import com.lumas.app.data.ProviderCatalog
import com.lumas.app.data.ProviderCategory
import com.lumas.app.data.ProviderProtocol
import com.lumas.app.data.ProviderRecord
import com.lumas.app.data.SkillRecord
import com.lumas.app.data.SshExecutionLog
import com.lumas.app.data.SshServerRecord
import com.lumas.app.data.ToolExecutionLog
import com.lumas.app.network.LumasAiClient
import com.lumas.app.network.McpClient
import com.lumas.app.network.SshClientManager
import com.lumas.app.phone.PhoneControlManager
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
    SSH,
    MCP,
    SKILLS,
    SETTINGS
}

data class LumasUiState(
    val page: AppPage = AppPage.CHAT,
    val providers: List<ProviderRecord> = emptyList(),
    val sshServers: List<SshServerRecord> = emptyList(),
    val mcpServers: List<McpServerRecord> = emptyList(),
    val skills: List<SkillRecord> = emptyList(),
    val conversations: List<Conversation> = emptyList(),
    val activeConversationId: String? = null,
    val settings: AppSettings = AppSettings(),
    val isGenerating: Boolean = false,
    val fetchingProviderIds: Set<String> = emptySet(),
    val testingSshIds: Set<String> = emptySet(),
    val fetchingMcpIds: Set<String> = emptySet(),
    val providerNotice: String? = null,
    val sshNotice: String? = null,
    val mcpNotice: String? = null,
    val retryStatus: String? = null,
    val accessibilityEnabled: Boolean = false
) {
    val activeConversation: Conversation?
        get() = conversations.firstOrNull { it.id == activeConversationId }

    val enabledProviders: List<ProviderRecord>
        get() = providers.filter { it.enabled }

    val enabledSshServers: List<SshServerRecord>
        get() = sshServers.filter { it.enabled }

    val enabledMcpServers: List<McpServerRecord>
        get() = mcpServers.filter { it.enabled }

    val enabledSkills: List<SkillRecord>
        get() = skills.filter { it.enabled }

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
    private val mcpClient = McpClient()
    private val phoneManager = PhoneControlManager(application)

    private val _page = MutableStateFlow(AppPage.CHAT)
    private val _providers = MutableStateFlow(store.loadProviders())
    private val _sshServers = MutableStateFlow(store.loadSshServers())
    private val _mcpServers = MutableStateFlow(store.loadMcpServers())
    private val _skills = MutableStateFlow(store.loadSkills())
    private val _conversations = MutableStateFlow(store.loadConversations())
    private val _activeConversationId = MutableStateFlow<String?>(null)
    private val _settings = MutableStateFlow(store.loadSettings())
    private val _isGenerating = MutableStateFlow(false)
    private val _fetchingProviderIds = MutableStateFlow<Set<String>>(emptySet())
    private val _testingSshIds = MutableStateFlow<Set<String>>(emptySet())
    private val _fetchingMcpIds = MutableStateFlow<Set<String>>(emptySet())
    private val _providerNotice = MutableStateFlow<String?>(null)
    private val _sshNotice = MutableStateFlow<String?>(null)
    private val _mcpNotice = MutableStateFlow<String?>(null)
    private val _retryStatus = MutableStateFlow<String?>(null)
    private val _accessibilityEnabled = MutableStateFlow(phoneManager.isAccessibilityEnabled())

    private var activeCall: Call? = null
    private var generationCancelled = false

    val uiState: StateFlow<LumasUiState> = combine(
        _page,
        _providers,
        _sshServers,
        _mcpServers,
        _skills,
        _conversations,
        _activeConversationId,
        _settings,
        _isGenerating,
        _fetchingProviderIds,
        _testingSshIds,
        _fetchingMcpIds,
        _providerNotice,
        _sshNotice,
        _mcpNotice,
        _retryStatus,
        _accessibilityEnabled
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        LumasUiState(
            page = values[0] as AppPage,
            providers = values[1] as List<ProviderRecord>,
            sshServers = values[2] as List<SshServerRecord>,
            mcpServers = values[3] as List<McpServerRecord>,
            skills = values[4] as List<SkillRecord>,
            conversations = values[5] as List<Conversation>,
            activeConversationId = values[6] as String?,
            settings = values[7] as AppSettings,
            isGenerating = values[8] as Boolean,
            fetchingProviderIds = values[9] as Set<String>,
            testingSshIds = values[10] as Set<String>,
            fetchingMcpIds = values[11] as Set<String>,
            providerNotice = values[12] as String?,
            sshNotice = values[13] as String?,
            mcpNotice = values[14] as String?,
            retryStatus = values[15] as String?,
            accessibilityEnabled = values[16] as Boolean
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, LumasUiState())

    fun refreshAccessibilityStatus() {
        _accessibilityEnabled.value = phoneManager.isAccessibilityEnabled()
    }

    fun openAccessibilitySettings() {
        phoneManager.openAccessibilitySettings()
    }

    fun navigateTo(page: AppPage) {
        refreshAccessibilityStatus()
        _page.value = page
    }

    fun clearNotice() {
        _providerNotice.value = null
    }

    fun clearSshNotice() {
        _sshNotice.value = null
    }

    fun clearMcpNotice() {
        _mcpNotice.value = null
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
            sshServers = state.enabledSshServers,
            mcpServers = state.enabledMcpServers,
            skills = state.enabledSkills,
            accessibilityEnabled = phoneManager.isAccessibilityEnabled()
        )

        runModelTurn(
            convId = convId,
            assistantMessageId = assistantMessageId,
            provider = provider,
            modelId = modelOption.modelId,
            requestMessages = historyForRequest,
            systemPrompt = effectiveSystemPrompt,
            step = 0
        )
    }

    private fun buildEffectiveSystemPrompt(
        userName: String,
        sshServers: List<SshServerRecord>,
        mcpServers: List<McpServerRecord>,
        skills: List<SkillRecord>,
        accessibilityEnabled: Boolean
    ): String {
        val userSection = if (userName.isNotBlank()) "The user's name is $userName." else ""

        val sshSection = if (sshServers.isEmpty()) {
            """
            ## SSH Server Access (None Enabled)
            You CAN execute commands on remote SSH servers once the user adds and enables an SSH server in **Settings -> SSH Servers**.
            """.trimIndent()
        } else {
            val serverList = sshServers.joinToString("\n") { s ->
                "- ${s.name}: ${s.username}@${s.host}:${s.port} (auth: ${s.authType.label})"
            }
            """
            ## SSH Server Access (Active)
            Enabled SSH servers:
            $serverList
            Run commands using: <ssh_exec server="SERVER_NAME">command to run</ssh_exec>
            """.trimIndent()
        }

        val mcpSection = if (mcpServers.isEmpty()) {
            """
            ## MCP Servers (None Enabled)
            Users can add HTTP/JSON-RPC MCP servers in **Settings -> MCP Servers**, or you can add/manage them via `<mcp_action>`.
            """.trimIndent()
        } else {
            val mcpList = mcpServers.joinToString("\n") { m ->
                val tools = if (m.cachedTools.isEmpty()) "(no cached tools — run fetch_tools)"
                else m.cachedTools.joinToString(", ") { it.name }
                "- ${m.name} (${m.url}): tools=[$tools]"
            }
            """
            ## MCP Servers (Active)
            Enabled MCP servers:
            $mcpList
            Call any MCP tool using: <mcp_call server="SERVER_NAME" tool="TOOL_NAME">{"arg":"value"}</mcp_call>
            """.trimIndent()
        }

        val skillsSection = if (skills.isEmpty()) {
            ""
        } else {
            val activeSkillsText = skills.joinToString("\n\n") { sk ->
                "### Skill: ${sk.name}\n${sk.description}\n${sk.instructions}".trim()
            }
            "## Active Skills\n$activeSkillsText"
        }

        val phoneSection = """
            ## Phone Control & Accessibility (${if (accessibilityEnabled) "ENABLED" else "NOT ENABLED"})
            You can inspect and control the user's Android phone using `<phone_action>`:
            - `<phone_action action="open_app" target="APP_NAME_OR_PACKAGE" />` — open any installed app (auto-waits 2s for launch)
            - `<phone_action action="list_apps" />` — list installed apps
            - `<phone_action action="screenshot" />` — take a live screenshot + read screen UI hierarchy with exact `center=(x,y)` coordinates
            - `<phone_action action="screen_tree" />` — inspect current screen UI elements and coordinates
            - `<phone_action action="tap_text" target="Search" />` — find a UI element by text or contentDescription and tap it accurately
            - `<phone_action action="tap" x="540" y="1200" />` — tap exact coordinates
            - `<phone_action action="swipe" x1="500" y1="1500" x2="500" y2="500" />` — swipe/scroll
            - `<phone_action action="type" text="hello" submit="true" />` — type text into focused input and optionally press Enter/Search
            - `<phone_action action="wait" ms="1500" />` — wait for loading/animations
            - `<phone_action action="back" />` / `home` / `recents` / `notifications`

            STRICT PHONE CONTROL RULES (follow carefully):
            1. NEVER rush or emit multiple UI control actions (`tap`, `tap_text`, `type`, `swipe`) in the same turn.
            2. Perform ONE action per turn, wait for the result, then call `screenshot` (or `screen_tree`) to analyze what is actually on screen before deciding the next action.
            3. After `open_app`, ALWAYS call `screenshot` first to inspect the app screen before tapping or typing.
            4. Prefer `tap_text` (matching visible text or contentDescription like `"Search"`) over guessing coordinates; when using `tap`, use exact `center=(x,y)` values from `screen_tree` / `screenshot`.
            ${if (!accessibilityEnabled) "Note: Accessibility is currently NOT enabled. If screenshot/tap/type is needed, instruct the user to enable it in **Settings -> Phone Control & Accessibility**." else ""}
        """.trimIndent()

        return """
            You are Lumas, a fast, local-first Android AI agent created by DxV Studio (https://github.com/d0x-dev) and owned by Dark (https://darkboy.pro).
            $userSection

            ## Operating Rules
            1. Be direct, accurate, and concise. Never fabricate command or tool outputs.
            2. Format responses cleanly in Markdown (fenced code blocks with language tags, headings, bullet lists, clickable links).
            3. You have full knowledge and management control over Lumas Android's Settings, Providers, SSH Servers, MCP Servers, Skills, and Phone Control:
               - `<provider_action action="list|add|test|fetch_models|add_model|remove_model|delete" provider="..." protocol="OPENAI|ANTHROPIC|GEMINI" base_url="..." api_key="..." model="..." />`
               - `<skill_action action="list|add|update|delete|toggle" name="..." description="..." instructions="..." enabled="true|false" />`
               - `<mcp_action action="list|add|fetch_tools|delete|toggle" name="..." url="..." auth="..." enabled="true|false" />`

            $phoneSection

            $sshSection

            $mcpSection

            $skillsSection
        """.trimIndent()
    }

    private fun runModelTurn(
        convId: String,
        assistantMessageId: String,
        provider: ProviderRecord,
        modelId: String,
        requestMessages: List<ChatMessage>,
        systemPrompt: String,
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
            onStatus = { status ->
                _retryStatus.value = status
            },
            onComplete = {
                _retryStatus.value = null
                activeCall = null
                val turnText = turnBuffer.toString()
                val sshCommands = parseSshCommands(turnText)
                val mcpCalls = parseMcpCalls(turnText)
                val providerActions = parseSelfClosingTags(turnText, "provider_action")
                val skillActions = parseSelfClosingTags(turnText, "skill_action")
                val mcpActions = parseSelfClosingTags(turnText, "mcp_action")
                val phoneActions = parseSelfClosingTags(turnText, "phone_action")

                val hasAnyTool = sshCommands.isNotEmpty() ||
                    mcpCalls.isNotEmpty() ||
                    providerActions.isNotEmpty() ||
                    skillActions.isNotEmpty() ||
                    mcpActions.isNotEmpty() ||
                    phoneActions.isNotEmpty()

                if (!generationCancelled && hasAnyTool && step < 15) {
                    viewModelScope.launch {
                        val resultParts = mutableListOf<String>()
                        val resultImages = mutableListOf<ImageAttachment>()
                        val sshServers = _sshServers.value.filter { it.enabled }

                        for ((serverName, cmd) in sshCommands) {
                            if (generationCancelled) break
                            if (sshServers.isEmpty()) {
                                resultParts.add("<ssh_result>No SSH servers enabled.</ssh_result>")
                                continue
                            }
                            val target = sshServers.firstOrNull {
                                it.name.equals(serverName, ignoreCase = true)
                            } ?: sshServers.first()
                            val logId = UUID.randomUUID().toString()
                            appendSshLog(
                                convId,
                                assistantMessageId,
                                SshExecutionLog(logId, target.name, cmd, "", 0, isRunning = true)
                            )
                            val finished = sshManager.executeCommand(target, cmd).copy(id = logId, isRunning = false)
                            updateSshLog(convId, assistantMessageId, finished)
                            resultParts.add("<ssh_result server=\"${finished.serverName}\" exit_code=\"${finished.exitCode}\">\n${finished.output}\n</ssh_result>")
                        }

                        for ((serverName, toolName, argsJson) in mcpCalls) {
                            if (generationCancelled) break
                            val target = _mcpServers.value.firstOrNull {
                                it.enabled && it.name.equals(serverName, ignoreCase = true)
                            } ?: _mcpServers.value.firstOrNull { it.enabled }
                            val logId = UUID.randomUUID().toString()
                            appendToolLog(convId, assistantMessageId, ToolExecutionLog(logId, "MCP", "$serverName · $toolName", "", isRunning = true))
                            val resText = if (target == null) {
                                "MCP server not found or disabled: $serverName"
                            } else {
                                mcpClient.callTool(target, toolName, argsJson).getOrElse { "MCP Error: ${it.message}" }
                            }
                            updateToolLog(convId, assistantMessageId, ToolExecutionLog(logId, "MCP", "$serverName · $toolName", resText, isError = target == null, isRunning = false))
                            resultParts.add("<mcp_result server=\"$serverName\" tool=\"$toolName\">\n$resText\n</mcp_result>")
                        }

                        for (attrs in phoneActions) {
                            if (generationCancelled) break
                            val actionName = attrs["action"].orEmpty()
                            val logId = UUID.randomUUID().toString()
                            appendToolLog(convId, assistantMessageId, ToolExecutionLog(logId, "Phone", actionName, "", isRunning = true))
                            val res = phoneManager.executeAction(attrs)
                            if (res.screenshot != null) resultImages.add(res.screenshot)
                            updateToolLog(convId, assistantMessageId, ToolExecutionLog(logId, "Phone", actionName, res.text, isError = res.isError, isRunning = false))
                            resultParts.add("<phone_result action=\"$actionName\">\n${res.text}\n</phone_result>")
                        }

                        for (attrs in providerActions) {
                            if (generationCancelled) break
                            val out = executeProviderAction(attrs, sshServers)
                            resultParts.add("<provider_result>\n$out\n</provider_result>")
                        }

                        for (attrs in skillActions) {
                            if (generationCancelled) break
                            val out = executeSkillAction(attrs)
                            resultParts.add("<skill_result>\n$out\n</skill_result>")
                        }

                        for (attrs in mcpActions) {
                            if (generationCancelled) break
                            val out = executeMcpAction(attrs)
                            resultParts.add("<mcp_manage_result>\n$out\n</mcp_manage_result>")
                        }

                        if (generationCancelled || resultParts.isEmpty()) {
                            _isGenerating.value = false
                            store.saveConversations(_conversations.value)
                            return@launch
                        }

                        val nextMessages = requestMessages +
                            ChatMessage(id = UUID.randomUUID().toString(), role = ChatRole.ASSISTANT, content = turnText) +
                            ChatMessage(
                                id = UUID.randomUUID().toString(),
                                role = ChatRole.USER,
                                content = resultParts.joinToString("\n\n"),
                                images = resultImages
                            )

                        val refreshedPrompt = buildEffectiveSystemPrompt(
                            userName = _settings.value.userName,
                            sshServers = _sshServers.value.filter { it.enabled },
                            mcpServers = _mcpServers.value.filter { it.enabled },
                            skills = _skills.value.filter { it.enabled },
                            accessibilityEnabled = phoneManager.isAccessibilityEnabled()
                        )

                        appendAssistantDelta(convId, assistantMessageId, "\n\n", "")
                        runModelTurn(
                            convId = convId,
                            assistantMessageId = assistantMessageId,
                            provider = provider,
                            modelId = modelId,
                            requestMessages = nextMessages,
                            systemPrompt = refreshedPrompt,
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
                _retryStatus.value = null
                _isGenerating.value = false
                activeCall = null
                store.saveConversations(_conversations.value)
            }
        )
    }

    fun retryLastMessage() {
        if (_isGenerating.value) return
        val state = uiState.value
        val conv = state.activeConversation ?: return
        val lastMsg = conv.messages.lastOrNull() ?: return
        val history = if (lastMsg.role == ChatRole.ASSISTANT) {
            conv.messages.dropLast(1)
        } else {
            conv.messages
        }
        if (history.isEmpty()) return

        val modelOption = state.activeModel ?: run {
            _providerNotice.value = "Enable a provider and select a model first."
            _page.value = AppPage.PROVIDERS
            return
        }
        val provider = state.providers.firstOrNull { it.id == modelOption.providerId } ?: return

        val assistantMessageId = UUID.randomUUID().toString()
        val placeholder = ChatMessage(
            id = assistantMessageId,
            role = ChatRole.ASSISTANT,
            content = "",
            modelLabel = "${provider.name} · ${modelOption.modelId}"
        )
        val updatedConv = conv.copy(
            messages = history + placeholder,
            providerId = provider.id,
            modelId = modelOption.modelId,
            updatedAt = System.currentTimeMillis()
        )
        val updatedList = listOf(updatedConv) + _conversations.value.filterNot { it.id == conv.id }
        _conversations.value = updatedList
        _isGenerating.value = true
        _retryStatus.value = null
        generationCancelled = false
        store.saveConversations(updatedList)

        val effectiveSystemPrompt = buildEffectiveSystemPrompt(
            userName = state.settings.userName,
            sshServers = state.enabledSshServers,
            mcpServers = state.enabledMcpServers,
            skills = state.enabledSkills,
            accessibilityEnabled = phoneManager.isAccessibilityEnabled()
        )

        runModelTurn(
            convId = conv.id,
            assistantMessageId = assistantMessageId,
            provider = provider,
            modelId = modelOption.modelId,
            requestMessages = history,
            systemPrompt = effectiveSystemPrompt,
            step = 0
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

    private fun parseMcpCalls(text: String): List<Triple<String, String, String>> {
        val regex = Regex("""<mcp_call\b([^>]*)>(.*?)</mcp_call>""", RegexOption.DOT_MATCHES_ALL)
        val attrRegex = Regex("""(\w+)\s*=\s*["']([^"']*)["']""")
        return regex.findAll(text).mapNotNull { match ->
            val attrs = attrRegex.findAll(match.groupValues[1]).associate {
                it.groupValues[1].lowercase() to it.groupValues[2]
            }
            val server = attrs["server"].orEmpty().trim()
            val tool = attrs["tool"].orEmpty().trim()
            val body = match.groupValues[2].trim()
            if (tool.isNotEmpty()) Triple(server, tool, body) else null
        }.toList()
    }

    private fun parseSelfClosingTags(text: String, tagName: String): List<Map<String, String>> {
        val tagRegex = Regex("""<$tagName\b([^>]*)/?>""")
        val attrRegex = Regex("""(\w+)\s*=\s*["']([^"']*)["']""")
        return tagRegex.findAll(text).map { match ->
            attrRegex.findAll(match.groupValues[1]).associate {
                it.groupValues[1].lowercase() to it.groupValues[2]
            }
        }.filter { it.isNotEmpty() }.toList()
    }

    private suspend fun executeProviderAction(
        attrs: Map<String, String>,
        sshServers: List<SshServerRecord>
    ): String {
        val action = attrs["action"].orEmpty().lowercase()
        val providerKey = attrs["provider"].orEmpty().trim()
        val modelId = attrs["model"].orEmpty().trim()

        fun findProvider(): ProviderRecord? {
            if (providerKey.isEmpty()) return null
            return _providers.value.firstOrNull {
                it.id.equals(providerKey, ignoreCase = true) ||
                    it.name.equals(providerKey, ignoreCase = true) ||
                    it.kind.equals(providerKey, ignoreCase = true)
            }
        }

        return when (action) {
            "list" -> _providers.value.joinToString("\n") { p ->
                val models = (listOf(p.modelId) + p.cachedModels).filter { it.isNotBlank() }.distinct()
                "- ${p.name} (id=${p.id}, enabled=${p.enabled}, protocol=${p.protocol.name}, url=${p.baseUrl}, models=${models.take(10).joinToString(",")})"
            }
            "add" -> {
                val name = providerKey.ifEmpty { "Custom Provider" }
                val proto = runCatching {
                    ProviderProtocol.valueOf(attrs["protocol"].orEmpty().uppercase())
                }.getOrDefault(ProviderProtocol.OPENAI)
                val baseUrl = attrs["base_url"].orEmpty().trim()
                val apiKey = attrs["api_key"].orEmpty().trim()
                if (baseUrl.isEmpty()) return "Error: base_url is required"

                val newRecord = ProviderRecord(
                    id = "custom-${UUID.randomUUID().toString().take(8)}",
                    kind = "custom",
                    name = name,
                    category = ProviderCategory.CUSTOM,
                    protocol = proto,
                    baseUrl = baseUrl,
                    apiKey = apiKey,
                    modelId = modelId,
                    enabled = true,
                    requiresApiKey = apiKey.isNotBlank(),
                    summary = baseUrl,
                    cachedModels = if (modelId.isNotBlank()) listOf(modelId) else emptyList()
                )
                val sshCheck = if (sshServers.isNotEmpty()) {
                    val cmd = "curl -sS -m 5 -o /dev/null -w \"HTTP %{http_code}\" \"${baseUrl.trimEnd('/')}/models\""
                    val log = sshManager.executeCommand(sshServers.first(), cmd, timeoutMs = 10_000)
                    " | SSH (${sshServers.first().name}): ${log.output}"
                } else ""
                val directTest = aiClient.testProvider(newRecord)
                saveProvider(newRecord)
                directTest.fold(
                    onSuccess = { "Added and verified ${newRecord.name}: $it$sshCheck" },
                    onFailure = { "Added ${newRecord.name} (direct test: ${it.message})$sshCheck" }
                )
            }
            "test" -> {
                val p = findProvider() ?: return "Provider not found: $providerKey"
                val sshCheck = if (sshServers.isNotEmpty()) {
                    val cmd = "curl -sS -m 5 -o /dev/null -w \"HTTP %{http_code}\" \"${p.baseUrl.trimEnd('/')}/models\""
                    val log = sshManager.executeCommand(sshServers.first(), cmd, timeoutMs = 10_000)
                    "SSH (${sshServers.first().name}): ${log.output}\n"
                } else ""
                val direct = aiClient.testProvider(p)
                sshCheck + direct.fold(
                    onSuccess = { "Direct: $it" },
                    onFailure = { "Direct failed: ${it.message}" }
                )
            }
            "fetch_models" -> {
                val p = findProvider() ?: return "Provider not found: $providerKey"
                aiClient.fetchModels(p).fold(
                    onSuccess = { models ->
                        saveProvider(p.copy(cachedModels = models, modelId = p.modelId.ifBlank { models.firstOrNull().orEmpty() }))
                        "Fetched ${models.size} models for ${p.name}: ${models.take(20).joinToString(", ")}"
                    },
                    onFailure = { "Failed to fetch models for ${p.name}: ${it.message}" }
                )
            }
            "add_model" -> {
                val p = findProvider() ?: return "Provider not found: $providerKey"
                if (modelId.isEmpty()) return "model is required"
                addModelToProvider(p.id, modelId)
                "Added model '$modelId' to ${p.name}"
            }
            "remove_model" -> {
                val p = findProvider() ?: return "Provider not found: $providerKey"
                if (modelId.isEmpty()) return "model is required"
                removeModelFromProvider(p.id, modelId)
                "Removed model '$modelId' from ${p.name}"
            }
            "delete" -> {
                val p = findProvider() ?: return "Provider not found: $providerKey"
                if (p.category != ProviderCategory.CUSTOM) return "Only custom providers can be deleted"
                removeProvider(p.id)
                "Deleted custom provider ${p.name}"
            }
            else -> "Unknown provider_action: $action"
        }
    }

    private fun executeSkillAction(attrs: Map<String, String>): String {
        val action = attrs["action"].orEmpty().lowercase()
        val name = attrs["name"].orEmpty().trim()
        val desc = attrs["description"].orEmpty().trim()
        val instructions = attrs["instructions"].orEmpty().trim()
        val enabled = attrs["enabled"]?.toBooleanStrictOrNull()

        return when (action) {
            "list" -> if (_skills.value.isEmpty()) "No skills configured."
            else _skills.value.joinToString("\n") { "- ${it.name} (enabled=${it.enabled}): ${it.description}" }

            "add", "update" -> {
                if (name.isEmpty()) return "Skill name is required."
                val existing = _skills.value.firstOrNull { it.name.equals(name, ignoreCase = true) }
                val record = SkillRecord(
                    id = existing?.id ?: "skill-${UUID.randomUUID().toString().take(8)}",
                    name = name,
                    description = desc.ifEmpty { existing?.description.orEmpty() },
                    instructions = instructions.ifEmpty { existing?.instructions.orEmpty() },
                    enabled = enabled ?: existing?.enabled ?: true
                )
                saveSkill(record)
                "${if (existing == null) "Added" else "Updated"} skill '${record.name}'."
            }

            "toggle" -> {
                val existing = _skills.value.firstOrNull { it.name.equals(name, ignoreCase = true) }
                    ?: return "Skill not found: $name"
                val next = existing.copy(enabled = enabled ?: !existing.enabled)
                saveSkill(next)
                "Skill '${next.name}' is now ${if (next.enabled) "enabled" else "disabled"}."
            }

            "delete" -> {
                val existing = _skills.value.firstOrNull { it.name.equals(name, ignoreCase = true) }
                    ?: return "Skill not found: $name"
                removeSkill(existing.id)
                "Deleted skill '${existing.name}'."
            }

            else -> "Unknown skill_action: $action"
        }
    }

    private suspend fun executeMcpAction(attrs: Map<String, String>): String {
        val action = attrs["action"].orEmpty().lowercase()
        val name = attrs["name"].orEmpty().trim()
        val url = attrs["url"].orEmpty().trim()
        val auth = attrs["auth"].orEmpty().trim()
        val enabled = attrs["enabled"]?.toBooleanStrictOrNull()

        fun findMcp() = _mcpServers.value.firstOrNull {
            it.name.equals(name, ignoreCase = true) || it.id.equals(name, ignoreCase = true)
        }

        return when (action) {
            "list" -> if (_mcpServers.value.isEmpty()) "No MCP servers configured."
            else _mcpServers.value.joinToString("\n") { "- ${it.name} (${it.url}, enabled=${it.enabled}, tools=${it.cachedTools.size})" }

            "add" -> {
                if (url.isEmpty()) return "MCP server url is required."
                val record = McpServerRecord(
                    id = "mcp-${UUID.randomUUID().toString().take(8)}",
                    name = name.ifEmpty { "MCP Server" },
                    url = url,
                    authHeader = auth,
                    enabled = enabled ?: true
                )
                val toolsRes = mcpClient.listTools(record)
                val finalRecord = toolsRes.fold(
                    onSuccess = { tools -> record.copy(cachedTools = tools) },
                    onFailure = { record }
                )
                saveMcpServer(finalRecord)
                toolsRes.fold(
                    onSuccess = { tools -> "Added MCP server '${finalRecord.name}' with ${tools.size} tools." },
                    onFailure = { "Added MCP server '${finalRecord.name}' (tool discovery failed: ${it.message})." }
                )
            }

            "fetch_tools" -> {
                val existing = findMcp() ?: return "MCP server not found: $name"
                mcpClient.listTools(existing).fold(
                    onSuccess = { tools ->
                        saveMcpServer(existing.copy(cachedTools = tools))
                        "Fetched ${tools.size} tools from ${existing.name}: ${tools.joinToString(", ") { it.name }}"
                    },
                    onFailure = { "Failed to fetch tools from ${existing.name}: ${it.message}" }
                )
            }

            "toggle" -> {
                val existing = findMcp() ?: return "MCP server not found: $name"
                val next = existing.copy(enabled = enabled ?: !existing.enabled)
                saveMcpServer(next)
                "MCP server '${next.name}' is now ${if (next.enabled) "enabled" else "disabled"}."
            }

            "delete" -> {
                val existing = findMcp() ?: return "MCP server not found: $name"
                removeMcpServer(existing.id)
                "Deleted MCP server '${existing.name}'."
            }

            else -> "Unknown mcp_action: $action"
        }
    }

    fun stopGeneration() {
        generationCancelled = true
        activeCall?.cancel()
        activeCall = null
        _retryStatus.value = null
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
                    if (msg.id != messageId) msg else msg.copy(sshLogs = msg.sshLogs + log)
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
                    else msg.copy(sshLogs = msg.sshLogs.map { if (it.id == log.id) log else it })
                }
            )
        }
    }

    private fun appendToolLog(convId: String, messageId: String, log: ToolExecutionLog) {
        _conversations.value = _conversations.value.map { conv ->
            if (conv.id != convId) conv
            else conv.copy(
                messages = conv.messages.map { msg ->
                    if (msg.id != messageId) msg else msg.copy(toolLogs = msg.toolLogs + log)
                }
            )
        }
    }

    private fun updateToolLog(convId: String, messageId: String, log: ToolExecutionLog) {
        _conversations.value = _conversations.value.map { conv ->
            if (conv.id != convId) conv
            else conv.copy(
                messages = conv.messages.map { msg ->
                    if (msg.id != messageId) msg
                    else msg.copy(toolLogs = msg.toolLogs.map { if (it.id == log.id) log else it })
                }
            )
        }
    }

    private fun setAssistantError(convId: String, messageId: String, errorText: String) {
        _conversations.value = _conversations.value.map { conv ->
            if (conv.id != convId) conv
            else conv.copy(
                messages = conv.messages.map { msg ->
                    if (msg.id != messageId) msg else msg.copy(error = errorText)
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
        modelId: String,
        cachedModels: List<String> = emptyList()
    ) {
        val mergedModels = (cachedModels + modelId.trim()).filter { it.isNotBlank() }.distinct()
        val record = ProviderRecord(
            id = "custom-${UUID.randomUUID().toString().take(8)}",
            kind = "custom",
            name = name.trim().ifEmpty { "Custom Provider" },
            category = ProviderCategory.CUSTOM,
            protocol = protocol,
            baseUrl = baseUrl.trim(),
            apiKey = apiKey.trim(),
            modelId = modelId.trim().ifEmpty { mergedModels.firstOrNull().orEmpty() },
            enabled = true,
            requiresApiKey = apiKey.isNotBlank(),
            summary = baseUrl.trim(),
            cachedModels = mergedModels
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

    fun testProvider(provider: ProviderRecord) {
        if (provider.id in _fetchingProviderIds.value) return
        _fetchingProviderIds.value = _fetchingProviderIds.value + provider.id
        _providerNotice.value = null

        viewModelScope.launch {
            val sshList = uiState.value.enabledSshServers
            val sshNote = if (sshList.isNotEmpty()) {
                val target = sshList.first()
                val cmd = "curl -sS -m 5 -o /dev/null -w \"HTTP %{http_code}\" \"${provider.baseUrl.trimEnd('/')}/models\""
                val log = sshManager.executeCommand(target, cmd, timeoutMs = 10_000)
                " | SSH (${target.name}): ${log.output}"
            } else ""

            val result = aiClient.testProvider(provider)
            result.onSuccess { msg ->
                _providerNotice.value = "$msg$sshNote"
            }.onFailure { err ->
                _providerNotice.value = "Test failed: ${err.message}$sshNote"
            }
            _fetchingProviderIds.value = _fetchingProviderIds.value - provider.id
        }
    }

    fun fetchModelsForDraft(
        provider: ProviderRecord,
        onModelsFetched: (List<String>) -> Unit
    ) {
        if (provider.id in _fetchingProviderIds.value) return
        _fetchingProviderIds.value = _fetchingProviderIds.value + provider.id
        _providerNotice.value = null

        viewModelScope.launch {
            val result = aiClient.fetchModels(provider)
            result.onSuccess { models ->
                onModelsFetched(models)
                _providerNotice.value = "Fetched ${models.size} models from ${provider.name.ifBlank { "endpoint" }}"
            }.onFailure { err ->
                _providerNotice.value = "Failed to fetch models: ${err.message}"
            }
            _fetchingProviderIds.value = _fetchingProviderIds.value - provider.id
        }
    }

    fun addModelToProvider(providerId: String, modelId: String) {
        val clean = modelId.trim()
        if (clean.isEmpty()) return
        val updated = _providers.value.map { p ->
            if (p.id != providerId) p
            else p.copy(
                cachedModels = (p.cachedModels + clean).distinct(),
                modelId = p.modelId.ifBlank { clean }
            )
        }
        _providers.value = updated
        store.saveProviders(updated)
    }

    fun removeModelFromProvider(providerId: String, modelId: String) {
        val updated = _providers.value.map { p ->
            if (p.id != providerId) p
            else {
                val nextModels = p.cachedModels.filterNot { it == modelId }
                val nextDefault = if (p.modelId == modelId) nextModels.firstOrNull().orEmpty() else p.modelId
                p.copy(cachedModels = nextModels, modelId = nextDefault)
            }
        }
        _providers.value = updated
        store.saveProviders(updated)
    }

    fun resetPresetProvider(providerId: String) {
        val preset = ProviderCatalog.defaultPresets.firstOrNull { it.id == providerId } ?: return
        saveProvider(preset)
        _providerNotice.value = "Reset ${preset.name} to defaults"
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

    fun saveSkill(record: SkillRecord) {
        val exists = _skills.value.any { it.id == record.id }
        val updated = if (exists) {
            _skills.value.map { if (it.id == record.id) record else it }
        } else {
            _skills.value + record
        }
        _skills.value = updated
        store.saveSkills(updated)
    }

    fun removeSkill(id: String) {
        val updated = _skills.value.filterNot { it.id == id }
        _skills.value = updated
        store.saveSkills(updated)
    }

    fun saveMcpServer(record: McpServerRecord) {
        val exists = _mcpServers.value.any { it.id == record.id }
        val updated = if (exists) {
            _mcpServers.value.map { if (it.id == record.id) record else it }
        } else {
            _mcpServers.value + record
        }
        _mcpServers.value = updated
        store.saveMcpServers(updated)
    }

    fun removeMcpServer(id: String) {
        val updated = _mcpServers.value.filterNot { it.id == id }
        _mcpServers.value = updated
        store.saveMcpServers(updated)
    }

    fun fetchMcpTools(server: McpServerRecord) {
        if (server.id in _fetchingMcpIds.value) return
        _fetchingMcpIds.value = _fetchingMcpIds.value + server.id
        _mcpNotice.value = null

        viewModelScope.launch {
            mcpClient.listTools(server).onSuccess { tools ->
                saveMcpServer(server.copy(cachedTools = tools))
                _mcpNotice.value = "Fetched ${tools.size} tools from ${server.name}"
            }.onFailure { err ->
                _mcpNotice.value = "MCP fetch failed (${server.name}): ${err.message}"
            }
            _fetchingMcpIds.value = _fetchingMcpIds.value - server.id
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
