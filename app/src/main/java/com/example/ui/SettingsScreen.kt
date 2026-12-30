package com.example.ui

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.GeminiMode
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
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.ZincWhite
import com.example.webview.RelayWebViewPool

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    webViewPool: RelayWebViewPool,
    isFirebaseConfigured: Boolean,
    isSignedIn: Boolean,
    isSigningIn: Boolean,
    userEmail: String?,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var openRouterKeyInput by remember { mutableStateOf("") }
    val currentGeminiMode = GeminiMode.fromNameSafe(state.preferences.preferredGeminiMode)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        // Slim top label bar matching screenshot 3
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
                            text = "No built-in AI is included. Use persistent web tabs or Copy Relay with your own accounts, or add an optional OpenRouter key below for $0 in-app replies.",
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

                // Account & Cloud Sync card (mirrors screenshot 3 horizontal row layout)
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
                                                "Sign in with Google to save your selected models and preferences across devices. Optional API keys always stay local."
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
                                        // Crisp white "Continue with Google" pill matching screenshot 3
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
                }

                // One-Key AI Hub (OpenRouter $0 / Custom) matching screenshot 3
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
                                            text = "AI Hub (OpenRouter $0)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ZincWhite
                                        )
                                        if (state.hasOpenRouterKey) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircleOutline,
                                                    contentDescription = "Connected",
                                                    tint = EmeraldFree,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = "Connected (${state.maskedKeyPreview})",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = EmeraldFree
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "Unlocks 3× $0 parallel compare (Gemma 4 31B, GLM 5.3, Nemotron 3 Ultra) and $0 Team chains. Encrypted on-device via Android Keystore — never synced or backed up.",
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

                // Gemini Default Profile + Haptics
                item {
                    StudioCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Preferences",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = ZincWhite
                            )
                            Text(
                                text = if (isFirebaseConfigured) {
                                    "Default Gemini mode (Firebase AI Logic) with automatic Balanced → Fast failover."
                                } else {
                                    "Applies when Firebase is configured via your own google-services.json."
                                },
                                style = MaterialTheme.typography.bodySmall,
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

                // Relay & WebView Security card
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
                                        text = "My AI Accounts (On-Device)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ZincWhite
                                    )
                                }
                                CopyOnlyLockedPill()
                            }
                            Text(
                                text = "• Persistent WebView cookies stay inside Android CookieManager on-device only.\n• External intent:// redirects are strictly blocked.\n• Zero User-Agent spoofing — Gemini stays on native stream or Chrome Custom Tab.",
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
}
