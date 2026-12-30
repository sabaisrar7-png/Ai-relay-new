package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiProvider
import com.example.data.GeminiMode
import com.example.data.LocalKeyVault
import com.example.data.OpenRouterModelCatalog
import com.example.data.PreferencesRepository
import com.example.data.TeamPreset
import com.example.data.UserPreferences
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val savedPresets: List<TeamPreset> = emptyList(),
    val defaultTeamPresetId: String = TeamPreset.ID_CLAUDE_SCRIPT_GEMINI,
    val syncStatus: String = "Syncing...",
    val isSynced: Boolean = false,
    val hasOpenRouterKey: Boolean = false,
    val maskedKeyPreview: String = "",
    val feedbackMessage: String? = null
)

class SettingsViewModel(
    private val prefsRepo: PreferencesRepository?,
    private val keyVault: LocalKeyVault,
    val isFirebaseConfigured: Boolean = true,
    val isSignedIn: Boolean = false,
    private val defaultsPrefs: android.content.SharedPreferences? = null
) : ViewModel() {

    private val initialTeamId = defaultsPrefs?.getString("default_team_preset_id", null)
        ?: if (isFirebaseConfigured) TeamPreset.ID_CLAUDE_SCRIPT_GEMINI else TeamPreset.ID_BEST_TOGETHER_FREE

    private val _uiState = MutableStateFlow(
        SettingsUiState(
            hasOpenRouterKey = keyVault.hasOpenRouterKey.value,
            maskedKeyPreview = keyVault.maskedPreview(),
            defaultTeamPresetId = initialTeamId,
            syncStatus = when {
                !isFirebaseConfigured -> "Local mode — add google-services.json for optional sync"
                !isSignedIn -> "Optional cloud sync — sign in anytime"
                else -> "Syncing..."
            }
        )
    )
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            keyVault.hasOpenRouterKey.collect { hasKey ->
                _uiState.update {
                    it.copy(
                        hasOpenRouterKey = hasKey,
                        maskedKeyPreview = if (hasKey) keyVault.maskedPreview() else ""
                    )
                }
            }
        }

        if (prefsRepo != null) {
            viewModelScope.launch {
                prefsRepo.observePreferences()
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        _uiState.update {
                            it.copy(
                                isSynced = false,
                                syncStatus = firestoreError?.message ?: "Offline / Sync Error"
                            )
                        }
                    }
                    .collect { prefs ->
                        _uiState.update {
                            it.copy(
                                preferences = prefs,
                                isSynced = true,
                                syncStatus = "Synced to Firestore"
                            )
                        }
                    }
            }

            viewModelScope.launch {
                prefsRepo.observeTeamPresets()
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                    }
                    .collect { presets ->
                        _uiState.update { it.copy(savedPresets = presets) }
                    }
            }
        }
    }

    fun updateGeminiMode(mode: GeminiMode) {
        persistPrefs(mode = mode)
    }

    fun updateDefaultProvider(provider: AiProvider) {
        persistPrefs(provider = provider)
    }

    fun updateDefaultOpenRouterModel(modelId: String) {
        defaultsPrefs?.edit()?.putString("default_openrouter_model_id", modelId)?.apply()
        persistPrefs(openRouterModelId = modelId)
    }

    fun updateDefaultTeamPreset(presetId: String) {
        defaultsPrefs?.edit()?.putString("default_team_preset_id", presetId)?.apply()
        val preset = TeamPreset.findBuiltInById(presetId, preferGemini = isFirebaseConfigured)
        _uiState.update {
            it.copy(
                defaultTeamPresetId = presetId,
                feedbackMessage = "Default Team set to: ${preset.title}"
            )
        }
    }

    fun updateHaptics(enabled: Boolean) {
        persistPrefs(hapticsEnabled = enabled)
    }

    private fun persistPrefs(
        mode: GeminiMode = GeminiMode.fromNameSafe(_uiState.value.preferences.preferredGeminiMode),
        provider: AiProvider = AiProvider.fromNameSafe(_uiState.value.preferences.defaultProvider),
        openRouterModelId: String = _uiState.value.preferences.defaultOpenRouterModelId,
        relayOrder: List<AiProvider> = _uiState.value.preferences.defaultRelayOrder
            .map { AiProvider.fromNameSafe(it) }
            .filter { it.supportsWebView }
            .ifEmpty { AiProvider.webViewProviders },
        hapticsEnabled: Boolean = _uiState.value.preferences.hapticsEnabled
    ) {
        val repo = prefsRepo
        if (repo == null) {
            _uiState.update { state ->
                state.copy(
                    preferences = state.preferences.copy(
                        preferredGeminiMode = mode.name,
                        defaultProvider = provider.name,
                        defaultOpenRouterModelId = openRouterModelId.ifBlank { OpenRouterModelCatalog.GEMMA_4_FREE },
                        defaultRelayOrder = relayOrder.map { it.name },
                        hapticsEnabled = hapticsEnabled
                    ),
                    feedbackMessage = "Updated for this session."
                )
            }
            return
        }
        viewModelScope.launch {
            val res = repo.savePreferences(
                preferredGeminiMode = mode,
                defaultProvider = provider,
                defaultOpenRouterModelId = openRouterModelId.ifBlank { OpenRouterModelCatalog.GEMMA_4_FREE },
                defaultRelayOrder = relayOrder,
                hapticsEnabled = hapticsEnabled
            )
            _uiState.update {
                it.copy(
                    feedbackMessage = if (res.isSuccess) "Preferences synced." else "Save failed: ${res.exceptionOrNull()?.localizedMessage}"
                )
            }
        }
    }

    fun saveOpenRouterKey(rawKey: String) {
        val ok = keyVault.saveOpenRouterKey(rawKey)
        _uiState.update {
            it.copy(
                hasOpenRouterKey = keyVault.hasOpenRouterKey.value,
                maskedKeyPreview = keyVault.maskedPreview(),
                feedbackMessage = if (ok) {
                    "OpenRouter key encrypted on-device (Android Keystore). Never synced to Firestore."
                } else {
                    "Enter a valid OpenRouter API key."
                }
            )
        }
    }

    fun clearOpenRouterKey() {
        keyVault.clearOpenRouterKey()
        _uiState.update {
            it.copy(
                hasOpenRouterKey = false,
                maskedKeyPreview = "",
                feedbackMessage = "Removed OpenRouter key from device."
            )
        }
    }

    fun deletePreset(presetId: String) {
        val repo = prefsRepo ?: return
        viewModelScope.launch {
            val res = repo.deleteTeamPreset(presetId)
            if (res.isFailure) {
                _uiState.update {
                    it.copy(feedbackMessage = "Delete failed: ${res.exceptionOrNull()?.localizedMessage}")
                }
            }
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(feedbackMessage = msg) }
    }
}
