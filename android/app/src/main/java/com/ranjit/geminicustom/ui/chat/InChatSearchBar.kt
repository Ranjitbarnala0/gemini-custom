package com.ranjit.geminicustom.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FirstPage
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import com.ranjit.geminicustom.ui.theme.LocalGcPalette

enum class ChatSearchFilter(val label: String) {
    ALL("All"),
    USER("My Prompts"),
    CODE("Code"),
    PINNED("Pinned"),
}

@Composable
fun InChatSearchBar(
    query: String,
    activeFilter: ChatSearchFilter,
    isRegex: Boolean,
    isSemantic: Boolean = false,
    matchCount: Int,
    currentMatchIndex: Int,
    onQueryChange: (String) -> Unit,
    onFilterChange: (ChatSearchFilter) -> Unit,
    onToggleRegex: () -> Unit,
    onToggleSemantic: () -> Unit = {},
    onPrevMatch: () -> Unit,
    onNextMatch: () -> Unit,
    onJumpGenesis: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGcPalette.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.bgCanvas)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(palette.surfaceCard)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Search, null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                    cursorBrush = SolidColor(palette.brandBlue),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        if (query.isEmpty()) {
                            Text("Find in chat (Turn #1…)", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                        }
                        inner()
                    },
                )
                if (query.isNotEmpty()) {
                    Text(
                        text = if (matchCount == 0) "0/0" else "${currentMatchIndex + 1}/$matchCount",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (matchCount == 0) palette.accentDanger else palette.brandBlue,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
            }
            IconButton(onClick = onPrevMatch, enabled = matchCount > 0, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.KeyboardArrowUp, "Previous", tint = if (matchCount > 0) palette.textPrimary else palette.textSecondary)
            }
            IconButton(onClick = onNextMatch, enabled = matchCount > 0, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.KeyboardArrowDown, "Next", tint = if (matchCount > 0) palette.textPrimary else palette.textSecondary)
            }
            IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.Close, "Close", tint = palette.textSecondary)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChatSearchFilter.entries.forEach { f ->
                val selected = activeFilter == f
                Text(
                    text = f.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) Color.White else palette.textSecondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (selected) palette.brandBlue else palette.surfaceCard)
                        .clickable { onFilterChange(f) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
            Text(
                text = "Semantic",
                style = MaterialTheme.typography.labelMedium,
                color = if (isSemantic) Color.White else palette.textSecondary,
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isSemantic) palette.voiceCircleBg else palette.surfaceCard)
                    .clickable { onToggleSemantic() }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
            Text(
                text = ".*",
                style = MaterialTheme.typography.labelSmall,
                color = if (isRegex) Color.White else palette.textSecondary,
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isRegex) palette.brandBlue else palette.surfaceCard)
                    .clickable { onToggleRegex() }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.surfaceCard)
                    .clickable { onJumpGenesis() }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.FirstPage, null, tint = palette.genesisGold, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("Turn #1", style = MaterialTheme.typography.labelMedium, color = palette.genesisGold)
            }
        }
    }
}
