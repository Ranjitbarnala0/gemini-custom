package com.ranjit.geminicustom.data.remote

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

/**
 * Standalone Direct-On-Phone Client (Separate Google AI Studio API Quota):
 * - Streams current Gemini 4 models via official Interactions API with live `thinking_level` + `thought_summary`.
 * - Synthesizes authentic Google `gemini-3.8-flash-tts` studio WAV voices (`Puck`, `Kore`, `Aoede`, `Charon`, etc.).
 * - Falls back to OpenAI direct API when away from the Gateway PC on 5G.
 */
class DirectProviderClient {
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    private fun mapThinkingLevel(model: String, effort: String): String {
        val m = model.lowercase()
        val e = effort.lowercase()
        return when {
            m.contains("carbon") -> when (e) {
                "none", "low" -> "low"
                "medium" -> "medium"
                else -> "high"
            }
            m.contains("neon") || m.contains("hydrogen") -> when (e) {
                "none", "low" -> "low"
                "medium" -> "medium"
                "xhigh" -> "xhigh"
                else -> "high"
            }
            else -> when (e) {
                "none" -> "minimal"
                "low" -> "low"
                "medium" -> "medium"
                else -> "high"
            }
        }
    }

    fun streamDirectGemini(
        apiKey: String,
        model: String,
        systemPrompt: String,
        userPrompt: String,
        reasoningEffort: String = "high",
    ): Flow<SseEvent> = flow {
        val cleanModel = when {
            model.contains("carbon", ignoreCase = true) -> "gemini-4-carbon"
            model.contains("neon", ignoreCase = true) -> "gemini-4-neon"
            model.contains("hydrogen", ignoreCase = true) -> "gemini-4-hydrogen"
            model.contains("lite", ignoreCase = true) -> "gemini-3.5-flash-lite"
            model.contains("sub") || model.contains("agy") || model.contains("codex") || model.contains("2.5") -> "gemini-helium"
            else -> model.ifBlank { "gemini-helium" }
        }
        val thinkingLevel = mapThinkingLevel(cleanModel, reasoningEffort)

        val payload = buildJsonObject {
            put("model", JsonPrimitive(cleanModel))
            put("system_instruction", JsonPrimitive(systemPrompt))
            put("input", JsonPrimitive(userPrompt))
            put("stream", JsonPrimitive(true))
            put(
                "generation_config",
                buildJsonObject {
                    put("thinking_level", JsonPrimitive(thinkingLevel))
                    put("thinking_summaries", JsonPrimitive("auto"))
                },
            )
        }.toString()

        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/interactions")
            .header("x-goog-api-key", apiKey.trim())
            .header("Accept", "text/event-stream")
            .post(payload.toRequestBody(jsonMedia))
            .build()

        var seq = 0
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                emit(SseEvent.Error(++seq, "Direct Gemini API HTTP ${resp.code}: ${resp.body?.string()?.take(240) ?: ""}"))
                return@use
            }
            val reader = BufferedReader(InputStreamReader(resp.body!!.byteStream(), Charsets.UTF_8))
            while (true) {
                val line = reader.readLine() ?: break
                if (!line.startsWith("data:")) continue
                val data = line.substring(5).trim()
                if (data.isBlank() || data == "[DONE]") continue
                runCatching {
                    val obj = json.parseToJsonElement(data).jsonObject
                    val eventType = obj["event_type"]?.jsonPrimitive?.content ?: ""
                    when (eventType) {
                        "step.start" -> {
                            val step = obj["step"]?.jsonObject
                            if (step?.get("type")?.jsonPrimitive?.content == "thought") {
                                step["summary"]?.jsonArray?.forEach { item ->
                                    val t = item.jsonObject["text"]?.jsonPrimitive?.content ?: ""
                                    if (t.isNotEmpty()) emit(SseEvent.ThoughtDelta(++seq, t))
                                }
                            }
                        }
                        "step.delta" -> {
                            val delta = obj["delta"]?.jsonObject ?: return@runCatching
                            when (delta["type"]?.jsonPrimitive?.content) {
                                "text" -> {
                                    val txt = delta["text"]?.jsonPrimitive?.content ?: ""
                                    if (txt.isNotEmpty()) emit(SseEvent.TextDelta(++seq, txt))
                                }
                                "thought_summary" -> {
                                    val t = delta["content"]?.jsonObject?.get("text")?.jsonPrimitive?.content
                                        ?: delta["text"]?.jsonPrimitive?.content ?: ""
                                    if (t.isNotEmpty()) emit(SseEvent.ThoughtDelta(++seq, t))
                                }
                            }
                        }
                    }
                }
            }
            emit(SseEvent.Completed(++seq, "complete"))
        }
    }.flowOn(Dispatchers.IO)

    suspend fun synthesizeDirectGeminiTts(
        apiKey: String,
        text: String,
        voiceName: String = "Puck",
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanVoice = voiceName.replaceFirstChar { it.uppercase() }.ifBlank { "Puck" }
            val payload = buildJsonObject {
                put("model", JsonPrimitive("gemini-3.8-flash-tts"))
                put(
                    "input",
                    JsonArray(
                        listOf(
                            buildJsonObject {
                                put("type", JsonPrimitive("user_input"))
                                put(
                                    "content",
                                    JsonArray(
                                        listOf(
                                            buildJsonObject {
                                                put("type", JsonPrimitive("text"))
                                                put("text", JsonPrimitive(text.take(4000)))
                                            }
                                        )
                                    ),
                                )
                            }
                        )
                    ),
                )
                put(
                    "response_format",
                    buildJsonObject {
                        put("type", JsonPrimitive("audio"))
                    },
                )
                put(
                    "generation_config",
                    buildJsonObject {
                        put(
                            "speech_config",
                            JsonArray(listOf(buildJsonObject { put("voice", JsonPrimitive(cleanVoice)) })),
                        )
                    },
                )
            }.toString()

            val req = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/interactions")
                .header("x-goog-api-key", apiKey.trim())
                .post(payload.toRequestBody(jsonMedia))
                .build()

            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Gemini TTS HTTP ${resp.code}")
                val root = json.parseToJsonElement(resp.body!!.string()).jsonObject
                var audioB64 = root["output_audio"]?.jsonObject?.get("data")?.jsonPrimitive?.content ?: ""
                if (audioB64.isBlank()) {
                    root["steps"]?.jsonArray?.forEach { step ->
                        val so = step.jsonObject
                        if (so["type"]?.jsonPrimitive?.content == "model_output") {
                            so["content"]?.jsonArray?.forEach { c ->
                                val co = c.jsonObject
                                if (co["type"]?.jsonPrimitive?.content == "audio") {
                                    audioB64 = co["data"]?.jsonPrimitive?.content ?: audioB64
                                }
                            }
                        }
                    }
                }
                if (audioB64.isBlank()) error("No audio returned from Gemini 3.8 TTS")
                Base64.decode(audioB64, Base64.DEFAULT)
            }
        }
    }

    fun streamDirectOpenAi(
        apiKey: String,
        model: String,
        systemPrompt: String,
        userPrompt: String,
    ): Flow<SseEvent> = flow {
        val cleanModel = if (model.contains("gpt")) model else "gpt-5"
        val payload = buildJsonObject {
            put("model", JsonPrimitive(cleanModel))
            put("stream", JsonPrimitive(true))
            put(
                "messages",
                JsonArray(
                    listOf(
                        buildJsonObject {
                            put("role", JsonPrimitive("system"))
                            put("content", JsonPrimitive(systemPrompt))
                        },
                        buildJsonObject {
                            put("role", JsonPrimitive("user"))
                            put("content", JsonPrimitive(userPrompt))
                        },
                    )
                ),
            )
        }.toString()

        val req = Request.Builder()
            .url("https://api.openai.com/v1/chat/completions")
            .header("Authorization", "Bearer $apiKey")
            .post(payload.toRequestBody(jsonMedia))
            .build()
        var seq = 0
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                emit(SseEvent.Error(++seq, "Direct OpenAI API HTTP ${resp.code}"))
                return@use
            }
            val reader = BufferedReader(InputStreamReader(resp.body!!.byteStream(), Charsets.UTF_8))
            while (true) {
                val line = reader.readLine() ?: break
                if (!line.startsWith("data:")) continue
                val data = line.substring(5).trim()
                if (data == "[DONE]") break
                val delta = runCatching {
                    json.parseToJsonElement(data).jsonObject["choices"]
                        ?.jsonArray?.firstOrNull()?.jsonObject?.get("delta")
                        ?.jsonObject?.get("content")?.jsonPrimitive?.content ?: ""
                }.getOrDefault("")
                if (delta.isNotEmpty()) emit(SseEvent.TextDelta(++seq, delta))
            }
            emit(SseEvent.Completed(++seq, "complete"))
        }
    }.flowOn(Dispatchers.IO)
}
