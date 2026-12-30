package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.GeminiMode
import com.example.data.ModelProviderGroup
import com.example.data.OpenRouterModel
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.CobaltContainer
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.EmeraldFree
import com.example.ui.theme.HairlineOutline
import com.example.ui.theme.HairlineSubtle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnCobaltContainer
import com.example.ui.theme.SlateDim
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.ZincWhite

enum class ModelFilterTab(val label: String) {
    ALL("All"),
    CLAUDE("Claude"),
    CODEX("Codex"),
    CHATGPT("ChatGPT"),
    GEMINI("Gemini"),
    GROK("Grok"),
    FREE("Free ($0)")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelPickerBottomSheet(
    title: String = "Choose AI Model",
    availableModels: List<OpenRouterModel>,
    isLoadingLive: Boolean,
    isLiveSynced: Boolean,
    freeRoutersEnabled: Boolean,
    hasOpenRouterKey: Boolean,
    isFirebaseConfigured: Boolean,
    selectedGeminiMode: GeminiMode?,
    selectedOpenRouterModelId: String?,
    onSelectGeminiMode: (GeminiMode) -> Unit,
    onSelectOpenRouterModel: (OpenRouterModel) -> Unit,
    onRefreshModels: () -> Unit,
    onOpenGeminiWeb: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(ModelFilterTab.ALL) }

    val visibleFilterTabs = remember(freeRoutersEnabled) {
        ModelFilterTab.entries.filter { tab ->
            freeRoutersEnabled || tab != ModelFilterTab.FREE
        }
    }

