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

enum class ReasoningEffort(
    val displayName: String,
    val apiValue: String,
    val maxTokens: Int
) {
    LOW("Low", "low", 768),
    MEDIUM("Medium", "medium", 1536),
    HIGH("High", "high", 2560)
}

enum class GeminiTaskMode(val displayName: String) {
    CHAT("Chat"),
    TASK("Task")
}

data class UsageMetrics(
    val promptTokens: Int = 0,
    val completionTokens: Int = 0,
    val isExact: Boolean = false
) {
    val totalTokens: Int get() = promptTokens + completionTokens

    fun shortLabel(): String {
        val prefix = if (isExact) "" else "~"
        return "$prefix$totalTokens tok"
    }

    companion object {
        fun estimateFromText(prompt: String, completion: String): UsageMetrics = UsageMetrics(
            promptTokens = estimateTokens(prompt),
            completionTokens = estimateTokens(completion),
            isExact = false
        )

        fun estimateTokens(text: String): Int {
            val len = text.trim().length
            if (len == 0) return 0
            return (len / 4).coerceAtLeast(1)
        }
    }
}

data class SessionUsage(
    val totalMessages: Int = 0,
    val totalPromptTokens: Int = 0,
    val totalCompletionTokens: Int = 0,
    val hasExactCount: Boolean = false,
    val byProvider: Map<String, Int> = emptyMap()
) {
    val totalTokens: Int get() = totalPromptTokens + totalCompletionTokens
}

enum class ModelProviderGroup(val displayName: String) {
    GEMINI_NATIVE("Gemini"),
    CLAUDE("Claude"),
    CHATGPT("ChatGPT"),
    CODEX("Codex"),
    GEMINI_API("Gemini API"),
    GROK("Grok"),
    FREE("Free ($0)");

    companion object {
        fun inferFromId(id: String): ModelProviderGroup = when {
            id.endsWith(":free") -> FREE
            id.startsWith("anthropic/") -> CLAUDE
            "codex" in id.lowercase() || "astra" in id.lowercase() -> CODEX
            id.startsWith("openai/") -> CHATGPT
            id.startsWith("google/gemini") -> GEMINI_API
            id.startsWith("x-ai/") -> GROK
            else -> CHATGPT
        }
    }
}

