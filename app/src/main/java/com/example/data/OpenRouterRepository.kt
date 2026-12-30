package com.example.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class OpenRouterPaymentRequiredException(message: String) : IOException(message)
class OpenRouterMissingKeyException : IOException("Add your optional OpenRouter API key in Settings to use multi-model OpenRouter inference.")

/**
 * Direct on-device OpenRouter SSE streaming client.
 * Reads the user-entered API key strictly from LocalKeyVault (Android Keystore encrypted).
 * Never logs keys, never stores keys in Firestore, and surfaces HTTP 402 clearly so users
 * can switch straight to a verified $0 :free model.
 */
class OpenRouterRepository(
    private val keyVault: LocalKeyVault
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun streamChat(
        prompt: String,
        modelId: String,
        maxTokens: Int = 1024,
        systemPrompt: String = "You are a concise, helpful assistant inside AI Relay Studio.",
        history: List<Pair<String, String>> = emptyList(),
        effort: ReasoningEffort = ReasoningEffort.MEDIUM,
        onUsage: (UsageMetrics) -> Unit = {},
        onChunk: (accumulated: String) -> Unit
    ): String = withContext(Dispatchers.IO) {
        val apiKey = keyVault.getOpenRouterKey()
        if (apiKey.isNullOrBlank()) {
            throw OpenRouterMissingKeyException()
        }

        val effectiveMaxTokens = maxOf(maxTokens, effort.maxTokens).coerceIn(256, 4096)
        val payload = JSONObject().apply {
            put("model", modelId)
            put("stream", true)
            put("max_tokens", effectiveMaxTokens)
            put("stream_options", JSONObject().apply {
                put("include_usage", true)
            })
            val supportsReasoningEffort = modelId.contains("o1") ||
                modelId.contains("o3") ||
                modelId.contains("o4") ||
                modelId.contains("gpt-5") ||
                modelId.contains("gpt-6") ||
                modelId.contains("astra") ||
                modelId.contains("codex") ||
                modelId.contains("r1")
            if (supportsReasoningEffort) {
                put("reasoning", JSONObject().apply {
                    put("effort", effort.apiValue)
                })
            }
            put("messages", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", systemPrompt)
                })
                history.takeLast(6).forEach { (role, content) ->
                    if (content.isNotBlank()) {
                        put(JSONObject().apply {
                            put("role", role)
                            put("content", content.take(2400))
                        })
                    }
                }
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", prompt)
                })
            })
        }

        val request = Request.Builder()
            .url("https://openrouter.ai/api/v1/chat/completions")
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .addHeader("HTTP-Referer", "https://airelaystudio.app")
            .addHeader("X-Title", "AI Relay Studio Android")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        val call = client.newCall(request)
        try {
            val response = call.execute()
            response.use { resp ->
                if (resp.code == 402) {
                    throw OpenRouterPaymentRequiredException(
                        "HTTP 402: This model requires credits. Switch to a verified $0 :free model."
                    )
                }
                if (!resp.isSuccessful) {
                    val errText = resp.body?.string().orEmpty().take(240)
                    val parsedMsg = try {
                        JSONObject(errText).optJSONObject("error")?.optString("message").orEmpty()
                    } catch (_: Exception) {
                        ""
                    }
                    throw IOException(
                        "OpenRouter HTTP ${resp.code}: ${parsedMsg.ifBlank { errText.ifBlank { resp.message } }}"
                    )
                }

                val source = resp.body?.source()
                    ?: throw IOException("Empty response stream from OpenRouter.")
                val accumulated = StringBuilder()

                while (!source.exhausted()) {
                    currentCoroutineContext().ensureActive()
                    val line = source.readUtf8Line() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.removePrefix("data:").trim()
                    if (data == "[DONE]") break
                    if (data.isEmpty()) continue

                    try {
                        val json = JSONObject(data)
                        val errorObj = json.optJSONObject("error")
                        if (errorObj != null) {
                            val errMsg = errorObj.optString("message", "OpenRouter stream error")
                            val code = errorObj.optInt("code", 0)
                            if (code == 402 || errMsg.contains("credits", ignoreCase = true)) {
                                throw OpenRouterPaymentRequiredException(errMsg)
                            }
                            throw IOException(errMsg)
                        }
                        val usageObj = json.optJSONObject("usage")
                        if (usageObj != null) {
                            val promptTok = usageObj.optInt("prompt_tokens", 0)
                            val compTok = usageObj.optInt("completion_tokens", 0)
                            if (promptTok > 0 || compTok > 0) {
                                onUsage(
                                    UsageMetrics(
                                        promptTokens = promptTok,
                                        completionTokens = compTok,
                                        isExact = true
                                    )
                                )
                            }
                        }
                        val choices = json.optJSONArray("choices")
                        if (choices != null && choices.length() > 0) {
                            val deltaObj = choices.getJSONObject(0).optJSONObject("delta")
                            val contentDelta = deltaObj?.optString("content", "") ?: ""
                            if (contentDelta.isNotEmpty()) {
                                accumulated.append(contentDelta)
                                onChunk(accumulated.toString())
                            }
                        }
                    } catch (e: OpenRouterPaymentRequiredException) {
                        throw e
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: IOException) {
                        throw e
                    } catch (_: org.json.JSONException) {
                        // Skip malformed SSE heartbeat frames safely
                    }
                }

                val finalStr = accumulated.toString()
                if (finalStr.isBlank()) {
                    throw IOException("OpenRouter returned an empty response for $modelId.")
                }
                finalStr
            }
        } catch (e: CancellationException) {
            call.cancel()
            throw e
        }
    }

    /**
     * Fetches the live public OpenRouter model catalog (no API key needed) and extracts
     * all currently available Anthropic Claude, OpenAI ChatGPT/o-series, Google Gemini,
     * xAI Grok, and verified :free models. Falls back cleanly on network errors.
     */
    suspend fun fetchAvailableModels(): Result<List<OpenRouterModel>> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url("https://openrouter.ai/api/v1/models")
                .addHeader("Accept", "application/json")
                .get()
                .build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IOException("HTTP ${resp.code} loading OpenRouter model catalog.")
                }
                val body = resp.body?.string().orEmpty()
                val data = JSONObject(body).optJSONArray("data")
                    ?: throw IOException("Malformed OpenRouter model list.")

                val parsed = mutableListOf<OpenRouterModel>()
                for (i in 0 until data.length()) {
                    val obj = data.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    if (id.isBlank()) continue
                    val isFree = id.endsWith(":free")
                    val matchesCoreProvider =
                        id.startsWith("anthropic/claude") ||
                            id.startsWith("openai/") ||
                            id.startsWith("google/gemini") ||
                            id.startsWith("x-ai/grok") ||
                            isFree
                    if (!matchesCoreProvider) continue

                    // Skip audio-only / image-only / embedding endpoints
                    val lowerId = id.lowercase()
                    if ("embedding" in lowerId || "whisper" in lowerId || "tts" in lowerId ||
                        "dall-e" in lowerId || "moderation" in lowerId || "image" in lowerId
                    ) {
                        continue
                    }

                    val rawName = obj.optString("name").trim()
                    val cleanName = rawName
                        .removePrefix("Anthropic: ")
                        .removePrefix("OpenAI: ")
                        .removePrefix("Google: ")
                        .removePrefix("xAI: ")
                        .removeSuffix(" (free)")
                        .ifBlank { id.substringAfter('/') }

                    val pricing = obj.optJSONObject("pricing")
                    val promptPrice = pricing?.optString("prompt")?.toDoubleOrNull()
                    val completionPrice = pricing?.optString("completion")?.toDoubleOrNull()
                    val trulyFree = isFree || (promptPrice == 0.0 && completionPrice == 0.0)

                    parsed.add(
                        OpenRouterModel(
                            id = id,
                            label = cleanName.take(40),
                            shortBadge = if (trulyFree) "$0" else "API",
                            isFree = trulyFree,
                            maxTokensCap = 1536,
                            group = when {
                                id.startsWith("anthropic/") && !trulyFree -> ModelProviderGroup.CLAUDE
                                ("codex" in lowerId || "astra" in lowerId) && !trulyFree -> ModelProviderGroup.CODEX
                                id.startsWith("openai/") && !trulyFree -> ModelProviderGroup.CHATGPT
                                id.startsWith("google/gemini") && !trulyFree -> ModelProviderGroup.GEMINI_API
                                id.startsWith("x-ai/") && !trulyFree -> ModelProviderGroup.GROK
                                trulyFree -> ModelProviderGroup.FREE
                                else -> ModelProviderGroup.inferFromId(id)
                            }
                        )
                    )
                }

                if (parsed.isEmpty()) {
                    OpenRouterModelCatalog.allChatModels
                } else {
                    // Prioritize curated favorites at the top of each group, followed by every live model
                    val curatedIds = OpenRouterModelCatalog.allChatModels.map { it.id }
                    parsed.distinctBy { it.id }.sortedWith(
                        compareBy<OpenRouterModel> { model ->
                            val idx = curatedIds.indexOf(model.id)
                            if (idx >= 0) idx else 10_000
                        }.thenBy { it.label.lowercase() }
                    )
                }
            }
        }
    }
}
