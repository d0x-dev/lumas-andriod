package com.lumas.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lumas.app.data.AppSettings
import com.lumas.app.data.ChatMessage
import com.lumas.app.data.ChatRole
import com.lumas.app.data.Conversation
import com.lumas.app.data.LumasStore
import com.lumas.app.data.ModelOption
import com.lumas.app.data.ProviderCategory
import com.lumas.app.data.ProviderProtocol
import com.lumas.app.data.ProviderRecord
import com.lumas.app.network.LumasAiClient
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
    PROVIDERS
}

data class LumasUiState(
    val page: AppPage = AppPage.CHAT,
    val providers: List<ProviderRecord> = emptyList(),
    val conversations: List<Conversation> = emptyList(),
    val activeConversationId: String? = null,
    val settings: AppSettings = AppSettings(),
    val isGenerating: Boolean = false,
    val fetchingProviderIds: Set<String> = emptySet(),
    val providerNotice: String? = null
) {
    val activeConversation: Conversation?
        get() = conversations.firstOrNull { it.id == activeConversationId }

    val enabledProviders: List<ProviderRecord>
        get() = providers.filter { it.enabled }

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

    private val _page = MutableStateFlow(AppPage.CHAT)
    private val _providers = MutableStateFlow(store.loadProviders())
    private val _conversations = MutableStateFlow(store.loadConversations())
    private val _activeConversationId = MutableStateFlow<String?>(null)
    private val _settings = MutableStateFlow(store.loadSettings())
    private val _isGenerating = MutableStateFlow(false)
    private val _fetchingProviderIds = MutableStateFlow<Set<String>>(emptySet())
    private val _providerNotice = MutableStateFlow<String?>(null)

    private var activeCall: Call? = null

    val uiState: StateFlow<LumasUiState> = combine(
        _page,
        _providers,
        _conversations,
        _activeConversationId,
        _settings,
        _isGenerating,
        _fetchingProviderIds,
        _providerNotice
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        LumasUiState(
            page = values[0] as AppPage,
            providers = values[1] as List<ProviderRecord>,
            conversations = values[2] as List<Conversation>,
            activeConversationId = values[3] as String?,
            settings = values[4] as AppSettings,
            isGenerating = values[5] as Boolean,
            fetchingProviderIds = values[6] as Set<String>,
            providerNotice = values[7] as String?
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, LumasUiState())

    fun navigateTo(page: AppPage) {
        _page.value = page
    }

    fun clearNotice() {
        _providerNotice.value = null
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

    fun renameConversation(id: String, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        val updated = _conversations.value.map {
            if (it.id == id) it.copy(title = clean) else it
        }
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

    fun sendMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || _isGenerating.value) return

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
            content = text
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
        val convTitle = existingConv?.title ?: text.take(42).let {
            if (text.length > 42) "$it…" else it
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
        store.saveConversations(updatedList)

        activeCall = aiClient.startStreamChat(
            provider = provider,
            modelId = modelOption.modelId,
            messages = historyForRequest,
            systemPrompt = state.settings.systemPrompt,
            onDelta = { contentDelta, reasoningDelta ->
                appendAssistantDelta(convId, assistantMessageId, contentDelta, reasoningDelta)
            },
            onComplete = {
                _isGenerating.value = false
                activeCall = null
                store.saveConversations(_conversations.value)
            },
            onError = { errMsg ->
                setAssistantError(convId, assistantMessageId, errMsg)
                _isGenerating.value = false
                activeCall = null
                store.saveConversations(_conversations.value)
            }
        )
    }

    fun stopGeneration() {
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

    fun updateSettings(userName: String, systemPrompt: String, darkTheme: Boolean) {
        val updated = _settings.value.copy(
            userName = userName.trim(),
            systemPrompt = systemPrompt.trim(),
            darkTheme = darkTheme
        )
        _settings.value = updated
        store.saveSettings(updated)
    }

    fun toggleTheme() {
        val current = _settings.value
        updateSettings(current.userName, current.systemPrompt, !current.darkTheme)
    }
}
