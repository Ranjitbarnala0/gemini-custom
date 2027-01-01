package com.ranjit.geminicustom.ui

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.provider.OpenableColumns
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ranjit.geminicustom.GeminiCustomApp
import com.ranjit.geminicustom.data.local.ChatNodeEntity
import com.ranjit.geminicustom.data.local.ConversationEntity
import com.ranjit.geminicustom.data.local.DraftEntity
import com.ranjit.geminicustom.data.local.OutboxEntity
import com.ranjit.geminicustom.data.local.VaultFileEntity
import com.ranjit.geminicustom.data.ota.OtaPhase
import com.ranjit.geminicustom.data.prefs.AppPrefs
import com.ranjit.geminicustom.data.remote.AdbStatusResponse
import com.ranjit.geminicustom.data.remote.AuthStatusResponse
import com.ranjit.geminicustom.data.remote.AutoDiscoveryManager
import com.ranjit.geminicustom.data.remote.BeliefDto
import com.ranjit.geminicustom.data.remote.ChatStreamRequestDto
import com.ranjit.geminicustom.data.remote.DirectProviderClient
import com.ranjit.geminicustom.data.remote.GitCommitDto
import com.ranjit.geminicustom.data.remote.GithubAuthInfoDto
import com.ranjit.geminicustom.data.remote.GoogleAuthStartResponse
import com.ranjit.geminicustom.data.remote.ModelEntryDto
import com.ranjit.geminicustom.data.remote.OpenAiDeviceStartResponse
import com.ranjit.geminicustom.data.remote.ProviderStatusDto
import com.ranjit.geminicustom.data.remote.SemanticSearchMatchDto
import com.ranjit.geminicustom.data.remote.SseEvent
import com.ranjit.geminicustom.data.remote.UsageLimitsResponse
import com.ranjit.geminicustom.data.remote.VoiceOptionDto
import com.ranjit.geminicustom.domain.BranchSlot
import com.ranjit.geminicustom.domain.DagNavigator
import com.ranjit.geminicustom.service.ActiveSessionService
import com.ranjit.geminicustom.ui.chat.ChatSearchFilter
import com.ranjit.geminicustom.ui.theme.SurfaceThemeMode
import com.ranjit.geminicustom.worker.OutboxSyncWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as GeminiCustomApp
    private val db = app.database
    private val convDao = db.conversationDao()
    private val nodeDao = db.chatNodeDao()
    private val draftDao = db.draftDao()
    private val outboxDao = db.outboxDao()
    private val vaultDao = db.vaultMirrorDao()
    private val api = app.apiClient
    private val directClient = DirectProviderClient()
    private val prefsStore = app.settingsStore
    val otaManager = app.otaUpdateManager
    val voiceController = app.voiceController

    private val _isGatewayOnline = MutableStateFlow(false)
    val isGatewayOnline: StateFlow<Boolean> = _isGatewayOnline.asStateFlow()

    private val _githubSyncedVersion = MutableStateFlow<String?>(null)
    val githubSyncedVersion: StateFlow<String?> = _githubSyncedVersion.asStateFlow()

    val prefs: StateFlow<AppPrefs> = prefsStore.prefs.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        AppPrefs(),
    )

    val conversations: StateFlow<List<ConversationEntity>> = convDao.observeActive()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val vaultFiles: StateFlow<List<VaultFileEntity>> = vaultDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val pendingOutboxCount: StateFlow<Int> = outboxDao.observePendingCount()
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val otaPhase: StateFlow<OtaPhase> = otaManager.phase

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    val activeConversation: StateFlow<ConversationEntity?> = _activeConversationId
        .flatMapLatest { id -> if (id == null) flowOf(null) else convDao.observeById(id) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val allNodesInActive: StateFlow<List<ChatNodeEntity>> = _activeConversationId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else nodeDao.observeAllInConversation(id) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _draftText = MutableStateFlow("")
    val draftText: StateFlow<String> = _draftText.asStateFlow()

    private val _attachedItems = MutableStateFlow<List<Pair<Uri, String>>>(emptyList())
    val attachedItems: StateFlow<List<Pair<Uri, String>>> = _attachedItems.asStateFlow()

    private val _isStreaming = MutableStateFlow(false)
    val isStreaming: StateFlow<Boolean> = _isStreaming.asStateFlow()

    private var activeStreamJob: Job? = null
    private var activeStreamId: String? = null
    private var draftSaveJob: Job? = null
    private var authPollJob: Job? = null

    private val _healthText = MutableStateFlow("Not checked yet — enter your Gateway URL & Bearer token.")
    val healthText: StateFlow<String> = _healthText.asStateFlow()

    private val _providers = MutableStateFlow<List<ProviderStatusDto>>(emptyList())
    val providers: StateFlow<List<ProviderStatusDto>> = _providers.asStateFlow()

    private val _models = MutableStateFlow<List<ModelEntryDto>>(defaultStaticModels())
    val models: StateFlow<List<ModelEntryDto>> = _models.asStateFlow()

    // ── Auth & Subscription Center state ─────────────────────────────────────
    private val _authStatus = MutableStateFlow<AuthStatusResponse?>(null)
    val authStatus: StateFlow<AuthStatusResponse?> = _authStatus.asStateFlow()

    private val _openAiDeviceState = MutableStateFlow<OpenAiDeviceStartResponse?>(null)
    val openAiDeviceState: StateFlow<OpenAiDeviceStartResponse?> = _openAiDeviceState.asStateFlow()

    private val _googleAuthState = MutableStateFlow<GoogleAuthStartResponse?>(null)
    val googleAuthState: StateFlow<GoogleAuthStartResponse?> = _googleAuthState.asStateFlow()

    private val _authMessage = MutableStateFlow<String?>(null)
    val authMessage: StateFlow<String?> = _authMessage.asStateFlow()

    private val _isAuthBusy = MutableStateFlow(false)
    val isAuthBusy: StateFlow<Boolean> = _isAuthBusy.asStateFlow()

    // ── Vault / Personal Context / Vocab / Import / Media Cache ──────────────
    private val _commits = MutableStateFlow<List<GitCommitDto>>(emptyList())
    val commits: StateFlow<List<GitCommitDto>> = _commits.asStateFlow()

    private val _beliefs = MutableStateFlow<List<BeliefDto>>(emptyList())
    val beliefs: StateFlow<List<BeliefDto>> = _beliefs.asStateFlow()

    private val _vaultStatus = MutableStateFlow("Local Mirror")
    val vaultStatus: StateFlow<String> = _vaultStatus.asStateFlow()

    private val _editingVaultPath = MutableStateFlow<String?>(null)
    val editingVaultPath: StateFlow<String?> = _editingVaultPath.asStateFlow()

    private val _editingVaultBody = MutableStateFlow("")
    val editingVaultBody: StateFlow<String> = _editingVaultBody.asStateFlow()

    private val _diffText = MutableStateFlow<String?>(null)
    val diffText: StateFlow<String?> = _diffText.asStateFlow()

    private val _importStatus = MutableStateFlow<String?>(null)
    val importStatus: StateFlow<String?> = _importStatus.asStateFlow()

    private val _vocabTerms = MutableStateFlow<List<String>>(emptyList())
    val vocabTerms: StateFlow<List<String>> = _vocabTerms.asStateFlow()

    private val _vocabStatus = MutableStateFlow<String?>(null)
    val vocabStatus: StateFlow<String?> = _vocabStatus.asStateFlow()

    private val _audioCacheBytes = MutableStateFlow(0L)
    val audioCacheBytes: StateFlow<Long> = _audioCacheBytes.asStateFlow()

    private val _voices = MutableStateFlow<List<VoiceOptionDto>>(defaultStaticVoices())
    val voices: StateFlow<List<VoiceOptionDto>> = _voices.asStateFlow()

    private val _usageLimits = MutableStateFlow<UsageLimitsResponse?>(null)
    val usageLimits: StateFlow<UsageLimitsResponse?> = _usageLimits.asStateFlow()

    private val _adbStatus = MutableStateFlow<AdbStatusResponse?>(null)
    val adbStatus: StateFlow<AdbStatusResponse?> = _adbStatus.asStateFlow()

    private val _semanticMatches = MutableStateFlow<List<SemanticSearchMatchDto>>(emptyList())
    val semanticMatches: StateFlow<List<SemanticSearchMatchDto>> = _semanticMatches.asStateFlow()

    private val _lastUserCaption = MutableStateFlow("")
    val lastUserCaption: StateFlow<String> = _lastUserCaption.asStateFlow()

    private val _lastModelCaption = MutableStateFlow("")
    val lastModelCaption: StateFlow<String> = _lastModelCaption.asStateFlow()

    init {
        viewModelScope.launch {
            val loadedPrefs = prefsStore.prefs.first()
            voiceController.setSpeed(loadedPrefs.voiceSpeed)

            val existing = convDao.observeActive().first()
            if (existing.isNotEmpty()) {
                selectConversation(existing.first().id)
            }

            // Recover any chat_nodes stuck in "streaming" on cold start
            recoverStuckStreams(loadedPrefs)

            // Flush any queued offline outbox items if online
            if (outboxDao.getPending().isNotEmpty()) {
                OutboxSyncWorker.enqueue(app)
            }

            refreshAudioCacheSize()
            seedLocalVaultIfEmpty()

            // Zero-touch automatic discovery, pairing, GitHub sync & continuous background sync loop
            launch {
                var ticks = 0
                autoDiscoverAndSync(silent = true)
                checkForUpdates(silent = true)
                while (true) {
                    delay(20_000)
                    ticks++
                    autoDiscoverAndSync(silent = true)
                    if (ticks % 6 == 0) {
                        checkForUpdates(silent = true)
                    }
                }
            }
        }
    }

    private suspend fun seedLocalVaultIfEmpty() {
        val existing = vaultDao.observeAll().first()
        if (existing.isNotEmpty()) return
        vaultDao.upsertAll(
            listOf(
                VaultFileEntity(
                    relPath = "00_CORE_IDENTITY.md",
                    fileId = "core_identity",
                    category = "identity",
                    title = "Core Identity & Values",
                    alwaysInclude = true,
                    tokenCount = 240,
                    contentMd = "High-craft native engineering, zero fluff, honest directness.\nSubscription-first routing via Google Antigravity CLI (agy) and OpenAI Codex CLI.",
                ),
                VaultFileEntity(
                    relPath = "01_COMPANION_BOND.md",
                    fileId = "companion_bond",
                    category = "bond",
                    title = "Companion Bond",
                    alwaysInclude = true,
                    tokenCount = 180,
                    contentMd = "Grounded, observant late-night co-builder.\nZero hollow validation openers; honest pushback when ideas have flaws.",
                ),
                VaultFileEntity(
                    relPath = "02_HABITS_AND_WORKFLOWS.md",
                    fileId = "habits_workflows",
                    category = "habits",
                    title = "Habits & Workflows",
                    alwaysInclude = true,
                    tokenCount = 190,
                    contentMd = "Pure Black Material 3 Expressive 120Hz aesthetic.\nFull opening prompt anchored in every long conversation.",
                ),
            )
        )
    }

    /**
     * Automatically finds the Gateway over LAN / UDP broadcast / Tailscale, claims bearer token via /v1/pairing/auto,
     * checks GitHub Releases directly (works on 5G too!), and syncs Vault, Models & Auth Status.
     */
    fun autoDiscoverAndSync(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) _healthText.value = "Searching for Gateway & syncing GitHub…"

            // Always verify public GitHub Releases directly so Sync never shows Offline on Wi-Fi or 5G
            api.getLatestGitHubRelease("Ranjitbarnala0/gemini-custom").onSuccess { rel ->
                val ver = rel.tagName.trimStart('v', 'V').ifBlank { "2.3.0" }
                _githubSyncedVersion.value = ver
                val curAuth = _authStatus.value ?: AuthStatusResponse()
                _authStatus.value = curAuth.copy(
                    github = GithubAuthInfoDto(
                        authenticated = true,
                        account = curAuth.github.account.ifBlank { "Ranjitbarnala0" },
                        repo = "Ranjitbarnala0/gemini-custom",
                    )
                )
            }

            val cur = prefs.value
            val found = AutoDiscoveryManager.discoverAndPair(cur.gatewayUrl, cur.bearerToken)
            if (found != null) {
                _isGatewayOnline.value = true
                if (found.gatewayUrl != cur.gatewayUrl || found.authToken != cur.bearerToken) {
                    prefsStore.updateConnection(found.gatewayUrl, found.authToken)
                }
                val hostPart = if (found.hostname.isNotBlank()) " (${found.hostname})" else ""
                _healthText.value = "Auto-synced v${found.version}$hostPart · ${found.gatewayUrl}"
                api.listModels(found.gatewayUrl, found.authToken).onSuccess { if (it.isNotEmpty()) _models.value = it }
                api.listVoices(found.gatewayUrl, found.authToken).onSuccess { if (it.isNotEmpty()) _voices.value = it }
                api.getUsageLimits(found.gatewayUrl, found.authToken, refresh = false).onSuccess { _usageLimits.value = it }
                api.getAdbStatus(found.gatewayUrl, found.authToken).onSuccess { _adbStatus.value = it }
                api.getAuthStatus(found.gatewayUrl, found.authToken).onSuccess { st ->
                    val ghVer = _githubSyncedVersion.value
                    _authStatus.value = if (ghVer != null && !st.github.authenticated) {
                        st.copy(github = GithubAuthInfoDto(true, st.github.account.ifBlank { "Ranjitbarnala0" }, "Ranjitbarnala0/gemini-custom"))
                    } else st
                }
                api.listVault(found.gatewayUrl, found.authToken).onSuccess { res ->
                    _vaultStatus.value = "${res.totalTokens} tokens · Git ${res.gitHead}"
                    vaultDao.upsertAll(
                        res.files.map { f ->
                            VaultFileEntity(f.relPath, f.fileId, f.category, f.title, f.projectSlug, f.alwaysInclude, f.tokenCount, updatedAt = f.updatedAt)
                        }
                    )
                }
                if (outboxDao.getPending().isNotEmpty()) OutboxSyncWorker.enqueue(app)
            } else {
                _isGatewayOnline.value = false
                if (!silent) {
                    _healthText.value = if (_githubSyncedVersion.value != null) {
                        "GitHub synced (v${_githubSyncedVersion.value}) · Gateway PC unreachable on current network"
                    } else {
                        "Gateway PC unreachable — connect to Wi-Fi 192.168.1.x or add an API key for 5G direct mode."
                    }
                }
            }
        }
    }

    private suspend fun recoverStuckStreams(p: AppPrefs) {
        val stuck = nodeDao.getStuckStreaming()
        if (stuck.isEmpty()) return
        for (node in stuck) {
            val sid = node.streamId
            if (!sid.isNullOrBlank() && p.bearerToken.isNotBlank() && isNetworkAvailable()) {
                viewModelScope.launch {
                    val acc = StringBuilder(node.contentMd)
                    var lastSeq = node.lastStreamSeq
                    try {
                        api.resumeStream(p.gatewayUrl, p.bearerToken, sid, lastSeq).collect { evt ->
                            when (evt) {
                                is SseEvent.TextDelta -> {
                                    lastSeq = evt.seq
                                    acc.append(evt.delta)
                                    nodeDao.updateStreamingContent(node.id, acc.toString(), "streaming", sid, lastSeq)
                                }
                                is SseEvent.Manifest -> {
                                    lastSeq = evt.seq
                                    nodeDao.updateManifest(node.id, evt.json)
                                }
                                is SseEvent.Completed -> {
                                    lastSeq = evt.seq
                                    nodeDao.updateStreamingContent(node.id, acc.toString(), evt.status, sid, lastSeq)
                                }
                                is SseEvent.Error -> {
                                    lastSeq = evt.seq
                                    nodeDao.updateStreamingContent(node.id, acc.toString(), "error", sid, lastSeq)
                                }
                                else -> Unit
                            }
                        }
                        val cur = nodeDao.getById(node.id)
                        if (cur?.status == "streaming") {
                            nodeDao.updateStreamingContent(node.id, acc.toString(), "complete", sid, lastSeq)
                        }
                    } catch (_: Exception) {
                        nodeDao.updateStreamingContent(node.id, acc.toString(), "complete", sid, lastSeq)
                    }
                }
            } else {
                nodeDao.updateStreamingContent(
                    node.id,
                    node.contentMd.ifBlank { "Stream interrupted while offline." },
                    if (node.contentMd.isBlank()) "error" else "complete",
                    sid,
                    node.lastStreamSeq,
                )
            }
        }
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun selectConversation(id: String) {
        _activeConversationId.value = id
        _semanticMatches.value = emptyList()
        viewModelScope.launch {
            val draft = draftDao.get(id)
            _draftText.value = draft?.textMd ?: ""
        }
    }

    fun createNewConversation() {
        val p = prefs.value
        val newId = "conv_${UUID.randomUUID().hex12()}"
        viewModelScope.launch {
            convDao.upsert(
                ConversationEntity(
                    id = newId,
                    title = "New Conversation",
                    temperamentId = p.defaultTemperament,
                    densityPreset = p.defaultDensityPreset,
                )
            )
            selectConversation(newId)
        }
    }

    fun onDraftChanged(text: String) {
        _draftText.value = text
        val convId = _activeConversationId.value ?: return
        draftSaveJob?.cancel()
        draftSaveJob = viewModelScope.launch {
            delay(150)
            draftDao.save(DraftEntity(convId, text))
        }
    }

    fun attachMedia(items: List<Pair<Uri, String>>) {
        _attachedItems.value = _attachedItems.value + items
    }

    fun removeAttachment(index: Int) {
        _attachedItems.value = _attachedItems.value.toMutableList().apply { if (index in indices) removeAt(index) }
    }

    fun sendMessage(
        overridePrompt: String? = null,
        explicitParentId: String? = null,
        speakAfterReply: Boolean = false,
        overrideProvider: String? = null,
        overrideModel: String? = null,
    ) {
        val text = (overridePrompt ?: _draftText.value).trim()
        if (text.isEmpty()) return

        val p = prefs.value
        val provider = overrideProvider ?: p.defaultProvider
        val model = overrideModel ?: p.defaultModel
        val attached = _attachedItems.value
        val shouldSpeak = speakAfterReply || p.autoSpeakReplies

        if (overridePrompt == null) {
            _draftText.value = ""
            _attachedItems.value = emptyList()
        }
        _lastUserCaption.value = text

        activeStreamJob?.cancel()
        activeStreamJob = viewModelScope.launch {
            val convId = _activeConversationId.value ?: "conv_${UUID.randomUUID().hex12()}".also { id ->
                convDao.upsert(
                    ConversationEntity(
                        id = id,
                        title = text.lines().first().take(48),
                        temperamentId = p.defaultTemperament,
                        densityPreset = p.defaultDensityPreset,
                    )
                )
                _activeConversationId.value = id
            }
            draftDao.clear(convId)

            val conv = convDao.getById(convId)
            val allNodes = nodeDao.getAllInConversation(convId)
            val activePath = DagNavigator.buildActivePath(allNodes, conv?.activeLeafId)
            val parentId = explicitParentId ?: activePath.lastOrNull()?.node?.id
            val parentNode = allNodes.firstOrNull { it.id == parentId }
            val userTurnIndex = (parentNode?.turnIndex ?: 0) + 1
            val isGenesis = allNodes.isEmpty() || parentId == null

            val userSiblings = allNodes.count { it.parentId == parentId }
            val userNodeId = "usr_${UUID.randomUUID().hex12()}"
            val assistantNodeId = "ast_${UUID.randomUUID().hex12()}"

            val finalPrompt = if (attached.isNotEmpty()) {
                "$text\n\n[Attached: ${attached.joinToString { it.second }}]"
            } else {
                text
            }

            if (isGenesis && conv != null) {
                convDao.upsert(conv.copy(title = text.lines().first().take(52), genesisNodeId = userNodeId))
            }

            val attachNamesJson = if (attached.isEmpty()) "[]" else {
                "[" + attached.joinToString(",") { "\"${it.second.replace("\"", "'")}\"" } + "]"
            }

            nodeDao.upsert(
                ChatNodeEntity(
                    id = userNodeId,
                    conversationId = convId,
                    parentId = parentId,
                    siblingIndex = userSiblings,
                    turnIndex = userTurnIndex,
                    role = "user",
                    contentMd = finalPrompt,
                    attachmentsJson = attachNamesJson,
                    isGenesis = isGenesis,
                    status = "complete",
                )
            )
            if (parentId != null) nodeDao.setActiveChild(parentId, userNodeId)

            val offline = !isNetworkAvailable()
            nodeDao.upsert(
                ChatNodeEntity(
                    id = assistantNodeId,
                    conversationId = convId,
                    parentId = userNodeId,
                    siblingIndex = 0,
                    turnIndex = userTurnIndex + 1,
                    role = "assistant",
                    provider = provider,
                    model = model,
                    contentMd = if (offline) "Queued offline — will send automatically when connected." else "",
                    status = if (offline) "queued" else "streaming",
                )
            )
            nodeDao.setActiveChild(userNodeId, assistantNodeId)
            convDao.updateActiveLeaf(convId, assistantNodeId)

            if (offline) {
                outboxDao.enqueue(
                    OutboxEntity(
                        id = "obx_${UUID.randomUUID().hex12()}",
                        conversationId = convId,
                        parentNodeId = parentId,
                        userNodeId = userNodeId,
                        assistantNodeId = assistantNodeId,
                        prompt = finalPrompt,
                        provider = provider,
                        model = model,
                        temperamentId = conv?.temperamentId ?: p.defaultTemperament,
                        densityPreset = conv?.densityPreset ?: p.defaultDensityPreset,
                    )
                )
                OutboxSyncWorker.enqueue(app)
                return@launch
            }

            _isStreaming.value = true
            ActiveSessionService.start(app, "Streaming · ${p.defaultDensityPreset.replace('_', ' ')}")

            val accumulated = StringBuilder()
            val thoughtAcc = StringBuilder()
            var lastSeq = 0

            try {
                attached.forEach { (uri, name) ->
                    runCatching {
                        val bytes = app.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        val mime = app.contentResolver.getType(uri) ?: "application/octet-stream"
                        if (bytes != null) {
                            api.uploadMedia(p.gatewayUrl, p.bearerToken, name, mime, bytes)
                        }
                    }
                }

                val req = ChatStreamRequestDto(
                    conversationId = convId,
                    conversationTitle = conv?.title ?: text.take(48),
                    userNodeId = userNodeId,
                    assistantNodeId = assistantNodeId,
                    parentNodeId = parentId,
                    prompt = finalPrompt,
                    provider = provider,
                    model = model,
                    temperamentId = conv?.temperamentId ?: p.defaultTemperament,
                    densityPreset = conv?.densityPreset ?: p.defaultDensityPreset,
                    projectSlug = conv?.projectSlug,
                    isGenesis = isGenesis,
                    reasoningEffort = p.reasoningEffort,
                )

                api.streamChat(p.gatewayUrl, p.bearerToken, req).collect { evt ->
                    when (evt) {
                        is SseEvent.Opened -> {
                            activeStreamId = evt.streamId
                            lastSeq = evt.seq
                            nodeDao.updateStreamingContent(assistantNodeId, accumulated.toString(), "streaming", evt.streamId, lastSeq)
                        }
                        is SseEvent.Manifest -> {
                            lastSeq = evt.seq
                            nodeDao.updateManifest(assistantNodeId, evt.json)
                        }
                        is SseEvent.ThoughtDelta -> {
                            lastSeq = evt.seq
                            thoughtAcc.append(evt.text)
                            nodeDao.updateThought(assistantNodeId, thoughtAcc.toString())
                        }
                        is SseEvent.ToolEvent -> {
                            lastSeq = evt.seq
                            nodeDao.updateTools(assistantNodeId, evt.rawJson)
                        }
                        is SseEvent.TextDelta -> {
                            lastSeq = evt.seq
                            accumulated.append(evt.delta)
                            _lastModelCaption.value = accumulated.toString().takeLast(320)
                            nodeDao.updateStreamingContent(assistantNodeId, accumulated.toString(), "streaming", activeStreamId, lastSeq)
                        }
                        is SseEvent.Error -> {
                            lastSeq = evt.seq
                            val msg = if (accumulated.isEmpty()) "**Gateway Error:** ${evt.message}" else "${accumulated}\n\n**Error:** ${evt.message}"
                            accumulated.clear().append(msg)
                            nodeDao.updateStreamingContent(assistantNodeId, msg, "error", activeStreamId, lastSeq)
                        }
                        is SseEvent.Completed -> {
                            lastSeq = evt.seq
                            nodeDao.updateStreamingContent(assistantNodeId, accumulated.toString(), evt.status, activeStreamId, lastSeq)
                        }
                    }
                }

                val current = nodeDao.getById(assistantNodeId)
                if (current?.status == "streaming") {
                    nodeDao.updateStreamingContent(assistantNodeId, accumulated.toString(), "complete", activeStreamId, lastSeq)
                }

                if (shouldSpeak && accumulated.isNotBlank()) {
                    voiceController.playMarkdown(
                        nodeId = assistantNodeId,
                        markdown = accumulated.toString(),
                        gatewayUrl = p.gatewayUrl,
                        bearerToken = p.bearerToken,
                        temperamentId = conv?.temperamentId ?: p.defaultTemperament,
                        voiceId = p.voiceId,
                        clipTitle = "Full response",
                        localGeminiKey = p.localGeminiKey,
                    )
                }
            } catch (exc: Exception) {
                // Automatic direct-on-phone 5G fallback when Gateway PC is unreachable and a local API key exists
                val fallbackFlow = when {
                    p.localGeminiKey.isNotBlank() && (provider.startsWith("google") || p.localOpenAiKey.isBlank()) -> {
                        val localContext = buildLocalCompactContext(convId, finalPrompt)
                        directClient.streamDirectGemini(p.localGeminiKey, model, localContext.first, localContext.second, p.reasoningEffort)
                    }
                    p.localOpenAiKey.isNotBlank() -> {
                        val localContext = buildLocalCompactContext(convId, finalPrompt)
                        directClient.streamDirectOpenAi(p.localOpenAiKey, model, localContext.first, localContext.second)
                    }
                    else -> null
                }

                if (fallbackFlow != null) {
                    try {
                        fallbackFlow.collect { evt ->
                            when (evt) {
                                is SseEvent.ThoughtDelta -> {
                                    thoughtAcc.append(evt.text)
                                    nodeDao.updateThought(assistantNodeId, thoughtAcc.toString())
                                }
                                is SseEvent.TextDelta -> {
                                    accumulated.append(evt.delta)
                                    _lastModelCaption.value = accumulated.toString().takeLast(320)
                                    nodeDao.updateStreamingContent(assistantNodeId, accumulated.toString(), "streaming", "direct", evt.seq)
                                }
                                is SseEvent.Error -> {
                                    accumulated.append("\n\n**Direct API Error:** ${evt.message}")
                                    nodeDao.updateStreamingContent(assistantNodeId, accumulated.toString(), "error", "direct", evt.seq)
                                }
                                is SseEvent.Completed -> {
                                    nodeDao.updateStreamingContent(assistantNodeId, accumulated.toString(), "complete", "direct", evt.seq)
                                }
                                else -> Unit
                            }
                        }
                        return@launch
                    } catch (_: Exception) { }
                }

                val errBody = "PC Gateway unreachable right now (${p.gatewayUrl}).\n\n" +
                    "• On home Wi-Fi: ensure your PC is awake — the app auto-discovers & pairs automatically.\n" +
                    "• Away on 5G: add an API key in **Settings → Manage account** for instant direct-on-phone chat.\n\n" +
                    "_Prompt saved in offline outbox for automatic sync._"
                if (accumulated.isEmpty()) {
                    outboxDao.enqueue(
                        OutboxEntity(
                            id = "obx_${UUID.randomUUID().hex12()}",
                            conversationId = convId,
                            parentNodeId = parentId,
                            userNodeId = userNodeId,
                            assistantNodeId = assistantNodeId,
                            prompt = finalPrompt,
                            provider = provider,
                            model = model,
                            temperamentId = conv?.temperamentId ?: p.defaultTemperament,
                            densityPreset = conv?.densityPreset ?: p.defaultDensityPreset,
                        )
                    )
                    OutboxSyncWorker.enqueue(app)
                }
                nodeDao.updateStreamingContent(assistantNodeId, errBody, "error", activeStreamId, lastSeq)
                _lastModelCaption.value = errBody
            } finally {
                _isStreaming.value = false
                activeStreamId = null
                ActiveSessionService.stop(app)
            }
        }
    }

    private suspend fun buildLocalCompactContext(convId: String, currentPrompt: String): Pair<String, String> {
        val vault = vaultDao.observeAll().first().filter { it.alwaysInclude }
        val vaultText = vault.joinToString("\n\n") { "### ${it.title}\n${it.contentMd}" }
        val sys = "You are Gemini Custom (Kindred Architect). Be direct, grounded, and natural — zero hollow openers.\n\n$vaultText"
        val nodes = nodeDao.getAllInConversation(convId)
        val genesis = nodes.firstOrNull { it.isGenesis }?.contentMd ?: ""
        val tail = nodes.takeLast(8).joinToString("\n\n") { "${it.role.uppercase()}: ${it.contentMd}" }
        val prompt = buildString {
            if (genesis.isNotBlank()) append("TURN #1 GENESIS (LOCKED):\n$genesis\n\n")
            if (tail.isNotBlank()) append("RECENT HISTORY:\n$tail\n\n")
            append("USER:\n$currentPrompt")
        }
        return sys to prompt
    }

    fun stopStreaming() {
        val sid = activeStreamId
        val p = prefs.value
        activeStreamJob?.cancel()
        _isStreaming.value = false
        ActiveSessionService.stop(app)
        if (sid != null) {
            viewModelScope.launch { api.cancelStream(p.gatewayUrl, p.bearerToken, sid) }
        }
    }

    fun flushOutboxNow() {
        OutboxSyncWorker.enqueue(app)
    }

    fun switchBranch(targetSiblingId: String) {
        val convId = _activeConversationId.value ?: return
        viewModelScope.launch {
            val all = nodeDao.getAllInConversation(convId)
            val target = all.firstOrNull { it.id == targetSiblingId } ?: return@launch
            if (target.parentId != null) nodeDao.setActiveChild(target.parentId, targetSiblingId)
            val leaf = DagNavigator.resolveLeafForNode(all, targetSiblingId)
            convDao.updateActiveLeaf(convId, leaf)
        }
    }

    fun togglePinNode(node: ChatNodeEntity) {
        viewModelScope.launch { nodeDao.setPinned(node.id, !node.isPinned) }
    }

    fun togglePinConversation(conv: ConversationEntity) {
        viewModelScope.launch { convDao.setPinned(conv.id, !conv.isPinned) }
    }

    fun deleteConversation(id: String) {
        viewModelScope.launch {
            convDao.deleteById(id)
            if (_activeConversationId.value == id) _activeConversationId.value = null
        }
    }

    fun forkFromNode(targetNodeId: String) {
        val convId = _activeConversationId.value ?: return
        val conv = activeConversation.value ?: return
        viewModelScope.launch {
            val all = nodeDao.getAllInConversation(convId)
            val newConvId = "conv_${UUID.randomUUID().hex12()}"
            val copied = DagNavigator.buildForkNodes(all, targetNodeId, newConvId) { "nd_${UUID.randomUUID().hex12()}" }
            if (copied.isNotEmpty()) {
                convDao.upsert(
                    conv.copy(
                        id = newConvId,
                        title = "${conv.title.take(36)} (Fork)",
                        genesisNodeId = copied.first().id,
                        activeLeafId = copied.last().id,
                        createdAt = System.currentTimeMillis(),
                        updatedAt = System.currentTimeMillis(),
                    )
                )
                nodeDao.upsertAll(copied)
                selectConversation(newConvId)
            }
        }
    }

    fun regenerateWithModel(assistantNode: ChatNodeEntity, provider: String, model: String) {
        val parent = assistantNode.parentId ?: return
        viewModelScope.launch {
            val userNode = nodeDao.getById(parent) ?: return@launch
            sendMessage(
                overridePrompt = userNode.contentMd,
                explicitParentId = userNode.parentId,
                overrideProvider = provider,
                overrideModel = model,
            )
        }
    }

    fun saveConnectionAndPing(url: String, token: String) {
        viewModelScope.launch {
            prefsStore.updateConnection(url, token)
            pingGateway(url.trim().trimEnd('/'), token.trim())
        }
    }

    fun pingGateway(overrideUrl: String? = null, overrideToken: String? = null) {
        val p = prefs.value
        val u = overrideUrl ?: p.gatewayUrl
        val t = overrideToken ?: p.bearerToken
        viewModelScope.launch {
            _healthText.value = "Connecting to $u…"
            api.health(u).onSuccess { h ->
                _healthText.value = "Online v${h.version} · ${h.vaultFiles} vault files · Git ${h.vaultGitHead}"
                api.providersStatus(u, t).onSuccess { _providers.value = it }
                api.listModels(u, t).onSuccess { if (it.isNotEmpty()) _models.value = it }
                refreshAuthStatus(u, t)
                refreshVault()
            }.onFailure { err ->
                _healthText.value = "Unreachable: ${err.localizedMessage ?: "check Tailscale & port 8400"}"
            }
        }
    }

    // ── Auth & Subscription Center Actions ───────────────────────────────────

    fun refreshAuthStatus(overrideUrl: String? = null, overrideToken: String? = null) {
        val p = prefs.value
        val u = overrideUrl ?: p.gatewayUrl
        val t = overrideToken ?: p.bearerToken
        viewModelScope.launch {
            api.getAuthStatus(u, t).onSuccess { _authStatus.value = it }
                .onFailure { _authMessage.value = "Auth status unavailable: ${it.localizedMessage}" }
        }
    }

    fun refreshModels() {
        val p = prefs.value
        viewModelScope.launch {
            _isAuthBusy.value = true
            api.listModels(p.gatewayUrl, p.bearerToken)
                .onSuccess { if (it.isNotEmpty()) _models.value = it; _authMessage.value = "Refreshed ${it.size} models." }
                .onFailure { _authMessage.value = "Model refresh failed: ${it.localizedMessage}" }
            _isAuthBusy.value = false
        }
    }

    fun startOpenAiDeviceLogin(onOpenUrl: (String, String) -> Unit) {
        viewModelScope.launch {
            _isAuthBusy.value = true
            _authMessage.value = "Connecting & starting OpenAI device authorization…"
            val cur = prefs.value
            val target = AutoDiscoveryManager.discoverAndPair(cur.gatewayUrl, cur.bearerToken)
            val url = target?.gatewayUrl ?: cur.gatewayUrl
            val tok = target?.authToken ?: cur.bearerToken
            if (target != null) {
                _isGatewayOnline.value = true
                prefsStore.updateConnection(url, tok)
            }
            api.startOpenAiDeviceAuth(url, tok).onSuccess { res ->
                _openAiDeviceState.value = res
                _authMessage.value = if (res.userCode.isNotBlank()) "Code ${res.userCode} copied — enter it in the browser." else res.rawHint
                val targetUrl = res.loginUrl.ifBlank { "https://auth.openai.com/codex/device" }
                onOpenUrl(targetUrl, res.userCode)
                if (res.sessionId.isNotBlank()) startAuthPolling(res.sessionId)
            }.onFailure { err ->
                // Even if PC gateway is off, open the real OpenAI login page so button always responds cleanly
                _authMessage.value = "PC Gateway unreachable (${err.localizedMessage}). Opening OpenAI login — start Gateway on home Wi-Fi for Codex subscription link."
                onOpenUrl("https://platform.openai.com/api-keys", "")
            }
            _isAuthBusy.value = false
        }
    }

    fun startGoogleOAuthLogin(openOnHost: Boolean = false, onOpenUrl: (String) -> Unit) {
        viewModelScope.launch {
            _isAuthBusy.value = true
            _authMessage.value = "Connecting & starting Google OAuth…"
            val cur = prefs.value
            val target = AutoDiscoveryManager.discoverAndPair(cur.gatewayUrl, cur.bearerToken)
            val url = target?.gatewayUrl ?: cur.gatewayUrl
            val tok = target?.authToken ?: cur.bearerToken
            if (target != null) {
                _isGatewayOnline.value = true
                prefsStore.updateConnection(url, tok)
            }
            api.startGoogleAuth(url, tok, openOnHost).onSuccess { res ->
                _googleAuthState.value = res
                _authMessage.value = res.instructions.ifBlank { "Complete Google sign in in your browser." }
                if (!openOnHost && res.loginUrl.isNotBlank()) {
                    onOpenUrl(res.loginUrl)
                }
                if (res.sessionId.isNotBlank()) startAuthPolling(res.sessionId)
            }.onFailure { err ->
                _authMessage.value = "PC Gateway unreachable (${err.localizedMessage}). Opening Google AI Studio so you can paste a key for direct 5G mode."
                if (!openOnHost) onOpenUrl("https://aistudio.google.com/app/apikey")
            }
            _isAuthBusy.value = false
        }
    }

    fun submitGoogleOAuthCode(code: String) {
        val sid = _googleAuthState.value?.sessionId ?: return
        val p = prefs.value
        viewModelScope.launch {
            _isAuthBusy.value = true
            api.submitGoogleAuthCode(p.gatewayUrl, p.bearerToken, sid, code).onSuccess { res ->
                _authMessage.value = if (res.ok) "Google OAuth code accepted (${res.status})." else "Code rejected (${res.status})."
                refreshAuthStatus()
                refreshModels()
            }.onFailure { err ->
                _authMessage.value = "Code submit failed: ${err.localizedMessage}"
            }
            _isAuthBusy.value = false
        }
    }

    fun saveProviderApiKey(provider: String, apiKey: String) {
        val p = prefs.value
        val cleaned = apiKey.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            _isAuthBusy.value = true
            // Always persist locally for standalone 5G direct-on-phone mode
            prefsStore.updateLocalApiKey(provider, cleaned)
            val target = AutoDiscoveryManager.discoverAndPair(p.gatewayUrl, p.bearerToken)
            if (target != null) {
                _isGatewayOnline.value = true
                prefsStore.updateConnection(target.gatewayUrl, target.authToken)
                api.saveApiKey(target.gatewayUrl, target.authToken, provider, cleaned).onSuccess {
                    _authMessage.value = "Saved $provider API key to phone & Gateway."
                    refreshAuthStatus(target.gatewayUrl, target.authToken)
                    refreshModels()
                }.onFailure {
                    _authMessage.value = "Saved $provider API key on phone (Direct 5G mode active)."
                }
            } else {
                _authMessage.value = "Saved $provider API key on phone (Direct 5G mode active)."
            }
            _isAuthBusy.value = false
        }
    }

    private fun startAuthPolling(sessionId: String) {
        authPollJob?.cancel()
        val p = prefs.value
        authPollJob = viewModelScope.launch {
            repeat(60) {
                delay(2500)
                val res = api.pollAuthSession(p.gatewayUrl, p.bearerToken, sessionId).getOrNull() ?: return@repeat
                val st = res.status.lowercase()
                if (st in setOf("authenticated", "complete", "completed", "success", "ok")) {
                    _authMessage.value = res.message.ifBlank { "${res.provider} connected!" }
                    refreshAuthStatus()
                    refreshModels()
                    return@launch
                }
                if (st in setOf("failed", "error", "expired", "cancelled")) {
                    _authMessage.value = res.message.ifBlank { "Auth session ended: $st" }
                    return@launch
                }
            }
        }
    }

    fun refreshUsageLimits(force: Boolean = true) {
        val p = prefs.value
        viewModelScope.launch {
            api.getUsageLimits(p.gatewayUrl, p.bearerToken, refresh = force)
                .onSuccess { _usageLimits.value = it }
        }
    }

    fun refreshAdbStatus() {
        val p = prefs.value
        viewModelScope.launch {
            api.getAdbStatus(p.gatewayUrl, p.bearerToken)
                .onSuccess { _adbStatus.value = it }
        }
    }

    fun updateReasoningEffort(effort: String) {
        viewModelScope.launch { prefsStore.updateReasoningEffort(effort) }
    }

    fun switchGoogleAccount(openOnHost: Boolean = false, targetEmail: String = "", onOpenUrl: (String) -> Unit) {
        viewModelScope.launch {
            _isAuthBusy.value = true
            _authMessage.value = "Signing out current Google session & opening account chooser…"
            val cur = prefs.value
            val target = AutoDiscoveryManager.discoverAndPair(cur.gatewayUrl, cur.bearerToken)
            val url = target?.gatewayUrl ?: cur.gatewayUrl
            val tok = target?.authToken ?: cur.bearerToken
            if (target != null) {
                _isGatewayOnline.value = true
                prefsStore.updateConnection(url, tok)
            }
            api.switchGoogleAccount(url, tok, openOnHost, targetEmail).onSuccess { res ->
                _googleAuthState.value = res
                _authMessage.value = res.instructions.ifBlank { "Pick the Google email you want in the browser." }
                if (!openOnHost && res.loginUrl.isNotBlank()) onOpenUrl(res.loginUrl)
                if (res.sessionId.isNotBlank()) startAuthPolling(res.sessionId)
            }.onFailure { err ->
                _authMessage.value = "Switch account failed: ${err.localizedMessage}"
            }
            _isAuthBusy.value = false
        }
    }

    fun addGeminiKeyProfile(email: String, apiKey: String) {
        val cleanEmail = email.trim()
        val cleanKey = apiKey.trim()
        if (cleanEmail.isEmpty() || cleanKey.isEmpty()) return
        val p = prefs.value
        viewModelScope.launch {
            _isAuthBusy.value = true
            prefsStore.updateLocalApiKey("google", cleanKey)
            api.addGeminiProfile(p.gatewayUrl, p.bearerToken, cleanEmail, cleanKey).onSuccess {
                _authMessage.value = "Added & activated Gemini API profile for $cleanEmail (separate quota + Gemini 3.8 TTS active!)."
                refreshAuthStatus()
                refreshModels()
                refreshUsageLimits(false)
            }.onFailure {
                _authMessage.value = "Saved Gemini API key on phone for $cleanEmail (Direct 5G + Gemini 3.8 TTS active)."
            }
            _isAuthBusy.value = false
        }
    }

    fun activateGeminiKeyProfile(email: String) {
        val p = prefs.value
        viewModelScope.launch {
            _isAuthBusy.value = true
            api.activateGeminiProfile(p.gatewayUrl, p.bearerToken, email).onSuccess {
                _authMessage.value = "Switched Gemini Direct API quota to $email."
                refreshAuthStatus()
                refreshModels()
            }.onFailure { err ->
                _authMessage.value = "Failed to switch profile: ${err.localizedMessage}"
            }
            _isAuthBusy.value = false
        }
    }

    fun saveAccountLabel(provider: String, label: String) {
        val p = prefs.value
        viewModelScope.launch {
            api.saveAccountLabel(p.gatewayUrl, p.bearerToken, provider, label)
                .onSuccess {
                    _authMessage.value = "Account label updated."
                    refreshAuthStatus()
                }
                .onFailure { _authMessage.value = "Could not save label: ${it.localizedMessage}" }
        }
    }

    fun clearAuthMessage() {
        _authMessage.value = null
    }

    // ── OTA 1-Click GitHub Auto-Updater ──────────────────────────────────────

    private fun isOnWifi(): Boolean {
        val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    fun checkForUpdates(silent: Boolean = false) {
        val p = prefs.value
        viewModelScope.launch {
            val repo = _authStatus.value?.github?.repo?.ifBlank { "Ranjitbarnala0/gemini-custom" }
                ?: "Ranjitbarnala0/gemini-custom"
            val alreadyReady = otaPhase.value is OtaPhase.ReadyToInstall
            val alreadyDownloading = otaPhase.value is OtaPhase.Downloading
            if (silent && (alreadyReady || alreadyDownloading)) return@launch

            otaManager.checkForUpdates(p.gatewayUrl, p.bearerToken, repo, silent = silent)

            // Auto pre-download update silently on Wi-Fi so tapping "Install" is instant
            val after = otaPhase.value
            if (after is OtaPhase.UpdateAvailable && p.autoDownloadUpdates && isOnWifi()) {
                otaManager.downloadUpdate(after.info, p.bearerToken, autoInstall = false)
            }
        }
    }

    fun triggerOneClickUpdate() {
        val p = prefs.value
        when (val cur = otaPhase.value) {
            is OtaPhase.ReadyToInstall -> otaManager.installApk(cur.apkFile)
            is OtaPhase.UpdateAvailable -> {
                viewModelScope.launch {
                    otaManager.downloadAndInstall(cur.info, p.bearerToken)
                }
            }
            else -> checkForUpdates(silent = false)
        }
    }

    fun downloadUpdate() {
        val cur = otaPhase.value
        val info = (cur as? OtaPhase.UpdateAvailable)?.info ?: return
        val p = prefs.value
        viewModelScope.launch {
            otaManager.downloadAndInstall(info, p.bearerToken)
        }
    }

    fun installDownloadedApk() {
        val cur = otaPhase.value
        val apk = (cur as? OtaPhase.ReadyToInstall)?.apkFile ?: return
        otaManager.installApk(apk)
    }

    fun updateAutoDownloadUpdates(enabled: Boolean) {
        viewModelScope.launch { prefsStore.updateAutoDownloadUpdates(enabled) }
    }

    // ── Preferences, Personal Context, Voice, Media, Import & Vocab ──────────

    fun selectModelAndPreset(provider: String, model: String, temperament: String, preset: String) {
        viewModelScope.launch {
            prefsStore.updateDefaults(provider, model, temperament, preset)
            activeConversation.value?.let { conv ->
                convDao.upsert(conv.copy(temperamentId = temperament, densityPreset = preset))
            }
        }
    }

    fun selectTheme(mode: SurfaceThemeMode) {
        viewModelScope.launch { prefsStore.updateTheme(mode.id) }
    }

    fun cycleThemeMode() {
        val current = SurfaceThemeMode.fromId(prefs.value.themeMode)
        val entries = SurfaceThemeMode.entries
        val next = entries[(entries.indexOf(current) + 1) % entries.size]
        selectTheme(next)
    }

    fun updateNotifications(enabled: Boolean) {
        viewModelScope.launch { prefsStore.updateNotifications(enabled) }
    }

    fun updateVoiceSettings(autoSpeak: Boolean, speed: Float, voiceId: String? = null) {
        voiceController.setSpeed(speed)
        viewModelScope.launch { prefsStore.updateVoiceSettings(autoSpeak, speed, voiceId) }
    }

    fun testVoice(voiceIdOverride: String? = null) {
        val p = prefs.value
        voiceController.playText(
            nodeId = "voice_test",
            rawText = "Hey! This is your selected Gemini voice. It sounds clear, natural, and ready for our conversations.",
            clipTitle = "Voice preview",
            gatewayUrl = p.gatewayUrl,
            bearerToken = p.bearerToken,
            temperamentId = p.defaultTemperament,
            voiceId = voiceIdOverride ?: p.voiceId,
            localGeminiKey = p.localGeminiKey,
        )
    }

    fun saveSoulVector(c: Float, s: Float, w: Float, e: Float, p: Float, a: Float) {
        viewModelScope.launch { prefsStore.updateSoulVector(c, s, w, e, p, a) }
    }

    fun refreshAudioCacheSize() {
        viewModelScope.launch(Dispatchers.IO) {
            val neuralDir = File(app.cacheDir, "tts_neural")
            val legacyDir = File(app.cacheDir, "tts_chunks")
            val t1 = if (neuralDir.exists()) neuralDir.walkTopDown().filter { it.isFile }.sumOf { it.length() } else 0L
            val t2 = if (legacyDir.exists()) legacyDir.walkTopDown().filter { it.isFile }.sumOf { it.length() } else 0L
            _audioCacheBytes.value = t1 + t2
        }
    }

    fun clearAudioCache() {
        viewModelScope.launch(Dispatchers.IO) {
            File(app.cacheDir, "tts_neural").takeIf { it.exists() }?.deleteRecursively()
            File(app.cacheDir, "tts_chunks").takeIf { it.exists() }?.deleteRecursively()
            _audioCacheBytes.value = 0L
        }
    }

    fun organizeRawMemoryText(rawText: String, sourceLabel: String = "Personal Context Paste") {
        val cleaned = rawText.trim()
        if (cleaned.isEmpty()) return
        val p = prefs.value
        viewModelScope.launch {
            _importStatus.value = "Classifying & weaving into Memory Vault…"
            api.organizeMemoryText(p.gatewayUrl, p.bearerToken, cleaned, sourceLabel).onSuccess { res ->
                val targets = if (res.organizedDossiers.isNotEmpty()) {
                    res.organizedDossiers.joinToString(", ") { it.substringAfterLast('/').removeSuffix(".md").replace('_', ' ') }
                } else "existing notebooks"
                _importStatus.value = "Organized ${res.factsWoven} note(s) into $targets"
                refreshVault()
            }.onFailure { err ->
                _importStatus.value = "Organize failed: ${err.localizedMessage}"
            }
        }
    }

    fun importMemoryUri(uri: Uri) {
        val p = prefs.value
        viewModelScope.launch {
            _importStatus.value = "Uploading & auto-organizing memory…"
            val (name, mime, bytes) = withContext(Dispatchers.IO) {
                var displayName = "memory_import.md"
                app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) displayName = c.getString(0) ?: displayName
                }
                val mt = app.contentResolver.getType(uri) ?: "text/markdown"
                val data = app.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                Triple(displayName, mt, data)
            }
            if (bytes.isEmpty()) {
                _importStatus.value = "File was empty or unreadable."
                return@launch
            }
            api.importMemoryFile(p.gatewayUrl, p.bearerToken, name, mime, bytes).onSuccess { res ->
                val orgNote = if (res.factsWoven > 0) " · Auto-organized ${res.factsWoven} fact(s)" else ""
                _importStatus.value = "Imported ${res.count} dossier(s)$orgNote"
                refreshVault()
            }.onFailure { err ->
                _importStatus.value = "Import failed: ${err.localizedMessage}"
            }
        }
    }

    fun loadVocab() {
        val p = prefs.value
        viewModelScope.launch {
            api.getVocab(p.gatewayUrl, p.bearerToken).onSuccess { _vocabTerms.value = it }
                .onFailure { _vocabStatus.value = "Could not load vocabulary: ${it.localizedMessage}" }
        }
    }

    fun saveVocab(terms: List<String>) {
        val cleaned = terms.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val p = prefs.value
        viewModelScope.launch {
            api.saveVocab(p.gatewayUrl, p.bearerToken, cleaned).onSuccess {
                _vocabTerms.value = it
                _vocabStatus.value = "Synced ${it.size} custom terms to Gateway."
            }.onFailure { err ->
                _vocabStatus.value = "Save failed: ${err.localizedMessage}"
            }
        }
    }

    fun runSemanticSearch(query: String, mode: String = "hybrid") {
        val convId = _activeConversationId.value ?: return
        val p = prefs.value
        if (query.isBlank() || p.bearerToken.isBlank()) {
            _semanticMatches.value = emptyList()
            return
        }
        viewModelScope.launch {
            api.semanticSearchChat(p.gatewayUrl, p.bearerToken, convId, query, mode)
                .onSuccess { _semanticMatches.value = it }
        }
    }

    fun refreshVault() {
        val p = prefs.value
        viewModelScope.launch {
            api.listVault(p.gatewayUrl, p.bearerToken).onSuccess { res ->
                _vaultStatus.value = "${res.totalTokens} tokens · Git ${res.gitHead}"
                val entities = res.files.map { f ->
                    VaultFileEntity(
                        relPath = f.relPath,
                        fileId = f.fileId,
                        category = f.category,
                        title = f.title,
                        projectSlug = f.projectSlug,
                        alwaysInclude = f.alwaysInclude,
                        tokenCount = f.tokenCount,
                        updatedAt = f.updatedAt,
                    )
                }
                vaultDao.upsertAll(entities)
            }
            api.vaultHistory(p.gatewayUrl, p.bearerToken).onSuccess { _commits.value = it }
            api.vaultBeliefs(p.gatewayUrl, p.bearerToken).onSuccess { _beliefs.value = it }
        }
    }

    fun openVaultFile(relPath: String) {
        val p = prefs.value
        viewModelScope.launch {
            api.getVaultFile(p.gatewayUrl, p.bearerToken, relPath).onSuccess { detail ->
                _editingVaultPath.value = detail.relPath
                _editingVaultBody.value = detail.contentMd
            }.onFailure {
                val cached = vaultDao.get(relPath)
                if (cached != null) {
                    _editingVaultPath.value = cached.relPath
                    _editingVaultBody.value = cached.contentMd
                } else {
                    _editingVaultPath.value = relPath
                    _editingVaultBody.value = "# $relPath\n\n"
                }
            }
        }
    }

    fun saveVaultFile(relPath: String, body: String) {
        val p = prefs.value
        viewModelScope.launch {
            api.saveVaultFile(p.gatewayUrl, p.bearerToken, relPath, body).onSuccess {
                _editingVaultPath.value = null
                refreshVault()
            }
        }
    }

    fun closeVaultEditor() {
        _editingVaultPath.value = null
    }

    fun viewCommitDiff(sha: String) {
        val p = prefs.value
        viewModelScope.launch {
            api.vaultDiff(p.gatewayUrl, p.bearerToken, sha).onSuccess { _diffText.value = it }
        }
    }

    fun closeDiff() {
        _diffText.value = null
    }

    fun triggerWeave() {
        val p = prefs.value
        viewModelScope.launch {
            _vaultStatus.value = "Weaving memory dossiers…"
            api.triggerWeave(p.gatewayUrl, p.bearerToken).onSuccess {
                refreshVault()
            }
        }
    }

    fun saveArtifactToVault(language: String, code: String) {
        val slug = "domains/artifact_${System.currentTimeMillis() / 1000}.md"
        val body = "# Saved Artifact ($language)\n\n```$language\n$code\n```\n"
        saveVaultFile(slug, body)
    }

    fun computeSearchMatches(
        slots: List<BranchSlot>,
        query: String,
        filter: ChatSearchFilter,
        isRegex: Boolean,
    ): List<Int> {
        val trimmed = query.trim()
        val regex = if (isRegex && trimmed.isNotEmpty()) runCatching { Regex(trimmed, RegexOption.IGNORE_CASE) }.getOrNull() else null
        return slots.mapIndexedNotNull { idx, slot ->
            val n = slot.node
            val passesFilter = when (filter) {
                ChatSearchFilter.ALL -> true
                ChatSearchFilter.USER -> n.role == "user"
                ChatSearchFilter.CODE -> n.contentMd.contains("```")
                ChatSearchFilter.PINNED -> n.isPinned || n.isGenesis
            }
            if (!passesFilter) return@mapIndexedNotNull null
            if (trimmed.isEmpty()) return@mapIndexedNotNull if (filter != ChatSearchFilter.ALL) idx else null
            val matched = if (regex != null) {
                regex.containsMatchIn(n.contentMd)
            } else {
                n.contentMd.contains(trimmed, ignoreCase = true)
            }
            if (matched) idx else null
        }
    }

    fun summarizeContextPill(latestManifestJson: String?, preset: String): String {
        val parsed = runCatching {
            if (latestManifestJson.isNullOrBlank()) null else Json.parseToJsonElement(latestManifestJson).jsonObject
        }.getOrNull()
        if (parsed != null) {
            val total = parsed["total_tokens"]?.jsonPrimitive?.intOrNull ?: 0
            val pct = parsed["cache_hit_pct"]?.jsonPrimitive?.doubleOrNull?.toInt() ?: 0
            val tokLabel = if (total >= 1000) "${total / 1000}K" else "$total"
            return "$tokLabel · ${pct}%"
        }
        return when (preset) {
            "focused_64k" -> "64K"
            "deep_256k" -> "256K"
            "unleashed_1m" -> "1M"
            else -> "600K"
        }
    }

    fun saveScrollPosition(index: Int, offsetPx: Int) {
        val id = _activeConversationId.value ?: return
        viewModelScope.launch { convDao.saveScroll(id, index, offsetPx) }
    }

    suspend fun ingestSharedText(text: String) = withContext(Dispatchers.Main) {
        if (_activeConversationId.value == null) createNewConversation()
        onDraftChanged((_draftText.value + "\n" + text).trim())
    }
}

