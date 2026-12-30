package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GeminiAiRepository
import com.example.data.GeminiMode
import com.example.data.LocalKeyVault
import com.example.data.OpenRouterModel
import com.example.data.OpenRouterModelCatalog
import com.example.data.OpenRouterPaymentRequiredException
import com.example.data.OpenRouterRepository
import com.example.data.PreferencesRepository
import com.example.data.ReasoningEffort
import com.example.data.SessionUsage
import com.example.data.TeamPreset
import com.example.data.TeamStepState
import com.example.data.UsageMetrics
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TeamUiState(
    val goalInput: String = "",
    val activePresetTitle: String = "Claude → Script → Gemini",
    val freeRoutersEnabled: Boolean = false,
    val savedPresets: List<TeamPreset> = emptyList(),
    val steps: List<TeamStepState> = buildStepsFromPreset(TeamPreset.claudeScriptGeminiPreset()),
    val isRunning: Boolean = false,
    val isBuildingPrompt: Boolean = false,
    val notice: String? = null,
    val availableModels: List<OpenRouterModel> = OpenRouterModelCatalog.allChatModels,
    val isLoadingModels: Boolean = false,
    val isLiveModelsSynced: Boolean = false,
    val effort: ReasoningEffort = ReasoningEffort.MEDIUM,
    val sessionUsage: SessionUsage = SessionUsage()
)

private fun buildStepsFromPreset(preset: TeamPreset): List<TeamStepState> = listOf(
    TeamStepState(1, preset.step1Role, preset.step1ModelId, preset.step1PromptTemplate),
    TeamStepState(2, preset.step2Role, preset.step2ModelId, preset.step2PromptTemplate),
    TeamStepState(3, preset.step3Role, preset.step3ModelId, preset.step3PromptTemplate)
)

private fun isFreePresetId(presetId: String): Boolean =
    presetId == TeamPreset.ID_BEST_TOGETHER_FREE || presetId == TeamPreset.ID_FREE_CHAIN

