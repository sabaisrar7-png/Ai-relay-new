package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiProvider
import com.example.data.ChatMessage
import com.example.data.CompareColumn
import com.example.data.GeminiAiRepository
import com.example.data.GeminiMode
import com.example.data.GeminiTaskMode
import com.example.data.InferenceEngine
import com.example.data.LocalKeyVault
import com.example.data.MessageRole
import com.example.data.OpenRouterMissingKeyException
import com.example.data.OpenRouterModel
import com.example.data.OpenRouterModelCatalog
import com.example.data.OpenRouterPaymentRequiredException
import com.example.data.OpenRouterRepository
import com.example.data.ReasoningEffort
import com.example.data.SessionUsage
import com.example.data.UsageMetrics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class ChatUiState(
    val activeProvider: AiProvider = AiProvider.GEMINI,
    val activeCustomTabId: String? = null,
    val freeRoutersEnabled: Boolean = false,
    val selectedEngine: InferenceEngine = InferenceEngine.GEMINI_FIREBASE,
    val selectedGeminiMode: GeminiMode = GeminiMode.BALANCED,
    val geminiTaskMode: GeminiTaskMode = GeminiTaskMode.CHAT,
    val effort: ReasoningEffort = ReasoningEffort.MEDIUM,
    val selectedOpenRouterModelId: String = OpenRouterModelCatalog.multiProviderModels.first().id,
    val promptInput: String = "",
    val lastRelayedPrompt: String = "",
    val messages: List<ChatMessage> = emptyList(),
    val isAnyStreaming: Boolean = false,
    val relayOrder: List<AiProvider> = AiProvider.webViewProviders,
    val blockedBanner: String? = null,
    val statusNotice: String? = null,
    val availableModels: List<OpenRouterModel> = OpenRouterModelCatalog.allChatModels,
    val isLoadingModels: Boolean = false,
    val isLiveModelsSynced: Boolean = false,
    val sessionUsage: SessionUsage = SessionUsage()
)