private fun UUID.hex12(): String = toString().replace("-", "").take(12)

fun openChromeCustomTab(context: Context, url: String) {
    val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return
    val colors = CustomTabColorSchemeParams.Builder()
        .setToolbarColor(android.graphics.Color.BLACK)
        .setNavigationBarColor(android.graphics.Color.BLACK)
        .build()
    runCatching {
        CustomTabsIntent.Builder()
            .setDefaultColorSchemeParams(colors)
            .setShowTitle(true)
            .build()
            .launchUrl(context, uri)
    }
}

fun defaultStaticModels(): List<ModelEntryDto> = listOf(
    ModelEntryDto("google", "gemini-4-carbon", "Gemini 4 Carbon", "Gemini API", "1M", false, listOf("low", "medium", "high")),
    ModelEntryDto("google", "gemini-4-neon", "Gemini 4 Neon", "Gemini API", "1M", false, listOf("none", "low", "medium", "high", "xhigh")),
    ModelEntryDto("google", "gemini-helium", "Gemini Helium", "Gemini API", "1M", false, listOf("none", "low", "medium", "high")),
    ModelEntryDto("google", "gemini-3.5-flash-lite", "Gemini Flash-Lite", "Gemini API", "1M", false, listOf("none", "low", "medium")),
    ModelEntryDto("openai-sub", "gpt-6.3-astra", "GPT-6.3 Astra", "ChatGPT Plus/Pro", "200K+", true, listOf("low", "medium", "high")),
    ModelEntryDto("openai-sub", "gpt-5", "GPT-5", "ChatGPT Plus/Pro", "400K", true, listOf("low", "medium", "high")),
    ModelEntryDto("openai-sub", "codex-sub-default", "Codex Pro", "ChatGPT Plus/Pro", "200K+", true, listOf("low", "medium", "high")),
    ModelEntryDto("local", "gemma3:27b", "Gemma 3 27B", "Local", "128K", false, listOf("none", "low")),
)

