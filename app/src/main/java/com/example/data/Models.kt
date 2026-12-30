package com.example.data

import android.net.Uri
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AiProvider(
    val displayName: String,
    val shortLabel: String,
    val webUrl: String?,
    val supportsWebView: Boolean
) {
    GEMINI("Gemini", "Gemini", "https://gemini.google.com/app", supportsWebView = false),
    CHATGPT("ChatGPT", "GPT", "https://chatgpt.com", supportsWebView = true),
    CLAUDE("Claude", "Claude", "https://claude.ai", supportsWebView = true),
    DEEPSEEK("DeepSeek", "DeepSeek", "https://chat.deepseek.com", supportsWebView = true),
    GROK("Grok", "Grok", "https://grok.com", supportsWebView = true),
    QWEN("Qwen", "Qwen", "https://chat.qwen.ai", supportsWebView = true);

    companion object {
        val webViewProviders: List<AiProvider> = entries.filter { it.supportsWebView }
        fun fromNameSafe(raw: String?): AiProvider =
            entries.firstOrNull { it.name == raw } ?: GEMINI
    }
}

enum class GeminiMode(val displayName: String, val modelId: String, val description: String) {
    BALANCED("Balanced", "gemini-4-hydrogen", "High-quality reasoning with low thinking latency"),
    FAST("Fast", "gemini-3.5-flash-lite", "Ultra-fast responses for quick turns & drafting");

    companion object {
        fun fromNameSafe(raw: String?): GeminiMode =
            entries.firstOrNull { it.name == raw } ?: BALANCED
    }
}

data class OpenRouterModel(
    val id: String,
    val label: String,
    val shortBadge: String,
    val isFree: Boolean,
    val maxTokensCap: Int = 1024
)

object OpenRouterModelCatalog {
    const val GEMMA_4_FREE = "google/gemma-4-31b-it:free"
    const val GLM_5_3_FREE = "z-ai/glm-5.3:free"
    const val NEMOTRON_ULTRA_FREE = "nvidia/nemotron-3-ultra-550b-a55b:free"

    val verifiedFreeModels: List<OpenRouterModel> = listOf(
        OpenRouterModel(
            id = GEMMA_4_FREE,
            label = "Gemma 4 31B",
            shortBadge = "$0",
            isFree = true,
            maxTokensCap = 1024
        ),
        OpenRouterModel(
            id = GLM_5_3_FREE,
            label = "GLM 5.3",
            shortBadge = "$0",
            isFree = true,
            maxTokensCap = 1024
        ),
        OpenRouterModel(
            id = NEMOTRON_ULTRA_FREE,
            label = "Nemotron 3 Ultra",
            shortBadge = "$0",
            isFree = true,
            maxTokensCap = 1024
        ),
        OpenRouterModel(
            id = "deepseek/deepseek-r1-0528:free",
            label = "DeepSeek R1",
            shortBadge = "$0",
            isFree = true,
            maxTokensCap = 1024
        ),
        OpenRouterModel(
            id = "qwen/qwen3-235b-a22b:free",
            label = "Qwen 3 235B",
            shortBadge = "$0",
            isFree = true,
            maxTokensCap = 1024
        ),
        OpenRouterModel(
            id = "meta-llama/llama-4-maverick:free",
            label = "Llama 4 Maverick",
            shortBadge = "$0",
            isFree = true,
            maxTokensCap = 1024
        )
    )

    val tripleCompareDefaults: List<OpenRouterModel> = listOf(
        verifiedFreeModels[0],
        verifiedFreeModels[1],
        verifiedFreeModels[2]
    )

    val defaultModel: OpenRouterModel = verifiedFreeModels[0]

    fun findById(id: String): OpenRouterModel =
        verifiedFreeModels.firstOrNull { it.id == id } ?: OpenRouterModel(
            id = id,
            label = id.substringAfter('/').ifBlank { id },
            shortBadge = if (id.endsWith(":free")) "$0" else "API",
            isFree = id.endsWith(":free"),
            maxTokensCap = 1024
        )
}

enum class InferenceEngine(val label: String) {
    GEMINI_FIREBASE("Gemini (Firebase AI Logic)"),
    OPENROUTER("OpenRouter ($0 / Custom)")
}

