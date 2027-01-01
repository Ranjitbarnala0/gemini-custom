package com.ranjit.geminicustom.ui

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ranjit.geminicustom.audio.AudioPlayerState
import com.ranjit.geminicustom.data.local.ChatNodeEntity
import com.ranjit.geminicustom.data.ota.OtaPhase
import com.ranjit.geminicustom.data.remote.ModelEntryDto
import com.ranjit.geminicustom.domain.BranchSlot
import com.ranjit.geminicustom.domain.DagNavigator
import com.ranjit.geminicustom.domain.markdown.IncrementalMarkdownParser
import com.ranjit.geminicustom.domain.markdown.MarkdownBlock
import com.ranjit.geminicustom.ui.artifacts.ArtifactCanvasSheet
import com.ranjit.geminicustom.ui.chat.ChatSearchFilter
import com.ranjit.geminicustom.ui.chat.InChatSearchBar
import com.ranjit.geminicustom.ui.chat.ListenSelectionContainer
import com.ranjit.geminicustom.ui.chat.MarkdownBlockView
import com.ranjit.geminicustom.ui.chat.TurnMinimapRail
import com.ranjit.geminicustom.ui.composer.FloatingPillComposer
import com.ranjit.geminicustom.ui.composer.InAppMediaPickerSheet
import com.ranjit.geminicustom.ui.drawer.SidebarScreen
import com.ranjit.geminicustom.ui.memory.ContextXRaySheet
import com.ranjit.geminicustom.ui.memory.MemoryStudioScreen
import com.ranjit.geminicustom.ui.settings.SettingsScreen
import com.ranjit.geminicustom.ui.theme.GeminiCustomTheme
import com.ranjit.geminicustom.ui.theme.Haptics
import com.ranjit.geminicustom.ui.theme.LocalGcPalette
import com.ranjit.geminicustom.ui.theme.PdfIcons
import com.ranjit.geminicustom.ui.theme.PdfSpacing
import com.ranjit.geminicustom.ui.theme.SurfaceThemeMode
import com.ranjit.geminicustom.ui.theme.temperamentAccent
import com.ranjit.geminicustom.ui.voice.LiveCompanionScreen
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private enum class RootScreen {
    CHAT,
    SIDEBAR,
    SETTINGS,
    MEMORY_STUDIO,
    LIVE_CALL,
}

