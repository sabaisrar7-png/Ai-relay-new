package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.OpenRouterModelCatalog
import com.example.data.PromptStarterCatalog
import com.example.data.ReasoningEffort
import com.example.data.TeamPreset
import com.example.data.TeamStepState
import com.example.ui.components.FreeDollarBadge
import com.example.ui.components.StudioBadge
import com.example.ui.components.StudioCard
import java.util.Locale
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
import com.example.ui.theme.RoseError
import com.example.ui.theme.SlateDim
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.ZincWhite

@Composable
fun TeamScreen(
    viewModel: TeamViewModel,
    hasOpenRouterKey: Boolean = false,
    isFirebaseConfigured: Boolean = true
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showSaveDialog by remember { mutableStateOf(false) }
    var presetNameInput by remember { mutableStateOf("") }

    fun copyText(text: String) {
        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cb.setPrimaryClip(ClipData.newPlainText("Team Handoff", text))
    }

    fun shareText(text: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_TEXT, text)
            type = "text/plain"
        }
        context.startActivity(Intent.createChooser(sendIntent, "Share Team Output"))
    }

    val completedCount = state.steps.count { it.isDone }
    val activeStepNumber = state.steps.firstOrNull { it.isStreaming }?.stepNumber
    val animatedProgress by animateFloatAsState(
        targetValue = (completedCount.toFloat() / state.steps.size.coerceAtLeast(1)).coerceIn(0f, 1f),
        label = "team_progress"
    )
    val finalStep = state.steps.lastOrNull()
    val hasFinalOutput = finalStep?.isDone == true && finalStep.outputText.isNotBlank()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        // Slim header bar with subtle ambient studio glow
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF2563EB).copy(alpha = 0.12f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.15f, size.height * 0.5f),
                            radius = size.width * 0.45f
                        ),
                        center = Offset(size.width * 0.15f, size.height * 0.5f),
                        radius = size.width * 0.45f
                    )
                }
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Team Pipeline",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ZincWhite
                )
                Text(
                    text = if (state.freeRoutersEnabled) {
                        "Chain Claude, ChatGPT, Gemini & $0 free models"
                    } else {
                        "Chain Claude, ChatGPT & Gemini in 3 steps"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMuted
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (state.sessionUsage.totalMessages > 0) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CharcoalSurface,
                        border = BorderStroke(1.dp, HairlineOutline),
                        modifier = Modifier.testTag("team_usage_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BarChart,
                                contentDescription = "Team session token usage",
                                tint = EmeraldFree,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = formatTeamTokens(
                                    state.sessionUsage.totalTokens,
                                    state.sessionUsage.hasExactCount
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = ZincWhite
                            )
                        }
                    }
                }
                IconButton(
                    onClick = { showSaveDialog = true },
                    modifier = Modifier.testTag("save_team_preset_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BookmarkAdd,
                        contentDescription = "Save pipeline preset",
                        tint = CobaltBright
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = HairlineSubtle)

        // Pipeline progress strip
        AnimatedVisibility(visible = state.isRunning || completedCount > 0) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0E0E12))
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when {
                            state.isRunning && activeStepNumber != null ->
                                "Running step $activeStepNumber of ${state.steps.size}…"
                            completedCount == state.steps.size ->
                                "${state.steps.size}/${state.steps.size} Complete"
                            else ->
                                "$completedCount/${state.steps.size} steps complete"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (completedCount == state.steps.size) EmeraldFree else CobaltBright
                    )
                    Text(
                        text = "${(animatedProgress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMuted
                    )
                }
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    color = if (completedCount == state.steps.size) EmeraldFree else CobaltPrimary,
                    trackColor = HairlineOutline,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
            }
        }

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 880.dp)
            ) {
                // Built-in team presets (Claude -> Script -> Gemini, Best Together $0, etc.)
                item {
                    val allPresets = remember(state.savedPresets, state.freeRoutersEnabled) {
                        val builtIns = TeamPreset.builtInPresets().filter { preset ->
                            state.freeRoutersEnabled ||
                                (preset.id != TeamPreset.ID_BEST_TOGETHER_FREE && preset.id != TeamPreset.ID_FREE_CHAIN)
                        }
                        builtIns + state.savedPresets
                    }
                    Text(
                        text = "TEAM COMBO",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateDim
                    )
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(allPresets, key = { it.id }) { preset ->
                            val selected = state.activePresetTitle == preset.title
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.applyPreset(preset) },
                                label = {
                                    Text(
                                        text = preset.title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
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
                                    borderColor = if (preset.id == TeamPreset.ID_BEST_TOGETHER_FREE) {
                                        EmeraldFree.copy(alpha = 0.45f)
                                    } else {
                                        HairlineOutline
                                    },
                                    selectedBorderColor = CobaltBright
                                ),
                                modifier = Modifier.testTag("team_preset_${preset.id}")
                            )
                        }
                    }
                }

                // Tap-to-build smart prompts
                item {
                    Text(
                        text = "TAP TO BUILD A PROMPT",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateDim
                    )
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PromptStarterCatalog.starters, key = { it.id }) { starter ->
                            Surface(
                                onClick = { viewModel.applyPromptStarter(starter) },
                                shape = RoundedCornerShape(10.dp),
                                color = CobaltContainer.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, CobaltBright.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("prompt_starter_${starter.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = CobaltBright,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = starter.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = OnCobaltContainer
                                    )
                                }
                            }
                        }
                    }
                }

                // Goal composer with Make Prompt + Run All 3 Steps
                item {
                    StudioCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = Color(0xFF13131A),
                        borderColor = CobaltBright.copy(alpha = 0.28f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            OutlinedTextField(
                                value = state.goalInput,
                                onValueChange = { viewModel.updateGoal(it) },
                                label = { Text("Pipeline Goal (or type a short idea)") },
                                placeholder = { Text("Tap a starter above or write a topic like 'AI video editing tips'...") },
                                minLines = 2,
                                maxLines = 5,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CobaltBright,
                                    unfocusedBorderColor = HairlineOutline,
                                    focusedContainerColor = ObsidianBg,
                                    unfocusedContainerColor = ObsidianBg
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("team_goal_input")
                            )
                            Spacer(Modifier.height(10.dp))
                            // Reasoning Effort selector row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = null,
                                    tint = SlateMuted,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Effort",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SlateMuted
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ReasoningEffort.entries.forEach { option ->
                                        val selected = state.effort == option
                                        FilterChip(
                                            selected = selected,
                                            onClick = { viewModel.selectEffort(option) },
                                            label = {
                                                Text(
                                                    text = option.displayName,
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = CobaltContainer,
                                                selectedLabelColor = OnCobaltContainer,
                                                containerColor = ObsidianBg,
                                                labelColor = SlateMuted
                                            ),
                                            border = FilterChipDefaults.filterChipBorder(
                                                enabled = true,
                                                selected = selected,
                                                borderColor = HairlineOutline,
                                                selectedBorderColor = CobaltBright.copy(alpha = 0.65f)
                                            ),
                                            modifier = Modifier.testTag("team_effort_${option.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { viewModel.generateSmartPrompt() },
                                    enabled = !state.isBuildingPrompt && !state.isRunning,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, CobaltBright.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("make_prompt_button")
                                ) {
                                    if (state.isBuildingPrompt) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            color = CobaltBright,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    } else {
                                        Icon(
                                            Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = CobaltBright,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text("Make Prompt", color = CobaltBright)
                                }

                                if (state.isRunning) {
                                    Button(
                                        onClick = { viewModel.cancelPipeline() },
                                        colors = ButtonDefaults.buttonColors(containerColor = RoseError),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("team_stop_button")
                                    ) {
                                        Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Stop")
                                    }
                                } else {
                                    Button(
                                        onClick = { viewModel.runFullPipeline() },
                                        colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("team_run_all_button")
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Run All 3 Steps")
                                    }
                                }
                            }
                            AnimatedVisibility(visible = state.notice != null) {
                                Text(
                                    text = state.notice.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CobaltBright,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                            }
                        }
                    }
                }

                // Connected vertical timeline of 3 steps
                items(state.steps, key = { it.stepNumber }) { step ->
                    val isLast = step.stepNumber == state.steps.size
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Timeline node + vertical connector
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(26.dp)
                                .fillMaxHeight()
                        ) {
                            Spacer(Modifier.height(14.dp))
                            TimelineNode(step = step)
                            if (!isLast) {
                                Box(
                                    modifier = Modifier
                                        .width(2.dp)
                                        .weight(1f)
                                        .padding(top = 4.dp)
                                        .background(
                                            when {
                                                step.isDone -> EmeraldFree.copy(alpha = 0.55f)
                                                step.isStreaming -> CobaltBright.copy(alpha = 0.6f)
                                                else -> HairlineOutline
                                            }
                                        )
                                )
                            }
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            TeamStepCard(
                                step = step,
                                isAnyRunning = state.isRunning,
                                freeRoutersEnabled = state.freeRoutersEnabled,
                                availableModels = state.availableModels,
                                isLoadingModels = state.isLoadingModels,
                                isLiveModelsSynced = state.isLiveModelsSynced,
                                hasOpenRouterKey = hasOpenRouterKey,
                                isFirebaseConfigured = isFirebaseConfigured,
                                onRefreshModels = { viewModel.refreshAvailableModels() },
                                onSelectModel = { viewModel.updateStepModel(step.stepNumber, it) },
                                onSelectRole = { viewModel.updateStepRole(step.stepNumber, it) },
                                onUpdatePrompt = { viewModel.updateStepInput(step.stepNumber, it) },
                                onRunStep = { viewModel.runSingleStep(step.stepNumber) },
                                onCopyOutput = { copyText(it) },
                                onUseFreeModel = {
                                    val freeModel = OpenRouterModelCatalog.verifiedFreeModels
                                        .getOrElse(step.stepNumber - 1) { OpenRouterModelCatalog.defaultModel }
                                    viewModel.updateStepModel(step.stepNumber, freeModel.id)
                                    viewModel.runSingleStep(step.stepNumber)
                                }
                            )
                        }
                    }
                }

                // Final Output Summary card when Step 3 finishes
                if (hasFinalOutput && finalStep != null) {
                    item(key = "final_summary_card") {
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFF0E1526),
                            border = BorderStroke(1.5.dp, CobaltBright.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("team_final_output_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = EmeraldFree,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Final Team Output",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ZincWhite
                                        )
                                    }
                                    StudioBadge(label = "READY")
                                }
                                Text(
                                    text = finalStep.outputText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ZincWhite
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { copyText(finalStep.outputText) },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("team_copy_final_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = "Copy final output",
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Copy Final")
                                    }
                                    OutlinedButton(
                                        onClick = { shareText(finalStep.outputText) },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, CobaltBright.copy(alpha = 0.5f)),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("team_share_final_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Share,
                                            contentDescription = "Share final output",
                                            tint = CobaltBright,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Share", color = CobaltBright)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = CharcoalSurface,
            title = { Text("Save Team Preset") },
            text = {
                OutlinedTextField(
                    value = presetNameInput,
                    onValueChange = { presetNameInput = it },
                    label = { Text("Preset Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveCurrentAsPreset(presetNameInput)
                        presetNameInput = ""
                        showSaveDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun TeamStepCard(
    step: TeamStepState,
    isAnyRunning: Boolean,
    freeRoutersEnabled: Boolean,
    availableModels: List<com.example.data.OpenRouterModel>,
    isLoadingModels: Boolean,
    isLiveModelsSynced: Boolean,
    hasOpenRouterKey: Boolean,
    isFirebaseConfigured: Boolean,
    onRefreshModels: () -> Unit,
    onSelectModel: (String) -> Unit,
    onSelectRole: (String) -> Unit,
    onUpdatePrompt: (String) -> Unit,
    onRunStep: () -> Unit,
    onCopyOutput: (String) -> Unit,
    onUseFreeModel: () -> Unit
) {
    var modelSheetOpen by remember { mutableStateOf(false) }
    var roleDropdownOpen by remember { mutableStateOf(false) }

    val roleSuggestions = listOf(
        "Script Writer", "Architect", "Researcher", "Structure & Hooks",
        "Coder", "Hook Editor", "Critic", "Final Polish"
    )

    val modelLabel = when {
        step.modelId == "gemini:BALANCED" -> "Gemini Balanced"
        step.modelId == "gemini:FAST" -> "Gemini Fast"
        else -> OpenRouterModelCatalog.findById(step.modelId, availableModels).label
    }
    val isGemini = step.modelId.startsWith("gemini:")
    val isFree = step.modelId.endsWith(":free")

    StudioCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Clickable Role selector (Step N • Role v)
                Box {
                    Surface(
                        onClick = { roleDropdownOpen = true },
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Transparent,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "STEP ${step.stepNumber} • ${step.role.uppercase()}",
                                style = MaterialTheme.typography.labelMedium,
                                color = CobaltBright,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Change step role",
                                tint = CobaltBright,
                                modifier = Modifier.size(16.dp)
                            )
                            if (step.isStreaming) {
                                Spacer(Modifier.width(6.dp))
                                CircularProgressIndicator(
                                    strokeWidth = 1.8.dp,
                                    color = CobaltBright,
                                    modifier = Modifier.size(12.dp)
                                )
                            } else if (step.isDone) {
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Step completed",
                                    tint = EmeraldFree,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    DropdownMenu(
                        expanded = roleDropdownOpen,
                        onDismissRequest = { roleDropdownOpen = false },
                        modifier = Modifier.background(CharcoalSurface)
                    ) {
                        roleSuggestions.forEach { role ->
                            DropdownMenuItem(
                                text = { Text(role) },
                                onClick = {
                                    onSelectRole(role)
                                    roleDropdownOpen = false
                                }
                            )
                        }
                    }
                }

                // Multi-provider searchable model picker (All Claude, ChatGPT, Gemini, Grok, optional $0)
                Surface(
                    onClick = { modelSheetOpen = true },
                    shape = RoundedCornerShape(8.dp),
                    color = ObsidianBg,
                    border = BorderStroke(1.dp, HairlineOutline),
                    modifier = Modifier.height(48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = modelLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = ZincWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        when {
                            isFree -> FreeDollarBadge()
                            isGemini -> StudioBadge(label = "GEMINI")
                            else -> StudioBadge(label = if (hasOpenRouterKey) "API" else "KEY")
                        }
                    }
                }
            }

            if (modelSheetOpen) {
                com.example.ui.components.ModelPickerBottomSheet(
                    title = "Step ${step.stepNumber} • ${step.role}",
                    availableModels = availableModels,
                    isLoadingLive = isLoadingModels,
                    isLiveSynced = isLiveModelsSynced,
                    freeRoutersEnabled = freeRoutersEnabled,
                    hasOpenRouterKey = hasOpenRouterKey,
                    isFirebaseConfigured = isFirebaseConfigured,
                    selectedGeminiMode = when (step.modelId) {
                        "gemini:BALANCED" -> com.example.data.GeminiMode.BALANCED
                        "gemini:FAST" -> com.example.data.GeminiMode.FAST
                        else -> null
                    },
                    selectedOpenRouterModelId = if (isGemini) null else step.modelId,
                    onSelectGeminiMode = { mode -> onSelectModel("gemini:${mode.name}") },
                    onSelectOpenRouterModel = { model -> onSelectModel(model.id) },
                    onRefreshModels = onRefreshModels,
                    onDismiss = { modelSheetOpen = false }
                )
            }

            if (step.inputPrompt.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = step.inputPrompt,
                    onValueChange = onUpdatePrompt,
                    label = { Text("Editable Handoff Prompt") },
                    maxLines = 3,
                    textStyle = MaterialTheme.typography.bodySmall,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CobaltBright,
                        unfocusedBorderColor = HairlineOutline
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (step.error != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = step.error,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (step.isPaymentRequired402) AmberWarn else RoseError
                )
                if (step.isPaymentRequired402 && freeRoutersEnabled) {
                    TextButton(onClick = onUseFreeModel) {
                        Text("Use Free ($0) Model", color = EmeraldFree)
                    }
                }
            }

            if (step.outputText.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ObsidianBg,
                    border = BorderStroke(1.dp, HairlineOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = step.outputText,
                        style = MaterialTheme.typography.bodySmall,
                        color = ZincWhite,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onRunStep,
                        enabled = !isAnyRunning,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, HairlineOutline),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Run Step")
                    }
                    if (step.outputText.isNotBlank()) {
                        OutlinedButton(
                            onClick = { onCopyOutput(step.outputText) },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, HairlineOutline),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy handoff", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy Handoff")
                        }
                    }
                }
            }

            if (!step.isStreaming && (step.usage != null || step.elapsedMs > 0L)) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (step.elapsedMs > 0L) {
                        TeamMetaPill(label = formatTeamElapsed(step.elapsedMs))
                    }
                    step.usage?.let { u ->
                        TeamMetaPill(
                            label = u.shortLabel(),
                            accentColor = if (u.isExact) EmeraldFree else SlateMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineNode(step: TeamStepState) {
    val bgColor = when {
        step.error != null -> RoseError.copy(alpha = 0.2f)
        step.isDone -> EmeraldFree.copy(alpha = 0.18f)
        step.isStreaming -> CobaltContainer
        else -> CharcoalSurface
    }
    val borderColor = when {
        step.error != null -> RoseError
        step.isDone -> EmeraldFree
        step.isStreaming -> CobaltBright
        else -> HairlineOutline
    }
    Surface(
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(1.5.dp, borderColor),
        modifier = Modifier.size(26.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            when {
                step.isStreaming -> CircularProgressIndicator(
                    strokeWidth = 1.8.dp,
                    color = CobaltBright,
                    modifier = Modifier.size(12.dp)
                )
                step.isDone -> Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Step ${step.stepNumber} complete",
                    tint = EmeraldFree,
                    modifier = Modifier.size(14.dp)
                )
                step.error != null -> Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Step ${step.stepNumber} error",
                    tint = RoseError,
                    modifier = Modifier.size(14.dp)
                )
                else -> Text(
                    text = step.stepNumber.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = SlateMuted
                )
            }
        }
    }
}

@Composable
private fun TeamMetaPill(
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

private fun formatTeamTokens(tokens: Int, hasExact: Boolean): String {
    val prefix = if (hasExact) "" else "~"
    val body = if (tokens >= 1000) {
        String.format(Locale.US, "%.1fk", tokens / 1000f)
    } else {
        tokens.toString()
    }
    return "$prefix$body tok"
}

private fun formatTeamElapsed(ms: Long): String {
    if (ms <= 0L) return ""
    return if (ms < 1000L) "${ms}ms" else String.format(Locale.US, "%.1fs", ms / 1000f)
}
