package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.OpenRouterModelCatalog
import com.example.data.TeamPreset
import com.example.data.TeamStepState
import com.example.ui.components.FreeDollarBadge
import com.example.ui.components.StudioCard
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.EmeraldFree
import com.example.ui.theme.HairlineOutline
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RoseError
import com.example.ui.theme.SlateMuted

@Composable
fun TeamScreen(viewModel: TeamViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showSaveDialog by remember { mutableStateOf(false) }
    var presetNameInput by remember { mutableStateOf("") }

    fun copyText(text: String) {
        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cb.setPrimaryClip(ClipData.newPlainText("Team Handoff", text))
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Team Pipeline",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "3-step sequential AI chain with editable handoffs",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted
                    )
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

        item {
            val allPresets = remember(state.savedPresets) {
                listOf(TeamPreset.defaultGeminiPreset(), TeamPreset.defaultFreePreset()) + state.savedPresets
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    OutlinedButton(
                        onClick = { viewModel.applyFreeDollarPreset() },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, EmeraldFree.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("use_free_preset_button")
                    ) {
                        Text("Use $0 Free", color = EmeraldFree, style = MaterialTheme.typography.labelLarge)
                    }
                }
                items(allPresets, key = { it.id }) { preset ->
                    FilterChip(
                        selected = state.activePresetTitle == preset.title,
                        onClick = { viewModel.applyPreset(preset) },
                        label = { Text(preset.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CobaltPrimary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            containerColor = CharcoalSurface,
                            labelColor = SlateMuted
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = state.activePresetTitle == preset.title,
                            borderColor = HairlineOutline
                        )
                    )
                }
            }
        }

        item {
            StudioCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    OutlinedTextField(
                        value = state.goalInput,
                        onValueChange = { viewModel.updateGoal(it) },
                        label = { Text("Pipeline Goal") },
                        placeholder = { Text("Describe what the 3-step team should build or solve...") },
                        minLines = 2,
                        maxLines = 4,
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (state.isRunning) {
                            Button(
                                onClick = { viewModel.cancelPipeline() },
                                colors = ButtonDefaults.buttonColors(containerColor = RoseError),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("team_stop_button")
                            ) {
                                Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Stop Pipeline")
                            }
                        } else {
                            Button(
                                onClick = { viewModel.runFullPipeline() },
                                colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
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

        items(state.steps, key = { it.stepNumber }) { step ->
            TeamStepCard(
                step = step,
                isAnyRunning = state.isRunning,
                onSelectModel = { viewModel.updateStepModel(step.stepNumber, it) },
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
    onSelectModel: (String) -> Unit,
    onUpdatePrompt: (String) -> Unit,
    onRunStep: () -> Unit,
    onCopyOutput: (String) -> Unit,
    onUseFreeModel: () -> Unit
) {
    var modelDropdownOpen by remember { mutableStateOf(false) }

    val modelLabel = when {
        step.modelId == "gemini:BALANCED" -> "Gemini Balanced"
        step.modelId == "gemini:FAST" -> "Gemini Fast"
        else -> OpenRouterModelCatalog.findById(step.modelId).label
    }

    StudioCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "STEP ${step.stepNumber} • ${step.role.uppercase()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = CobaltBright
                    )
                    if (step.isStreaming) {
                        Spacer(Modifier.width(8.dp))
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

                Box {
                    Surface(
                        onClick = { modelDropdownOpen = true },
                        shape = RoundedCornerShape(8.dp),
                        color = ObsidianBg,
                        border = BorderStroke(1.dp, HairlineOutline),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = modelLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (step.modelId.endsWith(":free")) {
                                Spacer(Modifier.width(6.dp))
                                FreeDollarBadge()
                            }
                        }
                    }

                    DropdownMenu(
                        expanded = modelDropdownOpen,
                        onDismissRequest = { modelDropdownOpen = false },
                        modifier = Modifier.background(CharcoalSurface)
                    ) {
                        DropdownMenuItem(
                            text = { Text("Gemini Balanced (Firebase AI)") },
                            onClick = { onSelectModel("gemini:BALANCED"); modelDropdownOpen = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Gemini Fast (Firebase AI)") },
                            onClick = { onSelectModel("gemini:FAST"); modelDropdownOpen = false }
                        )
                        OpenRouterModelCatalog.verifiedFreeModels.forEach { m ->
                            DropdownMenuItem(
                                text = { Text("${m.label} ($0)") },
                                onClick = { onSelectModel(m.id); modelDropdownOpen = false }
                            )
                        }
                    }
                }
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
                if (step.isPaymentRequired402) {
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
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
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
    }
}
