package com.ranjit.geminicustom.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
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
 * Standalone Direct-On-Phone SSE Streaming Client.
 * When the phone is away from home on 5G (Gateway unreachable) and the user saved a Gemini/OpenAI API key,
 * this compiles the local Room Memory Vault + Turn #1 Genesis + history and streams directly from the vendor API!
 */
class DirectProviderClient {
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    fun streamDirectGemini(
        apiKey: String,
        model: String,
        systemPrompt: String,
        userPrompt: String,
    ): Flow<SseEvent> = flow {
        val cleanModel = if (model.contains("sub") || model.contains("agy") || model.contains("codex")) {
            "gemini-2.5-flash"
        } else {
            model
        }
        val payload = buildJsonObject {
            put(
                "system_instruction",
                buildJsonObject {
                    put("parts", JsonArray(listOf(buildJsonObject { put("text", JsonPrimitive(systemPrompt)) })))
                },
            )
            put(
                "contents",
                JsonArray(
                    listOf(
                        buildJsonObject {
                            put("role", JsonPrimitive("user"))
                            put("parts", JsonArray(listOf(buildJsonObject { put("text", JsonPrimitive(userPrompt)) })))
                        }
                    )
                ),
            )
        }.toString()

        val url = "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:streamGenerateContent?alt=sse&key=$apiKey"
        val req = Request.Builder().url(url).post(payload.toRequestBody(jsonMedia)).build()
        var seq = 0
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                emit(SseEvent.Error(++seq, "Direct Gemini API HTTP ${resp.code}: ${resp.body?.string()?.take(200) ?: ""}"))
                return@use
            }
            val reader = BufferedReader(InputStreamReader(resp.body!!.byteStream(), Charsets.UTF_8))
            while (true) {
                val line = reader.readLine() ?: break
                if (!line.startsWith("data:")) continue
                val data = line.substring(5).trim()
                if (data.isBlank() || data == "[DONE]") continue
                val txt = runCatching {
                    json.parseToJsonElement(data).jsonObject["candidates"]
                        ?.jsonArray?.firstOrNull()?.jsonObject?.get("content")
                        ?.jsonObject?.get("parts")?.jsonArray?.firstOrNull()?.jsonObject?.get("text")
                        ?.jsonPrimitive?.content ?: ""
                }.getOrDefault("")
                if (txt.isNotEmpty()) {
                    emit(SseEvent.TextDelta(++seq, txt))
                }
            }
            emit(SseEvent.Completed(++seq, "complete"))
        }
    }.flowOn(Dispatchers.IO)

    fun streamDirectOpenAi(
        apiKey: String,
        model: String,
        systemPrompt: String,
        userPrompt: String,
    ): Flow<SseEvent> = flow {
        val cleanModel = if (model.contains("gpt")) model else "gpt-4.1-mini"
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
