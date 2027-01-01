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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import com.ranjit.geminicustom.data.local.ChatNodeEntity
import com.ranjit.geminicustom.domain.BranchSlot
import com.ranjit.geminicustom.domain.DagNavigator
import com.ranjit.geminicustom.domain.markdown.IncrementalMarkdownParser
import com.ranjit.geminicustom.ui.artifacts.ArtifactCanvasSheet
import com.ranjit.geminicustom.ui.chat.ChatSearchFilter
import com.ranjit.geminicustom.ui.chat.InChatSearchBar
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

@OptIn(ExperimentalMaterial3Api::class, FlowPreview::class)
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

    val themeMode = SurfaceThemeMode.fromId(prefs.themeMode)
    val activeTemp = activeConv?.temperamentId ?: prefs.defaultTemperament

    GeminiCustomTheme(mode = themeMode, temperamentId = activeTemp) {
        val palette = LocalGcPalette.current
        val accent = temperamentAccent(activeTemp, palette)
        val scope = rememberCoroutineScope()
        val view = LocalView.current
        val clipboard = LocalClipboardManager.current

        var screen by remember { mutableStateOf(RootScreen.CHAT) }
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

                // Compact Audio Mini-Player when speaking
                if (audioState.isPlaying) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = PdfSpacing.ScreenHorizontal, vertical = 4.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(palette.surfaceCard)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.GraphicEq, null, tint = palette.voiceCircleIcon, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            audioState.activeTextPreview.ifBlank { "Reading reply…" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { vm.voiceController.stop() }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Stop, "Stop audio", tint = palette.accentDanger, modifier = Modifier.size(18.dp))
                        }
                    }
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
                                            if (node.isGenesis || slot.siblingCount > 1 || node.status == "queued") {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    modifier = Modifier.padding(end = 6.dp),
                                                ) {
                                                    if (node.status == "queued") {
                                                        Text("Queued offline", style = MaterialTheme.typography.labelSmall, color = palette.genesisGold)
                                                    }
                                                    if (node.isGenesis) {
                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                            Icon(Icons.Rounded.Lock, null, tint = palette.textSecondary, modifier = Modifier.size(11.dp))
                                                            Spacer(Modifier.width(3.dp))
                                                            Text("Turn #1", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                                        }
                                                    }
                                                    if (slot.siblingCount > 1) {
                                                        BranchSwitcher(slot) { vm.switchBranch(it) }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    // Full-width editorial assistant reply (Screenshot 1: 24.dp margins, NO bubble)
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
                                    val blocks = IncrementalMarkdownParser.parse(node.id, node.contentMd)
                                    items(
                                        items = blocks,
                                        key = { it.blockKey },
                                        contentType = { it.contentType },
                                    ) { block ->
                                        Box(modifier = Modifier.padding(horizontal = PdfSpacing.ReplyHorizontal)) {
                                            MarkdownBlockView(
                                                block = block,
                                                searchQuery = if (showSearch && !searchSemantic) searchQuery else "",
                                                accent = palette.brandBlue,
                                                onOpenArtifact = { lang, code -> artifactTarget = lang to code },
                                            )
                                        }
                                    }

                                    // Inline #1C1C1C source chip + subtle action strip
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
                                                        vm.voiceController.playMarkdown(
                                                            nodeId = node.id,
                                                            markdown = node.contentMd,
                                                            gatewayUrl = prefs.gatewayUrl,
                                                            bearerToken = prefs.bearerToken,
                                                            temperamentId = activeTemp,
                                                        )
                                                    },
                                                    modifier = Modifier.size(30.dp),
                                                ) {
                                                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, "Read aloud", tint = palette.textSecondary, modifier = Modifier.size(16.dp))
                                                }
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
                                                        tint = if (node.isPinned) palette.genesisGold else palette.textSecondary,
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

                        // Subtle right-edge haptic Turn Minimap Rail for long threads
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

                // Exact 56.dp #1C1C1C borderless floating pill input bar (Screenshot 1)
                FloatingPillComposer(
                    draftText = draftText,
                    attachedLabels = attached.map { it.second },
                    isStreaming = isStreaming,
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
                    onOpenNotebook = {
                        vm.refreshVault()
                        screen = RootScreen.MEMORY_STUDIO
                    },
                    onBack = { screen = RootScreen.CHAT },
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
                        activeEditPath = editingPath,
                        activeEditBody = editingBody,
                        activeDiffText = diffText,
                        onBack = { screen = RootScreen.CHAT },
                        onRefresh = { vm.refreshVault() },
                        onTriggerWeave = { vm.triggerWeave() },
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
            ModalBottomSheet(
                onDismissRequest = { showModelSheet = false; regenTarget = null },
                containerColor = palette.surfaceCard,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        if (regenTarget != null) "Retry with another model" else "Choose model",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                    )
                    LazyColumn(modifier = Modifier.height(280.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(models, key = { "${it.provider}:${it.model}" }) { m ->
                            val sel = prefs.defaultProvider == m.provider && prefs.defaultModel == m.model
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (sel) palette.brandBlue.copy(alpha = 0.18f) else palette.surfaceBubble)
                                    .clickable {
                                        val target = regenTarget
                                        if (target != null) {
                                            vm.regenerateWithModel(target, m.provider, m.model)
                                            regenTarget = null
                                        } else {
                                            vm.selectModelAndPreset(m.provider, m.model, activeTemp, prefs.defaultDensityPreset)
                                            showModelSheet = false
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(m.label, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                                    Text("${m.tier} · ${m.context}", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                }
                                Text(m.provider, style = MaterialTheme.typography.labelSmall, color = palette.brandBlue)
                            }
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
    label.contains("Neon", ignoreCase = true) -> "Neon High"
    label.contains("Carbon", ignoreCase = true) -> "Carbon"
    label.contains("Helium", ignoreCase = true) -> "Helium"
    label.contains("Codex", ignoreCase = true) || label.contains("OpenAI Plus", ignoreCase = true) -> "Codex Pro"
    label.contains("Pro", ignoreCase = true) && label.contains("Gemini", ignoreCase = true) -> "Gemini Pro"
    label.contains("Flash", ignoreCase = true) && label.contains("Gemini", ignoreCase = true) -> "Gemini Flash"
    label.contains("Subscription", ignoreCase = true) -> "Gemini"
    else -> label.take(18)
}

private fun temperamentLabel(id: String): String = when (id) {
    "rain_cedar" -> "Rain & Cedar"
    "flint_iron" -> "Flint & Iron"
    "spark" -> "Mercurial Spark"
    else -> "Kindred"
}
