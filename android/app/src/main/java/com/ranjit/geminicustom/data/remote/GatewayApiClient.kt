package com.ranjit.geminicustom.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

class GatewayApiClient {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val downloadHttp = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(300, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private fun baseUrl(raw: String) = raw.trim().trimEnd('/')

    private fun Request.Builder.auth(token: String): Request.Builder = apply {
        if (token.isNotBlank()) header("Authorization", "Bearer $token")
    }

    // ── Health, Providers & Models ───────────────────────────────────────────

    suspend fun health(url: String): Result<HealthResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url("${baseUrl(url)}/v1/health").get().build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString(HealthResponse.serializer(), resp.body!!.string())
            }
        }
    }

    suspend fun providersStatus(url: String, token: String): Result<List<ProviderStatusDto>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url("${baseUrl(url)}/v1/providers/status").auth(token).get().build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString(ProvidersStatusResponse.serializer(), resp.body!!.string()).providers
            }
        }
    }

    suspend fun listModels(url: String, token: String): Result<List<ModelEntryDto>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url("${baseUrl(url)}/v1/models").auth(token).get().build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString(ModelsResponse.serializer(), resp.body!!.string()).models
            }
        }
    }

    // ── Auth & Subscription Center ───────────────────────────────────────────

    suspend fun getAuthStatus(url: String, token: String): Result<AuthStatusResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url("${baseUrl(url)}/v1/auth/status").auth(token).get().build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString(AuthStatusResponse.serializer(), resp.body!!.string())
            }
        }
    }

    suspend fun startOpenAiDeviceAuth(url: String, token: String): Result<OpenAiDeviceStartResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${baseUrl(url)}/v1/auth/openai/device-start")
                .auth(token)
                .post("{}".toRequestBody(jsonMedia))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}: ${resp.body?.string()?.take(200) ?: ""}")
                json.decodeFromString(OpenAiDeviceStartResponse.serializer(), resp.body!!.string())
            }
        }
    }

    suspend fun startGoogleAuth(url: String, token: String, openOnHost: Boolean = false): Result<GoogleAuthStartResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val body = json.encodeToString(GoogleAuthStartRequest(openOnHost))
            val req = Request.Builder()
                .url("${baseUrl(url)}/v1/auth/google/start")
                .auth(token)
                .post(body.toRequestBody(jsonMedia))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}: ${resp.body?.string()?.take(200) ?: ""}")
                json.decodeFromString(GoogleAuthStartResponse.serializer(), resp.body!!.string())
            }
        }
    }

    suspend fun submitGoogleAuthCode(url: String, token: String, sessionId: String, code: String): Result<GoogleAuthCodeResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val body = json.encodeToString(GoogleAuthCodeRequest(sessionId, code.trim()))
            val req = Request.Builder()
                .url("${baseUrl(url)}/v1/auth/google/code")
                .auth(token)
                .post(body.toRequestBody(jsonMedia))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString(GoogleAuthCodeResponse.serializer(), resp.body!!.string())
            }
        }
    }

    suspend fun pollAuthSession(url: String, token: String, sessionId: String): Result<AuthSessionResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${baseUrl(url)}/v1/auth/session/$sessionId")
                .auth(token)
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString(AuthSessionResponse.serializer(), resp.body!!.string())
            }
        }
    }

    suspend fun saveApiKey(url: String, token: String, provider: String, apiKey: String): Result<ApiKeySaveResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val body = json.encodeToString(ApiKeySaveRequest(provider, apiKey.trim()))
            val req = Request.Builder()
                .url("${baseUrl(url)}/v1/auth/apikey")
                .auth(token)
                .post(body.toRequestBody(jsonMedia))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString(ApiKeySaveResponse.serializer(), resp.body!!.string())
            }
        }
    }

    // ── OTA Auto-Updater ─────────────────────────────────────────────────────

    suspend fun getOtaLatestFromGateway(url: String, token: String): Result<OtaLatestResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${baseUrl(url)}/v1/ota/latest")
                .auth(token)
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString(OtaLatestResponse.serializer(), resp.body!!.string())
            }
        }
    }

    suspend fun getLatestGitHubRelease(repo: String = "Ranjitbarnala0/gemini-custom"): Result<GitHubReleaseDto> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://api.github.com/repos/$repo/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "GeminiCustom-Android/2.1.0")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("GitHub HTTP ${resp.code}")
                json.decodeFromString(GitHubReleaseDto.serializer(), resp.body!!.string())
            }
        }
    }

    suspend fun downloadFileWithProgress(
        downloadUrl: String,
        token: String,
        destFile: File,
        expectedSizeBytes: Long = 0L,
        onProgress: (Int) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            destFile.parentFile?.mkdirs()
            val tmpFile = File(destFile.parentFile, "${destFile.name}.part")
            val isGatewayUrl = !downloadUrl.contains("github.com") && !downloadUrl.contains("githubusercontent.com")
            val reqBuilder = Request.Builder()
                .url(downloadUrl)
                .header("User-Agent", "GeminiCustom-Android/2.1.0")
                .get()
            if (isGatewayUrl && token.isNotBlank()) {
                reqBuilder.auth(token)
            }
            downloadHttp.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) error("Download failed: HTTP ${resp.code}")
                val body = resp.body ?: error("Empty APK response")
                val total = if (body.contentLength() > 0L) body.contentLength() else expectedSizeBytes
                var downloaded = 0L
                var lastPct = -1
                body.byteStream().use { input ->
                    FileOutputStream(tmpFile).use { output ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            output.write(buf, 0, read)
                            downloaded += read
                            if (total > 0L) {
                                val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    onProgress(pct)
                                }
                            }
                        }
                        output.flush()
                    }
                }
            }
            if (destFile.exists()) destFile.delete()
            if (!tmpFile.renameTo(destFile)) {
                tmpFile.copyTo(destFile, overwrite = true)
                tmpFile.delete()
            }
            onProgress(100)
            destFile
        }
    }

    // ── Lossless SSE Chat Streaming with Auto-Reconnect Resume ───────────────

    fun streamChat(url: String, token: String, payload: ChatStreamRequestDto): Flow<SseEvent> = flow {
        var streamId = ""
        var lastSeq = 0
        var completed = false

        val bodyStr = json.encodeToString(payload)
        val initialReq = Request.Builder()
            .url("${baseUrl(url)}/v1/chat/stream")
            .auth(token)
            .header("Accept", "text/event-stream")
            .post(bodyStr.toRequestBody(jsonMedia))
            .build()

        try {
            val result = executeSseRequest(initialReq) { evt ->
                if (evt is SseEvent.Opened) {
                    streamId = evt.streamId
                    lastSeq = maxOf(lastSeq, evt.seq)
                } else {
                    lastSeq = maxOf(lastSeq, eventSeq(evt))
                }
                if (evt is SseEvent.Completed) completed = true
                emit(evt)
            }
            if (!result) return@flow
        } catch (firstErr: Exception) {
            if (streamId.isBlank()) throw firstErr
        }

        // Lossless auto-reconnect loop: 600ms -> 1.5s -> 3s if dropped before turn.completed
        if (!completed && streamId.isNotBlank()) {
            val backoffs = longArrayOf(600L, 1500L, 3000L)
            for (waitMs in backoffs) {
                delay(waitMs)
                val resumeReq = Request.Builder()
                    .url("${baseUrl(url)}/v1/chat/stream/$streamId?after_seq=$lastSeq")
                    .auth(token)
                    .header("Accept", "text/event-stream")
                    .header("Last-Event-ID", lastSeq.toString())
                    .get()
                    .build()
                val ok = runCatching {
                    executeSseRequest(resumeReq) { evt ->
                        val seq = eventSeq(evt)
                        if (seq > lastSeq || evt is SseEvent.Completed || evt is SseEvent.Error) {
                            lastSeq = maxOf(lastSeq, seq)
                            if (evt is SseEvent.Completed) completed = true
                            emit(evt)
                        }
                    }
                }.getOrDefault(false)
                if (completed) break
                if (!ok && waitMs == backoffs.last()) break
            }
        }
    }.flowOn(Dispatchers.IO)

    fun resumeStream(url: String, token: String, streamId: String, afterSeq: Int): Flow<SseEvent> = flow {
        var lastSeq = afterSeq
        var completed = false
        val backoffs = longArrayOf(0L, 600L, 1500L, 3000L)
        for (waitMs in backoffs) {
            if (waitMs > 0L) delay(waitMs)
            val req = Request.Builder()
                .url("${baseUrl(url)}/v1/chat/stream/$streamId?after_seq=$lastSeq")
                .auth(token)
                .header("Accept", "text/event-stream")
                .header("Last-Event-ID", lastSeq.toString())
                .get()
                .build()
            val ok = runCatching {
                executeSseRequest(req) { evt ->
                    val seq = eventSeq(evt)
                    if (seq > lastSeq || evt is SseEvent.Completed || evt is SseEvent.Error) {
                        lastSeq = maxOf(lastSeq, seq)
                        if (evt is SseEvent.Completed) completed = true
                        emit(evt)
                    }
                }
            }.getOrDefault(false)
            if (completed) break
            if (!ok && waitMs == backoffs.last()) {
                emit(SseEvent.Completed(lastSeq, "interrupted"))
            }
        }
    }.flowOn(Dispatchers.IO)

    private fun eventSeq(evt: SseEvent): Int = when (evt) {
        is SseEvent.Opened -> evt.seq
        is SseEvent.Manifest -> evt.seq
        is SseEvent.TextDelta -> evt.seq
        is SseEvent.ThoughtDelta -> evt.seq
        is SseEvent.ToolEvent -> evt.seq
        is SseEvent.Error -> evt.seq
        is SseEvent.Completed -> evt.seq
    }

    private suspend fun executeSseRequest(
        req: Request,
        onEvent: suspend (SseEvent) -> Unit,
    ): Boolean {
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                onEvent(SseEvent.Error(0, "Gateway returned HTTP ${resp.code}: ${resp.body?.string()?.take(200) ?: ""}"))
                return false
            }
            val source = resp.body?.byteStream() ?: run {
                onEvent(SseEvent.Error(0, "Empty response stream"))
                return false
            }
            val reader = BufferedReader(InputStreamReader(source, Charsets.UTF_8))
            var curSeq = 0
            var curEvent = ""
            val curData = StringBuilder()

            while (true) {
                val line = reader.readLine() ?: break
                when {
                    line.startsWith("id:") -> curSeq = line.substring(3).trim().toIntOrNull() ?: curSeq
                    line.startsWith("event:") -> curEvent = line.substring(6).trim()
                    line.startsWith("data:") -> {
                        if (curData.isNotEmpty()) curData.append('\n')
                        curData.append(line.substring(5).trim())
                    }
                    line.isBlank() && curEvent.isNotEmpty() -> {
                        val raw = curData.toString()
                        when (curEvent) {
                            "stream.opened" -> {
                                val sid = runCatching { json.parseToJsonElement(raw).jsonObject["stream_id"]?.jsonPrimitive?.content ?: "" }.getOrDefault("")
                                onEvent(SseEvent.Opened(curSeq, sid))
                            }
                            "context.manifest" -> onEvent(SseEvent.Manifest(curSeq, raw))
                            "text.delta" -> {
                                val delta = runCatching { json.parseToJsonElement(raw).jsonObject["delta"]?.jsonPrimitive?.content ?: "" }.getOrDefault("")
                                if (delta.isNotEmpty()) onEvent(SseEvent.TextDelta(curSeq, delta))
                            }
                            "thought.delta" -> {
                                val txt = runCatching { json.parseToJsonElement(raw).jsonObject["text"]?.jsonPrimitive?.content ?: "" }.getOrDefault("")
                                if (txt.isNotEmpty()) onEvent(SseEvent.ThoughtDelta(curSeq, txt))
                            }
                            "tool.call", "tool.result" -> onEvent(SseEvent.ToolEvent(curSeq, raw))
                            "stream.error" -> {
                                val msg = runCatching { json.parseToJsonElement(raw).jsonObject["message"]?.jsonPrimitive?.content ?: raw }.getOrDefault(raw)
                                onEvent(SseEvent.Error(curSeq, msg))
                            }
                            "turn.completed" -> {
                                val st = runCatching { json.parseToJsonElement(raw).jsonObject["status"]?.jsonPrimitive?.content ?: "complete" }.getOrDefault("complete")
                                onEvent(SseEvent.Completed(curSeq, st))
                            }
                        }
                        curEvent = ""
                        curData.clear()
                    }
                }
            }
            return true
        }
    }

    suspend fun cancelStream(url: String, token: String, streamId: String) = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${baseUrl(url)}/v1/chat/stream/$streamId/cancel")
                .auth(token)
                .post("{}".toRequestBody(jsonMedia))
                .build()
            http.newCall(req).execute().close()
        }
    }

    // ── Memory Vault, Import, Vocab & Semantic Search ────────────────────────

    suspend fun listVault(url: String, token: String): Result<VaultListResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url("${baseUrl(url)}/v1/memory/vault").auth(token).get().build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString(VaultListResponse.serializer(), resp.body!!.string())
            }
        }
    }

    suspend fun getVaultFile(url: String, token: String, relPath: String): Result<VaultFileDetailDto> = withContext(Dispatchers.IO) {
        runCatching {
            val encoded = java.net.URLEncoder.encode(relPath, "UTF-8")
            val req = Request.Builder().url("${baseUrl(url)}/v1/memory/vault/file?path=$encoded").auth(token).get().build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString(VaultFileDetailDto.serializer(), resp.body!!.string())
            }
        }
    }

    suspend fun saveVaultFile(url: String, token: String, relPath: String, contentMd: String, commitMsg: String? = null): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val body = json.encodeToString(VaultWriteDto(relPath, contentMd, commitMsg))
            val req = Request.Builder().url("${baseUrl(url)}/v1/memory/vault/file").auth(token).put(body.toRequestBody(jsonMedia)).build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
            }
        }
    }

    suspend fun importMemoryFile(url: String, token: String, filename: String, mimeType: String, bytes: ByteArray): Result<MemoryImportResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val mp = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("file", filename, bytes.toRequestBody(mimeType.toMediaType()))
                .build()
            val req = Request.Builder().url("${baseUrl(url)}/v1/memory/import").auth(token).post(mp).build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString(MemoryImportResponse.serializer(), resp.body!!.string())
            }
        }
    }

    suspend fun getVocab(url: String, token: String): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url("${baseUrl(url)}/v1/memory/vocab").auth(token).get().build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString(VocabResponse.serializer(), resp.body!!.string()).terms
            }
        }
    }

    suspend fun saveVocab(url: String, token: String, terms: List<String>): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val body = json.encodeToString(VocabResponse(terms))
            val req = Request.Builder().url("${baseUrl(url)}/v1/memory/vocab").auth(token).put(body.toRequestBody(jsonMedia)).build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString(VocabResponse.serializer(), resp.body!!.string()).terms
            }
        }
    }

    suspend fun semanticSearchChat(url: String, token: String, conversationId: String, query: String, mode: String): Result<List<SemanticSearchMatchDto>> = withContext(Dispatchers.IO) {
        runCatching {
            val body = json.encodeToString(SemanticSearchRequest(query, mode))
            val req = Request.Builder().url("${baseUrl(url)}/v1/search/chat/$conversationId").auth(token).post(body.toRequestBody(jsonMedia)).build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString(SemanticSearchResponse.serializer(), resp.body!!.string()).matches
            }
        }
    }

    suspend fun vaultHistory(url: String, token: String): Result<List<GitCommitDto>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url("${baseUrl(url)}/v1/memory/vault/history").auth(token).get().build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString(GitHistoryResponse.serializer(), resp.body!!.string()).commits
            }
        }
    }

    suspend fun vaultDiff(url: String, token: String, sha: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url("${baseUrl(url)}/v1/memory/vault/diff?sha=$sha").auth(token).get().build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString(GitDiffResponse.serializer(), resp.body!!.string()).diff
            }
        }
    }

    suspend fun vaultBeliefs(url: String, token: String): Result<List<BeliefDto>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url("${baseUrl(url)}/v1/memory/beliefs").auth(token).get().build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString(BeliefsResponse.serializer(), resp.body!!.string()).beliefs
            }
        }
    }

    suspend fun triggerWeave(url: String, token: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url("${baseUrl(url)}/v1/memory/weave").auth(token).post("{}".toRequestBody(jsonMedia)).build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                resp.body?.string() ?: "{}"
            }
        }
    }

    suspend fun getUsageLimits(url: String, token: String, refresh: Boolean = false): Result<UsageLimitsResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${baseUrl(url)}/v1/auth/usage?refresh=$refresh")
                .auth(token)
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString(UsageLimitsResponse.serializer(), resp.body!!.string())
            }
        }
    }

    suspend fun switchGoogleAccount(url: String, token: String, openOnHost: Boolean = false, targetEmail: String = ""): Result<GoogleAuthStartResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val body = json.encodeToString(GoogleSwitchRequest(openOnHost, targetEmail))
            val req = Request.Builder()
                .url("${baseUrl(url)}/v1/auth/google/switch")
                .auth(token)
                .post(body.toRequestBody(jsonMedia))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}: ${resp.body?.string()?.take(200) ?: ""}")
                json.decodeFromString(GoogleAuthStartResponse.serializer(), resp.body!!.string())
            }
        }
    }

    suspend fun addGeminiProfile(url: String, token: String, email: String, apiKey: String): Result<GeminiProfileResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val body = json.encodeToString(GeminiProfileAddRequest(email.trim(), apiKey.trim()))
            val req = Request.Builder()
                .url("${baseUrl(url)}/v1/auth/gemini-profile/add")
                .auth(token)
                .post(body.toRequestBody(jsonMedia))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString(GeminiProfileResponse.serializer(), resp.body!!.string())
            }
        }
    }

    suspend fun activateGeminiProfile(url: String, token: String, email: String): Result<GeminiProfileResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val body = json.encodeToString(GeminiProfileActivateRequest(email.trim()))
            val req = Request.Builder()
                .url("${baseUrl(url)}/v1/auth/gemini-profile/activate")
                .auth(token)
                .post(body.toRequestBody(jsonMedia))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString(GeminiProfileResponse.serializer(), resp.body!!.string())
            }
        }
    }

    suspend fun getAdbStatus(url: String, token: String): Result<AdbStatusResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${baseUrl(url)}/v1/ota/adb-status")
                .auth(token)
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString(AdbStatusResponse.serializer(), resp.body!!.string())
            }
        }
    }

    suspend fun saveAccountLabel(url: String, token: String, provider: String, label: String): Result<AccountLabelResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val body = json.encodeToString(AccountLabelRequest(provider, label.trim()))
            val req = Request.Builder()
                .url("${baseUrl(url)}/v1/auth/account-label")
                .auth(token)
                .post(body.toRequestBody(jsonMedia))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString(AccountLabelResponse.serializer(), resp.body!!.string())
            }
        }
    }

    suspend fun organizeMemoryText(url: String, token: String, text: String, sourceLabel: String = "Direct Memory Paste"): Result<MemoryOrganizeResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val body = json.encodeToString(MemoryOrganizeRequestDto(text, sourceLabel))
            val req = Request.Builder()
                .url("${baseUrl(url)}/v1/memory/organize")
                .auth(token)
                .post(body.toRequestBody(jsonMedia))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString(MemoryOrganizeResponse.serializer(), resp.body!!.string())
            }
        }
    }

    suspend fun listVoices(url: String, token: String): Result<List<VoiceOptionDto>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${baseUrl(url)}/v1/voice/voices")
                .auth(token)
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString(VoicesListResponse.serializer(), resp.body!!.string()).voices
            }
        }
    }

    suspend fun synthesizeTtsAudio(
        url: String,
        token: String,
        text: String,
        temperamentId: String,
        voiceId: String = "puck",
    ): Result<Pair<ByteArray, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val body = """{"text":${json.encodeToString(text)},"temperament_id":${json.encodeToString(temperamentId)},"voice_id":${json.encodeToString(voiceId)}}"""
            val req = Request.Builder().url("${baseUrl(url)}/v1/voice/tts/stream").auth(token).post(body.toRequestBody(jsonMedia)).build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("TTS HTTP ${resp.code}")
                val bytes = resp.body?.bytes() ?: error("Empty TTS audio")
                val ctype = resp.header("Content-Type") ?: "audio/mpeg"
                bytes to ctype
            }
        }
    }

    suspend fun synthesizeTtsWav(url: String, token: String, text: String, temperamentId: String): Result<ByteArray> =
        synthesizeTtsAudio(url, token, text, temperamentId).map { it.first }

    suspend fun uploadMedia(url: String, token: String, filename: String, mimeType: String, bytes: ByteArray): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val mp = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("file", filename, bytes.toRequestBody(mimeType.toMediaType()))
                .build()
            val req = Request.Builder().url("${baseUrl(url)}/v1/upload").auth(token).post(mp).build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                resp.body?.string() ?: "{}"
            }
        }
    }
}