    val filteredModels = remember(availableModels, searchQuery, activeFilter, freeRoutersEnabled) {
        val q = searchQuery.trim().lowercase()
        availableModels.filter { model ->
            if (!freeRoutersEnabled && model.isFree) return@filter false
            val matchesFilter = when (activeFilter) {
                ModelFilterTab.ALL -> true
                ModelFilterTab.CLAUDE -> model.group == ModelProviderGroup.CLAUDE
                ModelFilterTab.CODEX -> model.group == ModelProviderGroup.CODEX
                ModelFilterTab.CHATGPT -> model.group == ModelProviderGroup.CHATGPT
                ModelFilterTab.GEMINI -> model.group == ModelProviderGroup.GEMINI_API
                ModelFilterTab.GROK -> model.group == ModelProviderGroup.GROK
                ModelFilterTab.FREE -> model.isFree
            }
            val matchesQuery = q.isEmpty() ||
                model.label.lowercase().contains(q) ||
                model.id.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    val showNativeGemini = (activeFilter == ModelFilterTab.ALL || activeFilter == ModelFilterTab.GEMINI) &&
        (searchQuery.isBlank() || "gemini".contains(searchQuery.trim().lowercase()) || "balanced".contains(searchQuery.trim().lowercase()) || "fast".contains(searchQuery.trim().lowercase()))

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CharcoalSurface,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .padding(top = 14.dp, bottom = 12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ZincWhite
                    )
                    Text(
                        text = when {
                            isLoadingLive -> "Syncing live model list from OpenRouter..."
                            isLiveSynced -> "${filteredModels.size + if (showNativeGemini) 2 else 0} models • Live OpenRouter catalog"
                            else -> "${filteredModels.size + if (showNativeGemini) 2 else 0} models • Tap refresh for latest catalog"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isLiveSynced) EmeraldFree else SlateMuted
                    )
                }

                if (isLoadingLive) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = CobaltBright,
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .size(18.dp)
                    )
                } else {
                    IconButton(
                        onClick = onRefreshModels,
                        modifier = Modifier.testTag("refresh_models_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh model list",
                            tint = CobaltBright
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close model picker",
                        tint = SlateMuted
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search Claude, Astra, Codex, o3, Gemini...", color = SlateDim) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = SlateMuted,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                tint = SlateMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CobaltBright,
                    unfocusedBorderColor = HairlineOutline,
                    focusedContainerColor = ObsidianBg,
                    unfocusedContainerColor = ObsidianBg
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("model_picker_search_input")
            )

            // Provider filter chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(visibleFilterTabs, key = { it.name }) { tab ->
                    val selected = activeFilter == tab
                    FilterChip(
                        selected = selected,
                        onClick = { activeFilter = tab },
                        label = { Text(tab.label, style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CobaltPrimary,
                            selectedLabelColor = Color.White,
                            containerColor = ObsidianBg,
                            labelColor = SlateMuted
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = HairlineOutline,
                            selectedBorderColor = CobaltBright
                        ),
                        modifier = Modifier.testTag("model_filter_${tab.name.lowercase()}")
                    )
                }
            }

            HorizontalDivider(thickness = 1.dp, color = HairlineSubtle)

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f, fill = false)
            ) {
                if (showNativeGemini) {
                    item(key = "header_gemini_native") {
                        Text(
                            text = "GEMINI (IN-APP FIREBASE)",
                            style = MaterialTheme.typography.labelSmall,
                            color = CobaltBright,
                            modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
                        )
                    }
                    items(GeminiMode.entries, key = { "native_${it.name}" }) { mode ->
                        val isSelected = selectedGeminiMode == mode
                        ModelSheetRow(
                            title = "Gemini ${mode.displayName}",
                            subtitle = if (isFirebaseConfigured) mode.modelId else "Add google-services.json for in-app Gemini",
                            badgeText = "APP",
                            badgeColor = CobaltBright,
                            isSelected = isSelected,
                            onClick = {
                                onSelectGeminiMode(mode)
                                onDismiss()
                            }
                        )
                    }
                }

                val groupsToRender = listOf(
                    ModelProviderGroup.CLAUDE to "CLAUDE (ANTHROPIC • API)",
                    ModelProviderGroup.CODEX to "CODEX (CODING • OPENAI • API)",
                    ModelProviderGroup.CHATGPT to "CHATGPT / O-SERIES (OPENAI • API)",
                    ModelProviderGroup.GEMINI_API to "GEMINI (OPENROUTER • API)",
                    ModelProviderGroup.GROK to "GROK (XAI • API)",
                    ModelProviderGroup.FREE to "FREE ($0 • OPENROUTER)"
                )

                groupsToRender.forEach { (group, headerLabel) ->
                    val groupItems = filteredModels.filter { it.group == group }
                    if (groupItems.isNotEmpty()) {
                        item(key = "header_${group.name}") {
                            Text(
                                text = headerLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (group == ModelProviderGroup.FREE) EmeraldFree else SlateMuted,
                                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                            )
                        }
                        items(groupItems, key = { "or_${it.id}" }) { model ->
                            val isSelected = selectedGeminiMode == null && selectedOpenRouterModelId == model.id
                            ModelSheetRow(
                                title = model.label,
                                subtitle = if (hasOpenRouterKey) model.id else "${model.id} • Needs OpenRouter key",
                                badgeText = if (model.isFree) "$0" else "API",
                                badgeColor = if (model.isFree) EmeraldFree else SlateMuted,
                                isSelected = isSelected,
                                onClick = {
                                    onSelectOpenRouterModel(model)
                                    onDismiss()
                                }
                            )
                        }
                    }
                }

                if (filteredModels.isEmpty() && !showNativeGemini) {
                    item(key = "empty_state") {
                        Text(
                            text = "No matching models for \"$searchQuery\".",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateMuted,
                            modifier = Modifier.padding(vertical = 24.dp)
                        )
                    }
                }

                if (onOpenGeminiWeb != null) {
                    item(key = "open_gemini_web") {
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = HairlineSubtle,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                        TextButton(
                            onClick = {
                                onOpenGeminiWeb()
                                onDismiss()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInBrowser,
                                contentDescription = null,
                                tint = CobaltBright,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Open Gemini Web (Chrome Custom Tab)", color = CobaltBright)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModelSheetRow(
    title: String,
    subtitle: String,
    badgeText: String,
    badgeColor: Color,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) CobaltContainer else ObsidianBg,
        border = BorderStroke(1.dp, if (isSelected) CobaltBright.copy(alpha = 0.65f) else HairlineOutline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = if (isSelected) CobaltBright else badgeColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = if (isSelected) OnCobaltContainer else ZincWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = badgeColor
                )
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected",
                        tint = CobaltBright,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
