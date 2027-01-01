package com.ranjit.geminicustom.ui.drawer

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ranjit.geminicustom.data.local.ConversationEntity
import com.ranjit.geminicustom.data.local.VaultFileEntity
import com.ranjit.geminicustom.ui.theme.LocalGcPalette
import com.ranjit.geminicustom.ui.theme.PdfIcons
import com.ranjit.geminicustom.ui.theme.PdfSpacing

private enum class SidebarFilter(val label: String) {
    ALL("All"),
    PINNED("Pinned"),
}

/**
 * Pixel-exact Screen 2 — Pure Black Full-Screen Sidebar:
 * - #000000 background, zero borders, zero shadows
 * - "Gemini" (20.sp Medium) + 🔍 + ✕ header
 * - Top 3 Mnemosyne Vault notebooks (48.dp rows) + "⋯ All notebooks"
 * - "All" (15.sp #8C8C8C, 24.dp top spacing) + funnel filter icon
 * - 48.dp chat history rows with #141414 full pill highlighting active chat
 * - Bottom black gradient fade
 * - Floating 48.dp #1C1C1C circle gear bottom-left + floating 48.dp #3185FF "Chat" pill FAB bottom-right
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SidebarScreen(
    conversations: List<ConversationEntity>,
    activeConversationId: String?,
    vaultFiles: List<VaultFileEntity>,
    onSelectConversation: (String) -> Unit,
    onDeleteConversation: (String) -> Unit,
    onTogglePinConversation: (ConversationEntity) -> Unit,
    onNewChat: () -> Unit,
    onOpenNotebook: (String) -> Unit,
    onOpenAllNotebooks: () -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
) {
    val palette = LocalGcPalette.current
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(SidebarFilter.ALL) }
    var menuForConvId by remember { mutableStateOf<String?>(null) }

    val topNotebooks = remember(vaultFiles) {
        vaultFiles.take(3)
    }

    val filteredConversations = remember(conversations, searchQuery, filter) {
        conversations.filter { conv ->
            val passFilter = when (filter) {
                SidebarFilter.ALL -> true
                SidebarFilter.PINNED -> conv.isPinned
            }
            val passQuery = searchQuery.isBlank() || conv.title.contains(searchQuery.trim(), ignoreCase = true)
            passFilter && passQuery
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bgCanvas)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header: "Gemini" (20.sp Medium) + 🔍 + ✕
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showSearch) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(21.dp))
                            .background(palette.surfaceCard)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            PdfIcons.SearchThin,
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                            cursorBrush = SolidColor(palette.brandBlue),
                            modifier = Modifier.weight(1f),
                            decorationBox = { inner ->
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        "Search chats…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textSecondary,
                                    )
                                }
                                inner()
                            },
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    IconButton(onClick = {
                        showSearch = false
                        searchQuery = ""
                    }) {
                        Icon(
                            PdfIcons.CloseThin,
                            contentDescription = "Close search",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                } else {
                    Text(
                        text = "Gemini",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { showSearch = true }) {
                        Icon(
                            PdfIcons.SearchThin,
                            contentDescription = "Search chats",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    IconButton(onClick = onClose) {
                        Icon(
                            PdfIcons.CloseThin,
                            contentDescription = "Close sidebar",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                // Top 3 Mnemosyne Vault notebooks
                if (topNotebooks.isNotEmpty() && searchQuery.isBlank()) {
                    items(topNotebooks, key = { "nb_${it.relPath}" }) { file ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(PdfSpacing.SidebarRowHeight)
                                .clip(RoundedCornerShape(24.dp))
                                .clickable { onOpenNotebook(file.relPath) }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                PdfIcons.NotebookOutline,
                                contentDescription = null,
                                tint = palette.textPrimary,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.width(14.dp))
                            Text(
                                text = file.title.ifBlank { file.relPath.substringAfterLast('/') },
                                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                } else if (searchQuery.isBlank()) {
                    // Clean starter entries when vault mirror hasn't synced yet
                    listOf(
                        "identity/00_CORE_IDENTITY.md" to "Core Identity",
                        "identity/01_COMPANION_BOND.md" to "Companion Bond",
                        "identity/02_HABITS_AND_WORKFLOWS.md" to "Habits & Workflows",
                    ).forEach { (path, title) ->
                        item(key = "starter_$path") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(PdfSpacing.SidebarRowHeight)
                                    .clip(RoundedCornerShape(24.dp))
                                    .clickable { onOpenNotebook(path) }
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    PdfIcons.NotebookOutline,
                                    contentDescription = null,
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(Modifier.width(14.dp))
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                // "⋯ All notebooks"
                if (searchQuery.isBlank()) {
                    item(key = "all_notebooks") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(PdfSpacing.SidebarRowHeight)
                                .clip(RoundedCornerShape(24.dp))
                                .clickable { onOpenAllNotebooks() }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.MoreHoriz,
                                contentDescription = null,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.width(14.dp))
                            Text(
                                text = "All notebooks",
                                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
                                color = palette.textPrimary,
                            )
                        }
                    }
                }

                // Section header: "All" (15.sp #8C8C8C, 24.dp top spacing) + funnel filter icon
                item(key = "section_all") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = PdfSpacing.SectionTopSpacing, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (filter == SidebarFilter.PINNED) "Pinned" else "All",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
                            color = palette.textSecondary,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = {
                                filter = if (filter == SidebarFilter.ALL) SidebarFilter.PINNED else SidebarFilter.ALL
                            },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                PdfIcons.FunnelFilter,
                                contentDescription = "Filter chats",
                                tint = if (filter == SidebarFilter.PINNED) palette.brandBlue else palette.textSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                // Chat history rows (48.dp, #141414 full pill highlight on active chat)
                items(filteredConversations, key = { it.id }) { conv ->
                    val isActive = conv.id == activeConversationId
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(PdfSpacing.SidebarRowHeight)
                                .clip(RoundedCornerShape(24.dp))
                                .background(if (isActive) palette.surfaceBubble else Color.Transparent)
                                .combinedClickable(
                                    onClick = { onSelectConversation(conv.id) },
                                    onLongClick = { menuForConvId = conv.id },
                                )
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = conv.title,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = 17.sp,
                                    fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
                                ),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (conv.isPinned) {
                                Spacer(Modifier.width(8.dp))
                                Icon(
                                    Icons.Rounded.PushPin,
                                    contentDescription = "Pinned",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = menuForConvId == conv.id,
                            onDismissRequest = { menuForConvId = null },
                            containerColor = palette.surfaceCard,
                        ) {
                            DropdownMenuItem(
                                text = { Text(if (conv.isPinned) "Unpin chat" else "Pin chat", color = palette.textPrimary) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.PushPin, null, tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                                },
                                onClick = {
                                    menuForConvId = null
                                    onTogglePinConversation(conv)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Delete chat", color = palette.accentDanger) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.DeleteOutline, null, tint = palette.accentDanger, modifier = Modifier.size(18.dp))
                                },
                                onClick = {
                                    menuForConvId = null
                                    onDeleteConversation(conv.id)
                                },
                            )
                        }
                    }
                }

                if (filteredConversations.isEmpty()) {
                    item(key = "empty_state") {
                        Text(
                            text = if (filter == SidebarFilter.PINNED) "No pinned chats yet." else "No matching chats.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                        )
                    }
                }
            }
        }

        // Smooth bottom black gradient fade
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, palette.bgCanvas.copy(alpha = 0.85f), palette.bgCanvas)
                    )
                ),
        )

        // Floating 48.dp #1C1C1C circle gear button (bottom-left)
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 20.dp, bottom = 20.dp)
                .size(PdfSpacing.FabSize)
                .clip(CircleShape)
                .background(palette.surfaceCard)
                .clickable { onOpenSettings() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                PdfIcons.GearOutline,
                contentDescription = "Settings",
                tint = palette.textPrimary,
                modifier = Modifier.size(22.dp),
            )
        }

        // Floating 48.dp #3185FF "Chat" pill FAB (bottom-right)
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 20.dp)
                .height(PdfSpacing.FabSize)
                .clip(RoundedCornerShape(24.dp))
                .background(palette.brandBlue)
                .clickable { onNewChat() }
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                PdfIcons.ComposeCircle,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(19.dp),
            )
            Text(
                text = "Chat",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = Color.White,
            )
        }
    }
}
