package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID

private const val TAG = "GeminiAiRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class GeminiAiRepository(
    val isFirebaseConfigured: Boolean = true
) {
    private fun requireConfigured() {
        if (!isFirebaseConfigured) {
            throw IllegalStateException(
                "Firebase is not configured in this build. Add your own app/google-services.json or switch to OpenRouter $0 :free models."
            )
        }
    }

    private val defaultSystemInstruction = content {
        text("You are AI Relay Studio's concise, accurate assistant. Respond clearly using clean plain text or lightweight markdown.")
    }

    private val taskSystemInstruction = content {
        text(
            "You are AI Relay Studio's structured Task Planner. For every request, respond with:\n" +
                "1. Goal Summary (1 line)\n" +
                "2. Action Checklist (numbered concrete steps using [ ] checkboxes)\n" +
                "3. Key Risks or Edge Cases (2-3 bullets)\n" +
                "4. Immediate Next Action (1 crisp sentence)"
        )
    }

    private fun createChatModel(
        modelName: String,
        level: ThinkingLevel,
        taskMode: GeminiTaskMode = GeminiTaskMode.CHAT
    ): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = if (taskMode == GeminiTaskMode.TASK) taskSystemInstruction else defaultSystemInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private fun mapEffortToThinkingLevel(effort: ReasoningEffort, isFastModel: Boolean): ThinkingLevel =
        when (effort) {
            ReasoningEffort.LOW -> if (isFastModel) ThinkingLevel.MINIMAL else ThinkingLevel.LOW
            ReasoningEffort.MEDIUM -> ThinkingLevel.MEDIUM
            ReasoningEffort.HIGH -> ThinkingLevel.HIGH
        }

    private val primaryBalancedModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400; LOW minimizes latency safely.
        createChatModel(modelName = GeminiMode.BALANCED.modelId, level = ThinkingLevel.LOW)
    }

    private val fallbackFastModel by lazy {
        createChatModel(modelName = GeminiMode.FAST.modelId, level = ThinkingLevel.MINIMAL)
    }

    private val sceneSchema = Schema.obj(
        properties = mapOf(
            "objects" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "Short descriptive name"),
                        "type" to Schema.enumeration(
                            values = PrimitiveType.entries.map { it.name },
                            description = "Primitive mesh type"
                        ),
                        "posX" to Schema.double(description = "X coordinate between -4 and 4"),
                        "posY" to Schema.double(description = "Y coordinate (vertical height) between 0 and 4"),
                        "posZ" to Schema.double(description = "Z coordinate between -4 and 4"),
                        "rotY" to Schema.double(description = "Y rotation in degrees"),
                        "scale" to Schema.double(description = "Uniform scale between 0.3 and 3.0"),
                        "colorHex" to Schema.string(description = "Hex color string like #3B82F6")
                    )
                ),
                description = "Up to 8 primitives composing the 3D scene"
            )
        )
    )

    private fun createSceneModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = sceneSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primarySceneModel by lazy {
        createSceneModel(GeminiMode.BALANCED.modelId, ThinkingLevel.LOW)
    }

    private val fallbackSceneModel by lazy {
        createSceneModel(GeminiMode.FAST.modelId, ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        preferFastOnly: Boolean = false,
        block: suspend (GenerativeModel, String) -> T
    ): T {
        if (preferFastOnly) {
            return withTimeout(FALLBACK_TIMEOUT_MS) {
                block(fallback, GeminiMode.FAST.modelId)
            }
        }
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                block(primary, GeminiMode.BALANCED.modelId)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Gemini model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary Gemini model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) {
            block(fallback, GeminiMode.FAST.modelId)
        }
    }

    suspend fun streamPrompt(
        prompt: String,
        mode: GeminiMode,
        effort: ReasoningEffort = ReasoningEffort.MEDIUM,
        taskMode: GeminiTaskMode = GeminiTaskMode.CHAT,
        onChunk: (accumulated: String, activeModelId: String) -> Unit
    ): String {
        requireConfigured()
        val primaryModel = if (effort == ReasoningEffort.LOW && taskMode == GeminiTaskMode.CHAT) {
            primaryBalancedModel
        } else {
            createChatModel(
                modelName = GeminiMode.BALANCED.modelId,
                level = mapEffortToThinkingLevel(effort, isFastModel = false),
                taskMode = taskMode
            )
        }
        val fastModel = if (effort == ReasoningEffort.LOW && taskMode == GeminiTaskMode.CHAT) {
            fallbackFastModel
        } else {
            createChatModel(
                modelName = GeminiMode.FAST.modelId,
                level = mapEffortToThinkingLevel(effort, isFastModel = true),
                taskMode = taskMode
            )
        }
        val fullText = runWithFallback(
            primary = primaryModel,
            fallback = fastModel,
            preferFastOnly = mode == GeminiMode.FAST
        ) { model, activeModelId ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString(), activeModelId)
                }
            }
            buffer.toString()
        }
        if (fullText.isBlank()) {
            throw IllegalStateException("Gemini returned an empty response.")
        }
        return fullText
    }

    suspend fun generateSceneLayout(description: String): List<SceneObject> {
        requireConfigured()
        val prompt = """
            Design a clean, well-proportioned 3D scene using 3 to 7 simple primitives for:
            "$description"
            Place objects on or slightly above the ground plane (posY >= 0.4). Use a cohesive dark studio palette with cobalt blue, zinc, slate, or subtle accent hex colors.
        """.trimIndent()

        val rawJson = runWithFallback(
            primary = primarySceneModel,
            fallback = fallbackSceneModel
        ) { model, _ ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (rawJson.isBlank()) {
            throw IllegalStateException("Gemini returned an empty 3D scene definition.")
        }

        val root = JSONObject(rawJson)
        val array = root.getJSONArray("objects")
        val result = mutableListOf<SceneObject>()
        for (i in 0 until minOf(array.length(), 10)) {
            val item = array.getJSONObject(i)
            val typeStr = item.optString("type", PrimitiveType.CUBE.name)
            val type = PrimitiveType.entries.firstOrNull { it.name == typeStr } ?: PrimitiveType.CUBE
            val hexStr = item.optString("colorHex", "#3B82F6").removePrefix("#")
            val parsedColor = hexStr.toLongOrNull(16)?.let { 0xFF000000L or it } ?: 0xFF3B82F6L
            result.add(
                SceneObject(
                    id = UUID.randomUUID().toString(),
                    name = item.optString("name", "${type.displayName} ${i + 1}").take(28),
                    type = type,
                    posX = item.optDouble("posX", 0.0).toFloat().coerceIn(-4f, 4f),
                    posY = item.optDouble("posY", 0.8).toFloat().coerceIn(0f, 4f),
                    posZ = item.optDouble("posZ", 0.0).toFloat().coerceIn(-4f, 4f),
                    rotY = item.optDouble("rotY", 0.0).toFloat().coerceIn(-180f, 180f),
                    scale = item.optDouble("scale", 1.0).toFloat().coerceIn(0.3f, 3.0f),
                    colorHex = parsedColor
                )
            )
        }
        if (result.isEmpty()) {
            throw IllegalStateException("No valid 3D primitives were generated.")
        }
        return result
    }
}