data class OpenRouterModel(
    val id: String,
    val label: String,
    val shortBadge: String,
    val isFree: Boolean,
    val maxTokensCap: Int = 1024,
    val group: ModelProviderGroup = ModelProviderGroup.inferFromId(id)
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
            maxTokensCap = 1024,
            group = ModelProviderGroup.FREE
        ),
        OpenRouterModel(
            id = GLM_5_3_FREE,
            label = "GLM 5.3",
            shortBadge = "$0",
            isFree = true,
            maxTokensCap = 1024,
            group = ModelProviderGroup.FREE
        ),
        OpenRouterModel(
            id = NEMOTRON_ULTRA_FREE,
            label = "Nemotron 3 Ultra",
            shortBadge = "$0",
            isFree = true,
            maxTokensCap = 1024,
            group = ModelProviderGroup.FREE
        ),
        OpenRouterModel(
            id = "deepseek/deepseek-r1-0528:free",
            label = "DeepSeek R1",
            shortBadge = "$0",
            isFree = true,
            maxTokensCap = 1024,
            group = ModelProviderGroup.FREE
        ),
        OpenRouterModel(
            id = "qwen/qwen3-235b-a22b:free",
            label = "Qwen 3 235B",
            shortBadge = "$0",
            isFree = true,
            maxTokensCap = 1024,
            group = ModelProviderGroup.FREE
        ),
        OpenRouterModel(
            id = "meta-llama/llama-4-maverick:free",
            label = "Llama 4 Maverick",
            shortBadge = "$0",
            isFree = true,
            maxTokensCap = 1024,
            group = ModelProviderGroup.FREE
        )
    )

    val claudeModels: List<OpenRouterModel> = listOf(
        OpenRouterModel("anthropic/claude-opus-4.1", "Claude Opus 4.1", "API", false, 2048, ModelProviderGroup.CLAUDE),
        OpenRouterModel("anthropic/claude-sonnet-4.5", "Claude Sonnet 4.5", "API", false, 2048, ModelProviderGroup.CLAUDE),
        OpenRouterModel("anthropic/claude-haiku-4.5", "Claude Haiku 4.5", "API", false, 1536, ModelProviderGroup.CLAUDE),
        OpenRouterModel("anthropic/claude-sonnet-4", "Claude Sonnet 4", "API", false, 2048, ModelProviderGroup.CLAUDE),
        OpenRouterModel("anthropic/claude-opus-4", "Claude Opus 4", "API", false, 2048, ModelProviderGroup.CLAUDE),
        OpenRouterModel("anthropic/claude-3.7-sonnet", "Claude 3.7 Sonnet", "API", false, 2048, ModelProviderGroup.CLAUDE),
        OpenRouterModel("anthropic/claude-3.5-sonnet", "Claude 3.5 Sonnet", "API", false, 2048, ModelProviderGroup.CLAUDE),
        OpenRouterModel("anthropic/claude-3.5-haiku", "Claude 3.5 Haiku", "API", false, 1024, ModelProviderGroup.CLAUDE)
    )

    val codexModels: List<OpenRouterModel> = listOf(
        OpenRouterModel("openai/gpt-6.3-astra", "GPT-6.3 Astra (Codex)", "API", false, 3072, ModelProviderGroup.CODEX),
        OpenRouterModel("openai/gpt-5-codex", "GPT-5 Codex", "API", false, 2560, ModelProviderGroup.CODEX),
        OpenRouterModel("openai/gpt-5.1-codex-mini", "GPT-5.1 Codex Mini", "API", false, 2048, ModelProviderGroup.CODEX),
        OpenRouterModel("openai/codex-mini-latest", "Codex Mini", "API", false, 2048, ModelProviderGroup.CODEX)
    )

    val chatGptModels: List<OpenRouterModel> = listOf(
        OpenRouterModel("openai/gpt-5", "GPT-5", "API", false, 2048, ModelProviderGroup.CHATGPT),
        OpenRouterModel("openai/gpt-5-mini", "GPT-5 Mini", "API", false, 1536, ModelProviderGroup.CHATGPT),
        OpenRouterModel("openai/gpt-5-nano", "GPT-5 Nano", "API", false, 1024, ModelProviderGroup.CHATGPT),
        OpenRouterModel("openai/gpt-4.1", "GPT-4.1", "API", false, 2048, ModelProviderGroup.CHATGPT),
        OpenRouterModel("openai/gpt-4.1-mini", "GPT-4.1 Mini", "API", false, 1536, ModelProviderGroup.CHATGPT),
        OpenRouterModel("openai/gpt-4o", "GPT-4o", "API", false, 2048, ModelProviderGroup.CHATGPT),
        OpenRouterModel("openai/gpt-4o-mini", "GPT-4o mini", "API", false, 1024, ModelProviderGroup.CHATGPT),
        OpenRouterModel("openai/o3", "o3 (Reasoning)", "API", false, 2048, ModelProviderGroup.CHATGPT),
        OpenRouterModel("openai/o3-mini", "o3-mini", "API", false, 1536, ModelProviderGroup.CHATGPT),
        OpenRouterModel("openai/o4-mini", "o4-mini", "API", false, 1536, ModelProviderGroup.CHATGPT)
    )

    val geminiApiModels: List<OpenRouterModel> = listOf(
        OpenRouterModel("google/gemini-2.5-pro", "Gemini 2.5 Pro", "API", false, 2048, ModelProviderGroup.GEMINI_API),
        OpenRouterModel("google/gemini-2.5-flash", "Gemini 2.5 Flash", "API", false, 2048, ModelProviderGroup.GEMINI_API),
        OpenRouterModel("google/gemini-2.5-flash-lite", "Gemini 2.5 Flash-Lite", "API", false, 1024, ModelProviderGroup.GEMINI_API),
        OpenRouterModel("google/gemini-2.0-flash-001", "Gemini 2.0 Flash", "API", false, 1024, ModelProviderGroup.GEMINI_API)
    )

    val multiProviderModels: List<OpenRouterModel> = listOf(
        OpenRouterModel("openai/gpt-4o-mini", "ChatGPT (GPT-4o mini)", "API", false, 1024, ModelProviderGroup.CHATGPT),
        OpenRouterModel("anthropic/claude-3.5-haiku", "Claude 3.5 Haiku", "API", false, 1024, ModelProviderGroup.CLAUDE),
        OpenRouterModel("google/gemini-2.5-flash", "Gemini 2.5 Flash", "API", false, 1024, ModelProviderGroup.GEMINI_API),
        OpenRouterModel("x-ai/grok-3-mini", "Grok 3 Mini", "API", false, 1024, ModelProviderGroup.GROK)
    )

    val curatedApiModels: List<OpenRouterModel> =
        (claudeModels + codexModels + chatGptModels + geminiApiModels + multiProviderModels)
            .distinctBy { it.id }

    val allChatModels: List<OpenRouterModel> =
        (verifiedFreeModels + curatedApiModels).distinctBy { it.id }

    val tripleCompareDefaults: List<OpenRouterModel> = listOf(
        verifiedFreeModels[0],
        verifiedFreeModels[1],
        verifiedFreeModels[2]
    )

    val defaultModel: OpenRouterModel = verifiedFreeModels[0]

    fun findById(id: String, dynamicModels: List<OpenRouterModel> = emptyList()): OpenRouterModel =
        dynamicModels.firstOrNull { it.id == id }
            ?: allChatModels.firstOrNull { it.id == id }
            ?: OpenRouterModel(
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
        const val ID_BEST_TOGETHER_FREE = "builtin_best_free"
        const val ID_CLAUDE_SCRIPT_GEMINI = "builtin_claude_script_gemini"
        const val ID_FREE_CHAIN = "builtin_free"
        const val ID_GEMINI_CHAIN = "builtin_gemini"

        fun claudeScriptGeminiPreset(): TeamPreset = TeamPreset(
            id = ID_CLAUDE_SCRIPT_GEMINI,
            title = "Claude → Script → Gemini",
            description = "Claude writes script -> ChatGPT sharpens hooks -> Gemini polishes final",
            step1Role = "Script Writer",
            step2Role = "Structure & Hooks",
            step3Role = "Final Polish",
            step1ModelId = "anthropic/claude-3.5-haiku",
            step2ModelId = "openai/gpt-4o-mini",
            step3ModelId = "gemini:BALANCED",
            step1PromptTemplate = "Write an engaging, crisp first draft script for:\n{{goal}}",
            step2PromptTemplate = "Improve pacing, tighten the hook, and add clear section beats to this script:\n{{prev}}",
            step3PromptTemplate = "Polish this into a clean, ready-to-publish final script with a short summary:\n{{prev}}"
        )

        fun bestTogetherFreePreset(): TeamPreset = TeamPreset(
            id = ID_BEST_TOGETHER_FREE,
            title = "Best Together ($0)",
            description = "Gemma 4 drafts -> DeepSeek R1 reasons -> Qwen 3 polishes ($0 free)",
            step1Role = "Script & Plan",
            step2Role = "Deep Reasoner",
            step3Role = "Polish & Final",
            step1ModelId = OpenRouterModelCatalog.GEMMA_4_FREE,
            step2ModelId = "deepseek/deepseek-r1-0528:free",
            step3ModelId = "qwen/qwen3-235b-a22b:free",
            step1PromptTemplate = "Create a strong structured draft and key talking points for:\n{{goal}}",
            step2PromptTemplate = "Stress-test logic, add concrete examples, and fill any gaps in:\n{{prev}}",
            step3PromptTemplate = "Rewrite this into a sharp, clear, ready-to-use final result:\n{{prev}}"
        )

        fun defaultFreePreset(): TeamPreset = TeamPreset(
            id = ID_FREE_CHAIN,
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
            id = ID_GEMINI_CHAIN,
            title = "Gemini Studio Chain",
            description = "Keyless Firebase AI Logic 3-step pipeline",
            step1Role = "Strategist",
            step2Role = "Creator",
            step3Role = "Editor",
            step1ModelId = "gemini:BALANCED",
            step2ModelId = "gemini:BALANCED",
            step3ModelId = "gemini:FAST"
        )

        fun builtInPresets(): List<TeamPreset> = listOf(
            claudeScriptGeminiPreset(),
            bestTogetherFreePreset(),
            defaultFreePreset(),
            defaultGeminiPreset()
        )

        fun findBuiltInById(id: String, preferGemini: Boolean = false): TeamPreset =
            builtInPresets().firstOrNull { it.id == id }
                ?: if (preferGemini) defaultGeminiPreset() else bestTogetherFreePreset()
    }
}

