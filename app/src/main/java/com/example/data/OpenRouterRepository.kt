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
        onChunk: (accumulated: String) -> Unit
    ): String = withContext(Dispatchers.IO) {
        val apiKey = keyVault.getOpenRouterKey()
        if (apiKey.isNullOrBlank()) {
            throw OpenRouterMissingKeyException()
        }

        val payload = JSONObject().apply {
            put("model", modelId)
            put("stream", true)
            put("max_tokens", maxTokens.coerceIn(128, 2048))
            put("messages", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", systemPrompt)
                })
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
                    } catch (_: Exception) {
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
}
