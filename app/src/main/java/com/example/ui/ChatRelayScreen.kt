package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.core.content.ContextCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewColumn
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.RelayTtsController
import com.example.audio.VoiceSpeechController
import com.example.data.AiProvider
import com.example.data.ChatMessage
import com.example.data.CompareColumn
import com.example.data.CustomAiTab
import com.example.data.GeminiMode
import com.example.data.GeminiTaskMode
import com.example.data.InferenceEngine
import com.example.data.MessageRole
import com.example.data.OpenRouterModelCatalog
import com.example.data.ReasoningEffort
import com.example.data.SessionUsage
import java.util.Locale
import com.example.ui.components.BrandLogoBadge
import com.example.ui.components.ErrorCalloutCard
import com.example.ui.components.FreeDollarBadge
import com.example.ui.components.StudioCard
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.CobaltContainer
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.EmeraldFree
import com.example.ui.theme.HairlineOutline
import com.example.ui.theme.HairlineSubtle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnCobaltContainer
import com.example.ui.theme.RoseContainer
import com.example.ui.theme.RoseError
import com.example.ui.theme.SlateDim
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.ZincWhite
import com.example.webview.RelayWebViewPool

@Composable
fun ChatRelayScreen(
    viewModel: ChatRelayViewModel,
    webViewPool: RelayWebViewPool,
    hasOpenRouterKey: Boolean,
    freeRoutersEnabled: Boolean,
    enabledExtraBuiltIns: Set<AiProvider>,
    customTabs: List<CustomAiTab>,
    hapticsEnabled: Boolean,
    isFirebaseConfigured: Boolean,
    isSignedIn: Boolean,
    onSignIn: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    var modelSheetOpen by remember { mutableStateOf(false) }
    var showUsageDialog by remember { mutableStateOf(false) }
    var saveReplyTargetId by remember { mutableStateOf<String?>(null) }
    var saveReplyDraft by remember { mutableStateOf("") }
    var voicePartialText by remember { mutableStateOf("") }

    fun appendDictatedText(spoken: String) {
        val current = viewModel.uiState.value.promptInput
        val next = if (current.isBlank()) spoken else "${current.trimEnd()} $spoken"
        viewModel.updatePromptInput(next)
    }

    val speechController = remember(context) {
        VoiceSpeechController(
            context = context,
            onResultText = { spoken ->
                voicePartialText = ""
                appendDictatedText(spoken)
                if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            },
            onPartialText = { partial ->
                voicePartialText = partial
            },
            onErrorMessage = { msg ->
                voicePartialText = ""
                viewModel.showNotice(msg)
            }
        )
    }
    val isListening by speechController.isListening.collectAsStateWithLifecycle()

    val ttsController = remember(context) { RelayTtsController(context) }
    val speakingMessageId by ttsController.speakingMessageId.collectAsStateWithLifecycle()

    val fallbackSpeechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val match = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (match.isNotEmpty()) {
                appendDictatedText(match)
            }
        }
    }

    fun startVoiceCapture() {
        if (isListening) {
            speechController.stopListening()
            voicePartialText = ""
            return
        }
        if (speechController.isAvailable) {
            speechController.startListening()
        } else {
            runCatching {
                fallbackSpeechLauncher.launch(VoiceSpeechController.buildRecognizerIntent())
            }.onFailure {
                viewModel.showNotice("Voice input isn't available on this device.")
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceCapture()
        } else {
            viewModel.showNotice("Microphone permission denied. Enable it in app settings to dictate prompts.")
        }
    }

    fun onMicTap() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            startVoiceCapture()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    DisposableEffect(speechController, ttsController) {
        onDispose {
            speechController.destroy()
            ttsController.shutdown()
        }
    }

    fun copyToClipboard(text: String, notice: String = "Copied to clipboard") {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("AI Relay Prompt", text))
        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        viewModel.recordRelayedPrompt(text)
        viewModel.showNotice(notice)
    }

    fun readClipboardText(): String {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = clipboard.primaryClip ?: return ""
        if (clip.itemCount == 0) return ""
        return clip.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
    }

    val activeCustomTab = remember(state.activeCustomTabId, customTabs) {
        state.activeCustomTabId?.let { id -> customTabs.firstOrNull { it.id == id } }
    }

    LaunchedEffect(state.activeCustomTabId, customTabs) {
        if (state.activeCustomTabId != null && customTabs.none { it.id == state.activeCustomTabId }) {
            viewModel.selectProvider(AiProvider.GEMINI)
        }
    }

    LaunchedEffect(state.activeProvider, enabledExtraBuiltIns) {
        if ((state.activeProvider == AiProvider.GROK || state.activeProvider == AiProvider.QWEN) &&
            state.activeProvider !in enabledExtraBuiltIns
        ) {
            viewModel.selectProvider(AiProvider.GEMINI)
        }
    }

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty() && state.activeProvider == AiProvider.GEMINI && activeCustomTab == null) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        val isWide = maxWidth >= 600.dp

        Column(modifier = Modifier.fillMaxSize()) {
            // Minimalist top header bar matching screenshot
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (!isWide) {
                        BrandLogoBadge(sizeDp = 30)
                    }
                    Text(
                        text = "AI Relay Studio",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ZincWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (state.sessionUsage.totalMessages > 0) {
                        val usageBadgeText = formatCompactTokens(
                            tokens = state.sessionUsage.totalTokens,
                            hasExact = state.sessionUsage.hasExactCount
                        )
                        Surface(
                            onClick = { showUsageDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            color = CharcoalSurface,
                            border = BorderStroke(1.dp, HairlineOutline),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("chat_usage_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BarChart,
                                    contentDescription = "Session token usage",
                                    tint = EmeraldFree,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = usageBadgeText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ZincWhite,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    if (!isSignedIn && isFirebaseConfigured) {
                        Surface(
                            onClick = onSignIn,
                            shape = RoundedCornerShape(10.dp),
                            color = CharcoalSurface,
                            border = BorderStroke(1.dp, HairlineOutline),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("header_sign_in_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "G",
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF60A5FA),
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    text = "Sign in",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ZincWhite
                                )
                            }
                        }
                    }

                    Surface(
                        onClick = { viewModel.clearHistory() },
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("clear_chat_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.EditNote,
                                contentDescription = "New Chat",
                                tint = SlateMuted,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "New Chat",
                                style = MaterialTheme.typography.labelLarge,
                                color = ZincWhite
                            )
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = HairlineSubtle)

            // Compact provider tabs row (All-in-One + core 3 + enabled extras + custom HTTPS tabs)
            val visibleBuiltIns = remember(enabledExtraBuiltIns) {
                listOf(AiProvider.GEMINI, AiProvider.CHATGPT, AiProvider.CLAUDE, AiProvider.DEEPSEEK) +
                    listOf(AiProvider.GROK, AiProvider.QWEN).filter { it in enabledExtraBuiltIns }
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(visibleBuiltIns, key = { it.name }) { provider ->
                    val selected = activeCustomTab == null && state.activeProvider == provider
                    FilterChip(
                        selected = selected,
                        onClick = {
                            webViewPool.flushCookies()
                            viewModel.selectProvider(provider)
                        },
                        label = {
                            Text(
                                text = if (provider == AiProvider.GEMINI) "All-in-One" else provider.shortLabel,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CobaltContainer,
                            selectedLabelColor = OnCobaltContainer,
                            containerColor = Color.Transparent,
                            labelColor = SlateMuted
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = HairlineOutline,
                            selectedBorderColor = CobaltBright.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier.testTag("provider_chip_${provider.name.lowercase()}")
                    )
                }

                item(key = "gemini_web_login_chip") {
                    FilterChip(
                        selected = false,
                        onClick = {
                            val prompt = state.promptInput.ifBlank { state.lastRelayedPrompt }
                            if (prompt.isNotBlank()) {
                                copyToClipboard(prompt, "Copied prompt — opening Gemini Web")
                            }
                            RelayWebViewPool.openGeminiCustomTab(context)
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.OpenInBrowser,
                                contentDescription = "Open Gemini Web sign-in",
                                tint = CobaltBright,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = {
                            Text(
                                text = "Gemini Web",
                                style = MaterialTheme.typography.labelMedium,
                                color = CobaltBright
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = Color.Transparent,
                            labelColor = CobaltBright
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = false,
                            borderColor = CobaltBright.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.testTag("provider_chip_gemini_web")
                    )
                }

                items(customTabs, key = { "custom_${it.id}" }) { tab ->
                    val selected = activeCustomTab?.id == tab.id
                    FilterChip(
                        selected = selected,
                        onClick = {
                            webViewPool.flushCookies()
                            viewModel.selectCustomTab(tab.id)
                        },
                        label = {
                            Text(
                                text = tab.name,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CobaltContainer,
                            selectedLabelColor = OnCobaltContainer,
                            containerColor = Color.Transparent,
                            labelColor = SlateMuted
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = HairlineOutline,
                            selectedBorderColor = CobaltBright.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier.testTag("custom_tab_chip_${tab.id}")
                    )
                }
            }

            // Non-blocking banners
            AnimatedVisibility(visible = state.blockedBanner != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = RoseContainer,
                    border = BorderStroke(1.dp, RoseError.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = state.blockedBanner.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = RoseError,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { viewModel.dismissBanners() }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss banner",
                                tint = RoseError,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = state.statusNotice != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = CobaltContainer,
                    border = BorderStroke(1.dp, CobaltBright.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = state.statusNotice.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = OnCobaltContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { viewModel.dismissBanners() }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss notice",
                                tint = OnCobaltContainer,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (activeCustomTab != null) {
                // Custom HTTPS AI Link WebView Tab
                val poolKey = webViewPool.keyForCustom(activeCustomTab.id)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(ObsidianBg)
                ) {
                    androidx.compose.runtime.key(poolKey) {
                        AndroidView(
                            factory = {
                                webViewPool.getOrCreateByKey(poolKey, activeCustomTab.url).apply {
                                    (parent as? ViewGroup)?.removeView(this)
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Surface(
                    color = CharcoalSurface,
                    border = BorderStroke(1.dp, HairlineOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { webViewPool.goBackByKey(poolKey) }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "WebView back",
                                tint = SlateMuted
                            )
                        }
                        IconButton(onClick = { webViewPool.reloadByKey(poolKey) }) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Reload page",
                                tint = SlateMuted
                            )
                        }
                        Text(
                            text = state.lastRelayedPrompt.ifBlank { activeCustomTab.url.removePrefix("https://") },
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 6.dp)
                        )
                        Button(
                            onClick = {
                                val prompt = state.lastRelayedPrompt.ifBlank { state.promptInput }
                                val next = viewModel.advanceRelayProvider()
                                if (prompt.isNotBlank()) {
                                    copyToClipboard(prompt, "Copied — switched to ${next.displayName}")
                                } else {
                                    viewModel.showNotice("Switched to ${next.displayName}")
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("custom_webview_copy_next_button")
                        ) {
                            Text("Copy & Next", style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "Copy and open next AI tab",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            } else if (state.activeProvider == AiProvider.GEMINI) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (state.messages.isEmpty()) {
                        EmptyChatWelcome(
                            state = state,
                            hasOpenRouterKey = hasOpenRouterKey,
                            freeRoutersEnabled = freeRoutersEnabled,
                            isFirebaseConfigured = isFirebaseConfigured,
                            onSelectGeminiMode = { mode ->
                                viewModel.selectEngine(InferenceEngine.GEMINI_FIREBASE)
                                viewModel.selectGeminiMode(mode)
                            },
                            onSelectOpenRouterModel = { modelId ->
                                viewModel.selectOpenRouterModel(modelId)
                            },
                            onBrowseAllModels = { modelSheetOpen = true },
                            onQuickPrompt = { viewModel.updatePromptInput(it) },
                            onOpenSettings = onOpenSettings
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 880.dp)
                                .align(Alignment.TopCenter)
                        ) {
                            items(state.messages, key = { it.id }) { msg ->
                                ChatMessageItem(
                                    message = msg,
                                    freeRoutersEnabled = freeRoutersEnabled,
                                    isSpeaking = speakingMessageId == msg.id,
                                    onToggleAudio = {
                                        val started = ttsController.toggleSpeak(msg.id, msg.text)
                                        if (!started) {
                                            viewModel.showNotice("Audio playback isn't ready on this device yet.")
                                        }
                                    },
                                    onCopy = { copyToClipboard(it) },
                                    onRetryFreeModel = { viewModel.switchToFreeModelAndRetry(msg.id) },
                                    onOpenRelayProvider = { targetProvider ->
                                        val promptToCopy = state.lastRelayedPrompt
                                        if (promptToCopy.isNotBlank()) {
                                            copyToClipboard(promptToCopy, "Copied — paste into ${targetProvider.displayName}")
                                        }
                                        if (targetProvider == AiProvider.GEMINI) {
                                            RelayWebViewPool.openGeminiCustomTab(context)
                                        } else {
                                            webViewPool.flushCookies()
                                            viewModel.selectProvider(targetProvider)
                                        }
                                    },
                                    onSaveRelayReply = { msgId ->
                                        saveReplyTargetId = msgId
                                        saveReplyDraft = readClipboardText()
                                    },
                                    onContinueNextAi = {
                                        val priorPrompt = state.lastRelayedPrompt
                                        val next = viewModel.advanceRelayProvider()
                                        if (priorPrompt.isNotBlank()) {
                                            copyToClipboard(priorPrompt, "Copied — switched to ${next.displayName}")
                                        }
                                    },
                                    onOpenSettings = onOpenSettings
                                )
                            }
                        }
                    }
                }

                // Bottom Composer matching attached screenshots
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    ScreenshotComposer(
                        state = state,
                        hasOpenRouterKey = hasOpenRouterKey,
                        freeRoutersEnabled = freeRoutersEnabled,
                        isListening = isListening,
                        voicePartialText = voicePartialText,
                        onMicClick = { onMicTap() },
                        onPromptChange = { viewModel.updatePromptInput(it) },
                        onOpenModelPicker = { modelSheetOpen = true },
                        onSelectEffort = { viewModel.selectEffort(it) },
                        onToggleTaskMode = {
                            val next = if (state.geminiTaskMode == GeminiTaskMode.TASK) {
                                GeminiTaskMode.CHAT
                            } else {
                                GeminiTaskMode.TASK
                            }
                            viewModel.selectGeminiTaskMode(next)
                        },
                        onRunTripleCompare = { viewModel.runTripleCompare() },
                        onSend = {
                            if (isListening) {
                                speechController.stopListening()
                                voicePartialText = ""
                            }
                            viewModel.sendPrompt { provider, contextualPrompt, modelLabel ->
                                copyToClipboard(
                                    contextualPrompt,
                                    "Copied for $modelLabel — open ${provider.displayName} (no API key needed)"
                                )
                            }
                        },
                        onStop = { viewModel.stopAllStreams() },
                        modifier = Modifier.widthIn(max = 880.dp)
                    )
                }
            } else {
                // Persistent WebView Tab (ChatGPT / Claude / DeepSeek / Grok / Qwen)
                val provider = state.activeProvider
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(ObsidianBg)
                ) {
                    androidx.compose.runtime.key(provider) {
                        AndroidView(
                            factory = {
                                webViewPool.getOrCreate(provider).apply {
                                    (parent as? ViewGroup)?.removeView(this)
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // Docked Copy & Next Relay Bar
                Surface(
                    color = CharcoalSurface,
                    border = BorderStroke(1.dp, HairlineOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { webViewPool.goBack(provider) }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "WebView back",
                                tint = SlateMuted
                            )
                        }
                        IconButton(onClick = { webViewPool.reload(provider) }) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Reload page",
                                tint = SlateMuted
                            )
                        }
                        Text(
                            text = state.lastRelayedPrompt.ifBlank { "No prompt copied yet" },
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 6.dp)
                        )
                        Button(
                            onClick = {
                                val prompt = state.lastRelayedPrompt.ifBlank { state.promptInput }
                                val next = viewModel.advanceRelayProvider()
                                if (prompt.isNotBlank()) {
                                    copyToClipboard(prompt, "Copied — switched to ${next.displayName}")
                                } else {
                                    viewModel.showNotice("Switched to ${next.displayName}")
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("webview_copy_next_button")
                        ) {
                            Text("Copy & Next", style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "Copy and open next AI tab",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (modelSheetOpen) {
        com.example.ui.components.ModelPickerBottomSheet(
            title = "All-in-One Model Picker",
            availableModels = state.availableModels,
            isLoadingLive = state.isLoadingModels,
            isLiveSynced = state.isLiveModelsSynced,
            freeRoutersEnabled = freeRoutersEnabled,
            hasOpenRouterKey = hasOpenRouterKey,
            isFirebaseConfigured = isFirebaseConfigured,
            selectedGeminiMode = if (state.selectedEngine == InferenceEngine.GEMINI_FIREBASE) {
                state.selectedGeminiMode
            } else {
                null
            },
            selectedOpenRouterModelId = if (state.selectedEngine == InferenceEngine.OPENROUTER) {
                state.selectedOpenRouterModelId
            } else {
                null
            },
            onSelectGeminiMode = { mode ->
                viewModel.selectEngine(InferenceEngine.GEMINI_FIREBASE)
                viewModel.selectGeminiMode(mode)
            },
            onSelectOpenRouterModel = { model ->
                viewModel.selectOpenRouterModel(model.id)
            },
            onRefreshModels = { viewModel.refreshAvailableModels() },
            onOpenGeminiWeb = { RelayWebViewPool.openGeminiCustomTab(context) },
            onDismiss = { modelSheetOpen = false }
        )
    }

    saveReplyTargetId?.let { targetId ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { saveReplyTargetId = null },
            containerColor = CharcoalSurface,
            title = { Text("Save AI Reply to Thread", color = ZincWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Paste the reply from your signed-in web tab to keep your full multi-AI conversation together in one thread.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted
                    )
                    androidx.compose.material3.OutlinedTextField(
                        value = saveReplyDraft,
                        onValueChange = { saveReplyDraft = it },
                        placeholder = { Text("Paste reply here...") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_relay_reply_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveRelayReply(targetId, saveReplyDraft)
                        saveReplyTargetId = null
                        saveReplyDraft = ""
                    },
                    enabled = saveReplyDraft.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary)
                ) { Text("Save Reply") }
            },
            dismissButton = {
                TextButton(onClick = { saveReplyTargetId = null }) { Text("Cancel", color = SlateMuted) }
            }
        )
    }

    if (showUsageDialog) {
        SessionUsageDialog(
            usage = state.sessionUsage,
            onReset = {
                viewModel.resetSessionUsage()
                showUsageDialog = false
            },
            onDismiss = { showUsageDialog = false }
        )
    }
}

private fun formatCompactTokens(tokens: Int, hasExact: Boolean): String {
    val prefix = if (hasExact) "" else "~"
    val body = if (tokens >= 1000) {
        String.format(Locale.US, "%.1fk", tokens / 1000f)
    } else {
        tokens.toString()
    }
    return "$prefix$body tok"
}

private fun formatElapsed(ms: Long): String {
    if (ms <= 0L) return ""
    return if (ms < 1000L) "${ms}ms" else String.format(Locale.US, "%.1fs", ms / 1000f)
}

@Composable
private fun SessionUsageDialog(
    usage: SessionUsage,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalSurface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.BarChart,
                    contentDescription = null,
                    tint = EmeraldFree,
                    modifier = Modifier.size(20.dp)
                )
                Text("Session Usage", color = ZincWhite)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    UsageStatTile("Messages", usage.totalMessages.toString(), Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    UsageStatTile(
                        "Prompt",
                        formatCompactTokens(usage.totalPromptTokens, usage.hasExactCount).removeSuffix(" tok"),
                        Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    UsageStatTile(
                        "Output",
                        formatCompactTokens(usage.totalCompletionTokens, usage.hasExactCount).removeSuffix(" tok"),
                        Modifier.weight(1f)
                    )
                }

                if (usage.byProvider.isNotEmpty()) {
                    HorizontalDivider(color = HairlineSubtle)
                    Text(
                        text = "BY MODEL / PROVIDER",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateDim
                    )
                    usage.byProvider.entries
                        .sortedByDescending { it.value }
                        .forEach { (provider, count) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = provider,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ZincWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = formatCompactTokens(count, usage.hasExactCount),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CobaltBright
                                )
                            }
                        }
                }

                Text(
                    text = if (usage.hasExactCount) {
                        "Includes exact token counts reported by OpenRouter streams. Other providers use ~4 chars/token estimates."
                    } else {
                        "Estimated locally (~4 characters per token). Exact counts appear automatically when reported by OpenRouter."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateDim
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary)
            ) { Text("Done") }
        },
        dismissButton = {
            TextButton(
                onClick = onReset,
                modifier = Modifier.testTag("reset_usage_button")
            ) { Text("Reset", color = RoseError) }
        }
    )
}

@Composable
private fun UsageStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = ObsidianBg,
        border = BorderStroke(1.dp, HairlineOutline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = ZincWhite
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = SlateMuted
            )
        }
    }
}

@Composable
private fun ScreenshotComposer(
    state: ChatUiState,
    hasOpenRouterKey: Boolean,
    freeRoutersEnabled: Boolean,
    isListening: Boolean,
    voicePartialText: String,
    onMicClick: () -> Unit,
    onPromptChange: (String) -> Unit,
    onOpenModelPicker: () -> Unit,
    onSelectEffort: (ReasoningEffort) -> Unit,
    onToggleTaskMode: () -> Unit,
    onRunTripleCompare: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    var effortMenuOpen by remember { mutableStateOf(false) }
    val selectedOrModel = OpenRouterModelCatalog.findById(state.selectedOpenRouterModelId, state.availableModels)
    val modelPillLabel = if (state.selectedEngine == InferenceEngine.GEMINI_FIREBASE) {
        "Gemini • ${state.selectedGeminiMode.displayName}"
    } else {
        selectedOrModel.label
    }
    val modelPillBadge = when {
        state.selectedEngine == InferenceEngine.GEMINI_FIREBASE -> null
        selectedOrModel.isFree && freeRoutersEnabled && hasOpenRouterKey -> "$0"
        hasOpenRouterKey -> "API"
        else -> "WEB"
    }

    val composerBorderColor = when {
        isListening -> RoseError.copy(alpha = 0.72f)
        state.promptInput.isNotBlank() -> CobaltBright.copy(alpha = 0.55f)
        else -> HairlineOutline
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF13131A),
        tonalElevation = 2.dp,
        border = BorderStroke(1.dp, composerBorderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                if (state.promptInput.isEmpty()) {
                    Text(
                        text = when {
                            state.selectedEngine == InferenceEngine.GEMINI_FIREBASE &&
                                state.geminiTaskMode == GeminiTaskMode.TASK ->
                                "Describe a goal to turn into a checklist..."
                            state.selectedEngine == InferenceEngine.GEMINI_FIREBASE || hasOpenRouterKey ->
                                "Message $modelPillLabel..."
                            else ->
                                "Ask $modelPillLabel (copies to web tab — no API key)..."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = state.promptInput,
                    onValueChange = onPromptChange,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = ZincWhite),
                    cursorBrush = SolidColor(CobaltBright),
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chat_prompt_input")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Single unified searchable Model Picker button
                    Surface(
                        onClick = onOpenModelPicker,
                        shape = RoundedCornerShape(9.dp),
                        color = Color(0xFF18181D),
                        border = BorderStroke(1.dp, HairlineOutline),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("model_picker_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = when (modelPillBadge) {
                                    "$0" -> EmeraldFree
                                    "WEB" -> EmeraldFree
                                    else -> CobaltBright
                                },
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = modelPillLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = ZincWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (modelPillBadge != null) {
                                Text(
                                    text = modelPillBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (modelPillBadge == "$0" || modelPillBadge == "WEB") EmeraldFree else SlateMuted
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Choose AI model",
                                tint = SlateMuted,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    // Reasoning Effort selector pill (Low / Medium / High)
                    Box {
                        Surface(
                            onClick = { effortMenuOpen = true },
                            shape = RoundedCornerShape(9.dp),
                            color = Color(0xFF18181D),
                            border = BorderStroke(
                                1.dp,
                                if (state.effort == ReasoningEffort.HIGH) CobaltBright.copy(alpha = 0.55f) else HairlineOutline
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("effort_picker_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = "Reasoning effort",
                                    tint = if (state.effort == ReasoningEffort.HIGH) CobaltBright else SlateMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = state.effort.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ZincWhite,
                                    maxLines = 1
                                )
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = SlateMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = effortMenuOpen,
                            onDismissRequest = { effortMenuOpen = false },
                            modifier = Modifier.background(CharcoalSurface)
                        ) {
                            ReasoningEffort.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = option.displayName,
                                                color = if (option == state.effort) CobaltBright else ZincWhite,
                                                fontWeight = if (option == state.effort) FontWeight.SemiBold else FontWeight.Normal
                                            )
                                            Text(
                                                text = "${option.maxTokens} max",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SlateDim
                                            )
                                        }
                                    },
                                    onClick = {
                                        onSelectEffort(option)
                                        effortMenuOpen = false
                                    }
                                )
                            }
                        }
                    }

                    // Gemini Task Mode toggle (shown when Gemini native engine is selected)
                    if (state.selectedEngine == InferenceEngine.GEMINI_FIREBASE) {
                        val isTask = state.geminiTaskMode == GeminiTaskMode.TASK
                        Surface(
                            onClick = onToggleTaskMode,
                            shape = RoundedCornerShape(9.dp),
                            color = if (isTask) CobaltContainer else Color(0xFF18181D),
                            border = BorderStroke(
                                1.dp,
                                if (isTask) CobaltBright.copy(alpha = 0.65f) else HairlineOutline
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("gemini_task_mode_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Checklist,
                                    contentDescription = "Toggle Gemini Task Mode",
                                    tint = if (isTask) OnCobaltContainer else SlateMuted,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (isTask) "Task" else "Chat",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isTask) OnCobaltContainer else ZincWhite,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    if (freeRoutersEnabled) {
                        // Compact 3× $0 Compare pill (only visible when Free Agent Routers are enabled in Settings)
                        Surface(
                            onClick = onRunTripleCompare,
                            shape = RoundedCornerShape(9.dp),
                            color = Color(0xFF0E231C),
                            border = BorderStroke(1.dp, EmeraldFree.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("triple_compare_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ViewColumn,
                                    contentDescription = "Run 3x compare",
                                    tint = EmeraldFree,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "3× $0",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldFree
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.width(6.dp))

                // Microphone voice input button
                Surface(
                    onClick = onMicClick,
                    shape = RoundedCornerShape(10.dp),
                    color = if (isListening) RoseContainer else Color(0xFF18181D),
                    border = BorderStroke(
                        1.dp,
                        if (isListening) RoseError.copy(alpha = 0.7f) else HairlineOutline
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("voice_mic_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isListening) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            contentDescription = if (isListening) "Stop voice input" else "Speak prompt with microphone",
                            tint = if (isListening) RoseError else SlateMuted,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                Spacer(Modifier.width(6.dp))

                // Square-rounded cobalt up-arrow send button matching screenshot
                Surface(
                    onClick = { if (state.isAnyStreaming) onStop() else onSend() },
                    enabled = state.isAnyStreaming || state.promptInput.isNotBlank(),
                    shape = RoundedCornerShape(10.dp),
                    color = when {
                        state.isAnyStreaming -> RoseError
                        state.promptInput.isNotBlank() -> CobaltPrimary
                        else -> Color(0xFF1D3566)
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag(if (state.isAnyStreaming) "stop_stream_button" else "send_prompt_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (state.isAnyStreaming) Icons.Rounded.Stop else Icons.Rounded.ArrowUpward,
                            contentDescription = if (state.isAnyStreaming) "Stop streaming" else "Send prompt",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = isListening) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = RoseContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, RoseError.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = null,
                            tint = RoseError,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = voicePartialText.ifBlank { "Listening… tap mic to stop" },
                            style = MaterialTheme.typography.labelSmall,
                            color = ZincWhite,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyChatWelcome(
    state: ChatUiState,
    hasOpenRouterKey: Boolean,
    freeRoutersEnabled: Boolean,
    isFirebaseConfigured: Boolean,
    onSelectGeminiMode: (GeminiMode) -> Unit,
    onSelectOpenRouterModel: (String) -> Unit,
    onBrowseAllModels: () -> Unit,
    onQuickPrompt: (String) -> Unit,
    onOpenSettings: () -> Unit
) {
    val isGeminiSelected = state.selectedEngine == InferenceEngine.GEMINI_FIREBASE
    val modeBadge = if (hasOpenRouterKey) "API" else "WEB"

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF2563EB).copy(alpha = 0.14f),
                            Color(0xFF1D4ED8).copy(alpha = 0.04f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.16f),
                        radius = size.minDimension * 0.65f
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.16f),
                    radius = size.minDimension * 0.65f
                )
            }
    ) {
        item {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
            ) {
                BrandLogoBadge(sizeDp = 50)
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "All-in-One AI Chat",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = ZincWhite
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (hasOpenRouterKey) {
                        "Switch seamlessly between Claude, GPT-6.3 Astra, ChatGPT, and Gemini in one thread."
                    } else {
                        "No API keys required. Stream Gemini directly or relay any Claude, GPT-6.3 Astra, or ChatGPT prompt to your web tabs."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMuted,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                Spacer(Modifier.height(18.dp))

                Text(
                    text = "QUICK PICK MODEL",
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateDim
                )
                Spacer(Modifier.height(6.dp))

                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FilterChip(
                        selected = isGeminiSelected,
                        onClick = { onSelectGeminiMode(GeminiMode.BALANCED) },
                        label = { Text("Gemini") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CobaltPrimary,
                            selectedLabelColor = Color.White,
                            containerColor = CharcoalSurface,
                            labelColor = ZincWhite
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isGeminiSelected,
                            borderColor = HairlineOutline,
                            selectedBorderColor = CobaltBright
                        ),
                        modifier = Modifier.testTag("intro_model_gemini")
                    )

                    if (freeRoutersEnabled) {
                        OpenRouterModelCatalog.verifiedFreeModels.take(3).forEach { model ->
                            val selected = !isGeminiSelected && state.selectedOpenRouterModelId == model.id
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectOpenRouterModel(model.id) },
                                label = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(model.label)
                                        Text(
                                            text = if (hasOpenRouterKey) "$0" else "WEB",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) Color.White else EmeraldFree
                                        )
                                    }
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CobaltPrimary,
                                    selectedLabelColor = Color.White,
                                    containerColor = CharcoalSurface,
                                    labelColor = ZincWhite
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = EmeraldFree.copy(alpha = 0.35f),
                                    selectedBorderColor = CobaltBright
                                ),
                                modifier = Modifier.testTag("intro_model_${model.id.substringAfter('/').substringBefore(':')}")
                            )
                        }
                    }

                    // Featured quick picks for Claude, Codex & ChatGPT (WEB when keyless, API when key saved)
                    val featured = listOf(
                        OpenRouterModelCatalog.claudeModels.first(),
                        OpenRouterModelCatalog.codexModels.first(),
                        OpenRouterModelCatalog.chatGptModels.first()
                    )
                    featured.forEach { model ->
                        val selected = !isGeminiSelected && state.selectedOpenRouterModelId == model.id
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectOpenRouterModel(model.id) },
                            label = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(model.label)
                                    Text(
                                        text = modeBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = when {
                                            selected -> Color.White
                                            !hasOpenRouterKey -> EmeraldFree
                                            else -> SlateMuted
                                        }
                                    )
                                }
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CobaltPrimary,
                                selectedLabelColor = Color.White,
                                containerColor = CharcoalSurface,
                                labelColor = ZincWhite
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = HairlineOutline,
                                selectedBorderColor = CobaltBright
                            ),
                            modifier = Modifier.testTag("intro_model_${model.id.substringAfter('/')}")
                        )
                    }

                    FilterChip(
                        selected = false,
                        onClick = onBrowseAllModels,
                        label = {
                            Text(
                                text = "All ${state.availableModels.size + 2} models…",
                                color = CobaltBright
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CobaltContainer.copy(alpha = 0.6f),
                            labelColor = CobaltBright
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = false,
                            borderColor = CobaltBright.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.testTag("browse_all_models_chip")
                    )
                }

                Spacer(Modifier.height(16.dp))

                val starterItems = if (isGeminiSelected && state.geminiTaskMode == GeminiTaskMode.TASK) {
                    listOf(
                        Triple(Icons.Rounded.Checklist, "Plan an app feature with milestones & edge cases", CobaltBright),
                        Triple(Icons.Rounded.Code, "Create a debug checklist for slow Android startup", EmeraldFree),
                        Triple(Icons.Rounded.RocketLaunch, "Build a 7-day study sprint for Kotlin Coroutines", AmberWarn)
                    )
                } else {
                    listOf(
                        Triple(Icons.Rounded.Code, "Compare Kotlin Coroutines vs RxJava in 5 bullet points", EmeraldFree),
                        Triple(Icons.Rounded.ViewInAr, "Write a Blender 4.x bpy prompt plan for a matte-black studio lamp", CobaltBright),
                        Triple(Icons.Rounded.RocketLaunch, "Draft a clean checklist for shipping an open-source Android app", AmberWarn)
                    )
                }
                Column(
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    starterItems.forEach { (icon, prompt, accent) ->
                        Surface(
                            onClick = { onQuickPrompt(prompt) },
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFF121218),
                            border = BorderStroke(1.dp, HairlineOutline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 13.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = accent.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = prompt,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ZincWhite,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = SlateDim,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(
                        text = when {
                            !freeRoutersEnabled -> "Manage AI accounts & optional routers in Settings"
                            !hasOpenRouterKey && !isFirebaseConfigured -> "Add optional API keys in Settings"
                            !hasOpenRouterKey -> "Add optional OpenRouter key for direct streaming"
                            else -> "Manage AI accounts in Settings"
                        },
                        color = CobaltBright
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatMessageItem(
    message: ChatMessage,
    freeRoutersEnabled: Boolean,
    isSpeaking: Boolean,
    onToggleAudio: () -> Unit,
    onCopy: (String) -> Unit,
    onRetryFreeModel: () -> Unit,
    onOpenRelayProvider: (AiProvider) -> Unit,
    onSaveRelayReply: (String) -> Unit,
    onContinueNextAi: () -> Unit,
    onOpenSettings: () -> Unit
) {
    when (message.role) {
        MessageRole.USER -> {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Surface(
                    shape = RoundedCornerShape(
                        topStart = 16.dp,
                        topEnd = 16.dp,
                        bottomStart = 16.dp,
                        bottomEnd = 6.dp
                    ),
                    color = Color(0xFF14213D),
                    border = BorderStroke(1.dp, CobaltBright.copy(alpha = 0.28f)),
                    modifier = Modifier.widthIn(max = 360.dp)
                ) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ZincWhite,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
        }

        MessageRole.ASSISTANT -> {
            if (message.error != null) {
                val title = if (message.isPaymentRequired402) {
                    "${message.providerLabel} (402)"
                } else {
                    message.providerLabel
                }
                ErrorCalloutCard(
                    title = title,
                    message = message.error,
                    primaryLabel = "Continue with Next AI →",
                    onPrimaryClick = onContinueNextAi,
                    secondaryLabel = "Settings",
                    onSecondaryClick = onOpenSettings,
                    tertiaryLabel = if (message.isPaymentRequired402 && freeRoutersEnabled) "Use $0 Free" else null,
                    onTertiaryClick = if (message.isPaymentRequired402 && freeRoutersEnabled) onRetryFreeModel else null,
                    icon = Icons.Outlined.Info,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                StudioCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                val providerDotColor = remember(message.modelId, message.providerLabel) {
                                    val key = "${message.modelId} ${message.providerLabel}".lowercase()
                                    when {
                                        "codex" in key || "astra" in key -> EmeraldFree
                                        "claude" in key || "anthropic" in key -> AmberWarn
                                        "gemini" in key || "google" in key -> CobaltBright
                                        else -> SlateMuted
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(providerDotColor)
                                )
                                Text(
                                    text = message.providerLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ZincWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (message.isTaskMode) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = CobaltContainer,
                                        border = BorderStroke(1.dp, CobaltBright.copy(alpha = 0.45f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.TaskAlt,
                                                contentDescription = null,
                                                tint = OnCobaltContainer,
                                                modifier = Modifier.size(11.dp)
                                            )
                                            Text(
                                                text = "TASK",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = OnCobaltContainer
                                            )
                                        }
                                    }
                                }
                                if (message.isStreaming) {
                                    CircularProgressIndicator(
                                        strokeWidth = 1.8.dp,
                                        color = CobaltBright,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                            if (message.text.isNotBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = onToggleAudio,
                                        modifier = Modifier.testTag("audio_play_button_${message.id}")
                                    ) {
                                        Icon(
                                            imageVector = if (isSpeaking) Icons.Rounded.StopCircle else Icons.Rounded.VolumeUp,
                                            contentDescription = if (isSpeaking) "Stop audio playback" else "Read reply aloud",
                                            tint = if (isSpeaking) CobaltBright else SlateMuted,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    if (message.isTaskMode) {
                                        TextButton(
                                            onClick = { onCopy(message.text) },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("copy_checklist_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentCopy,
                                                contentDescription = "Copy checklist",
                                                tint = CobaltBright,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = "Copy Checklist",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = CobaltBright
                                            )
                                        }
                                    } else {
                                        IconButton(onClick = { onCopy(message.text) }) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentCopy,
                                                contentDescription = "Copy response",
                                                tint = SlateMuted,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Text(
                            text = message.text.ifEmpty { if (message.isStreaming) "Thinking..." else "" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = ZincWhite
                        )

                        // Per-message Effort, latency, and honest Usage metadata pills
                        val showMeta = !message.isStreaming && (message.usage != null || message.elapsedMs > 0L)
                        if (showMeta) {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                MetaChip(label = message.effort.displayName)
                                if (message.elapsedMs > 0L) {
                                    MetaChip(label = formatElapsed(message.elapsedMs))
                                }
                                message.usage?.let { u ->
                                    MetaChip(
                                        label = u.shortLabel(),
                                        accentColor = if (u.isExact) EmeraldFree else SlateMuted
                                    )
                                }
                            }
                        }

                        message.relayProvider?.let { target ->
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onOpenRelayProvider(target) },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("relay_open_${target.name.lowercase()}")
                                ) {
                                    Text("Open ${target.displayName}")
                                }
                                androidx.compose.material3.OutlinedButton(
                                    onClick = { onSaveRelayReply(message.id) },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, HairlineOutline),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("relay_save_reply_${message.id}")
                                ) {
                                    Text("Save Reply", color = ZincWhite)
                                }
                            }
                        }
                    }
                }
            }
        }

        MessageRole.COMPARE -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = message.providerLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = EmeraldFree
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    message.compareColumns.forEach { col ->
                        CompareColumnCard(col = col, onCopy = onCopy)
                    }
                }
            }
        }
    }
}

@Composable
private fun CompareColumnCard(
    col: CompareColumn,
    onCopy: (String) -> Unit
) {
    StudioCard(
        modifier = Modifier.width(268.dp),
        containerColor = SurfaceElevated
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = col.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = ZincWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (col.isFreeBadge) {
                    FreeDollarBadge()
                }
            }
            Spacer(Modifier.height(6.dp))
            if (col.error != null) {
                Text(
                    text = col.error,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (col.isPaymentRequired402) AmberWarn else RoseError
                )
            } else {
                Text(
                    text = col.text.ifEmpty { if (col.isStreaming) "Streaming..." else "" },
                    style = MaterialTheme.typography.bodySmall,
                    color = ZincWhite
                )
            }
            if (col.text.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                TextButton(
                    onClick = { onCopy(col.text) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy compare answer",
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Copy", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun MetaChip(
    label: String,
    accentColor: Color = SlateMuted
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = Color(0xFF141418),
        border = BorderStroke(1.dp, HairlineSubtle)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accentColor,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}
