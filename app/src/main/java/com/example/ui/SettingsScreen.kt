package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AccountPreferencesStore
import com.example.data.AccountPrefsState
import com.example.data.AiProvider
import com.example.data.CustomAiTab
import com.example.data.GeminiMode
import com.example.data.OpenRouterModelCatalog
import com.example.data.TeamPreset
import com.example.ui.components.CopyOnlyLockedPill
import com.example.ui.components.StudioBadge
import com.example.ui.components.StudioCard
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldFree
import com.example.ui.theme.HairlineOutline
import com.example.ui.theme.HairlineSubtle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RoseError
import com.example.ui.theme.SlateDim
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.ZincWhite
import com.example.webview.RelayWebViewPool

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    webViewPool: RelayWebViewPool,
    accountState: AccountPrefsState,
    isFirebaseConfigured: Boolean,
    isSignedIn: Boolean,
    isSigningIn: Boolean,
    userEmail: String?,
    onToggleFreeRouters: (Boolean) -> Unit,
    onToggleExtraBuiltIn: (AiProvider, Boolean) -> Unit,
    onAddCustomTab: (name: String, url: String) -> Result<CustomAiTab>,
    onRemoveCustomTab: (String) -> Unit,
    onMarkIntroOpened: (String) -> Unit,
    onRerunIntro: () -> Unit,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var openRouterKeyInput by remember { mutableStateOf("") }
    var customNameInput by remember { mutableStateOf("") }
    var customUrlInput by remember { mutableStateOf("") }
    var customUrlError by remember { mutableStateOf<String?>(null) }
    var loginTarget by remember { mutableStateOf<WebViewLoginTarget?>(null) }

    val currentGeminiMode = GeminiMode.fromNameSafe(state.preferences.preferredGeminiMode)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = ZincWhite
            )
        }
        HorizontalDivider(thickness = 1.dp, color = HairlineSubtle)

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 860.dp)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Accounts & App",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = ZincWhite
                        )
                        Text(
                            text = "Connect your AI accounts directly on-device, add extra tabs or custom HTTPS links, and optionally enable free OpenRouter agent routers.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateMuted
                        )
                    }
                }

                item {
                    androidx.compose.animation.AnimatedVisibility(visible = state.feedbackMessage != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = EmeraldContainer,
                            border = BorderStroke(1.dp, EmeraldFree.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = state.feedbackMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EmeraldFree,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { viewModel.clearFeedback() }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Dismiss message",
                                        tint = EmeraldFree,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // My AI Accounts: 4 core + extra built-ins (Grok, Qwen) + custom HTTPS links
                item {
                    StudioCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "My AI Accounts",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ZincWhite
                                    )
                                    Text(
                                        text = "Sign into your 4 core AIs, enable extra built-in tabs, or add custom HTTPS links.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SlateMuted
                                    )
                                }
                                OutlinedButton(
                                    onClick = onRerunIntro,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, HairlineOutline),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("rerun_onboarding_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.RestartAlt,
                                        contentDescription = null,
                                        tint = CobaltBright,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Setup", color = CobaltBright)
                                }
                            }

                            Text(
                                text = "CORE 4 ACCOUNTS",
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateDim
                            )
                            AccountPreferencesStore.INTRO_PROVIDERS.forEach { provider ->
                                val isOpened = provider.name in accountState.openedIntroProviders
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = provider.displayName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                color = ZincWhite
                                            )
                                            if (isOpened) {
                                                Text(
                                                    text = "Opened",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = EmeraldFree
                                                )
                                            }
                                        }
                                        Text(
                                            text = if (provider == AiProvider.GEMINI) {
                                                "gemini.google.com • Secure Chrome sign-in tab"
                                            } else {
                                                provider.webUrl?.removePrefix("https://").orEmpty()
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SlateMuted
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            onMarkIntroOpened(provider.name)
                                            if (provider == AiProvider.GEMINI) {
                                                RelayWebViewPool.openGeminiCustomTab(context)
                                            } else {
                                                val url = provider.webUrl ?: return@OutlinedButton
                                                loginTarget = WebViewLoginTarget(
                                                    title = "Sign in to ${provider.displayName}",
                                                    subtitle = url.removePrefix("https://"),
                                                    poolKey = webViewPool.keyForProvider(provider),
                                                    url = url
                                                )
                                            }
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (provider == AiProvider.GEMINI && !isOpened) CobaltBright.copy(alpha = 0.6f) else HairlineOutline
                                        ),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("settings_open_account_${provider.name.lowercase()}")
                                    ) {
                                        if (provider == AiProvider.GEMINI) {
                                            Icon(
                                                imageVector = Icons.Rounded.OpenInBrowser,
                                                contentDescription = "Open Gemini sign-in tab",
                                                tint = CobaltBright,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (isOpened) "Manage" else "Sign in", color = CobaltBright)
                                        } else {
                                            Text(if (isOpened) "Manage" else "Sign in", color = ZincWhite)
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(thickness = 1.dp, color = HairlineSubtle)

                            Text(
                                text = "MORE ACCOUNTS (SHOW TAB IN CHAT)",
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateDim
                            )
                            AccountPreferencesStore.EXTRA_BUILT_IN_PROVIDERS.forEach { provider ->
                                val enabled = provider in accountState.enabledExtraBuiltIns
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = provider.displayName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = ZincWhite
                                        )
                                        Text(
                                            text = provider.webUrl?.removePrefix("https://").orEmpty(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SlateMuted
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                val url = provider.webUrl ?: return@OutlinedButton
                                                if (!enabled) onToggleExtraBuiltIn(provider, true)
                                                loginTarget = WebViewLoginTarget(
                                                    title = "Sign in to ${provider.displayName}",
                                                    subtitle = url.removePrefix("https://"),
                                                    poolKey = webViewPool.keyForProvider(provider),
                                                    url = url
                                                )
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, HairlineOutline),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("settings_login_extra_${provider.name.lowercase()}")
                                        ) {
                                            Text("Sign in", color = ZincWhite)
                                        }
                                        Switch(
                                            checked = enabled,
                                            onCheckedChange = { onToggleExtraBuiltIn(provider, it) },
                                            colors = SwitchDefaults.colors(checkedTrackColor = CobaltPrimary),
                                            modifier = Modifier.testTag("toggle_extra_${provider.name.lowercase()}")
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(thickness = 1.dp, color = HairlineSubtle)

                            Text(
                                text = "CUSTOM AI LINKS (HTTPS ONLY)",
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateDim
                            )

                            accountState.customTabs.forEach { tab ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = ObsidianBg,
                                    border = BorderStroke(1.dp, HairlineOutline),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = tab.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                color = ZincWhite
                                            )
                                            Text(
                                                text = tab.url.removePrefix("https://"),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SlateMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                loginTarget = WebViewLoginTarget(
                                                    title = tab.name,
                                                    subtitle = tab.url.removePrefix("https://"),
                                                    poolKey = webViewPool.keyForCustom(tab.id),
                                                    url = tab.url
                                                )
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, HairlineOutline),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("Open", color = ZincWhite)
                                        }
                                        IconButton(
                                            onClick = {
                                                webViewPool.removeAndDestroy(webViewPool.keyForCustom(tab.id))
                                                onRemoveCustomTab(tab.id)
                                                viewModel.showMessage("Removed ${tab.name}.")
                                            },
                                            modifier = Modifier.testTag("delete_custom_tab_${tab.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Delete,
                                                contentDescription = "Remove ${tab.name}",
                                                tint = RoseError
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = customNameInput,
                                    onValueChange = {
                                        customNameInput = it
                                        customUrlError = null
                                    },
                                    placeholder = { Text("Name (e.g. Perplexity)", color = SlateMuted) },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = CobaltBright,
                                        unfocusedBorderColor = HairlineOutline,
                                        focusedContainerColor = ObsidianBg,
                                        unfocusedContainerColor = ObsidianBg
                                    ),
                                    modifier = Modifier
                                        .weight(0.45f)
                                        .testTag("custom_ai_name_input")
                                )
                                OutlinedTextField(
                                    value = customUrlInput,
                                    onValueChange = {
                                        customUrlInput = it
                                        customUrlError = null
                                    },
                                    placeholder = { Text("https://...", color = SlateMuted) },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = CobaltBright,
                                        unfocusedBorderColor = HairlineOutline,
                                        focusedContainerColor = ObsidianBg,
                                        unfocusedContainerColor = ObsidianBg
                                    ),
                                    modifier = Modifier
                                        .weight(0.55f)
                                        .testTag("custom_ai_url_input")
                                )
                            }

                            if (customUrlError != null) {
                                Text(
                                    text = customUrlError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = RoseError
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    val result = onAddCustomTab(customNameInput, customUrlInput)
                                    result.onSuccess { added ->
                                        customNameInput = ""
                                        customUrlInput = ""
                                        customUrlError = null
                                        viewModel.showMessage("Added ${added.name} tab to Chat.")
                                    }.onFailure { err ->
                                        customUrlError = err.message ?: "Invalid https:// link."
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, CobaltBright.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("add_custom_ai_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = CobaltBright,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Add Custom AI Link", color = CobaltBright)
                            }
                        }
                    }
                }

                // Master toggle for Free Agent Routers (OpenRouter) — OFF by default
                item {
                    StudioCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Free Agent Routers (OpenRouter)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ZincWhite
                                        )
                                        if (accountState.freeRoutersEnabled && state.hasOpenRouterKey) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircleOutline,
                                                contentDescription = "Connected",
                                                tint = EmeraldFree,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = if (accountState.freeRoutersEnabled) {
                                            "ON — $0 free models, 3× compare, and free Team chains are visible in Chat & Team."
                                        } else {
                                            "OFF by default for a clean UI. Turn on to show optional $0 OpenRouter free models & routers."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SlateMuted
                                    )
                                }

                                Switch(
                                    checked = accountState.freeRoutersEnabled,
                                    onCheckedChange = { enabled ->
                                        onToggleFreeRouters(enabled)
                                        viewModel.showMessage(
                                            if (enabled) "Free agent routers enabled."
                                            else "Free agent routers hidden from Chat & Team."
                                        )
                                    },
                                    colors = SwitchDefaults.colors(checkedTrackColor = CobaltPrimary),
                                    modifier = Modifier.testTag("toggle_free_routers_switch")
                                )
                            }

                            androidx.compose.animation.AnimatedVisibility(visible = accountState.freeRoutersEnabled) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    HorizontalDivider(thickness = 1.dp, color = HairlineSubtle)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (state.hasOpenRouterKey) {
                                                    "Connected (${state.maskedKeyPreview})"
                                                } else {
                                                    "OpenRouter API Key (Optional)"
                                                },
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (state.hasOpenRouterKey) EmeraldFree else ZincWhite
                                            )
                                            Text(
                                                text = "Encrypted on-device via Android Keystore — never synced or backed up.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = SlateMuted
                                            )
                                        }

                                        if (state.hasOpenRouterKey) {
                                            OutlinedButton(
                                                onClick = { viewModel.clearOpenRouterKey() },
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(1.dp, HairlineOutline),
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("disconnect_openrouter_button")
                                            ) {
                                                Icon(
                                                    Icons.AutoMirrored.Rounded.Logout,
                                                    contentDescription = null,
                                                    tint = ZincWhite,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text("Disconnect", color = ZincWhite)
                                            }
                                        }
                                    }

                                    if (!state.hasOpenRouterKey) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            OutlinedTextField(
                                                value = openRouterKeyInput,
                                                onValueChange = { openRouterKeyInput = it },
                                                placeholder = { Text("sk-or-v1-...", color = SlateMuted) },
                                                visualTransformation = PasswordVisualTransformation(),
                                                singleLine = true,
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = CobaltBright,
                                                    unfocusedBorderColor = HairlineOutline,
                                                    focusedContainerColor = ObsidianBg,
                                                    unfocusedContainerColor = ObsidianBg
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("openrouter_key_input")
                                            )
                                            Button(
                                                onClick = {
                                                    viewModel.saveOpenRouterKey(openRouterKeyInput)
                                                    openRouterKeyInput = ""
                                                },
                                                enabled = openRouterKeyInput.isNotBlank(),
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
                                                modifier = Modifier
                                                    .height(52.dp)
                                                    .testTag("save_openrouter_key_button")
                                            ) {
                                                Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Save")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Account & Cloud Sync card (optional Google Sign-In / Firestore sync)
                item {
                    StudioCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Account & Cloud Sync",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ZincWhite
                                    )
                                    if (isSignedIn) {
                                        StudioBadge(
                                            label = if (state.isSynced) "SYNCED" else "LOCAL",
                                            containerColor = if (state.isSynced) EmeraldContainer else CharcoalSurface,
                                            contentColor = if (state.isSynced) EmeraldFree else SlateMuted,
                                            dotColor = if (state.isSynced) EmeraldFree else CobaltBright
                                        )
                                    }
                                }
                                Text(
                                    text = when {
                                        !isFirebaseConfigured ->
                                            "Optional. Add your own app/google-services.json and firebase_applet_config.xml to enable Google Sign-In, Firestore sync, and Gemini."
                                        isSignedIn ->
                                            "${userEmail ?: "Signed in"} • ${state.syncStatus}"
                                        else ->
                                            "Sign in with Google to save preferences across devices. WebView sessions and keys always stay local."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateMuted
                                )
                            }

                            when {
                                isSignedIn -> {
                                    OutlinedButton(
                                        onClick = onSignOut,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, HairlineOutline),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("sign_out_button")
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.Logout,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Sign Out", color = ZincWhite)
                                    }
                                }
                                isFirebaseConfigured -> {
                                    Button(
                                        onClick = onSignIn,
                                        enabled = !isSigningIn,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color.White,
                                            contentColor = Color(0xFF111113)
                                        ),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("settings_google_sign_in_button")
                                    ) {
                                        if (isSigningIn) {
                                            CircularProgressIndicator(
                                                strokeWidth = 2.dp,
                                                color = Color(0xFF111113),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        } else {
                                            Text(
                                                text = "G",
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF2563EB)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text("Continue with Google", fontWeight = FontWeight.Medium)
                                        }
                                    }
                                }
                                else -> {
                                    StudioBadge(
                                        label = "OPTIONAL",
                                        containerColor = CharcoalSurface,
                                        contentColor = SlateMuted
                                    )
                                }
                            }
                        }
                    }
                }

                // Default "Best Together" AI Mix (Team + Chat) + Haptics
                item {
                    val availablePresets = remember(accountState.freeRoutersEnabled) {
                        TeamPreset.builtInPresets().filter { preset ->
                            accountState.freeRoutersEnabled ||
                                (preset.id != TeamPreset.ID_BEST_TOGETHER_FREE && preset.id != TeamPreset.ID_FREE_CHAIN)
                        }
                    }
                    val quickDefaults = remember(accountState.freeRoutersEnabled) {
                        if (accountState.freeRoutersEnabled) {
                            listOf(
                                OpenRouterModelCatalog.verifiedFreeModels[0],
                                OpenRouterModelCatalog.verifiedFreeModels[3],
                                OpenRouterModelCatalog.verifiedFreeModels[4],
                                OpenRouterModelCatalog.multiProviderModels[0],
                                OpenRouterModelCatalog.multiProviderModels[1]
                            )
                        } else {
                            OpenRouterModelCatalog.multiProviderModels
                        }
                    }

                    StudioCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Best Together (Default AI Mix)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = ZincWhite
                            )
                            Text(
                                text = "Choose which AI combo loads automatically when you open Team or All-in-One Chat.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMuted
                            )

                            Text(
                                text = "DEFAULT TEAM WORKFLOW",
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateMuted
                            )
                            androidx.compose.foundation.layout.FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                availablePresets.forEach { preset ->
                                    val selected = state.defaultTeamPresetId == preset.id
                                    FilterChip(
                                        selected = selected,
                                        onClick = { viewModel.updateDefaultTeamPreset(preset.id) },
                                        label = { Text(preset.title) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = CobaltPrimary,
                                            selectedLabelColor = Color.White,
                                            containerColor = ObsidianBg,
                                            labelColor = SlateMuted
                                        ),
                                        modifier = Modifier.testTag("settings_team_default_${preset.id}")
                                    )
                                }
                            }

                            Text(
                                text = "DEFAULT CHAT MODEL (API)",
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateMuted
                            )
                            androidx.compose.foundation.layout.FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                quickDefaults.forEach { model ->
                                    val selected = state.preferences.defaultOpenRouterModelId == model.id
                                    FilterChip(
                                        selected = selected,
                                        onClick = { viewModel.updateDefaultOpenRouterModel(model.id) },
                                        label = {
                                            Text(
                                                if (model.isFree) "${model.label} ($0)"
                                                else model.label.substringBefore(" (")
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = CobaltPrimary,
                                            selectedLabelColor = Color.White,
                                            containerColor = ObsidianBg,
                                            labelColor = SlateMuted
                                        ),
                                        modifier = Modifier.testTag("settings_model_default_${model.id.substringAfter('/').substringBefore(':')}")
                                    )
                                }
                            }

                            Text(
                                text = if (isFirebaseConfigured) {
                                    "GEMINI MODE (FIREBASE AI LOGIC)"
                                } else {
                                    "GEMINI MODE (WHEN FIREBASE IS ADDED)"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateMuted
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GeminiMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = currentGeminiMode == mode,
                                        onClick = { viewModel.updateGeminiMode(mode) },
                                        label = { Text(mode.displayName) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = CobaltPrimary,
                                            selectedLabelColor = Color.White,
                                            containerColor = ObsidianBg,
                                            labelColor = SlateMuted
                                        ),
                                        modifier = Modifier.testTag("gemini_mode_${mode.name.lowercase()}")
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Haptic feedback on relay snaps",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ZincWhite
                                )
                                Switch(
                                    checked = state.preferences.hapticsEnabled,
                                    onCheckedChange = { viewModel.updateHaptics(it) },
                                    colors = SwitchDefaults.colors(checkedTrackColor = CobaltPrimary)
                                )
                            }
                        }
                    }
                }

                // WebView Security & Session controls
                item {
                    StudioCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.Security,
                                        contentDescription = null,
                                        tint = CobaltBright,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "WebView Privacy & Sessions",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ZincWhite
                                    )
                                }
                                CopyOnlyLockedPill()
                            }
                            Text(
                                text = "• Persistent WebView cookies stay inside Android CookieManager on-device only.\n• External intent:// and non-HTTPS redirects are strictly blocked.\n• Zero User-Agent spoofing — Gemini opens via native stream or Chrome Custom Tab.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMuted
                            )
                            OutlinedButton(
                                onClick = {
                                    webViewPool.clearAllSessions {
                                        viewModel.showMessage("Cleared on-device WebView cookies and cache.")
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, HairlineOutline),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("clear_webview_cookies_button")
                            ) {
                                Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Clear WebView Cookies & Cache", color = ZincWhite)
                            }
                        }
                    }
                }

                // Saved Firestore Team Presets
                if (state.savedPresets.isNotEmpty()) {
                    item {
                        Text(
                            text = "SAVED TEAM PRESETS (${state.savedPresets.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateMuted
                        )
                    }
                    items(state.savedPresets, key = { it.id }) { preset ->
                        StudioCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(preset.title, style = MaterialTheme.typography.titleSmall, color = ZincWhite)
                                    Text(
                                        text = preset.description.ifBlank { "${preset.step1Role} -> ${preset.step2Role} -> ${preset.step3Role}" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SlateMuted
                                    )
                                }
                                IconButton(onClick = { viewModel.deletePreset(preset.id) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = "Delete preset",
                                        tint = RoseError
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    loginTarget?.let { target ->
        WebViewLoginDialog(
            target = target,
            webViewPool = webViewPool,
            onDismiss = {
                webViewPool.flushCookies()
                loginTarget = null
            }
        )
    }
}