class ChatRelayViewModel(
    private val geminiRepo: GeminiAiRepository,
    private val openRouterRepo: OpenRouterRepository,
    private val keyVault: LocalKeyVault,
    private val isFirebaseConfigured: Boolean = true,
    initialFreeRoutersEnabled: Boolean = false
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ChatUiState(
            freeRoutersEnabled = initialFreeRoutersEnabled,
            selectedEngine = if (isFirebaseConfigured) {
                InferenceEngine.GEMINI_FIREBASE
            } else {
                InferenceEngine.OPENROUTER
            },
            selectedOpenRouterModelId = if (initialFreeRoutersEnabled) {
                OpenRouterModelCatalog.GEMMA_4_FREE
            } else {
                OpenRouterModelCatalog.multiProviderModels.first().id
            }
        )
    )
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private val activeJobs = mutableListOf<Job>()

    init {
        refreshAvailableModels()
    }

    fun refreshAvailableModels() {
        if (_uiState.value.isLoadingModels) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingModels = true) }
            openRouterRepo.fetchAvailableModels()
                .onSuccess { liveModels ->
                    _uiState.update {
                        it.copy(
                            availableModels = liveModels,
                            isLoadingModels = false,
                            isLiveModelsSynced = true
                        )
                    }
                }
                .onFailure {
                    _uiState.update { it.copy(isLoadingModels = false) }
                }
        }
    }

    fun setFreeRoutersEnabled(enabled: Boolean) {
        _uiState.update { state ->
            val modelIsFree = state.selectedOpenRouterModelId.endsWith(":free")
            val nextModelId = when {
                !enabled && modelIsFree -> OpenRouterModelCatalog.multiProviderModels.first().id
                enabled && state.selectedOpenRouterModelId.isBlank() -> OpenRouterModelCatalog.GEMMA_4_FREE
                else -> state.selectedOpenRouterModelId
            }
            val nextEngine = if (!enabled && modelIsFree && isFirebaseConfigured) {
                InferenceEngine.GEMINI_FIREBASE
            } else {
                state.selectedEngine
            }
            state.copy(
                freeRoutersEnabled = enabled,
                selectedOpenRouterModelId = nextModelId,
                selectedEngine = nextEngine
            )
        }
    }

    fun applySyncedDefaults(
        geminiMode: GeminiMode,
        defaultProvider: AiProvider,
        defaultOpenRouterModelId: String,
        relayOrder: List<AiProvider>
    ) {
        _uiState.update { state ->
            val fallbackModel = if (state.freeRoutersEnabled) {
                OpenRouterModelCatalog.GEMMA_4_FREE
            } else {
                OpenRouterModelCatalog.multiProviderModels.first().id
            }
            val resolvedModel = when {
                defaultOpenRouterModelId.isBlank() -> fallbackModel
                !state.freeRoutersEnabled && defaultOpenRouterModelId.endsWith(":free") -> fallbackModel
                else -> defaultOpenRouterModelId
            }
            state.copy(
                selectedGeminiMode = geminiMode,
                activeProvider = if (state.messages.isEmpty()) defaultProvider else state.activeProvider,
                selectedOpenRouterModelId = resolvedModel,
                relayOrder = relayOrder.ifEmpty { AiProvider.webViewProviders }
            )
        }
    }

    fun selectProvider(provider: AiProvider) {
        _uiState.update { it.copy(activeProvider = provider, activeCustomTabId = null, blockedBanner = null) }
    }

    fun selectCustomTab(tabId: String) {
        _uiState.update { it.copy(activeCustomTabId = tabId, blockedBanner = null) }
    }

    fun selectEngine(engine: InferenceEngine) {
        _uiState.update {
            it.copy(
                selectedEngine = engine,
                activeProvider = AiProvider.GEMINI,
                activeCustomTabId = null,
                statusNotice = null
            )
        }
    }

    fun selectGeminiMode(mode: GeminiMode) {
        _uiState.update { it.copy(selectedGeminiMode = mode) }
    }

    fun selectGeminiTaskMode(mode: GeminiTaskMode) {
        _uiState.update { it.copy(geminiTaskMode = mode) }
    }

    fun selectEffort(effort: ReasoningEffort) {
        _uiState.update { it.copy(effort = effort) }
    }

    fun resetSessionUsage() {
        _uiState.update { it.copy(sessionUsage = SessionUsage()) }
    }

    fun selectOpenRouterModel(modelId: String) {
        if (!_uiState.value.freeRoutersEnabled && modelId.endsWith(":free")) return
        _uiState.update {
            it.copy(
                selectedOpenRouterModelId = modelId,
                selectedEngine = InferenceEngine.OPENROUTER,
                activeProvider = AiProvider.GEMINI,
                activeCustomTabId = null
            )
        }
    }

    fun updatePromptInput(text: String) {
        _uiState.update { it.copy(promptInput = text) }
    }

    fun recordRelayedPrompt(text: String) {
        if (text.isNotBlank()) {
            _uiState.update { it.copy(lastRelayedPrompt = text.trim()) }
        }
    }

    fun showBlockedBanner(message: String) {
        _uiState.update { it.copy(blockedBanner = message) }
    }

    fun dismissBanners() {
        _uiState.update { it.copy(blockedBanner = null, statusNotice = null) }
    }

    fun showNotice(message: String) {
        _uiState.update { it.copy(statusNotice = message) }
    }

    fun advanceRelayProvider(): AiProvider {
        val state = _uiState.value
        val order = state.relayOrder.ifEmpty { AiProvider.webViewProviders }
        val currentIdx = order.indexOf(state.activeProvider)
        val next = if (currentIdx == -1) order.first() else order[(currentIdx + 1) % order.size]
        _uiState.update { it.copy(activeProvider = next, activeCustomTabId = null, blockedBanner = null) }
        return next
    }

    fun stopAllStreams() {
        activeJobs.forEach { it.cancel() }
        activeJobs.clear()
        _uiState.update { state ->
            state.copy(
                isAnyStreaming = false,
                messages = state.messages.map { msg ->
                    msg.copy(
                        isStreaming = false,
                        compareColumns = msg.compareColumns.map { it.copy(isStreaming = false) }
                    )
                }
            )
        }
    }

    fun clearHistory() {
        stopAllStreams()
        _uiState.update { it.copy(messages = emptyList()) }
    }

    fun inferWebProviderForModel(modelId: String): AiProvider = when {
        modelId.startsWith("anthropic/") -> AiProvider.CLAUDE
        modelId.startsWith("openai/") -> AiProvider.CHATGPT
        modelId.startsWith("deepseek/") -> AiProvider.DEEPSEEK
        modelId.startsWith("x-ai/") -> AiProvider.GROK
        modelId.startsWith("qwen/") -> AiProvider.QWEN
        else -> AiProvider.GEMINI
    }

    fun saveRelayReply(messageId: String, replyText: String) {
        val clean = replyText.trim()
        if (clean.isEmpty()) return
        val existingMsg = _uiState.value.messages.firstOrNull { it.id == messageId } ?: return
        val promptForEstimate = _uiState.value.messages
            .takeWhile { it.id != messageId }
            .lastOrNull { it.role == MessageRole.USER }
            ?.text
            .orEmpty()
        val usage = UsageMetrics.estimateFromText(promptForEstimate, clean)
        updateAssistantMessage(messageId) {
            it.copy(
                text = clean,
                relayProvider = null,
                isStreaming = false,
                error = null,
                usage = usage
            )
        }
        recordUsage(existingMsg.providerLabel, usage)
        showNotice("Saved reply into your All-in-One thread.")
    }

    fun sendPrompt(
        onKeylessWebRelay: (provider: AiProvider, contextualPrompt: String, modelLabel: String) -> Unit = { _, _, _ -> }
    ) {
        val prompt = _uiState.value.promptInput.trim()
        if (prompt.isEmpty()) return

        stopAllStreams()
        val userMsgId = UUID.randomUUID().toString()
        val assistantMsgId = UUID.randomUUID().toString()
        val state = _uiState.value

        val useOpenRouter = state.selectedEngine == InferenceEngine.OPENROUTER
        if (useOpenRouter && state.selectedOpenRouterModelId.endsWith(":free") && !state.freeRoutersEnabled) {
            showNotice("Free agent routers are turned OFF. Enable them in Settings or pick a connected AI tab above.")
            return
        }
        val targetModelId = if (useOpenRouter) {
            state.selectedOpenRouterModelId
        } else {
            state.selectedGeminiMode.modelId
        }
        val providerLabel = if (useOpenRouter) {
            OpenRouterModelCatalog.findById(targetModelId, state.availableModels).label
        } else {
            "Gemini (${state.selectedGeminiMode.displayName})"
        }

        val priorHistory = state.messages
            .filter {
                it.error == null &&
                    it.text.isNotBlank() &&
                    it.relayProvider == null &&
                    (it.role == MessageRole.USER || it.role == MessageRole.ASSISTANT)
            }
            .takeLast(6)
            .map { msg ->
                val role = if (msg.role == MessageRole.USER) "user" else "assistant"
                role to msg.text
            }

        val contextualPrompt = if (priorHistory.isEmpty()) {
            prompt
        } else {
            val transcript = priorHistory.joinToString("\n") { (role, text) ->
                val speaker = if (role == "user") "User" else "Assistant"
                "$speaker: ${text.take(1200)}"
            }
            "Conversation so far:\n$transcript\n\nUser: $prompt"
        }

        val isTaskModeActive = !useOpenRouter && state.geminiTaskMode == GeminiTaskMode.TASK
        val taskEnhancedPrompt = if (isTaskModeActive) {
            "Task Mode — respond with a concise Goal Summary, numbered [ ] Action Checklist, Key Risks, and Immediate Next Action:\n\n$contextualPrompt"
        } else {
            contextualPrompt
        }

        // Keyless Web Relay mode: works without ANY API key by routing to the user's logged-in web account!
        val needsKeylessRelay =
            (useOpenRouter && !keyVault.hasOpenRouterKey.value) ||
                (!useOpenRouter && !isFirebaseConfigured)

        if (needsKeylessRelay) {
            val targetProvider = if (useOpenRouter) inferWebProviderForModel(targetModelId) else AiProvider.GEMINI
            val handoffText = if (targetProvider == AiProvider.GEMINI) {
                "Prompt copied for $providerLabel. Open Gemini in your browser tab (no API key needed), paste it, and tap Save Reply to keep the whole chat together here."
            } else {
                "Prompt copied for $providerLabel. Tap Open ${targetProvider.displayName} below to paste into your signed-in tab (no API key needed), then tap Save Reply to keep your thread together."
            }
            _uiState.update {
                it.copy(
                    activeProvider = AiProvider.GEMINI,
                    activeCustomTabId = null,
                    promptInput = "",
                    lastRelayedPrompt = prompt,
                    isAnyStreaming = false,
                    statusNotice = "Copied prompt — ready for ${targetProvider.displayName} (no API key needed).",
                    messages = it.messages + listOf(
                        ChatMessage(id = userMsgId, role = MessageRole.USER, text = prompt),
                        ChatMessage(
                            id = assistantMsgId,
                            role = MessageRole.ASSISTANT,
                            providerLabel = providerLabel,
                            modelId = targetModelId,
                            text = handoffText,
                            relayProvider = targetProvider,
                            isTaskMode = isTaskModeActive,
                            effort = state.effort,
                            isStreaming = false
                        )
                    )
                )
            }
            onKeylessWebRelay(targetProvider, taskEnhancedPrompt, providerLabel)
            return
        }

        _uiState.update {
            it.copy(
                activeProvider = AiProvider.GEMINI,
                activeCustomTabId = null,
                promptInput = "",
                lastRelayedPrompt = prompt,
                isAnyStreaming = true,
                statusNotice = null,
                messages = it.messages + listOf(
                    ChatMessage(id = userMsgId, role = MessageRole.USER, text = prompt),
                    ChatMessage(
                        id = assistantMsgId,
                        role = MessageRole.ASSISTANT,
                        providerLabel = providerLabel,
                        modelId = targetModelId,
                        isTaskMode = isTaskModeActive,
                        effort = state.effort,
                        isStreaming = true
                    )
                )
            )
        }

        val startedAtMs = System.currentTimeMillis()
        var reportedUsage: UsageMetrics? = null
        val job = viewModelScope.launch {
            try {
                if (useOpenRouter) {
                    val resultText = openRouterRepo.streamChat(
                        prompt = prompt,
                        modelId = targetModelId,
                        maxTokens = maxOf(
                            OpenRouterModelCatalog.findById(targetModelId, state.availableModels).maxTokensCap,
                            state.effort.maxTokens
                        ),
                        history = priorHistory,
                        effort = state.effort,
                        onUsage = { metrics -> reportedUsage = metrics }
                    ) { accumulated ->
                        updateAssistantMessage(assistantMsgId) {
                            it.copy(text = accumulated, isStreaming = true, error = null)
                        }
                    }
                    val elapsed = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(1L)
                    val finalUsage = reportedUsage ?: UsageMetrics.estimateFromText(contextualPrompt, resultText)
                    updateAssistantMessage(assistantMsgId) {
                        it.copy(
                            text = resultText,
                            isStreaming = false,
                            error = null,
                            usage = finalUsage,
                            elapsedMs = elapsed
                        )
                    }
                    recordUsage(providerLabel, finalUsage)
                } else {
                    val resultText = geminiRepo.streamPrompt(
                        prompt = contextualPrompt,
                        mode = state.selectedGeminiMode,
                        effort = state.effort,
                        taskMode = state.geminiTaskMode
                    ) { accumulated, activeModel ->
                        updateAssistantMessage(assistantMsgId) {
                            it.copy(text = accumulated, modelId = activeModel, isStreaming = true, error = null)
                        }
                    }
                    val elapsed = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(1L)
                    val finalUsage = UsageMetrics.estimateFromText(taskEnhancedPrompt, resultText)
                    updateAssistantMessage(assistantMsgId) {
                        it.copy(
                            text = resultText,
                            isStreaming = false,
                            error = null,
                            usage = finalUsage,
                            elapsedMs = elapsed
                        )
                    }
                    recordUsage("Gemini", finalUsage)
                }
            } catch (e: OpenRouterMissingKeyException) {
                updateAssistantMessage(assistantMsgId) {
                    it.copy(
                        isStreaming = false,
                        error = "Your saved OpenRouter key could not be unlocked. Re-enter it in Settings or switch to a web tab."
                    )
                }
            } catch (e: OpenRouterPaymentRequiredException) {
                updateAssistantMessage(assistantMsgId) {
                    it.copy(
                        isStreaming = false,
                        error = e.message ?: "HTTP 402: Credits required. Switch to a $0 :free model.",
                        isPaymentRequired402 = true
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                updateAssistantMessage(assistantMsgId) {
                    it.copy(
                        isStreaming = false,
                        error = e.localizedMessage ?: "Generation failed."
                    )
                }
            } finally {
                _uiState.update { it.copy(isAnyStreaming = false) }
            }
        }
        activeJobs.add(job)
    }

    fun switchToFreeModelAndRetry(failedMessageId: String) {
        if (!_uiState.value.freeRoutersEnabled) {
            showNotice("Enable Free Agent Routers in Settings to use $0 fallback models.")
            return
        }
        val state = _uiState.value
        val failedIdx = state.messages.indexOfFirst { it.id == failedMessageId }
        val priorPrompt = if (failedIdx > 0) {
            state.messages.take(failedIdx).lastOrNull { it.role == MessageRole.USER }?.text
        } else {
            state.lastRelayedPrompt
        }
        selectOpenRouterModel(OpenRouterModelCatalog.GEMMA_4_FREE)
        if (!priorPrompt.isNullOrBlank()) {
            _uiState.update { it.copy(promptInput = priorPrompt) }
            sendPrompt()
        }
    }

    /**
     * Runs 3 parallel streams side-by-side:
     * - When Free Agent Routers are enabled and an optional OpenRouter key is stored locally:
     *   streams Gemma 4 31B, GLM 5.3, and Nemotron 3 Ultra ($0 :free) in parallel.
     * - Otherwise: streams 3 distinct Gemini angles (Concise, Analytical, Creative) via Firebase AI Logic.
     */
    fun runTripleCompare() {
        val prompt = _uiState.value.promptInput.trim().ifEmpty { _uiState.value.lastRelayedPrompt }
        if (prompt.isEmpty()) {
            showNotice("Enter a prompt first to run 3× compare.")
            return
        }

        stopAllStreams()
        val hasOpenRouter = _uiState.value.freeRoutersEnabled && keyVault.hasOpenRouterKey.value
        if (!hasOpenRouter && !isFirebaseConfigured) {
            showNotice("Enable Free Agent Routers and add an OpenRouter key in Settings, or add google-services.json for Gemini.")
            return
        }
        val userMsgId = UUID.randomUUID().toString()
        val compareMsgId = UUID.randomUUID().toString()

        val initialCols = if (hasOpenRouter) {
            OpenRouterModelCatalog.tripleCompareDefaults.map { model ->
                CompareColumn(
                    id = UUID.randomUUID().toString(),
                    label = model.label,
                    modelId = model.id,
                    isFreeBadge = true,
                    isStreaming = true
                )
            }
        } else {
            listOf(
                CompareColumn(UUID.randomUUID().toString(), "Concise", GeminiMode.FAST.modelId, false, isStreaming = true),
                CompareColumn(UUID.randomUUID().toString(), "Deep Dive", GeminiMode.BALANCED.modelId, false, isStreaming = true),
                CompareColumn(UUID.randomUUID().toString(), "Creative", GeminiMode.BALANCED.modelId, false, isStreaming = true)
            )
        }

        _uiState.update {
            it.copy(
                activeProvider = AiProvider.GEMINI,
                activeCustomTabId = null,
                promptInput = "",
                lastRelayedPrompt = prompt,
                isAnyStreaming = true,
                statusNotice = if (hasOpenRouter) {
                    "Streaming 3 verified $0 :free OpenRouter models in parallel."
                } else {
                    "Running 3 Gemini angles in parallel."
                },
                messages = it.messages + listOf(
                    ChatMessage(id = userMsgId, role = MessageRole.USER, text = prompt),
                    ChatMessage(
                        id = compareMsgId,
                        role = MessageRole.COMPARE,
                        providerLabel = if (hasOpenRouter) "3× $0 Compare" else "3× Gemini Compare",
                        isStreaming = true,
                        compareColumns = initialCols
                    )
                )
            )
        }

        val pendingCount = java.util.concurrent.atomic.AtomicInteger(initialCols.size)

        initialCols.forEachIndexed { index, col ->
            val job = viewModelScope.launch {
                try {
                    if (hasOpenRouter) {
                        val finalStr = openRouterRepo.streamChat(
                            prompt = prompt,
                            modelId = col.modelId,
                            maxTokens = 768
                        ) { accumulated ->
                            updateCompareColumn(compareMsgId, col.id) {
                                it.copy(text = accumulated, isStreaming = true, error = null)
                            }
                        }
                        updateCompareColumn(compareMsgId, col.id) {
                            it.copy(text = finalStr, isStreaming = false, error = null)
                        }
                    } else {
                        val anglePrompt = when (index) {
                            0 -> "Answer concisely in 3-5 crisp bullet points:\n$prompt"
                            1 -> "Provide a thorough, structured technical analysis:\n$prompt"
                            else -> "Give a creative, lateral, memorable perspective:\n$prompt"
                        }
                        val mode = if (index == 0) GeminiMode.FAST else GeminiMode.BALANCED
                        val finalStr = geminiRepo.streamPrompt(
                            prompt = anglePrompt,
                            mode = mode
                        ) { accumulated, activeModel ->
                            updateCompareColumn(compareMsgId, col.id) {
                                it.copy(text = accumulated, modelId = activeModel, isStreaming = true, error = null)
                            }
                        }
                        updateCompareColumn(compareMsgId, col.id) {
                            it.copy(text = finalStr, isStreaming = false, error = null)
                        }
                    }
                } catch (e: OpenRouterPaymentRequiredException) {
                    updateCompareColumn(compareMsgId, col.id) {
                        it.copy(
                            isStreaming = false,
                            error = e.message ?: "HTTP 402",
                            isPaymentRequired402 = true
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    updateCompareColumn(compareMsgId, col.id) {
                        it.copy(
                            isStreaming = false,
                            error = e.localizedMessage ?: "Failed"
                        )
                    }
                } finally {
                    if (pendingCount.decrementAndGet() <= 0) {
                        updateAssistantMessage(compareMsgId) { it.copy(isStreaming = false) }
                        _uiState.update { it.copy(isAnyStreaming = false) }
                    }
                }
            }
            activeJobs.add(job)
        }
    }

    private fun recordUsage(providerKey: String, usage: UsageMetrics) {
        _uiState.update { state ->
            val prev = state.sessionUsage
            val existing = prev.byProvider[providerKey] ?: 0
            val allExact = if (prev.totalMessages == 0) usage.isExact else prev.hasExactCount && usage.isExact
            state.copy(
                sessionUsage = prev.copy(
                    totalMessages = prev.totalMessages + 1,
                    totalPromptTokens = prev.totalPromptTokens + usage.promptTokens,
                    totalCompletionTokens = prev.totalCompletionTokens + usage.completionTokens,
                    hasExactCount = allExact,
                    byProvider = prev.byProvider + (providerKey to (existing + usage.totalTokens))
                )
            )
        }
    }

    private fun updateAssistantMessage(msgId: String, transform: (ChatMessage) -> ChatMessage) {
        _uiState.update { state ->
            state.copy(
                messages = state.messages.map { if (it.id == msgId) transform(it) else it }
            )
        }
    }

    private fun updateCompareColumn(
        msgId: String,
        colId: String,
        transform: (CompareColumn) -> CompareColumn
    ) {
        updateAssistantMessage(msgId) { msg ->
            msg.copy(
                compareColumns = msg.compareColumns.map { if (it.id == colId) transform(it) else it }
            )
        }
    }
}
