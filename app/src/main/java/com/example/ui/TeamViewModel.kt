package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GeminiAiRepository
import com.example.data.GeminiMode
import com.example.data.LocalKeyVault
import com.example.data.OpenRouterModelCatalog
import com.example.data.OpenRouterPaymentRequiredException
import com.example.data.OpenRouterRepository
import com.example.data.PreferencesRepository
import com.example.data.TeamPreset
import com.example.data.TeamStepState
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
    val activePresetTitle: String = "3× $0 Free Chain",
    val savedPresets: List<TeamPreset> = emptyList(),
    val steps: List<TeamStepState> = buildStepsFromPreset(TeamPreset.defaultGeminiPreset()),
    val isRunning: Boolean = false,
    val notice: String? = null
)

private fun buildStepsFromPreset(preset: TeamPreset): List<TeamStepState> = listOf(
    TeamStepState(1, preset.step1Role, preset.step1ModelId, preset.step1PromptTemplate),
    TeamStepState(2, preset.step2Role, preset.step2ModelId, preset.step2PromptTemplate),
    TeamStepState(3, preset.step3Role, preset.step3ModelId, preset.step3PromptTemplate)
)

class TeamViewModel(
    private val geminiRepo: GeminiAiRepository,
    private val openRouterRepo: OpenRouterRepository,
    private val prefsRepo: PreferencesRepository?,
    private val keyVault: LocalKeyVault,
    private val isFirebaseConfigured: Boolean = true
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        TeamUiState(
            activePresetTitle = if (isFirebaseConfigured) "Gemini Studio Chain" else "3× $0 Free Chain",
            steps = buildStepsFromPreset(
                if (isFirebaseConfigured) TeamPreset.defaultGeminiPreset() else TeamPreset.defaultFreePreset()
            )
        )
    )
    val uiState: StateFlow<TeamUiState> = _uiState.asStateFlow()

    private var pipelineJob: Job? = null

    init {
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

    fun updateGoal(goal: String) {
        _uiState.update { it.copy(goalInput = goal) }
    }

    fun applyPreset(preset: TeamPreset) {
        cancelPipeline()
        _uiState.update {
            it.copy(
                activePresetTitle = preset.title,
                steps = buildStepsFromPreset(preset),
                notice = "Loaded preset: ${preset.title}"
            )
        }
    }

    fun applyFreeDollarPreset() {
        val useOpenRouter = keyVault.hasOpenRouterKey.value || !isFirebaseConfigured
        val preset = if (useOpenRouter) {
            TeamPreset.defaultFreePreset()
        } else {
            TeamPreset.defaultGeminiPreset().copy(
                title = "Gemini Free Keyless",
                description = "Add optional OpenRouter key in Settings for 3 distinct :free models"
            )
        }
        applyPreset(preset)
    }

    fun updateStepModel(stepNumber: Int, modelId: String) {
        _uiState.update { state ->
            state.copy(
                steps = state.steps.map {
                    if (it.stepNumber == stepNumber) it.copy(modelId = modelId, isPaymentRequired402 = false, error = null) else it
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
        return try {
            val result = if (step.modelId.startsWith("gemini:")) {
                val mode = GeminiMode.fromNameSafe(step.modelId.removePrefix("gemini:"))
                geminiRepo.streamPrompt(
                    prompt = "[Role: ${step.role}]\n$prompt",
                    mode = mode
                ) { accumulated, _ ->
                    updateStep(stepNumber) { it.copy(outputText = accumulated, isStreaming = true) }
                }
            } else {
                openRouterRepo.streamChat(
                    prompt = prompt,
                    modelId = step.modelId,
                    systemPrompt = "You are the ${step.role} in a 3-step AI Relay Studio pipeline. Be concise and high-signal.",
                    maxTokens = OpenRouterModelCatalog.findById(step.modelId).maxTokensCap
                ) { accumulated ->
                    updateStep(stepNumber) { it.copy(outputText = accumulated, isStreaming = true) }
                }
            }
            updateStep(stepNumber) { it.copy(outputText = result, isStreaming = false, isDone = true) }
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