data class PromptStarterTemplate(
    val id: String,
    val label: String,
    val generatedGoal: String,
    val step1Role: String,
    val step2Role: String,
    val step3Role: String,
    val recommendedPresetId: String
)

object PromptStarterCatalog {
    val starters: List<PromptStarterTemplate> = listOf(
        PromptStarterTemplate(
            id = "reel_script",
            label = "Reel / YT Script",
            generatedGoal = "Write a high-retention 60-second video script with a strong 3-second hook, 3 punchy visual beats, on-screen captions, and a clear call to action about: [insert topic].",
            step1Role = "Script Writer",
            step2Role = "Hook Editor",
            step3Role = "Final Polish",
            recommendedPresetId = TeamPreset.ID_CLAUDE_SCRIPT_GEMINI
        ),
        PromptStarterTemplate(
            id = "app_spec",
            label = "App Feature Spec",
            generatedGoal = "Design a clean mobile app feature spec covering user flow, edge cases, UI layout hierarchy, data model, and a realistic 3-step build checklist for: [insert feature].",
            step1Role = "Architect",
            step2Role = "UX & Edge Cases",
            step3Role = "Tech Reviewer",
            recommendedPresetId = TeamPreset.ID_BEST_TOGETHER_FREE
        ),
        PromptStarterTemplate(
            id = "code_fix",
            label = "Code & Bug Plan",
            generatedGoal = "Analyze the root cause of a tricky bug, propose a minimal safe fix with clear code steps, and list quick test cases to prevent regressions for: [describe issue].",
            step1Role = "Diagnostician",
            step2Role = "Implementer",
            step3Role = "Code Reviewer",
            recommendedPresetId = TeamPreset.ID_BEST_TOGETHER_FREE
        ),
        PromptStarterTemplate(
            id = "social_post",
            label = "Thread / Post",
            generatedGoal = "Turn a rough idea into a punchy 5-part post/thread with a scroll-stopping opener, concrete takeaways, and zero fluff about: [insert idea].",
            step1Role = "Draft Writer",
            step2Role = "Clarity Editor",
            step3Role = "Tone Polish",
            recommendedPresetId = TeamPreset.ID_CLAUDE_SCRIPT_GEMINI
        ),
        PromptStarterTemplate(
            id = "study_guide",
            label = "Study Breakdown",
            generatedGoal = "Explain a complex topic simply with an analogy, 5 key bullet points, a quick worked example, and 3 self-check quiz questions about: [insert topic].",
            step1Role = "Explainer",
            step2Role = "Example Maker",
            step3Role = "Quiz Master",
            recommendedPresetId = TeamPreset.ID_BEST_TOGETHER_FREE
        ),
        PromptStarterTemplate(
            id = "blender_scene",
            label = "3D Scene Plan",
            generatedGoal = "Plan a dark matte-studio 3D scene for Blender 4.x with hero geometry, Principled BSDF materials (color, roughness, metallic, coat), 3-point lighting, and camera angle for: [insert concept].",
            step1Role = "Concept Artist",
            step2Role = "Lighting & PBR",
            step3Role = "bpy Checklist",
            recommendedPresetId = TeamPreset.ID_CLAUDE_SCRIPT_GEMINI
        )
    )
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
    val relayProvider: AiProvider? = null,
    val isTaskMode: Boolean = false,
    val effort: ReasoningEffort = ReasoningEffort.MEDIUM,
    val usage: UsageMetrics? = null,
    val elapsedMs: Long = 0L,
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
    val isPaymentRequired402: Boolean = false,
    val usage: UsageMetrics? = null,
    val elapsedMs: Long = 0L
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
