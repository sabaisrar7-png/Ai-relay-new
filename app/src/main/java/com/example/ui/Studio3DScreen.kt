package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.LightingPreset
import com.example.data.PrimitiveType
import com.example.studio3d.Studio3DCanvas
import com.example.ui.components.StudioCard
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.HairlineOutline
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RoseError
import com.example.ui.theme.SlateMuted

@Composable
fun Studio3DScreen(viewModel: Studio3DViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val saveScriptLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/x-python")
    ) { uri ->
        if (uri != null) {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(state.blenderScript.toByteArray(Charsets.UTF_8))
            }
        }
    }

    fun copyScript() {
        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cb.setPrimaryClip(ClipData.newPlainText("Blender bpy Script", state.blenderScript))
    }

    fun shareScript() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "AI Relay Studio — Blender bpy Scene")
            putExtra(Intent.EXTRA_TEXT, state.blenderScript)
        }
        context.startActivity(Intent.createChooser(intent, "Share Blender Python Script"))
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
                        text = "3D Studio",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Drag to orbit • Export Blender 4.x bpy script",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted
                    )
                }
                Button(
                    onClick = { viewModel.toggleScriptSheet(true) },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("export_blender_button")
                ) {
                    Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("bpy")
                }
            }
        }

        // 3D Viewport
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianBg,
                border = BorderStroke(1.dp, HairlineOutline),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
            ) {
                Studio3DCanvas(
                    objects = state.objects,
                    selectedId = state.selectedId,
                    lightingPreset = state.lightingPreset,
                    yawDeg = state.yawDeg,
                    pitchDeg = state.pitchDeg,
                    distance = state.distance,
                    onOrbit = { dy, dp -> viewModel.orbit(dy, dp) }
                )
            }
        }

        // AI Scene Generator (Gemini Structured JSON)
        item {
            StudioCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = state.aiPrompt,
                            onValueChange = { viewModel.updateAiPrompt(it) },
                            placeholder = { Text("Describe a 3D scene for Gemini...") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CobaltBright,
                                unfocusedBorderColor = HairlineOutline,
                                focusedContainerColor = ObsidianBg,
                                unfocusedContainerColor = ObsidianBg
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("scene_ai_prompt_input")
                        )
                        Button(
                            onClick = { viewModel.generateSceneFromPrompt() },
                            enabled = !state.isGenerating && state.aiPrompt.isNotBlank(),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("generate_scene_button")
                        ) {
                            if (state.isGenerating) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = "Generate scene with Gemini", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    if (state.error != null) {
                        Text(
                            text = state.error.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = RoseError,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
            }
        }

        // Add Primitives
        item {
            Text("Add Primitive", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PrimitiveType.entries) { primitive ->
                    OutlinedButton(
                        onClick = { viewModel.addPrimitive(primitive) },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, HairlineOutline),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("add_${primitive.name.lowercase()}_button")
                    ) {
                        Text("+ ${primitive.displayName}")
                    }
                }
            }
        }

        // Lighting Presets
        item {
            Text("Lighting Rig", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LightingPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = state.lightingPreset == preset,
                        onClick = { viewModel.setLighting(preset) },
                        label = { Text(preset.displayName) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CobaltPrimary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            containerColor = CharcoalSurface,
                            labelColor = SlateMuted
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = state.lightingPreset == preset,
                            borderColor = HairlineOutline
                        )
                    )
                }
            }
        }

        // Scene Object Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.objects, key = { it.id }) { obj ->
                    FilterChip(
                        selected = obj.id == state.selectedId,
                        onClick = { viewModel.selectObject(obj.id) },
                        label = { Text(obj.name) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CobaltPrimary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            containerColor = CharcoalSurface,
                            labelColor = SlateMuted
                        )
                    )
                }
            }
        }

        // Transform Controls for Selected Object
        state.selectedObject?.let { selected ->
            item {
                StudioCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(selected.name, style = MaterialTheme.typography.titleMedium)
                            IconButton(onClick = { viewModel.deleteSelected() }) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = "Delete selected object",
                                    tint = RoseError
                                )
                            }
                        }

                        TransformSlider("Pos X", selected.posX, -4f..4f) { v ->
                            viewModel.updateSelected { it.copy(posX = v) }
                        }
                        TransformSlider("Pos Y", selected.posY, 0f..4f) { v ->
                            viewModel.updateSelected { it.copy(posY = v) }
                        }
                        TransformSlider("Pos Z", selected.posZ, -4f..4f) { v ->
                            viewModel.updateSelected { it.copy(posZ = v) }
                        }
                        TransformSlider("Scale", selected.scale, 0.3f..2.5f) { v ->
                            viewModel.updateSelected { it.copy(scale = v) }
                        }
                        TransformSlider("Yaw °", selected.rotY, -180f..180f) { v ->
                            viewModel.updateSelected { it.copy(rotY = v) }
                        }

                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Principled BSDF Material",
                            style = MaterialTheme.typography.labelMedium,
                            color = CobaltBright
                        )
                        TransformSlider("Metallic", selected.metallic, 0f..1f) { v ->
                            viewModel.updateSelected { it.copy(metallic = v) }
                        }
                        TransformSlider("Roughness", selected.roughness, 0.05f..1f) { v ->
                            viewModel.updateSelected { it.copy(roughness = v) }
                        }
                        TransformSlider("Coat", selected.coatWeight, 0f..1f) { v ->
                            viewModel.updateSelected { it.copy(coatWeight = v) }
                        }
                        TransformSlider("Emission", selected.emissionStrength, 0f..5f) { v ->
                            viewModel.updateSelected { it.copy(emissionStrength = v) }
                        }

                        Spacer(Modifier.height(6.dp))
                        val swatches = listOf(0xFF2563EBL, 0xFF3B82F6L, 0xFF10B981L, 0xFFF59E0BL, 0xFFEF4444L, 0xFFE4E4E7L, 0xFF27272AL)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            swatches.forEach { hex ->
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clickable { viewModel.updateSelected { it.copy(colorHex = hex) } },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color(hex))
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.showScriptSheet) {
        val opts = state.exportOptions
        val cliCmd = com.example.studio3d.BlenderScriptGenerator.HEADLESS_CLI_COMMAND

        AlertDialog(
            onDismissRequest = { viewModel.toggleScriptSheet(false) },
            containerColor = CharcoalSurface,
            title = { Text("Export Blender 4.x+ Script") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Engine selection
                    Text("Render Engine", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        com.example.data.BlenderEngine.entries.forEach { engine ->
                            FilterChip(
                                selected = opts.engine == engine,
                                onClick = { viewModel.setBlenderEngine(engine) },
                                label = { Text(engine.displayName) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CobaltPrimary,
                                    selectedLabelColor = Color.White,
                                    containerColor = ObsidianBg,
                                    labelColor = SlateMuted
                                ),
                                modifier = Modifier.testTag("blender_engine_${engine.name.lowercase()}")
                            )
                        }
                    }

                    // Output branch selection
                    Text("Output Format", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(com.example.data.BlenderOutputFormat.entries) { format ->
                            FilterChip(
                                selected = opts.outputFormat == format,
                                onClick = { viewModel.setBlenderOutputFormat(format) },
                                label = { Text(format.displayName) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CobaltPrimary,
                                    selectedLabelColor = Color.White,
                                    containerColor = ObsidianBg,
                                    labelColor = SlateMuted
                                ),
                                modifier = Modifier.testTag("blender_output_${format.name.lowercase()}")
                            )
                        }
                    }

                    // Modifiers
                    Text("Geometry Modifiers", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = opts.smoothShading,
                                onClick = { viewModel.toggleSmoothShading() },
                                label = { Text("Smooth") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CobaltPrimary,
                                    selectedLabelColor = Color.White,
                                    containerColor = ObsidianBg,
                                    labelColor = SlateMuted
                                ),
                                modifier = Modifier.testTag("blender_toggle_smooth")
                            )
                        }
                        item {
                            FilterChip(
                                selected = opts.bevelModifier,
                                onClick = { viewModel.toggleBevelModifier() },
                                label = { Text("Bevel") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CobaltPrimary,
                                    selectedLabelColor = Color.White,
                                    containerColor = ObsidianBg,
                                    labelColor = SlateMuted
                                ),
                                modifier = Modifier.testTag("blender_toggle_bevel")
                            )
                        }
                        item {
                            FilterChip(
                                selected = opts.subdivisionModifier,
                                onClick = { viewModel.toggleSubdivisionModifier() },
                                label = { Text("Subdiv") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CobaltPrimary,
                                    selectedLabelColor = Color.White,
                                    containerColor = ObsidianBg,
                                    labelColor = SlateMuted
                                ),
                                modifier = Modifier.testTag("blender_toggle_subdiv")
                            )
                        }
                    }

                    // Copyable one-line headless CLI command
                    Text("Headless CLI Command", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ObsidianBg,
                        border = BorderStroke(1.dp, CobaltBright.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = cliCmd,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                color = CobaltBright,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cb.setPrimaryClip(ClipData.newPlainText("Blender Headless CLI", cliCmd))
                                },
                                modifier = Modifier.testTag("copy_blender_cli_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy Blender headless command",
                                    tint = CobaltBright,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    // Script preview
                    Text("scene.py Preview", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ObsidianBg,
                        border = BorderStroke(1.dp, HairlineOutline)
                    ) {
                        Text(
                            text = state.blenderScript,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { copyScript() },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy")
                        }
                        OutlinedButton(
                            onClick = { shareScript() },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Share")
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { saveScriptLauncher.launch("scene.py") },
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Save scene.py")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.toggleScriptSheet(false) },
                    modifier = Modifier.height(48.dp)
                ) { Text("Close") }
            }
        )
    }
}

@Composable
private fun TransformSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "$label ${String.format(java.util.Locale.US, "%.2f", value)}",
            style = MaterialTheme.typography.labelMedium,
            color = SlateMuted,
            modifier = Modifier.width(96.dp)
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = CobaltBright,
                activeTrackColor = CobaltPrimary,
                inactiveTrackColor = HairlineOutline
            ),
            modifier = Modifier.weight(1f)
        )
    }
}
