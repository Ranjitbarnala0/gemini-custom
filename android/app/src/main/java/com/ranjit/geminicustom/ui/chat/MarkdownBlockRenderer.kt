package com.ranjit.geminicustom.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ranjit.geminicustom.domain.markdown.MarkdownBlock
import com.ranjit.geminicustom.ui.theme.Haptics
import com.ranjit.geminicustom.ui.theme.LocalGcPalette

@Composable
fun MarkdownBlockView(
    block: MarkdownBlock,
    searchQuery: String,
    accent: Color,
    onOpenArtifact: (language: String, code: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGcPalette.current
    val clipboard = LocalClipboardManager.current
    val view = LocalView.current

    when (block) {
        is MarkdownBlock.Heading -> {
            val size = when (block.level) {
                1 -> 22.sp
                2 -> 19.sp
                3 -> 17.5.sp
                else -> 17.sp
            }
            val annotated = remember(block.text, searchQuery, palette.searchHighlight) {
                buildInlineAnnotated(block.text, searchQuery, palette.brandBlue, palette.surfaceCard, palette.searchHighlight)
            }
            SelectionContainer {
                Text(
                    text = annotated,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = size,
                        lineHeight = size * 1.35f,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = palette.textPrimary,
                    modifier = modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp, bottom = 6.dp),
                )
            }
        }

        is MarkdownBlock.Paragraph -> {
            val annotated = remember(block.text, searchQuery, palette.searchHighlight) {
                buildInlineAnnotated(block.text, searchQuery, palette.accentGemini, palette.surfaceCard, palette.searchHighlight)
            }
            SelectionContainer {
                Text(
                    text = annotated,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 17.sp,
                        lineHeight = 26.sp,
                    ),
                    color = palette.textPrimary,
                    modifier = modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp),
                )
            }
        }

        is MarkdownBlock.BulletList -> {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                block.items.forEach { item ->
                    val annotated = remember(item, searchQuery, palette.searchHighlight) {
                        buildInlineAnnotated(item, searchQuery, palette.accentGemini, palette.surfaceCard, palette.searchHighlight)
                    }
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "•",
                            color = palette.textSecondary,
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 26.sp),
                            modifier = Modifier.padding(start = 4.dp, end = 12.dp),
                        )
                        SelectionContainer {
                            Text(
                                text = annotated,
                                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 26.sp),
                                color = palette.textPrimary,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        is MarkdownBlock.Quote -> {
            val annotated = remember(block.text, searchQuery, palette.searchHighlight) {
                buildInlineAnnotated(block.text, searchQuery, palette.accentGemini, palette.surfaceCard, palette.searchHighlight)
            }
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.surfaceBubble)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(22.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(palette.textSecondary),
                )
                Spacer(Modifier.width(12.dp))
                SelectionContainer {
                    Text(
                        text = annotated,
                        style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic, lineHeight = 23.sp),
                        color = palette.textMuted,
                    )
                }
            }
        }

        is MarkdownBlock.CodeBlock -> {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.surfaceBubble),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.surfaceCard)
                        .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Code, null, tint = palette.textSecondary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = block.language.uppercase() + if (!block.isClosed) " · STREAMING" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = {
                            Haptics.confirm(view)
                            onOpenArtifact(block.language, block.code)
                        },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(Icons.Rounded.OpenInFull, "Open in Canvas", tint = palette.textSecondary, modifier = Modifier.size(16.dp))
                    }
                    IconButton(
                        onClick = {
                            Haptics.confirm(view)
                            clipboard.setText(AnnotatedString(block.code))
                        },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(Icons.Rounded.ContentCopy, "Copy code", tint = palette.textSecondary, modifier = Modifier.size(16.dp))
                    }
                }
                val codeAnnotated = remember(block.code, searchQuery, palette.searchHighlight) {
                    highlightSearchOnly(block.code, searchQuery, palette.searchHighlight)
                }
                SelectionContainer {
                    Text(
                        text = codeAnnotated,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp,
                        ),
                        color = palette.textPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(14.dp),
                    )
                }
            }
        }

        is MarkdownBlock.MathBlock -> {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.surfaceBubble)
                    .horizontalScroll(rememberScrollState())
                    .padding(14.dp),
            ) {
                Text(
                    text = block.expression,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 14.sp,
                        letterSpacing = 0.3.sp,
                    ),
                    color = palette.accentGemini,
                )
            }
        }

        is MarkdownBlock.TableBlock -> {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.surfaceBubble)
                    .horizontalScroll(rememberScrollState()),
            ) {
                block.rows.forEachIndexed { rIdx, row ->
                    Row(
                        modifier = Modifier
                            .background(if (rIdx == 0) palette.surfaceCard else Color.Transparent)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        row.forEach { cell ->
                            Text(
                                text = cell,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (rIdx == 0) FontWeight.Medium else FontWeight.Normal,
                                    fontSize = 14.sp,
                                ),
                                color = if (rIdx == 0) palette.textPrimary else palette.textMuted,
                                modifier = Modifier
                                    .width(132.dp)
                                    .padding(end = 10.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun highlightSearchOnly(text: String, query: String, highlight: Color): AnnotatedString {
    if (query.isBlank()) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        val low = text.lowercase()
        val qLow = query.lowercase()
        var idx = low.indexOf(qLow)
        while (idx >= 0) {
            addStyle(SpanStyle(background = highlight, color = Color.White, fontWeight = FontWeight.Medium), idx, idx + qLow.length)
            idx = low.indexOf(qLow, idx + qLow.length)
        }
    }
}

private fun buildInlineAnnotated(
    raw: String,
    searchQuery: String,
    accent: Color,
    codeBg: Color,
    highlight: Color,
): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < raw.length) {
        when {
            raw.startsWith("**", i) -> {
                val end = raw.indexOf("**", i + 2)
                if (end > i + 2) {
                    val startOut = length
                    append(raw.substring(i + 2, end))
                    addStyle(SpanStyle(fontWeight = FontWeight.SemiBold), startOut, length)
                    i = end + 2
                } else {
                    append(raw[i]); i++
                }
            }
            raw[i] == '`' -> {
                val end = raw.indexOf('`', i + 1)
                if (end > i + 1) {
                    val startOut = length
                    append(" ${raw.substring(i + 1, end)} ")
                    addStyle(
                        SpanStyle(fontFamily = FontFamily.Monospace, fontSize = 14.sp, background = codeBg, color = accent),
                        startOut,
                        length,
                    )
                    i = end + 1
                } else {
                    append(raw[i]); i++
                }
            }
            raw[i] == '*' -> {
                val end = raw.indexOf('*', i + 1)
                if (end > i + 1 && raw[i + 1] != ' ') {
                    val startOut = length
                    append(raw.substring(i + 1, end))
                    addStyle(SpanStyle(fontStyle = FontStyle.Italic), startOut, length)
                    i = end + 1
                } else {
                    append(raw[i]); i++
                }
            }
            else -> {
                append(raw[i]); i++
            }
        }
    }

    if (searchQuery.isNotBlank()) {
        val built = toString().lowercase()
        val qLow = searchQuery.lowercase()
        var idx = built.indexOf(qLow)
        while (idx >= 0) {
            addStyle(SpanStyle(background = highlight, color = Color.White, fontWeight = FontWeight.Medium), idx, idx + qLow.length)
            idx = built.indexOf(qLow, idx + qLow.length)
        }
    }
}
