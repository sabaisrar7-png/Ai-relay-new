package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewColumn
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.data.AiProvider
import com.example.data.ChatMessage
import com.example.data.CompareColumn
import com.example.data.GeminiMode
import com.example.data.InferenceEngine
import com.example.data.MessageRole
import com.example.data.OpenRouterModelCatalog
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

    fun copyToClipboard(text: String, notice: String = "Copied to clipboard") {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("AI Relay Prompt", text))
        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        viewModel.recordRelayedPrompt(text)
        viewModel.showNotice(notice)
    }

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty() && state.activeProvider == AiProvider.GEMINI) {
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

            // Compact provider tabs row (Gemini Hub + Persistent WebViews)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(AiProvider.entries) { provider ->
                    val selected = state.activeProvider == provider
                    FilterChip(
                        selected = selected,
                        onClick = {
                            webViewPool.flushCookies()
                            viewModel.selectProvider(provider)
                        },
                        label = {
                            Text(
                                text = provider.shortLabel,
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

            if (state.activeProvider == AiProvider.GEMINI) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (state.messages.isEmpty()) {
                        EmptyChatWelcome(
                            hasOpenRouterKey = hasOpenRouterKey,
                            isFirebaseConfigured = isFirebaseConfigured,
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
                                    onCopy = { copyToClipboard(it) },
                                    onRetryFreeModel = { viewModel.switchToFreeModelAndRetry(msg.id) },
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
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    ScreenshotComposer(
                        state = state,
                        hasOpenRouterKey = hasOpenRouterKey,
                        isFirebaseConfigured = isFirebaseConfigured,
                        onPromptChange = { viewModel.updatePromptInput(it) },
                        onSelectEngine = { viewModel.selectEngine(it) },
                        onSelectGeminiMode = { viewModel.selectGeminiMode(it) },
                        onSelectOpenRouterModel = { viewModel.selectOpenRouterModel(it) },
                        onRunTripleCompare = { viewModel.runTripleCompare() },
                        onSend = { viewModel.sendPrompt() },
                        onStop = { viewModel.stopAllStreams() },
                        onOpenGeminiCustomTab = { RelayWebViewPool.openGeminiCustomTab(context) },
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
}

@Composable
private fun ScreenshotComposer(
    state: ChatUiState,
    hasOpenRouterKey: Boolean,
    isFirebaseConfigured: Boolean,
    onPromptChange: (String) -> Unit,
    onSelectEngine: (InferenceEngine) -> Unit,
    onSelectGeminiMode: (GeminiMode) -> Unit,
    onSelectOpenRouterModel: (String) -> Unit,
    onRunTripleCompare: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onOpenGeminiCustomTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    var engineMenuOpen by remember { mutableStateOf(false) }
    var modelMenuOpen by remember { mutableStateOf(false) }

    val activeLabel = if (state.selectedEngine == InferenceEngine.GEMINI_FIREBASE) {
        "Gemini"
    } else {
        "OpenRouter"
    }
    val modelPillLabel = if (state.selectedEngine == InferenceEngine.GEMINI_FIREBASE) {
        "${state.selectedGeminiMode.displayName}"
    } else {
        OpenRouterModelCatalog.findById(state.selectedOpenRouterModelId).label
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF111115),
        border = BorderStroke(1.dp, HairlineOutline)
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
                        text = if (state.selectedEngine == InferenceEngine.GEMINI_FIREBASE) {
                            "Message Gemini..."
                        } else {
                            "Message $modelPillLabel..."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateDim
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
                    // Engine selector pill
                    Box {
                        Surface(
                            onClick = { engineMenuOpen = true },
                            shape = RoundedCornerShape(9.dp),
                            color = Color(0xFF18181D),
                            border = BorderStroke(1.dp, HairlineOutline),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("engine_picker_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = SlateMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = activeLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ZincWhite
                                )
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = SlateMuted,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = engineMenuOpen,
                            onDismissRequest = { engineMenuOpen = false },
                            modifier = Modifier.background(CharcoalSurface)
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text("Gemini (Firebase AI)", fontWeight = FontWeight.Medium)
                                        Text(
                                            text = if (isFirebaseConfigured) "Configured" else "Optional — add google-services.json",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SlateMuted
                                        )
                                    }
                                },
                                onClick = {
                                    onSelectEngine(InferenceEngine.GEMINI_FIREBASE)
                                    engineMenuOpen = false
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text("OpenRouter ($0 / Custom)", fontWeight = FontWeight.Medium)
                                        Text(
                                            text = if (hasOpenRouterKey) "Local key stored" else "Add key in Settings",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SlateMuted
                                        )
                                    }
                                },
                                onClick = {
                                    onSelectEngine(InferenceEngine.OPENROUTER)
                                    engineMenuOpen = false
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Open Gemini Web Tab")
                                    }
                                },
                                onClick = {
                                    onOpenGeminiCustomTab()
                                    engineMenuOpen = false
                                }
                            )
                        }
                    }

                    // Model / Mode selector pill
                    Box {
                        Surface(
                            onClick = { modelMenuOpen = true },
                            shape = RoundedCornerShape(9.dp),
                            color = Color(0xFF18181D),
                            border = BorderStroke(1.dp, HairlineOutline),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("model_picker_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = null,
                                    tint = CobaltBright,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = modelPillLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ZincWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = SlateMuted,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = modelMenuOpen,
                            onDismissRequest = { modelMenuOpen = false },
                            modifier = Modifier
                                .background(CharcoalSurface)
                                .widthIn(min = 250.dp)
                        ) {
                            if (state.selectedEngine == InferenceEngine.GEMINI_FIREBASE) {
                                GeminiMode.entries.forEach { mode ->
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text("Gemini ${mode.displayName}", fontWeight = FontWeight.Medium)
                                                Text(mode.modelId, style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                                            }
                                        },
                                        onClick = {
                                            onSelectGeminiMode(mode)
                                            modelMenuOpen = false
                                        }
                                    )
                                }
                            }
                            OpenRouterModelCatalog.verifiedFreeModels.forEach { model ->
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(model.label, fontWeight = FontWeight.Medium)
                                                Text(
                                                    text = if (hasOpenRouterKey) model.id else "Add key in Settings",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = SlateMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            FreeDollarBadge()
                                        }
                                    },
                                    onClick = {
                                        onSelectOpenRouterModel(model.id)
                                        modelMenuOpen = false
                                    }
                                )
                            }
                        }
                    }

                    // Compact 3× $0 Compare pill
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

                Spacer(Modifier.width(8.dp))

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
        }
    }
}