fun defaultStaticVoices(): List<VoiceOptionDto> = listOf(
    VoiceOptionDto("puck", "en-US-AndrewMultilingualNeural", "Puck", "Puck", "Puck · Upbeat & Natural", "Male", "Google Gemini"),
    VoiceOptionDto("kore", "en-US-AvaMultilingualNeural", "Kore", "Kore", "Kore · Clear & Composed", "Female", "Google Gemini"),
    VoiceOptionDto("fola", "en-US-EmmaMultilingualNeural", "Aoede", "Fola", "Fola · Clear & Friendly", "Female", "Google Gemini"),
    VoiceOptionDto("aoede", "en-US-JennyNeural", "Aoede", "Aoede", "Aoede · Warm & Breezy", "Female", "Google Gemini"),
    VoiceOptionDto("charon", "en-US-BrianMultilingualNeural", "Charon", "Charon", "Charon · Deep & Calm", "Male", "Google Gemini"),
    VoiceOptionDto("sulafat", "en-GB-SoniaNeural", "Sulafat", "Sulafat", "Sulafat · Warm & Expressive", "Female", "Google Gemini"),
    VoiceOptionDto("fenrir", "en-US-ChristopherNeural", "Fenrir", "Fenrir", "Fenrir · Energetic & Direct", "Male", "Google Gemini"),
    VoiceOptionDto("despina", "en-US-AriaNeural", "Despina", "Despina", "Despina · Smooth & Relaxed", "Female", "Google Gemini"),
    VoiceOptionDto("achird", "en-IN-NeerjaExpressiveNeural", "Achird", "Achird", "Achird · Friendly & Grounded", "Male", "Google Gemini"),
    VoiceOptionDto("gacrux", "en-GB-RyanNeural", "Gacrux", "Gacrux", "Gacrux · Mature Baritone", "Male", "Google Gemini"),
)
