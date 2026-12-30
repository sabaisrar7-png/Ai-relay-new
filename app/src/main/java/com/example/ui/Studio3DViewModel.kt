package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BlenderEngine
import com.example.data.BlenderExportOptions
import com.example.data.BlenderOutputFormat
import com.example.data.GeminiAiRepository
import com.example.data.LightingPreset
import com.example.data.PrimitiveType
import com.example.data.SceneObject
import com.example.studio3d.BlenderScriptGenerator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class Studio3DUiState(
    val objects: List<SceneObject> = defaultScene(),
    val selectedId: String? = "obj_hero_cube",
    val lightingPreset: LightingPreset = LightingPreset.STUDIO,
    val exportOptions: BlenderExportOptions = BlenderExportOptions(),
    val yawDeg: Float = 38f,
    val pitchDeg: Float = 24f,
    val distance: Float = 7.5f,
    val aiPrompt: String = "",
    val isGenerating: Boolean = false,
    val error: String? = null,
    val showScriptSheet: Boolean = false
) {
    val selectedObject: SceneObject?
        get() = objects.firstOrNull { it.id == selectedId }

    val blenderScript: String
        get() = BlenderScriptGenerator.generate(
            objects = objects,
            lightingPreset = lightingPreset,
            yawDeg = yawDeg,
            pitchDeg = pitchDeg,
            distance = distance,
            options = exportOptions
        )
}

private fun defaultScene(): List<SceneObject> = listOf(
    SceneObject(
        id = "obj_pedestal",
        name = "Studio Pedestal",
        type = PrimitiveType.CYLINDER,
        posX = 0f,
        posY = 0.2f,
        posZ = 0f,
        scale = 1.4f,
        colorHex = 0xFF1F2430L
    ),
    SceneObject(
        id = "obj_hero_cube",
        name = "Cobalt Monolith",
        type = PrimitiveType.CUBE,
        posX = -0.3f,
        posY = 1.35f,
        posZ = 0.2f,
        rotY = 25f,
        scale = 0.9f,
        colorHex = 0xFF2563EBL
    ),
    SceneObject(
        id = "obj_accent_sphere",
        name = "Orbital Sphere",
        type = PrimitiveType.SPHERE,
        posX = 1.1f,
        posY = 1.1f,
        posZ = -0.6f,
        scale = 0.55f,
        colorHex = 0xFF3B82F6L
    )
)

class Studio3DViewModel(
    private val geminiRepo: GeminiAiRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(Studio3DUiState())
    val uiState: StateFlow<Studio3DUiState> = _uiState.asStateFlow()

    fun orbit(deltaYaw: Float, deltaPitch: Float) {
        _uiState.update {
            it.copy(
                yawDeg = (it.yawDeg + deltaYaw) % 360f,
                pitchDeg = (it.pitchDeg + deltaPitch).coerceIn(-65f, 75f)
            )
        }
    }

    fun setDistance(distance: Float) {
        _uiState.update { it.copy(distance = distance.coerceIn(4f, 15f)) }
    }

    fun selectObject(id: String) {
        _uiState.update { it.copy(selectedId = id) }
    }

    fun addPrimitive(type: PrimitiveType) {
        val count = _uiState.value.objects.size
        val offsetX = ((count % 4) - 1.5f) * 0.9f
        val newObj = SceneObject(
            id = UUID.randomUUID().toString(),
            name = "${type.displayName} ${count + 1}",
            type = type,
            posX = offsetX,
            posY = 0.8f,
            posZ = 0f,
            scale = 0.85f,
            colorHex = if (count % 2 == 0) 0xFF3B82F6L else 0xFF52525BL
        )
        _uiState.update {
            it.copy(
                objects = it.objects + newObj,
                selectedId = newObj.id
            )
        }
    }

    fun deleteSelected() {
        val id = _uiState.value.selectedId ?: return
        _uiState.update { state ->
            val remaining = state.objects.filterNot { it.id == id }
            state.copy(objects = remaining, selectedId = remaining.lastOrNull()?.id)
        }
    }

    fun updateSelected(transform: (SceneObject) -> SceneObject) {
        val id = _uiState.value.selectedId ?: return
        _uiState.update { state ->
            state.copy(
                objects = state.objects.map { if (it.id == id) transform(it) else it }
            )
        }
    }

    fun setLighting(preset: LightingPreset) {
        _uiState.update { it.copy(lightingPreset = preset) }
    }

    fun updateAiPrompt(prompt: String) {
        _uiState.update { it.copy(aiPrompt = prompt, error = null) }
    }

    fun toggleScriptSheet(show: Boolean) {
        _uiState.update { it.copy(showScriptSheet = show) }
    }

    fun setBlenderEngine(engine: BlenderEngine) {
        _uiState.update { it.copy(exportOptions = it.exportOptions.copy(engine = engine)) }
    }

    fun setBlenderOutputFormat(format: BlenderOutputFormat) {
        _uiState.update {
            it.copy(
                exportOptions = it.exportOptions.copy(
                    outputFormat = format,
                    outputFileName = format.defaultFileName
                )
            )
        }
    }

    fun toggleSmoothShading() {
        _uiState.update {
            it.copy(exportOptions = it.exportOptions.copy(smoothShading = !it.exportOptions.smoothShading))
        }
    }

    fun toggleBevelModifier() {
        _uiState.update {
            it.copy(exportOptions = it.exportOptions.copy(bevelModifier = !it.exportOptions.bevelModifier))
        }
    }

    fun toggleSubdivisionModifier() {
        _uiState.update {
            it.copy(exportOptions = it.exportOptions.copy(subdivisionModifier = !it.exportOptions.subdivisionModifier))
        }
    }

    fun generateSceneFromPrompt() {
        val description = _uiState.value.aiPrompt.trim()
        if (description.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isGenerating = true, error = null) }
            try {
                val objects = geminiRepo.generateSceneLayout(description)
                _uiState.update {
                    it.copy(
                        objects = objects,
                        selectedId = objects.firstOrNull()?.id,
                        isGenerating = false,
                        aiPrompt = ""
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        error = e.localizedMessage ?: "Failed to generate 3D layout."
                    )
                }
            }
        }
    }
}
