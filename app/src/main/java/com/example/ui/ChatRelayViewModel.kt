package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiProvider
import com.example.data.ChatMessage
import com.example.data.CompareColumn
import com.example.data.GeminiAiRepository
import com.example.data.GeminiMode
import com.example.data.InferenceEngine
import com.example.data.LocalKeyVault
import com.example.data.MessageRole
import com.example.data.OpenRouterModelCatalog
import com.example.data.OpenRouterPaymentRequiredException
import com.example.data.OpenRouterRepository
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
    val selectedEngine: InferenceEngine = InferenceEngine.GEMINI_FIREBASE,
    val selectedGeminiMode: GeminiMode = GeminiMode.BALANCED,
    val selectedOpenRouterModelId: String = OpenRouterModelCatalog.GEMMA_4_FREE,
    val promptInput: String = "",
    val lastRelayedPrompt: String = "",
    val messages: List<ChatMessage> = emptyList(),
    val isAnyStreaming: Boolean = false,
    val relayOrder: List<AiProvider> = AiProvider.webViewProviders,
    val blockedBanner: String? = null,
    val statusNotice: String? = null
)

class ChatRelayViewModel(
    private val geminiRepo: GeminiAiRepository,
    private val openRouterRepo: OpenRouterRepository,
    private val keyVault: LocalKeyVault,
    private val isFirebaseConfigured: Boolean = true
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ChatUiState(
            selectedEngine = if (isFirebaseConfigured) {
                InferenceEngine.GEMINI_FIREBASE
            } else {
                InferenceEngine.OPENROUTER
            }
        )
    )
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private val activeJobs = mutableListOf<Job>()

    fun applySyncedDefaults(
        geminiMode: GeminiMode,
        defaultProvider: AiProvider,
        defaultOpenRouterModelId: String,
        relayOrder: List<AiProvider>
    ) {
        _uiState.update {
            it.copy(
                selectedGeminiMode = geminiMode,
                activeProvider = if (it.messages.isEmpty()) defaultProvider else it.activeProvider,
                selectedOpenRouterModelId = defaultOpenRouterModelId.ifBlank { OpenRouterModelCatalog.GEMMA_4_FREE },
                relayOrder = relayOrder.ifEmpty { AiProvider.webViewProviders }
            )
        }
    }

    fun selectProvider(provider: AiProvider) {
        _uiState.update { it.copy(activeProvider = provider, blockedBanner = null) }
    }

    fun selectEngine(engine: InferenceEngine) {
        _uiState.update {
            it.copy(
                selectedEngine = engine,
                activeProvider = AiProvider.GEMINI,
                statusNotice = null
            )
        }
    }

    fun selectGeminiMode(mode: GeminiMode) {
        _uiState.update { it.copy(selectedGeminiMode = mode) }
    }

    fun selectOpenRouterModel(modelId: String) {
        _uiState.update {
            it.copy(
                selectedOpenRouterModelId = modelId,
                selectedEngine = InferenceEngine.OPENROUTER,
                activeProvider = AiProvider.GEMINI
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
        _uiState.update { it.copy(activeProvider = next, blockedBanner = null) }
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

    fun sendPrompt() {
        val prompt = _uiState.value.promptInput.trim()
        if (prompt.isEmpty()) return

        stopAllStreams()
        val userMsgId = UUID.randomUUID().toString()
        val assistantMsgId = UUID.randomUUID().toString()
        val state = _uiState.value

        val useOpenRouter = state.selectedEngine == InferenceEngine.OPENROUTER
        val targetModelId = if (useOpenRouter) {
            state.selectedOpenRouterModelId
        } else {
            state.selectedGeminiMode.modelId
        }
        val providerLabel = if (useOpenRouter) {
            OpenRouterModelCatalog.findById(targetModelId).label
        } else {
            "Gemini (${state.selectedGeminiMode.displayName})"
        }

        _uiState.update {
            it.copy(
                activeProvider = AiProvider.GEMINI,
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
                        isStreaming = true
                    )
                )
            )
        }

        val job = viewModelScope.launch {
            try {
                if (useOpenRouter) {
                    val resultText = openRouterRepo.streamChat(
                        prompt = prompt,
                        modelId = targetModelId,
                        maxTokens = OpenRouterModelCatalog.findById(targetModelId).maxTokensCap
                    ) { accumulated ->
                        updateAssistantMessage(assistantMsgId) {
                            it.copy(text = accumulated, isStreaming = true, error = null)
                        }
                    }
                    updateAssistantMessage(assistantMsgId) {
                        it.copy(text = resultText, isStreaming = false, error = null)
                    }
                } else {
                    val resultText = geminiRepo.streamPrompt(
                        prompt = prompt,
                        mode = state.selectedGeminiMode
                    ) { accumulated, activeModel ->
                        updateAssistantMessage(assistantMsgId) {
                            it.copy(text = accumulated, modelId = activeModel, isStreaming = true, error = null)
                        }
                    }
                    updateAssistantMessage(assistantMsgId) {
                        it.copy(text = resultText, isStreaming = false, error = null)
                    }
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
     * - When an optional OpenRouter key is stored locally: streams Gemma 4 31B, GLM 5.3,
     *   and Nemotron 3 Ultra ($0 :free) in parallel.
     * - Otherwise: streams 3 distinct Gemini angles (Concise, Analytical, Creative) via Firebase AI Logic.
     */
    fun runTripleCompare() {
        val prompt = _uiState.value.promptInput.trim().ifEmpty { _uiState.value.lastRelayedPrompt }
        if (prompt.isEmpty()) {
            showNotice("Enter a prompt first to run 3× compare.")
            return
        }

        stopAllStreams()
        val hasOpenRouter = keyVault.hasOpenRouterKey.value
        if (!hasOpenRouter && !isFirebaseConfigured) {
            showNotice("Add a free OpenRouter key in Settings to run 3× $0 parallel compare, or add your own google-services.json for Gemini.")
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
                promptInput = "",
                lastRelayedPrompt = prompt,
                isAnyStreaming = true,
                statusNotice = if (hasOpenRouter) {
                    "Streaming 3 verified $0 :free OpenRouter models in parallel."
                } else {
                    "Tip: Add an optional OpenRouter key in Settings for 3 distinct $0 models. Running 3 Gemini angles now."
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
