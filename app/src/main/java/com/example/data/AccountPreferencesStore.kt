package com.example.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class CustomAiTab(
    val id: String,
    val name: String,
    val url: String
)

data class AccountPrefsState(
    val freeRoutersEnabled: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val openedIntroProviders: Set<String> = emptySet(),
    val enabledExtraBuiltIns: Set<AiProvider> = emptySet(),
    val customTabs: List<CustomAiTab> = emptyList()
)

class AccountPreferencesStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    private val _state = MutableStateFlow(loadState())
    val state: StateFlow<AccountPrefsState> = _state.asStateFlow()

    private fun loadState(): AccountPrefsState {
        val freeRouters = prefs.getBoolean(KEY_FREE_ROUTERS_ENABLED, false)
        val onboardingDone = prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false)
        val opened = prefs.getStringSet(KEY_OPENED_INTRO_PROVIDERS, emptySet())
            ?.toSet()
            ?: emptySet()
        val extraRaw = prefs.getStringSet(KEY_ENABLED_EXTRA_BUILT_INS, emptySet())
            ?: emptySet()
        val extras = extraRaw.mapNotNull { name ->
            EXTRA_BUILT_IN_PROVIDERS.firstOrNull { it.name == name }
        }.toSet()
        val customTabs = decodeCustomTabs(prefs.getString(KEY_CUSTOM_TABS_JSON, "[]") ?: "[]")

        return AccountPrefsState(
            freeRoutersEnabled = freeRouters,
            onboardingCompleted = onboardingDone,
            openedIntroProviders = opened,
            enabledExtraBuiltIns = extras,
            customTabs = customTabs
        )
    }

    fun setFreeRoutersEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FREE_ROUTERS_ENABLED, enabled).apply()
        _state.update { it.copy(freeRoutersEnabled = enabled) }
    }

    fun markIntroProviderOpened(providerKey: String) {
        val updated = _state.value.openedIntroProviders + providerKey
        prefs.edit().putStringSet(KEY_OPENED_INTRO_PROVIDERS, updated).apply()
        _state.update { it.copy(openedIntroProviders = updated) }
    }

    fun completeOnboarding() {
        prefs.edit().putBoolean(KEY_ONBOARDING_COMPLETED, true).apply()
        _state.update { it.copy(onboardingCompleted = true) }
    }

    fun resetOnboarding() {
        prefs.edit().putBoolean(KEY_ONBOARDING_COMPLETED, false).apply()
        _state.update { it.copy(onboardingCompleted = false) }
    }

    fun setExtraBuiltInEnabled(provider: AiProvider, enabled: Boolean) {
        if (provider !in EXTRA_BUILT_IN_PROVIDERS) return
        val updated = if (enabled) {
            _state.value.enabledExtraBuiltIns + provider
        } else {
            _state.value.enabledExtraBuiltIns - provider
        }
        prefs.edit()
            .putStringSet(KEY_ENABLED_EXTRA_BUILT_INS, updated.map { it.name }.toSet())
            .apply()
        _state.update { it.copy(enabledExtraBuiltIns = updated) }
    }

    fun addCustomTab(rawName: String, rawUrl: String): Result<CustomAiTab> {
        val cleanName = rawName.trim()
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter a short name for this AI link."))
        }
        val cleanUrl = rawUrl.trim()
        if (cleanUrl.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter a valid https:// link."))
        }
        val uri = runCatching { Uri.parse(cleanUrl) }.getOrNull()
        if (!isSafeExternalHttpsUrl(uri)) {
            return Result.failure(
                IllegalArgumentException("Only public https:// links (no local IPs or credentials) are allowed.")
            )
        }
        if (_state.value.customTabs.any { it.url.equals(cleanUrl, ignoreCase = true) }) {
            return Result.failure(IllegalArgumentException("This AI link is already added."))
        }
        val tab = CustomAiTab(
            id = UUID.randomUUID().toString().take(8),
            name = cleanName.take(24),
            url = cleanUrl
        )
        val updated = _state.value.customTabs + tab
        prefs.edit().putString(KEY_CUSTOM_TABS_JSON, encodeCustomTabs(updated)).apply()
        _state.update { it.copy(customTabs = updated) }
        return Result.success(tab)
    }

    fun removeCustomTab(id: String) {
        val updated = _state.value.customTabs.filterNot { it.id == id }
        prefs.edit().putString(KEY_CUSTOM_TABS_JSON, encodeCustomTabs(updated)).apply()
        _state.update { it.copy(customTabs = updated) }
    }

    private fun encodeCustomTabs(tabs: List<CustomAiTab>): String {
        val array = JSONArray()
        tabs.forEach { tab ->
            array.put(
                JSONObject().apply {
                    put("id", tab.id)
                    put("name", tab.name)
                    put("url", tab.url)
                }
            )
        }
        return array.toString()
    }

    private fun decodeCustomTabs(rawJson: String): List<CustomAiTab> {
        return runCatching {
            val array = JSONArray(rawJson)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val name = obj.optString("name")
                    val url = obj.optString("url")
                    val uri = runCatching { Uri.parse(url) }.getOrNull()
                    if (id.isNotBlank() && name.isNotBlank() && isSafeExternalHttpsUrl(uri)) {
                        add(CustomAiTab(id = id, name = name, url = url))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        const val PREFS_NAME = "ai_relay_defaults"
        private const val KEY_FREE_ROUTERS_ENABLED = "free_routers_enabled"
        private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
        private const val KEY_OPENED_INTRO_PROVIDERS = "opened_intro_providers"
        private const val KEY_ENABLED_EXTRA_BUILT_INS = "enabled_extra_built_ins"
        private const val KEY_CUSTOM_TABS_JSON = "custom_ai_tabs_json"

        private val PRIVATE_IPV4_REGEX = Regex(
            "^(10\\.|127\\.|0\\.|169\\.254\\.|192\\.168\\.|172\\.(1[6-9]|2[0-9]|3[0-1])\\.).*"
        )

        fun isSafeExternalHttpsUrl(uri: Uri?): Boolean {
            if (uri == null) return false
            if (uri.scheme?.lowercase() != "https") return false
            if (!uri.userInfo.isNullOrEmpty()) return false
            val host = uri.host?.lowercase()?.trim()?.trim('[', ']') ?: return false
            if (host.isBlank()) return false
            if (host == "localhost" || host.endsWith(".localhost") || host.endsWith(".local")) return false
            if (host == "::1" || host == "0:0:0:0:0:0:0:1" || host.startsWith("fc") || host.startsWith("fd") || host.startsWith("fe80")) return false
            if (PRIVATE_IPV4_REGEX.matches(host)) return false
            return true
        }

        val INTRO_PROVIDERS = listOf(
            AiProvider.CHATGPT,
            AiProvider.CLAUDE,
            AiProvider.DEEPSEEK,
            AiProvider.GEMINI
        )

        val EXTRA_BUILT_IN_PROVIDERS = listOf(
            AiProvider.GROK,
            AiProvider.QWEN
        )
    }
}