@Keep
@IgnoreExtraProperties
data class UserPreferences(
    val preferredGeminiMode: String = GeminiMode.BALANCED.name,
    val defaultProvider: String = AiProvider.GEMINI.name,
    val defaultOpenRouterModelId: String = OpenRouterModelCatalog.GEMMA_4_FREE,
    val copyOnlyLocked: Boolean = true,
    val defaultRelayOrder: List<String> = AiProvider.webViewProviders.map { it.name },
    val hapticsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TeamPreset(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val step1Role: String = "Architect",
    val step2Role: String = "Specialist",
    val step3Role: String = "Reviewer",
    val step1ModelId: String = OpenRouterModelCatalog.GEMMA_4_FREE,
    val step2ModelId: String = OpenRouterModelCatalog.GLM_5_3_FREE,
    val step3ModelId: String = OpenRouterModelCatalog.NEMOTRON_ULTRA_FREE,
    val step1PromptTemplate: String = "Plan a concise, actionable breakdown for:\n{{goal}}",
    val step2PromptTemplate: String = "Execute the strongest concrete solution based on this plan:\n{{prev}}",
    val step3PromptTemplate: String = "Critique, tighten, and polish this output for clarity:\n{{prev}}",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        fun defaultFreePreset(): TeamPreset = TeamPreset(
            id = "builtin_free",
            title = "3× $0 Free Chain",
            description = "Gemma 4 31B -> GLM 5.3 -> Nemotron 3 Ultra",
            step1Role = "Architect",
            step2Role = "Builder",
            step3Role = "Critic",
            step1ModelId = OpenRouterModelCatalog.GEMMA_4_FREE,
            step2ModelId = OpenRouterModelCatalog.GLM_5_3_FREE,
            step3ModelId = OpenRouterModelCatalog.NEMOTRON_ULTRA_FREE
        )

        fun defaultGeminiPreset(): TeamPreset = TeamPreset(
            id = "builtin_gemini",
            title = "Gemini Studio Chain",
            description = "Keyless Firebase AI Logic 3-step pipeline",
            step1Role = "Strategist",
            step2Role = "Creator",
            step3Role = "Editor",
            step1ModelId = "gemini:BALANCED",
            step2ModelId = "gemini:BALANCED",
            step3ModelId = "gemini:FAST"
        )
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class MessageRole {
    USER, ASSISTANT, COMPARE
}

data class CompareColumn(
    val id: String,
    val label: String,
    val modelId: String,
    val isFreeBadge: Boolean = false,
    val text: String = "",
    val isStreaming: Boolean = false,
    val error: String? = null,
    val isPaymentRequired402: Boolean = false
)

data class ChatMessage(
    val id: String,
    val role: MessageRole,
    val text: String = "",
    val providerLabel: String = "Gemini",
    val modelId: String = GeminiMode.BALANCED.modelId,
    val isStreaming: Boolean = false,
    val error: String? = null,
    val isPaymentRequired402: Boolean = false,
    val compareColumns: List<CompareColumn> = emptyList(),
    val timestampMs: Long = System.currentTimeMillis()
)

data class TeamStepState(
    val stepNumber: Int,
    val role: String,
    val modelId: String,
    val promptTemplate: String,
    val inputPrompt: String = "",
    val outputText: String = "",
    val isStreaming: Boolean = false,
    val isDone: Boolean = false,
    val error: String? = null,
    val isPaymentRequired402: Boolean = false
)

// 3D Studio Models
enum class PrimitiveType(val displayName: String, val blenderOp: String) {
    CUBE("Cube", "primitive_cube_add"),
    SPHERE("Sphere", "primitive_uv_sphere_add"),
    CYLINDER("Cylinder", "primitive_cylinder_add"),
    CONE("Cone", "primitive_cone_add"),
    TORUS("Torus", "primitive_torus_add"),
    PLANE("Plane", "primitive_plane_add")
}

data class SceneObject(
    val id: String,
    val name: String,
    val type: PrimitiveType,
    val posX: Float = 0f,
    val posY: Float = 0f,
    val posZ: Float = 0f,
    val rotX: Float = 0f,
    val rotY: Float = 0f,
    val rotZ: Float = 0f,
    val scale: Float = 1f,
    val colorHex: Long = 0xFF3B82F6L,
    val metallic: Float = 0.2f,
    val roughness: Float = 0.35f,
    val coatWeight: Float = 0.15f,
    val emissionStrength: Float = 0f
)

enum class BlenderEngine(val displayName: String, val blenderId: String) {
    EEVEE_NEXT("EEVEE Next", "BLENDER_EEVEE_NEXT"),
    CYCLES("Cycles", "CYCLES")
}

enum class BlenderOutputFormat(val displayName: String, val extension: String, val defaultFileName: String) {
    PNG("PNG Render", "png", "scene_render.png"),
    GLB(".glb Export", "glb", "scene_export.glb"),
    BLEND(".blend Save", "blend", "scene_export.blend")
}

data class BlenderExportOptions(
    val engine: BlenderEngine = BlenderEngine.EEVEE_NEXT,
    val outputFormat: BlenderOutputFormat = BlenderOutputFormat.PNG,
    val smoothShading: Boolean = true,
    val bevelModifier: Boolean = true,
    val subdivisionModifier: Boolean = false,
    val resolutionX: Int = 1280,
    val resolutionY: Int = 720,
    val outputFileName: String = outputFormat.defaultFileName
)

enum class LightingPreset(val displayName: String, val blenderEnergy: Float, val lightDirX: Float, val lightDirY: Float, val lightDirZ: Float) {
    STUDIO("Studio Key", 1200f, 0.6f, 0.8f, 0.7f),
    DRAMATIC("Rim Dramatic", 1800f, -0.8f, 0.4f, 0.6f),
    SOFT("Soft Daylight", 850f, 0.2f, 1.0f, 0.5f)
}

// Video Editor Models
enum class ClipMediaType { VIDEO, IMAGE }

data class VideoTimelineClip(
    val id: String,
    val uri: Uri,
    val label: String,
    val mediaType: ClipMediaType,
    val originalDurationMs: Long = 5000L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 5000L,
    val speed: Float = 1.0f,
    val captionText: String = "",
    val muted: Boolean = false
) {
    val effectiveDurationMs: Long
        get() = ((trimEndMs - trimStartMs).coerceAtLeast(500L) / speed.coerceIn(0.5f, 2.0f)).toLong()
}

sealed interface Mp4ExportState {
    data object Idle : Mp4ExportState
    data class Exporting(val progressPercent: Int) : Mp4ExportState
    data class Completed(val outputUri: Uri, val fileName: String, val fileSizeBytes: Long) : Mp4ExportState
    data class Error(val message: String) : Mp4ExportState
}