@Composable
private fun EmptyChatWelcome(
    hasOpenRouterKey: Boolean,
    isFirebaseConfigured: Boolean,
    onQuickPrompt: (String) -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        BrandLogoBadge(sizeDp = 44)
        Spacer(Modifier.height(14.dp))
        Text(
            text = "AI Relay Studio",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = ZincWhite
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = when {
                hasOpenRouterKey && isFirebaseConfigured ->
                    "Gemini (Firebase AI) and 6 verified $0 :free OpenRouter models are ready."
                hasOpenRouterKey ->
                    "OpenRouter $0 :free models and persistent AI web tabs are ready right away."
                isFirebaseConfigured ->
                    "Gemini is ready via Firebase AI. Add an optional OpenRouter key for $0 multi-model compare."
                else ->
                    "Persistent AI web tabs, 3D Studio, and MP4 Video Editor work right away. Add an optional OpenRouter key in Settings for $0 streaming."
            },
            style = MaterialTheme.typography.bodySmall,
            color = SlateMuted,
            modifier = Modifier.widthIn(max = 460.dp)
        )
        Spacer(Modifier.height(18.dp))
        val starters = listOf(
            "Compare Kotlin Coroutines vs RxJava in 5 bullet points",
            "Write a Blender 4.x bpy prompt plan for a matte-black studio lamp",
            "Draft a clean checklist for shipping an open-source Android app"
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.widthIn(max = 520.dp)
        ) {
            starters.forEach { prompt ->
                Surface(
                    onClick = { onQuickPrompt(prompt) },
                    shape = RoundedCornerShape(12.dp),
                    color = CharcoalSurface,
                    border = BorderStroke(1.dp, HairlineOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.bodySmall,
                        color = ZincWhite,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
            if (!hasOpenRouterKey && !isFirebaseConfigured) {
                TextButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text("Configure optional OpenRouter or Firebase in Settings", color = CobaltBright)
                }
            }
        }
    }
}

@Composable
private fun ChatMessageItem(
    message: ChatMessage,
    onCopy: (String) -> Unit,
    onRetryFreeModel: () -> Unit,
    onContinueNextAi: () -> Unit,
    onOpenSettings: () -> Unit
) {
    when (message.role) {
        MessageRole.USER -> {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF18181D),
                    border = BorderStroke(1.dp, HairlineOutline),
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
                    tertiaryLabel = if (message.isPaymentRequired402) "Use $0 Free" else null,
                    onTertiaryClick = if (message.isPaymentRequired402) onRetryFreeModel else null,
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
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = message.providerLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = CobaltBright
                                )
                                if (message.isStreaming) {
                                    Spacer(Modifier.width(8.dp))
                                    CircularProgressIndicator(
                                        strokeWidth = 1.8.dp,
                                        color = CobaltBright,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                            if (message.text.isNotBlank()) {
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

                        Text(
                            text = message.text.ifEmpty { if (message.isStreaming) "Thinking..." else "" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = ZincWhite
                        )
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