@OptIn(ExperimentalMaterial3Api::class, FlowPreview::class, ExperimentalFoundationApi::class)
@Composable
fun GeminiCustomRoot(vm: MainViewModel) {
    val prefs by vm.prefs.collectAsState()
    val conversations by vm.conversations.collectAsState()
    val activeConv by vm.activeConversation.collectAsState()
    val allNodes by vm.allNodesInActive.collectAsState()
    val draftText by vm.draftText.collectAsState()
    val attached by vm.attachedItems.collectAsState()
    val isStreaming by vm.isStreaming.collectAsState()
    val audioState by vm.voiceController.state.collectAsState()
    val vaultFiles by vm.vaultFiles.collectAsState()
    val commits by vm.commits.collectAsState()
    val beliefs by vm.beliefs.collectAsState()
    val vaultStatus by vm.vaultStatus.collectAsState()
    val editingPath by vm.editingVaultPath.collectAsState()
    val editingBody by vm.editingVaultBody.collectAsState()
    val diffText by vm.diffText.collectAsState()
    val models by vm.models.collectAsState()
    val semanticMatches by vm.semanticMatches.collectAsState()
    val lastUserCaption by vm.lastUserCaption.collectAsState()
    val lastModelCaption by vm.lastModelCaption.collectAsState()
    val isGatewayOnline by vm.isGatewayOnline.collectAsState()
    val githubVer by vm.githubSyncedVersion.collectAsState()
    val otaPhase by vm.otaPhase.collectAsState()
    val authStatus by vm.authStatus.collectAsState()
    val importStatus by vm.importStatus.collectAsState()

    val themeMode = SurfaceThemeMode.fromId(prefs.themeMode)
    val activeTemp = activeConv?.temperamentId ?: prefs.defaultTemperament

    GeminiCustomTheme(mode = themeMode, temperamentId = activeTemp) {
        val palette = LocalGcPalette.current
        val accent = temperamentAccent(activeTemp, palette)
        val scope = rememberCoroutineScope()
        val view = LocalView.current
        val clipboard = LocalClipboardManager.current

        var screen by remember { mutableStateOf(RootScreen.CHAT) }
        var settingsInitialRoute by remember { mutableStateOf<String?>(null) }
        var showSearch by remember { mutableStateOf(false) }
        var searchQuery by remember { mutableStateOf("") }
        var searchFilter by remember { mutableStateOf(ChatSearchFilter.ALL) }
        var searchRegex by remember { mutableStateOf(false) }
        var searchSemantic by remember { mutableStateOf(false) }
        var currentMatchIdx by remember { mutableIntStateOf(0) }
        var showOverflow by remember { mutableStateOf(false) }

        var showMediaPicker by remember { mutableStateOf(false) }
        var showModelSheet by remember { mutableStateOf(false) }
        var contextXRayJson by remember { mutableStateOf<String?>(null) }
        var showContextXRay by remember { mutableStateOf(false) }
        var artifactTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
        var regenTarget by remember { mutableStateOf<ChatNodeEntity?>(null) }

        val activeSlots = remember(allNodes, activeConv?.activeLeafId) {
            DagNavigator.buildActivePath(allNodes, activeConv?.activeLeafId)
        }
        val latestManifest = remember(activeSlots) {
            activeSlots.lastOrNull { !it.node.contextManifestJson.isNullOrBlank() }?.node?.contextManifestJson
        }

        // Compute search matches (local FTS/Regex or Gateway Semantic)
        LaunchedEffect(searchQuery, searchSemantic, showSearch) {
            if (showSearch && searchSemantic && searchQuery.isNotBlank()) {
                vm.runSemanticSearch(searchQuery, mode = "semantic")
            }
        }
        val searchMatches = remember(activeSlots, searchQuery, searchFilter, searchRegex, searchSemantic, semanticMatches) {
            if (!showSearch) emptyList()
            else if (searchSemantic && semanticMatches.isNotEmpty()) {
                val ids = semanticMatches.map { it.nodeId }.toSet()
                activeSlots.mapIndexedNotNull { idx, slot -> if (slot.node.id in ids) idx else null }
            } else {
                vm.computeSearchMatches(activeSlots, searchQuery, searchFilter, searchRegex)
            }
        }

        val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
            if (res.resultCode == Activity.RESULT_OK) {
                val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
                if (!spoken.isNullOrBlank()) {
                    if (screen == RootScreen.LIVE_CALL) {
                        vm.sendMessage(overridePrompt = spoken, speakAfterReply = true)
                    } else {
                        vm.onDraftChanged((draftText + " " + spoken).trim())
                    }
                }
            }
        }

        fun launchVoiceInput() {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to Gemini…")
            }
            runCatching { micLauncher.launch(intent) }
        }

        // Back button routing
        BackHandler(enabled = screen != RootScreen.CHAT) {
            screen = when (screen) {
                RootScreen.SETTINGS -> RootScreen.CHAT
                RootScreen.MEMORY_STUDIO -> RootScreen.SIDEBAR
                RootScreen.LIVE_CALL -> {
                    vm.voiceController.stop()
                    RootScreen.CHAT
                }
                else -> RootScreen.CHAT
            }
        }

        val modelShortLabel = remember(models, prefs.defaultProvider, prefs.defaultModel) {
            val full = models.firstOrNull { it.provider == prefs.defaultProvider && it.model == prefs.defaultModel }?.label
                ?: prefs.defaultModel
            shortenModelTitle(full)
        }

        // Main container with pure black background
        Box(modifier = Modifier.fillMaxSize().background(palette.bgCanvas)) {
            val listState = rememberLazyListState()
            var autoScrollEnabled by remember { mutableStateOf(true) }

            // Restore exact pixel scroll position when switching conversations
            LaunchedEffect(activeConv?.id) {
                val c = activeConv ?: return@LaunchedEffect
                if (c.lastScrollIndex > 0 || c.lastScrollOffsetPx > 0) {
                    runCatching { listState.scrollToItem(c.lastScrollIndex, c.lastScrollOffsetPx) }
                }
            }

            // Persist exact pixel scroll offset (debounced 250ms)
            LaunchedEffect(listState, activeConv?.id) {
                if (activeConv?.id == null) return@LaunchedEffect
                snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
                    .distinctUntilChanged()
                    .debounce(250)
                    .collect { (idx, off) ->
                        vm.saveScrollPosition(idx, off)
                    }
            }

            // Gesture-yielding auto-scroll
            val scrollYield = remember {
                object : NestedScrollConnection {
                    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                        if (source == NestedScrollSource.UserInput && available.y > 4f) {
                            autoScrollEnabled = false
                        }
                        return Offset.Zero
                    }
                }
            }

            val slotFirstRowIndex = remember(activeSlots) {
                val map = mutableMapOf<Int, Int>()
                var row = 0
                activeSlots.forEachIndexed { sIdx, slot ->
                    map[sIdx] = row
                    row += if (slot.node.role == "user") 1
                    else 1 + IncrementalMarkdownParser.parse(slot.node.id, slot.node.contentMd).size + 1
                }
                map
            }

            val totalRows by remember(activeSlots) {
                derivedStateOf {
                    activeSlots.sumOf { slot ->
                        if (slot.node.role == "user") 1
                        else 2 + IncrementalMarkdownParser.parse(slot.node.id, slot.node.contentMd).size
                    }
                }
            }

            val canScrollDown by remember { derivedStateOf { listState.canScrollForward } }

            LaunchedEffect(totalRows, isStreaming) {
                if (autoScrollEnabled && isStreaming && totalRows > 0) {
                    listState.scrollToItem((totalRows - 1).coerceAtLeast(0))
                }
            }

            // ── Screen 1: Pure Black Chat (Screenshot 1) ─────────────────────
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.bgCanvas)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                // Minimal Top Bar: "=" + "ModelName ⌄" | Compose + "⋯"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { screen = RootScreen.SIDEBAR }) {
                        Icon(PdfIcons.TwoLineMenu, contentDescription = "Menu", tint = palette.textPrimary, modifier = Modifier.size(24.dp))
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { showModelSheet = true }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = modelShortLabel,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.Medium),
                            color = palette.textPrimary,
                            maxLines = 1,
                        )
                        Spacer(Modifier.width(4.dp))
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isGatewayOnline -> palette.accentSage
                                        githubVer != null -> palette.brandBlue
                                        else -> palette.textSecondary
                                    }
                                ),
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Choose model",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { vm.createNewConversation() }) {
                        Icon(PdfIcons.ComposeCircle, contentDescription = "New chat", tint = palette.textPrimary, modifier = Modifier.size(22.dp))
                    }
                    Box {
                        IconButton(onClick = { showOverflow = true }) {
                            Icon(Icons.Rounded.MoreHoriz, contentDescription = "More options", tint = palette.textPrimary)
                        }
                        DropdownMenu(
                            expanded = showOverflow,
                            onDismissRequest = { showOverflow = false },
                            containerColor = palette.surfaceCard,
                        ) {
                            DropdownMenuItem(
                                text = { Text("Find in chat", color = palette.textPrimary) },
                                onClick = { showOverflow = false; showSearch = !showSearch },
                            )
                            DropdownMenuItem(
                                text = { Text("Context X-Ray", color = palette.textPrimary) },
                                onClick = {
                                    showOverflow = false
                                    contextXRayJson = latestManifest
                                    showContextXRay = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Living Memory Studio", color = palette.textPrimary) },
                                onClick = {
                                    showOverflow = false
                                    vm.refreshVault()
                                    screen = RootScreen.MEMORY_STUDIO
                                },
                            )
                            activeConv?.let { c ->
                                DropdownMenuItem(
                                    text = { Text(if (c.isPinned) "Unpin thread" else "Pin thread", color = palette.textPrimary) },
                                    onClick = { showOverflow = false; vm.togglePinConversation(c) },
                                )
                            }
                            activeSlots.lastOrNull { it.node.role == "assistant" }?.node?.let { lastAst ->
                                DropdownMenuItem(
                                    text = { Text("Read latest reply", color = palette.textPrimary) },
                                    onClick = {
                                        showOverflow = false
                                        vm.voiceController.playMarkdown(
                                            nodeId = lastAst.id,
                                            markdown = lastAst.contentMd,
                                            gatewayUrl = prefs.gatewayUrl,
                                            bearerToken = prefs.bearerToken,
                                            temperamentId = activeTemp,
                                            voiceId = prefs.voiceId,
                                            clipTitle = "Full response",
                                            localGeminiKey = prefs.localGeminiKey,
                                        )
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Fork thread", color = palette.textPrimary) },
                                    onClick = { showOverflow = false; vm.forkFromNode(lastAst.id) },
                                )
                            }
                        }
                    }
                }

                // Slide-down In-Chat Search
                if (showSearch) {
                    InChatSearchBar(
                        query = searchQuery,
                        activeFilter = searchFilter,
                        isRegex = searchRegex,
                        isSemantic = searchSemantic,
                        matchCount = searchMatches.size,
                        currentMatchIndex = currentMatchIdx.coerceIn(0, (searchMatches.size - 1).coerceAtLeast(0)),
                        onQueryChange = { searchQuery = it; currentMatchIdx = 0 },
                        onFilterChange = { searchFilter = it; currentMatchIdx = 0 },
                        onToggleRegex = { searchRegex = !searchRegex },
                        onToggleSemantic = { searchSemantic = !searchSemantic },
                        onPrevMatch = {
                            if (searchMatches.isNotEmpty()) {
                                currentMatchIdx = (currentMatchIdx - 1 + searchMatches.size) % searchMatches.size
                                val row = slotFirstRowIndex[searchMatches[currentMatchIdx]] ?: 0
                                scope.launch { listState.animateScrollToItem(row) }
                            }
                        },
                        onNextMatch = {
                            if (searchMatches.isNotEmpty()) {
                                currentMatchIdx = (currentMatchIdx + 1) % searchMatches.size
                                val row = slotFirstRowIndex[searchMatches[currentMatchIdx]] ?: 0
                                scope.launch { listState.animateScrollToItem(row) }
                            }
                        },
                        onJumpGenesis = {
                            Haptics.confirm(view)
                            scope.launch { listState.animateScrollToItem(0) }
                        },
                        onClose = { showSearch = false; searchQuery = ""; searchSemantic = false },
                    )
                }

                // Top-of-Chat 1-Click Auto-OTA Update Banner
                when (val ph = otaPhase) {
                    is OtaPhase.UpdateAvailable -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = PdfSpacing.ScreenHorizontal, vertical = 4.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(palette.surfaceCard)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.SystemUpdate, null, tint = palette.brandBlue, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "Update v${ph.info.latestVersion} available",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                "Update",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = Color.White,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(palette.brandBlue)
                                    .clickable { vm.triggerOneClickUpdate() }
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                            )
                        }
                    }
                    is OtaPhase.Downloading -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = PdfSpacing.ScreenHorizontal, vertical = 4.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(palette.surfaceCard)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                "Updating to v${ph.info.latestVersion} · ${ph.progressPct}%",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary,
                            )
                            LinearProgressIndicator(
                                progress = { ph.progressPct / 100f },
                                color = palette.brandBlue,
                                trackColor = palette.surfaceBubble,
                                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                            )
                        }
                    }
                    is OtaPhase.ReadyToInstall -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = PdfSpacing.ScreenHorizontal, vertical = 4.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(palette.surfaceCard)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.SystemUpdate, null, tint = palette.accentSage, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "Update v${ph.info.latestVersion} ready to install",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                "Install",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = Color.White,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(palette.brandBlue)
                                    .clickable { vm.triggerOneClickUpdate() }
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                            )
                        }
                    }
                    else -> Unit
                }

                // Compact Audio Scrubber Bar docked at top when an audio clip is active
                if (audioState.isActive && activeSlots.none { it.node.id == audioState.activeNodeId }) {
                    AudioScrubberCard(
                        state = audioState,
                        onTogglePlayPause = {
                            if (audioState.isPlaying) vm.voiceController.pause() else vm.voiceController.resume()
                        },
                        onSeekTo = { vm.voiceController.seekTo(it) },
                        onSeekBy = { vm.voiceController.seekBy(it) },
                        onCycleSpeed = {
                            val next = nextPlaybackSpeed(audioState.speed)
                            vm.updateVoiceSettings(prefs.autoSpeakReplies, next, prefs.voiceId)
                        },
                        onClose = { vm.voiceController.stop() },
                        modifier = Modifier.padding(horizontal = PdfSpacing.ScreenHorizontal, vertical = 4.dp),
                    )
                }

                // Main Content Viewport + Bottom Gradient + Scroll-to-Bottom Button
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (activeSlots.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = PdfSpacing.ReplyHorizontal),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(PdfIcons.SparkleStar, null, tint = palette.brandBlue, modifier = Modifier.size(34.dp))
                            Spacer(Modifier.height(14.dp))
                            Text(
                                "Hello",
                                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 28.sp, fontWeight = FontWeight.Medium),
                                color = palette.textPrimary,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                when {
                                    isGatewayOnline -> "Live sync active · Mnemosyne Memory ready"
                                    githubVer != null -> "GitHub v$githubVer synced · Auto-connecting PC"
                                    else -> "Searching local Wi-Fi for Gateway…"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary,
                            )
                            Spacer(Modifier.height(20.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("Review my Vault", "Build a spec", "Think together").forEach { chip ->
                                    Text(
                                        chip,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.textSecondary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(palette.surfaceCard)
                                            .clickable { vm.onDraftChanged(chip) }
                                            .padding(horizontal = 14.dp, vertical = 9.dp),
                                    )
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .nestedScroll(scrollYield),
                            contentPadding = PaddingValues(top = 8.dp, bottom = 36.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            activeSlots.forEach { slot ->
                                val node = slot.node
                                if (node.role == "user") {
                                    item(key = "${node.id}:usr", contentType = "user_pill") {
                                        val (cleanBody, fileNames) = remember(node.contentMd) {
                                            parseUserAttachments(node.contentMd)
                                        }
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(
                                                    start = PdfSpacing.ReplyHorizontal,
                                                    end = PdfSpacing.ScreenHorizontal,
                                                    top = 14.dp,
                                                    bottom = 12.dp,
                                                ),
                                            horizontalAlignment = Alignment.End,
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            // Right-aligned #141414 attachment cards (Screenshot 1)
                                            if (fileNames.isNotEmpty()) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    fileNames.forEach { fn ->
                                                        AttachmentPreviewTile(fn)
                                                    }
                                                }
                                            }
                                            // Right-aligned #141414 32.dp borderless user bubble (Screenshot 1)
                                            Box(
                                                modifier = Modifier
                                                    .widthIn(max = 310.dp)
                                                    .clip(RoundedCornerShape(PdfSpacing.UserBubbleRadius))
                                                    .background(palette.surfaceBubble)
                                                    .padding(horizontal = 18.dp, vertical = 14.dp),
                                            ) {
                                                Text(
                                                    text = cleanBody,
                                                    style = MaterialTheme.typography.bodyLarge.copy(
                                                        fontSize = 17.sp,
                                                        lineHeight = 24.sp,
                                                    ),
                                                    color = palette.textPrimary,
                                                )
                                            }
                                            if (slot.siblingCount > 1 || node.status == "queued") {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    modifier = Modifier.padding(end = 6.dp),
                                                ) {
                                                    if (node.status == "queued") {
                                                        Text("Queued offline", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                                    }
                                                    if (slot.siblingCount > 1) {
                                                        BranchSwitcher(slot) { vm.switchBranch(it) }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    // Assistant Header Row: Sparkle left + prominent right-aligned "Listen" pill
                                    val blocks = IncrementalMarkdownParser.parse(node.id, node.contentMd)
                                    val isAudioForNode = audioState.activeNodeId == node.id && audioState.isActive
                                    item(key = "${node.id}:hdr", contentType = "ast_header") {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = PdfSpacing.ReplyHorizontal)
                                                .padding(top = 12.dp, bottom = 4.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Icon(
                                                    PdfIcons.SparkleStar,
                                                    contentDescription = null,
                                                    tint = palette.brandBlue,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                                Spacer(Modifier.weight(1f))
                                                if (node.contentMd.isNotBlank()) {
                                                    Row(
                                                        modifier = Modifier
                                                            .height(38.dp)
                                                            .clip(RoundedCornerShape(19.dp))
                                                            .background(
                                                                if (isAudioForNode) palette.voiceCircleBg else palette.surfaceCard
                                                            )
                                                            .clickable {
                                                                Haptics.confirm(view)
                                                                vm.voiceController.togglePlayPause(node.id) {
                                                                    vm.voiceController.playMarkdown(
                                                                        nodeId = node.id,
                                                                        markdown = node.contentMd,
                                                                        gatewayUrl = prefs.gatewayUrl,
                                                                        bearerToken = prefs.bearerToken,
                                                                        temperamentId = activeTemp,
                                                                        voiceId = prefs.voiceId,
                                                                        clipTitle = "Full response",
                                                                        localGeminiKey = prefs.localGeminiKey,
                                                                    )
                                                                }
                                                            }
                                                            .padding(horizontal = 14.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    ) {
                                                        when {
                                                            isAudioForNode && audioState.isLoading -> CircularProgressIndicator(
                                                                modifier = Modifier.size(16.dp),
                                                                color = palette.voiceCircleIcon,
                                                                strokeWidth = 2.dp,
                                                            )
                                                            isAudioForNode && audioState.isPlaying -> Icon(
                                                                Icons.Rounded.Pause,
                                                                contentDescription = "Pause response",
                                                                tint = palette.voiceCircleIcon,
                                                                modifier = Modifier.size(19.dp),
                                                            )
                                                            else -> Icon(
                                                                Icons.AutoMirrored.Rounded.VolumeUp,
                                                                contentDescription = "Listen to response",
                                                                tint = if (isAudioForNode) palette.voiceCircleIcon else palette.textPrimary,
                                                                modifier = Modifier.size(19.dp),
                                                            )
                                                        }
                                                        Text(
                                                            text = when {
                                                                isAudioForNode && audioState.isLoading -> "Loading"
                                                                isAudioForNode && audioState.isPlaying -> "Pause"
                                                                isAudioForNode && audioState.isPaused -> "Resume"
                                                                else -> "Listen"
                                                            },
                                                            style = MaterialTheme.typography.labelLarge.copy(
                                                                fontSize = 14.sp,
                                                                fontWeight = FontWeight.Medium,
                                                            ),
                                                            color = if (isAudioForNode) palette.voiceCircleIcon else palette.textPrimary,
                                                        )
                                                    }
                                                }
                                            }
                                            if (isAudioForNode) {
                                                AudioScrubberCard(
                                                    state = audioState,
                                                    onTogglePlayPause = {
                                                        if (audioState.isPlaying) vm.voiceController.pause() else vm.voiceController.resume()
                                                    },
                                                    onSeekTo = { vm.voiceController.seekTo(it) },
                                                    onSeekBy = { vm.voiceController.seekBy(it) },
                                                    onCycleSpeed = {
                                                        val next = nextPlaybackSpeed(audioState.speed)
                                                        vm.updateVoiceSettings(prefs.autoSpeakReplies, next, prefs.voiceId)
                                                    },
                                                    onClose = { vm.voiceController.stop() },
                                                )
                                            }
                                            // Live Collapsible Model Reasoning Card
                                            val thoughtText = node.thoughtSummary.orEmpty()
                                            if (thoughtText.isNotBlank() || (node.status == "streaming" && node.contentMd.isEmpty())) {
                                                ModelThinkingCard(
                                                    thoughtText = thoughtText,
                                                    isStreaming = node.status == "streaming" && node.contentMd.isEmpty(),
                                                )
                                            }
                                        }
                                    }

                                    // Full-width editorial assistant reply (24.dp margins, Select-Part-to-Listen + Section menu)
                                    if (node.status == "streaming" && node.contentMd.isEmpty()) {
                                        item(key = "${node.id}:thinking", contentType = "thinking") {
                                            Row(
                                                modifier = Modifier
                                                    .padding(horizontal = PdfSpacing.ReplyHorizontal, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Box(
                                                    Modifier
                                                        .size(9.dp)
                                                        .clip(CircleShape)
                                                        .background(palette.brandBlue),
                                                )
                                                Text(
                                                    "Thinking…",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = palette.textSecondary,
                                                )
                                            }
                                        }
                                    }
                                    items(
                                        items = blocks,
                                        key = { it.blockKey },
                                        contentType = { it.contentType },
                                    ) { block ->
                                        val blockIndex = blocks.indexOf(block)
                                        var showBlockListenMenu by remember { mutableStateOf(false) }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = PdfSpacing.ReplyHorizontal)
                                                .combinedClickable(
                                                    onClick = {},
                                                    onLongClick = {
                                                        if (blocks.size >= 2) {
                                                            Haptics.segment(view)
                                                            showBlockListenMenu = true
                                                        }
                                                    },
                                                ),
                                        ) {
                                            ListenSelectionContainer(
                                                onListenSelectedText = { selected ->
                                                    Haptics.confirm(view)
                                                    vm.voiceController.playText(
                                                        nodeId = node.id,
                                                        rawText = selected,
                                                        clipTitle = "Selected passage",
                                                        gatewayUrl = prefs.gatewayUrl,
                                                        bearerToken = prefs.bearerToken,
                                                        temperamentId = activeTemp,
                                                        voiceId = prefs.voiceId,
                                                        localGeminiKey = prefs.localGeminiKey,
                                                    )
                                                },
                                            ) {
                                                MarkdownBlockView(
                                                    block = block,
                                                    searchQuery = if (showSearch && !searchSemantic) searchQuery else "",
                                                    accent = palette.brandBlue,
                                                    onOpenArtifact = { lang, code -> artifactTarget = lang to code },
                                                )
                                            }
                                            DropdownMenu(
                                                expanded = showBlockListenMenu,
                                                onDismissRequest = { showBlockListenMenu = false },
                                                containerColor = palette.surfaceCard,
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text("Listen to this section", color = palette.textPrimary) },
                                                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = palette.brandBlue, modifier = Modifier.size(18.dp)) },
                                                    onClick = {
                                                        showBlockListenMenu = false
                                                        val sectionText = extractBlockPlainText(block)
                                                        if (sectionText.isNotBlank()) {
                                                            vm.voiceController.playText(
                                                                nodeId = node.id,
                                                                rawText = sectionText,
                                                                clipTitle = "Section ${blockIndex + 1}",
                                                                gatewayUrl = prefs.gatewayUrl,
                                                                bearerToken = prefs.bearerToken,
                                                                temperamentId = activeTemp,
                                                                voiceId = prefs.voiceId,
                                                                localGeminiKey = prefs.localGeminiKey,
                                                            )
                                                        }
                                                    },
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Listen from here to end", color = palette.textPrimary) },
                                                    leadingIcon = { Icon(Icons.Rounded.PlayArrow, null, tint = palette.brandBlue, modifier = Modifier.size(18.dp)) },
                                                    onClick = {
                                                        showBlockListenMenu = false
                                                        val fromHere = blocks.drop(blockIndex).joinToString("\n\n") { extractBlockPlainText(it) }
                                                        if (fromHere.isNotBlank()) {
                                                            vm.voiceController.playText(
                                                                nodeId = node.id,
                                                                rawText = fromHere,
                                                                clipTitle = "From section ${blockIndex + 1}",
                                                                gatewayUrl = prefs.gatewayUrl,
                                                                bearerToken = prefs.bearerToken,
                                                                temperamentId = activeTemp,
                                                                voiceId = prefs.voiceId,
                                                                localGeminiKey = prefs.localGeminiKey,
                                                            )
                                                        }
                                                    },
                                                )
                                            }
                                        }
                                    }

                                    // Inline #1C1C1C source chip + subtle action strip (no tiny redundant speaker)
                                    item(key = "${node.id}:ftr", contentType = "ast_actions") {
                                        val sourceChip = remember(node.contextManifestJson) {
                                            extractSourceChipLabel(node.contextManifestJson)
                                        }
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = PdfSpacing.ReplyHorizontal)
                                                .padding(top = 6.dp, bottom = 10.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            if (sourceChip != null) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(palette.surfaceCard)
                                                        .clickable {
                                                            contextXRayJson = node.contextManifestJson
                                                            showContextXRay = true
                                                        }
                                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                                ) {
                                                    Text(
                                                        text = sourceChip,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = palette.textMuted,
                                                        maxLines = 1,
                                                    )
                                                }
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                            ) {
                                                IconButton(
                                                    onClick = {
                                                        Haptics.confirm(view)
                                                        clipboard.setText(AnnotatedString(node.contentMd))
                                                    },
                                                    modifier = Modifier.size(30.dp),
                                                ) {
                                                    Icon(Icons.Rounded.ContentCopy, "Copy", tint = palette.textSecondary, modifier = Modifier.size(15.dp))
                                                }
                                                IconButton(
                                                    onClick = {
                                                        Haptics.confirm(view)
                                                        vm.togglePinNode(node)
                                                    },
                                                    modifier = Modifier.size(30.dp),
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.PushPin,
                                                        "Pin to Zone 3",
                                                        tint = if (node.isPinned) palette.brandBlue else palette.textSecondary,
                                                        modifier = Modifier.size(15.dp),
                                                    )
                                                }
                                                IconButton(
                                                    onClick = {
                                                        Haptics.confirm(view)
                                                        vm.forkFromNode(node.id)
                                                    },
                                                    modifier = Modifier.size(30.dp),
                                                ) {
                                                    Icon(Icons.AutoMirrored.Rounded.CallSplit, "Fork thread", tint = palette.textSecondary, modifier = Modifier.size(15.dp))
                                                }
                                                IconButton(
                                                    onClick = { regenTarget = node },
                                                    modifier = Modifier.size(30.dp),
                                                ) {
                                                    Icon(Icons.Rounded.Refresh, "Retry with model", tint = palette.textSecondary, modifier = Modifier.size(15.dp))
                                                }
                                                if (slot.siblingCount > 1) {
                                                    Spacer(Modifier.width(4.dp))
                                                    BranchSwitcher(slot) { vm.switchBranch(it) }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Turn Minimap Rail shown only during in-chat search so default canvas stays pure black
                        if (showSearch) {
                            TurnMinimapRail(
                                slots = activeSlots,
                                activeTurnIndex = 0,
                                onScrubToSlot = { slot ->
                                    val sIdx = activeSlots.indexOfFirst { it.node.id == slot.node.id }
                                    val row = slotFirstRowIndex[sIdx] ?: 0
                                    scope.launch { listState.scrollToItem(row) }
                                },
                                modifier = Modifier.align(Alignment.CenterEnd),
                            )
                        }
                    }

                    // Bottom black gradient fade matching Screenshot 1
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(28.dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, palette.bgCanvas),
                                )
                            ),
                    )

                    // Centered 44.dp #1C1C1C circular ↓ button (Screenshot 1)
                    if (canScrollDown || (!autoScrollEnabled && isStreaming)) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 10.dp)
                                .size(PdfSpacing.JumpButtonSize)
                                .clip(CircleShape)
                                .background(palette.surfaceCard)
                                .clickable {
                                    autoScrollEnabled = true
                                    scope.launch {
                                        if (totalRows > 0) listState.animateScrollToItem(totalRows - 1)
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(PdfIcons.ArrowDownThin, contentDescription = "Scroll to bottom", tint = palette.textPrimary, modifier = Modifier.size(20.dp))
                        }
                    }
                }

                // Exact 56.dp #1C1C1C borderless floating pill input bar + Reasoning Effort selector
                FloatingPillComposer(
                    draftText = draftText,
                    attachedLabels = attached.map { it.second },
                    isStreaming = isStreaming,
                    reasoningEffort = prefs.reasoningEffort,
                    onReasoningEffortChange = { vm.updateReasoningEffort(it) },
                    onDraftChange = { vm.onDraftChanged(it) },
                    onOpenMediaPicker = { showMediaPicker = true },
                    onRemoveAttachment = { vm.removeAttachment(it) },
                    onDictateMic = { launchVoiceInput() },
                    onOpenLiveCall = { screen = RootScreen.LIVE_CALL },
                    onSend = {
                        autoScrollEnabled = true
                        vm.sendMessage()
                    },
                    onStop = { vm.stopStreaming() },
                )
            }

            // ── Screen 2: Full-Screen Pure Black Sidebar Overlay ─────────────
            AnimatedVisibility(
                visible = screen == RootScreen.SIDEBAR,
                enter = slideInHorizontally(initialOffsetX = { -it }) + fadeIn(),
                exit = slideOutHorizontally(targetOffsetX = { -it }) + fadeOut(),
            ) {
                SidebarScreen(
                    conversations = conversations,
                    activeConversationId = activeConv?.id,
                    vaultFiles = vaultFiles,
                    onSelectConversation = {
                        vm.selectConversation(it)
                        screen = RootScreen.CHAT
                    },
                    onDeleteConversation = { vm.deleteConversation(it) },
                    onTogglePinConversation = { vm.togglePinConversation(it) },
                    onNewChat = {
                        vm.createNewConversation()
                        screen = RootScreen.CHAT
                    },
                    onOpenNotebook = { relPath ->
                        vm.openVaultFile(relPath)
                        screen = RootScreen.MEMORY_STUDIO
                    },
                    onOpenAllNotebooks = {
                        vm.refreshVault()
                        screen = RootScreen.MEMORY_STUDIO
                    },
                    onOpenSettings = {
                        settingsInitialRoute = null
                        vm.refreshAuthStatus()
                        screen = RootScreen.SETTINGS
                    },
                    onClose = { screen = RootScreen.CHAT },
                )
            }

            // ── Screen 3: Full-Screen Grouped-Card Settings ──────────────────
            if (screen == RootScreen.SETTINGS) {
                SettingsScreen(
                    vm = vm,
                    initialRoute = settingsInitialRoute,
                    onOpenNotebook = {
                        vm.refreshVault()
                        screen = RootScreen.MEMORY_STUDIO
                    },
                    onBack = {
                        settingsInitialRoute = null
                        screen = RootScreen.CHAT
                    },
                )
            }

            // ── Mnemosyne Living Memory Studio (Gemini Notebook) ─────────────
            if (screen == RootScreen.MEMORY_STUDIO) {
                Box(Modifier.fillMaxSize().background(palette.bgCanvas).statusBarsPadding().navigationBarsPadding()) {
                    MemoryStudioScreen(
                        files = vaultFiles,
                        commits = commits,
                        beliefs = beliefs,
                        statusBanner = vaultStatus,
                        importStatus = importStatus,
                        activeEditPath = editingPath,
                        activeEditBody = editingBody,
                        activeDiffText = diffText,
                        onBack = { screen = RootScreen.CHAT },
                        onRefresh = { vm.refreshVault() },
                        onTriggerWeave = { vm.triggerWeave() },
                        onUploadMemoryUri = { vm.importMemoryUri(it) },
                        onOpenFile = { vm.openVaultFile(it) },
                        onSaveFile = { path, body -> vm.saveVaultFile(path, body) },
                        onCloseFile = { vm.closeVaultEditor() },
                        onViewDiff = { vm.viewCommitDiff(it) },
                        onCloseDiff = { vm.closeDiff() },
                    )
                }
            }

            // ── Full-Screen Live Companion Voice Call ────────────────────────
            if (screen == RootScreen.LIVE_CALL) {
                LiveCompanionScreen(
                    temperamentName = temperamentLabel(activeTemp),
                    accent = accent,
                    isSpeaking = audioState.isPlaying,
                    isStreaming = isStreaming,
                    lastUserCaption = lastUserCaption,
                    lastModelCaption = lastModelCaption,
                    onTapSpeak = { launchVoiceInput() },
                    onInterrupt = {
                        vm.voiceController.stop()
                        vm.stopStreaming()
                    },
                    onEndCall = {
                        vm.voiceController.stop()
                        screen = RootScreen.CHAT
                    },
                )
            }
        }

        // Bottom Sheets
        if (showMediaPicker) {
            InAppMediaPickerSheet(
                onDismiss = { showMediaPicker = false },
                onAttach = { vm.attachMedia(it) },
            )
        }
        if (showContextXRay) {
            ContextXRaySheet(
                manifestJson = contextXRayJson ?: latestManifest,
                onDismiss = { showContextXRay = false },
            )
        }
        artifactTarget?.let { (lang, code) ->
            ArtifactCanvasSheet(
                language = lang,
                code = code,
                onSaveToVault = { l, c -> vm.saveArtifactToVault(l, c) },
                onDismiss = { artifactTarget = null },
            )
        }
        if (showModelSheet || regenTarget != null) {
            val directGeminiGroup = models.filter { it.provider == "google" }
            val chatGptGroup = models.filter { it.provider == "openai-sub" }
            val extraGroup = models.filter { it.provider !in setOf("google", "google-sub", "openai-sub") && it.available }
            val geminiApiActive = authStatus?.googleApi?.authenticated == true || prefs.localGeminiKey.isNotBlank()
            val chatGptSignedIn = authStatus?.openaiSub?.authenticated == true

            ModalBottomSheet(
                onDismissRequest = { showModelSheet = false; regenTarget = null },
                containerColor = palette.surfaceCard,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(500.dp)
                        .padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                if (regenTarget != null) "Retry with model" else "Model & Reasoning",
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 19.sp, fontWeight = FontWeight.Medium),
                                color = palette.textPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                "Usage limits →",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = palette.brandBlue,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.brandBlue.copy(alpha = 0.16f))
                                    .clickable {
                                        showModelSheet = false
                                        regenTarget = null
                                        settingsInitialRoute = "usage"
                                        vm.refreshUsageLimits(force = true)
                                        screen = RootScreen.SETTINGS
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                    // Reasoning Effort Selector
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(palette.surfaceBubble)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                "Reasoning Effort",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(
                                    "none" to "Fast",
                                    "low" to "Low",
                                    "medium" to "Med",
                                    "high" to "High",
                                    "xhigh" to "Max",
                                ).forEach { (id, label) ->
                                    val sel = prefs.reasoningEffort.equals(id, ignoreCase = true)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (sel) palette.brandBlue else palette.surfaceCard)
                                            .clickable {
                                                Haptics.segment(view)
                                                vm.updateReasoningEffort(id)
                                            }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            label,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal),
                                            color = if (sel) Color.White else palette.textSecondary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (directGeminiGroup.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 4.dp, top = 8.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "Gemini Direct API · Standalone",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                                    color = palette.textSecondary,
                                    modifier = Modifier.weight(1f),
                                )
                                if (!geminiApiActive) {
                                    Text(
                                        "Add key",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        color = palette.brandBlue,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(palette.brandBlue.copy(alpha = 0.16f))
                                            .clickable {
                                                showModelSheet = false
                                                regenTarget = null
                                                settingsInitialRoute = "account"
                                                screen = RootScreen.SETTINGS
                                            }
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                        item {
                            ModelGroupCard(
                                models = directGeminiGroup,
                                selectedProvider = prefs.defaultProvider,
                                selectedModel = prefs.defaultModel,
                                onSelect = { m ->
                                    val target = regenTarget
                                    if (target != null) {
                                        vm.regenerateWithModel(target, m.provider, m.model)
                                        regenTarget = null
                                    } else {
                                        vm.selectModelAndPreset(m.provider, m.model, activeTemp, prefs.defaultDensityPreset)
                                        showModelSheet = false
                                    }
                                },
                            )
                        }
                    }
                    if (chatGptGroup.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 4.dp, top = 12.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "ChatGPT · Plus / Pro",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                                    color = palette.textSecondary,
                                    modifier = Modifier.weight(1f),
                                )
                                if (!chatGptSignedIn) {
                                    Text(
                                        "Sign in",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        color = palette.brandBlue,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(palette.brandBlue.copy(alpha = 0.16f))
                                            .clickable {
                                                showModelSheet = false
                                                regenTarget = null
                                                settingsInitialRoute = "account"
                                                screen = RootScreen.SETTINGS
                                            }
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                        item {
                            ModelGroupCard(
                                models = chatGptGroup,
                                selectedProvider = prefs.defaultProvider,
                                selectedModel = prefs.defaultModel,
                                onSelect = { m ->
                                    val target = regenTarget
                                    if (target != null) {
                                        vm.regenerateWithModel(target, m.provider, m.model)
                                        regenTarget = null
                                    } else {
                                        vm.selectModelAndPreset(m.provider, m.model, activeTemp, prefs.defaultDensityPreset)
                                        showModelSheet = false
                                    }
                                },
                            )
                        }
                    }
                    if (extraGroup.isNotEmpty()) {
                        item {
                            Text(
                                "Other API & Local",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                                color = palette.textSecondary,
                                modifier = Modifier.padding(start = 6.dp, top = 12.dp, bottom = 2.dp),
                            )
                        }
                        item {
                            ModelGroupCard(
                                models = extraGroup,
                                selectedProvider = prefs.defaultProvider,
                                selectedModel = prefs.defaultModel,
                                onSelect = { m ->
                                    val target = regenTarget
                                    if (target != null) {
                                        vm.regenerateWithModel(target, m.provider, m.model)
                                        regenTarget = null
                                    } else {
                                        vm.selectModelAndPreset(m.provider, m.model, activeTemp, prefs.defaultDensityPreset)
                                        showModelSheet = false
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AttachmentPreviewTile(filename: String) {
    val palette = LocalGcPalette.current
    val ext = filename.substringAfterLast('.', "FILE").uppercase().take(4)
    val badgeColor = when (ext) {
        "CSV", "XLS", "XLSX" -> Color(0xFF1E8E3E)
        "PDF" -> Color(0xFFD93025)
        "MD", "TXT" -> palette.brandBlue
        else -> Color(0xFF5F6368)
    }
    Column(
        modifier = Modifier
            .size(PdfSpacing.AttachmentCardSize)
            .clip(RoundedCornerShape(PdfSpacing.AttachmentCardRadius))
            .background(palette.surfaceBubble)
            .padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(badgeColor)
                .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
            Text(ext, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = Color.White)
        }
        Text(
            text = filename,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp, lineHeight = 15.sp),
            color = palette.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun BranchSwitcher(
    slot: BranchSlot,
    onSwitch: (String) -> Unit,
) {
    val palette = LocalGcPalette.current
    val view = LocalView.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = {
                Haptics.segment(view)
                val prev = (slot.siblingIndex - 1 + slot.siblingCount) % slot.siblingCount
                onSwitch(slot.siblings[prev])
            },
            modifier = Modifier.size(22.dp),
        ) {
            Icon(Icons.Rounded.ChevronLeft, null, tint = palette.textSecondary, modifier = Modifier.size(16.dp))
        }
        Text("${slot.siblingIndex + 1}/${slot.siblingCount}", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
        IconButton(
            onClick = {
                Haptics.segment(view)
                val next = (slot.siblingIndex + 1) % slot.siblingCount
                onSwitch(slot.siblings[next])
            },
            modifier = Modifier.size(22.dp),
        ) {
            Icon(Icons.Rounded.ChevronRight, null, tint = palette.textSecondary, modifier = Modifier.size(16.dp))
        }
    }
}

private fun parseUserAttachments(raw: String): Pair<String, List<String>> {
    val marker = "\n\n[Attached: "
    val idx = raw.indexOf(marker)
    if (idx < 0 || !raw.endsWith("]")) return raw to emptyList()
    val body = raw.substring(0, idx)
    val names = raw.substring(idx + marker.length, raw.length - 1)
        .split(",")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    return body to names
}

private fun extractSourceChipLabel(manifestJson: String?): String? {
    if (manifestJson.isNullOrBlank()) return null
    return runCatching {
        val obj = Json.parseToJsonElement(manifestJson).jsonObject
        val files = obj["vault_files"]?.jsonArray ?: return null
        if (files.isEmpty()) return null
        val firstPath = files.first().jsonObject["path"]?.jsonPrimitive?.content ?: return null
        val shortName = firstPath.substringAfterLast('/')
        if (files.size > 1) "$shortName +${files.size - 1}" else shortName
    }.getOrNull()
}

private fun shortenModelTitle(label: String): String = when {
    label.contains("XHigh", ignoreCase = true) -> "Neon XHigh"
    label.contains("Neon", ignoreCase = true) -> "Neon High"
    label.contains("Carbon", ignoreCase = true) -> "Gemini 4 Carbon"
    label.contains("Helium", ignoreCase = true) -> "Gemini Helium"
    label.contains("Hydrogen", ignoreCase = true) -> "Gemini 4 Hydrogen"
    label.contains("Astra", ignoreCase = true) -> "GPT-6.3 Astra"
    label.contains("Codex", ignoreCase = true) || label.contains("OpenAI Plus", ignoreCase = true) -> "Codex Pro"
    label.contains("Sonnet 5.5", ignoreCase = true) -> "Claude Sonnet 5.5"
    label.contains("Opus 5.5", ignoreCase = true) -> "Claude Opus 5.5"
    label.contains("Pro", ignoreCase = true) && label.contains("Gemini", ignoreCase = true) -> "Gemini Pro"
    label.contains("Flash", ignoreCase = true) && label.contains("Gemini", ignoreCase = true) -> "Gemini Flash"
    label.contains("Subscription", ignoreCase = true) -> "Gemini"
    else -> label.take(20)
}

private fun modelSubtitle(m: ModelEntryDto): String = when {
    m.model.contains("neon-xhigh", ignoreCase = true) -> "Maximum reasoning depth · ${m.context}"
    m.model == "agy-default" || m.model.contains("neon", ignoreCase = true) -> "Flagship reasoning & everyday intelligence · ${m.context}"
    m.model.contains("carbon", ignoreCase = true) -> "Balanced speed and deep coding · ${m.context}"
    m.model.contains("helium", ignoreCase = true) -> "Fast conversational & drafting · ${m.context}"
    m.model.contains("hydrogen", ignoreCase = true) -> "Ultra-fast responses · ${m.context}"
    m.model.contains("astra", ignoreCase = true) -> "OpenAI flagship reasoning · ${m.context}"
    m.model.contains("codex", ignoreCase = true) -> "Agentic coding & analysis · ${m.context}"
    m.model.contains("claude", ignoreCase = true) -> "Long-form writing & engineering · ${m.context}"
    else -> "${m.context} context"
}

@Composable
private fun ModelGroupCard(
    models: List<ModelEntryDto>,
    selectedProvider: String,
    selectedModel: String,
    onSelect: (ModelEntryDto) -> Unit,
) {
    val palette = LocalGcPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(palette.surfaceBubble),
    ) {
        models.forEachIndexed { idx, m ->
            if (idx > 0) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    thickness = 1.dp,
                    color = palette.hairline,
                )
            }
            val sel = selectedProvider == m.provider && selectedModel == m.model
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp)
                    .clickable { onSelect(m) }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        m.label,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 17.sp,
                            fontWeight = if (sel) FontWeight.Medium else FontWeight.Normal,
                        ),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        modelSubtitle(m),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (sel) {
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Rounded.CheckCircle, null, tint = palette.brandBlue, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun AudioScrubberCard(
    state: AudioPlayerState,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onCycleSpeed: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGcPalette.current
    val dur = state.durationMs.coerceAtLeast(1L)
    var draggingValue by remember { mutableStateOf<Float?>(null) }
    val sliderFraction = draggingValue ?: (state.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
    val displayPosMs = if (draggingValue != null) (draggingValue!! * dur).toLong() else state.positionMs

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(palette.surfaceCard)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.GraphicEq, null, tint = palette.voiceCircleIcon, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = state.clipTitle.ifBlank { "Studio Neural Audio" },
                style = MaterialTheme.typography.labelMedium,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = formatSpeedLabel(state.speed),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = palette.voiceCircleIcon,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.voiceCircleBg)
                    .clickable { onCycleSpeed() }
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
            Spacer(Modifier.width(4.dp))
            IconButton(onClick = onClose, modifier = Modifier.size(26.dp)) {
                Icon(Icons.Rounded.Close, "Close audio player", tint = palette.textSecondary, modifier = Modifier.size(16.dp))
            }
        }

        Slider(
            value = sliderFraction,
            onValueChange = { draggingValue = it },
            onValueChangeFinished = {
                val target = draggingValue
                draggingValue = null
                if (target != null && state.durationMs > 0L) {
                    onSeekTo((target * state.durationMs).toLong())
                }
            },
            colors = SliderDefaults.colors(
                thumbColor = palette.brandBlue,
                activeTrackColor = palette.brandBlue,
                inactiveTrackColor = palette.hairline,
            ),
            modifier = Modifier.fillMaxWidth().height(24.dp),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = formatMs(displayPosMs),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                modifier = Modifier.width(42.dp),
            )
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { onSeekBy(-10_000L) }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.Replay10, "Back 10 seconds", tint = palette.textPrimary, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(palette.brandBlue)
                    .clickable { onTogglePlayPause() },
                contentAlignment = Alignment.Center,
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Icon(
                        if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (state.isPlaying) "Pause" else "Resume",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            IconButton(onClick = { onSeekBy(10_000L) }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.Forward10, "Forward 10 seconds", tint = palette.textPrimary, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = if (state.durationMs > 0L) formatMs(state.durationMs) else "--:--",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                modifier = Modifier.width(42.dp),
            )
        }
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "$min:${sec.toString().padStart(2, '0')}"
}

@Composable
private fun ModelThinkingCard(
    thoughtText: String,
    isStreaming: Boolean,
) {
    val palette = LocalGcPalette.current
    var expanded by remember(isStreaming) { mutableStateOf(isStreaming) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(palette.surfaceBubble)
            .clickable(enabled = thoughtText.isNotBlank()) { expanded = !expanded }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isStreaming) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    color = palette.brandBlue,
                    strokeWidth = 2.dp,
                )
            } else {
                Icon(
                    Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = palette.voiceCircleIcon,
                    modifier = Modifier.size(15.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (isStreaming) "Thinking…" else "Show thinking",
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                color = if (isStreaming) palette.textPrimary else palette.voiceCircleIcon,
                modifier = Modifier.weight(1f),
            )
            if (thoughtText.isNotBlank()) {
                Icon(
                    if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (expanded) "Collapse thinking" else "Expand thinking",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (expanded && thoughtText.isNotBlank()) {
            Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(1.dp))
                        .background(palette.brandBlue.copy(alpha = 0.65f)),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = thoughtText.trim(),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                    ),
                    color = palette.textMuted,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private fun formatSpeedLabel(speed: Float): String = when {
    speed >= 1.9f -> "2.0x"
    speed >= 1.4f -> "1.5x"
    speed >= 1.15f -> "1.25x"
    speed <= 0.85f -> "0.75x"
    else -> "1.0x"
}

private fun nextPlaybackSpeed(current: Float): Float = when {
    current < 1.1f -> 1.25f
    current < 1.4f -> 1.5f
    current < 1.8f -> 2.0f
    else -> 1.0f
}

private fun extractBlockPlainText(block: MarkdownBlock): String = when (block) {
    is MarkdownBlock.Heading -> block.text
    is MarkdownBlock.Paragraph -> block.text
    is MarkdownBlock.BulletList -> block.items.joinToString(". ")
    is MarkdownBlock.Quote -> block.text
    is MarkdownBlock.CodeBlock -> "${block.language} code snippet."
    is MarkdownBlock.MathBlock -> block.expression
    is MarkdownBlock.TableBlock -> block.rows.joinToString(". ") { it.joinToString(", ") }
}

private fun temperamentLabel(id: String): String = when (id) {
    "rain_cedar" -> "Rain & Cedar"
    "flint_iron" -> "Flint & Iron"
    "spark" -> "Mercurial Spark"
    else -> "Kindred"
}