class TeamViewModel(
    private val geminiRepo: GeminiAiRepository,
    private val openRouterRepo: OpenRouterRepository,
    private val prefsRepo: PreferencesRepository?,
    private val keyVault: LocalKeyVault,
    private val isFirebaseConfigured: Boolean = true,
    initialPresetId: String = "",
    initialFreeRoutersEnabled: Boolean = false
) : ViewModel() {

    private val initialPreset = run {
        val candidate = if (initialPresetId.isNotBlank()) {
            TeamPreset.findBuiltInById(initialPresetId, preferGemini = isFirebaseConfigured)
        } else if (initialFreeRoutersEnabled && !isFirebaseConfigured) {
            TeamPreset.bestTogetherFreePreset()
        } else {
            TeamPreset.claudeScriptGeminiPreset()
        }
        if (!initialFreeRoutersEnabled && isFreePresetId(candidate.id)) {
            if (isFirebaseConfigured) TeamPreset.claudeScriptGeminiPreset() else TeamPreset.claudeScriptGeminiPreset()
        } else {
            candidate
        }
    }

    private val _uiState = MutableStateFlow(
        TeamUiState(
            activePresetTitle = initialPreset.title,
            freeRoutersEnabled = initialFreeRoutersEnabled,
            steps = buildStepsFromPreset(initialPreset)
        )
    )
    val uiState: StateFlow<TeamUiState> = _uiState.asStateFlow()

    private var pipelineJob: Job? = null

    init {
        refreshAvailableModels()
        if (prefsRepo != null) {
            viewModelScope.launch {
                prefsRepo.observeTeamPresets()
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        _uiState.update { it.copy(notice = firestoreError?.message ?: "Unable to load saved presets.") }
                    }
                    .collect { presets ->
                        _uiState.update { it.copy(savedPresets = presets) }
                    }
            }
        }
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
            val hasFreeStep = state.steps.any { it.modelId.endsWith(":free") }
            if (!enabled && hasFreeStep) {
                val fallback = TeamPreset.claudeScriptGeminiPreset()
                state.copy(
                    freeRoutersEnabled = false,
                    activePresetTitle = fallback.title,
                    steps = buildStepsFromPreset(fallback)
                )
            } else {
                state.copy(freeRoutersEnabled = enabled)
            }
        }
    }

    fun selectEffort(effort: ReasoningEffort) {
        _uiState.update { it.copy(effort = effort) }
    }

    fun updateGoal(goal: String) {
        _uiState.update { it.copy(goalInput = goal) }
    }

    fun applyPreset(preset: TeamPreset) {
        cancelPipeline()
        val effectivePreset = if (!_uiState.value.freeRoutersEnabled && isFreePresetId(preset.id)) {
            TeamPreset.claudeScriptGeminiPreset()
        } else {
            preset
        }
        _uiState.update {
            it.copy(
                activePresetTitle = effectivePreset.title,
                steps = buildStepsFromPreset(effectivePreset),
                notice = "Loaded team: ${effectivePreset.title}"
            )
        }
    }

    fun applyDefaultPresetById(presetId: String) {
        val resolvedId = if (!_uiState.value.freeRoutersEnabled && isFreePresetId(presetId)) {
            TeamPreset.ID_CLAUDE_SCRIPT_GEMINI
        } else {
            presetId
        }
        val preset = TeamPreset.findBuiltInById(resolvedId, preferGemini = isFirebaseConfigured)
        applyPreset(preset)
    }

    fun applyPromptStarter(starter: com.example.data.PromptStarterTemplate) {
        cancelPipeline()
        val targetPresetId = if (!_uiState.value.freeRoutersEnabled && isFreePresetId(starter.recommendedPresetId)) {
            TeamPreset.ID_CLAUDE_SCRIPT_GEMINI
        } else {
            starter.recommendedPresetId
        }
        val preset = TeamPreset.findBuiltInById(targetPresetId, preferGemini = isFirebaseConfigured)
        val newSteps = buildStepsFromPreset(preset).mapIndexed { index, step ->
            when (index) {
                0 -> step.copy(role = starter.step1Role)
                1 -> step.copy(role = starter.step2Role)
                else -> step.copy(role = starter.step3Role)
            }
        }
        _uiState.update {
            it.copy(
                goalInput = starter.generatedGoal,
                activePresetTitle = preset.title,
                steps = newSteps,
                notice = "Ready! Swap [brackets] and tap Run All 3 Steps (or Make Prompt)."
            )
        }
    }

    fun generateSmartPrompt() {
        val seed = _uiState.value.goalInput.trim()
        val stepSummary = _uiState.value.steps.joinToString(" -> ") { it.role }

        if (seed.isEmpty()) {
            val starter = com.example.data.PromptStarterCatalog.starters.first()
            applyPromptStarter(starter)
            return
        }

        val canUseFreeOpenRouter = _uiState.value.freeRoutersEnabled && keyVault.hasOpenRouterKey.value

        // Instant structured fallback if neither Gemini nor enabled OpenRouter is available
        if (!isFirebaseConfigured && !canUseFreeOpenRouter) {
            val expanded = buildString {
                appendLine("Goal: $seed")
                appendLine()
                appendLine("Requirements:")
                appendLine("- Keep the tone clear, engaging, and practical with zero fluff.")
                appendLine("- Structure output for a 3-step team handoff ($stepSummary).")
                appendLine("- Include concrete examples, key hooks/highlights, and a crisp final deliverable.")
            }.trim()
            _uiState.update {
                it.copy(
                    goalInput = expanded,
                    notice = "Built structured prompt template."
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isBuildingPrompt = true, notice = null) }
            val metaPrompt = """
                Turn this rough user idea into one crisp, specific, high-signal prompt for a 3-step AI team ($stepSummary).
                Return ONLY the rewritten prompt text (under 90 words, no intro quotes):
                "$seed"
            """.trimIndent()
            try {
                val rewritten = if (canUseFreeOpenRouter) {
                    openRouterRepo.streamChat(
                        prompt = metaPrompt,
                        modelId = OpenRouterModelCatalog.GEMMA_4_FREE,
                        maxTokens = 256,
                        systemPrompt = "You are a concise prompt engineer. Return only the improved prompt."
                    ) {}
                } else {
                    geminiRepo.streamPrompt(
                        prompt = metaPrompt,
                        mode = GeminiMode.FAST
                    ) { _, _ -> }
                }
                _uiState.update {
                    it.copy(
                        goalInput = rewritten.trim().removeSurrounding("\""),
                        isBuildingPrompt = false,
                        notice = "Prompt upgraded — ready to run all 3 steps."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isBuildingPrompt = false,
                        notice = "Couldn't expand prompt: ${e.localizedMessage ?: "error"}"
                    )
                }
            }
        }
    }

    fun applyFreeDollarPreset() {
        if (!_uiState.value.freeRoutersEnabled) {
            applyPreset(TeamPreset.defaultGeminiPreset())
            return
        }
        val useOpenRouter = keyVault.hasOpenRouterKey.value || !isFirebaseConfigured
        val preset = if (useOpenRouter) {
            TeamPreset.bestTogetherFreePreset()
        } else {
            TeamPreset.defaultGeminiPreset().copy(
                title = "Gemini Free Keyless",
                description = "Add optional OpenRouter key in Settings for 3 distinct :free models"
            )
        }
        applyPreset(preset)
    }

    fun updateStepModel(stepNumber: Int, modelId: String) {
        if (!_uiState.value.freeRoutersEnabled && modelId.endsWith(":free")) {
            _uiState.update {
                it.copy(notice = "Free agent routers are OFF. Turn them on in Settings to use :free models.")
            }
            return
        }
        _uiState.update { state ->
            state.copy(
                steps = state.steps.map {
                    if (it.stepNumber == stepNumber) it.copy(modelId = modelId, isPaymentRequired402 = false, error = null) else it
                }
            )
        }
    }

    fun updateStepRole(stepNumber: Int, role: String) {
        _uiState.update { state ->
            state.copy(
                steps = state.steps.map {
                    if (it.stepNumber == stepNumber) it.copy(role = role.take(36)) else it
                }
            )
        }
    }

    fun updateStepInput(stepNumber: Int, customPrompt: String) {
        _uiState.update { state ->
            state.copy(
                steps = state.steps.map {
                    if (it.stepNumber == stepNumber) it.copy(inputPrompt = customPrompt) else it
                }
            )
        }
    }

    fun saveCurrentAsPreset(title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val steps = _uiState.value.steps
        if (steps.size < 3) return
        val preset = TeamPreset(
            title = clean.take(60),
            description = "${steps[0].role} -> ${steps[1].role} -> ${steps[2].role}",
            step1Role = steps[0].role,
            step2Role = steps[1].role,
            step3Role = steps[2].role,
            step1ModelId = steps[0].modelId,
            step2ModelId = steps[1].modelId,
            step3ModelId = steps[2].modelId,
            step1PromptTemplate = steps[0].promptTemplate,
            step2PromptTemplate = steps[1].promptTemplate,
            step3PromptTemplate = steps[2].promptTemplate
        )
        val repo = prefsRepo
        if (repo == null) {
            _uiState.update {
                it.copy(
                    notice = if (isFirebaseConfigured) {
                        "Sign in with Google in Settings to sync Team presets to Firestore."
                    } else {
                        "Cloud preset sync requires your own google-services.json in Settings."
                    }
                )
            }
            return
        }
        viewModelScope.launch {
            val result = repo.saveTeamPreset(preset)
            _uiState.update {
                it.copy(
                    notice = if (result.isSuccess) "Saved preset to Firestore." else "Failed to save preset: ${result.exceptionOrNull()?.localizedMessage}"
                )
            }
        }
    }

    fun dismissNotice() {
        _uiState.update { it.copy(notice = null) }
    }

    fun cancelPipeline() {
        pipelineJob?.cancel()
        pipelineJob = null
        _uiState.update { state ->
            state.copy(
                isRunning = false,
                steps = state.steps.map { it.copy(isStreaming = false) }
            )
        }
    }

    fun runFullPipeline() {
        val goal = _uiState.value.goalInput.trim()
        if (goal.isEmpty()) {
            _uiState.update { it.copy(notice = "Enter a goal before running the 3-step pipeline.") }
            return
        }
        cancelPipeline()
        pipelineJob = viewModelScope.launch {
            _uiState.update { it.copy(isRunning = true, notice = null) }
            var previousOutput = ""
            try {
                for (stepNumber in 1..3) {
                    val step = _uiState.value.steps.first { it.stepNumber == stepNumber }
                    val resolvedPrompt = step.promptTemplate
                        .replace("{{goal}}", goal)
                        .replace("{{prev}}", previousOutput.ifBlank { goal })
                    val out = executeStepInternal(stepNumber, resolvedPrompt)
                    if (out == null) break
                    previousOutput = out
                }
            } finally {
                _uiState.update { it.copy(isRunning = false) }
            }
        }
    }

    fun runSingleStep(stepNumber: Int) {
        val goal = _uiState.value.goalInput.trim()
        val step = _uiState.value.steps.firstOrNull { it.stepNumber == stepNumber } ?: return
        val prevOut = _uiState.value.steps.firstOrNull { it.stepNumber == stepNumber - 1 }?.outputText.orEmpty()
        val promptToRun = step.inputPrompt.ifBlank {
            step.promptTemplate
                .replace("{{goal}}", goal.ifBlank { "Describe the task clearly." })
                .replace("{{prev}}", prevOut.ifBlank { goal })
        }
        cancelPipeline()
        pipelineJob = viewModelScope.launch {
            _uiState.update { it.copy(isRunning = true, notice = null) }
            try {
                executeStepInternal(stepNumber, promptToRun)
            } finally {
                _uiState.update { it.copy(isRunning = false) }
            }
        }
    }

    private suspend fun executeStepInternal(stepNumber: Int, prompt: String): String? {
        val step = _uiState.value.steps.first { it.stepNumber == stepNumber }
        updateStep(stepNumber) {
            it.copy(
                inputPrompt = prompt,
                outputText = "",
                isStreaming = true,
                isDone = false,
                error = null,
                isPaymentRequired402 = false
            )
        }
        val startedAtMs = System.currentTimeMillis()
        val effort = _uiState.value.effort
        var reportedUsage: UsageMetrics? = null
        return try {
            val result = if (step.modelId.startsWith("gemini:")) {
                val mode = GeminiMode.fromNameSafe(step.modelId.removePrefix("gemini:"))
                geminiRepo.streamPrompt(
                    prompt = "[Role: ${step.role}]\n$prompt",
                    mode = mode,
                    effort = effort
                ) { accumulated, _ ->
                    updateStep(stepNumber) { it.copy(outputText = accumulated, isStreaming = true) }
                }
            } else {
                if (step.modelId.endsWith(":free") && !_uiState.value.freeRoutersEnabled) {
                    updateStep(stepNumber) {
                        it.copy(
                            isStreaming = false,
                            error = "Free agent routers are turned OFF in Settings. Switch this step's model or enable them in Settings."
                        )
                    }
                    return null
                }
                if (!keyVault.hasOpenRouterKey.value) {
                    updateStep(stepNumber) {
                        it.copy(
                            isStreaming = false,
                            error = "Add an optional OpenRouter API key in Settings to run non-Gemini steps automatically."
                        )
                    }
                    return null
                }
                openRouterRepo.streamChat(
                    prompt = prompt,
                    modelId = step.modelId,
                    systemPrompt = "You are the ${step.role} in a 3-step AI Relay Studio pipeline. Be concise and high-signal.",
                    maxTokens = maxOf(
                        OpenRouterModelCatalog.findById(step.modelId, _uiState.value.availableModels).maxTokensCap,
                        effort.maxTokens
                    ),
                    effort = effort,
                    onUsage = { reportedUsage = it }
                ) { accumulated ->
                    updateStep(stepNumber) { it.copy(outputText = accumulated, isStreaming = true) }
                }
            }
            val elapsed = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(1L)
            val usage = reportedUsage ?: UsageMetrics.estimateFromText(prompt, result)
            updateStep(stepNumber) {
                it.copy(
                    outputText = result,
                    isStreaming = false,
                    isDone = true,
                    usage = usage,
                    elapsedMs = elapsed
                )
            }
            _uiState.update { state ->
                val prev = state.sessionUsage
                val label = if (step.modelId.startsWith("gemini:")) "Gemini" else step.role
                val allExact = if (prev.totalMessages == 0) usage.isExact else prev.hasExactCount && usage.isExact
                state.copy(
                    sessionUsage = prev.copy(
                        totalMessages = prev.totalMessages + 1,
                        totalPromptTokens = prev.totalPromptTokens + usage.promptTokens,
                        totalCompletionTokens = prev.totalCompletionTokens + usage.completionTokens,
                        hasExactCount = allExact,
                        byProvider = prev.byProvider + (label to ((prev.byProvider[label] ?: 0) + usage.totalTokens))
                    )
                )
            }
            result
        } catch (e: OpenRouterPaymentRequiredException) {
            updateStep(stepNumber) {
                it.copy(
                    isStreaming = false,
                    error = e.message ?: "HTTP 402: Switch to a $0 :free model.",
                    isPaymentRequired402 = true
                )
            }
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            updateStep(stepNumber) {
                it.copy(
                    isStreaming = false,
                    error = e.localizedMessage ?: "Step failed."
                )
            }
            null
        }
    }

    private fun updateStep(stepNumber: Int, transform: (TeamStepState) -> TeamStepState) {
        _uiState.update { state ->
            state.copy(
                steps = state.steps.map { if (it.stepNumber == stepNumber) transform(it) else it }
            )
        }
    }
}
