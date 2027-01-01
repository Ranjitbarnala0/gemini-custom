package com.ranjit.geminicustom.ui.chat

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ranjit.geminicustom.domain.BranchSlot
import com.ranjit.geminicustom.ui.theme.Haptics
import com.ranjit.geminicustom.ui.theme.LocalGcPalette

@Composable
fun TurnMinimapRail(
    slots: List<BranchSlot>,
    activeTurnIndex: Int,
    onScrubToSlot: (BranchSlot) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (slots.size < 4) return
    val palette = LocalGcPalette.current
    val view = LocalView.current
    var isDragging by remember { mutableStateOf(false) }
    var previewIdx by remember { mutableIntStateOf(-1) }

    Box(modifier = modifier.fillMaxHeight(), contentAlignment = Alignment.CenterEnd) {
        if (isDragging && previewIdx in slots.indices) {
            val s = slots[previewIdx]
            Box(
                modifier = Modifier
                    .padding(end = 28.dp)
                    .width(210.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.surfaceCard)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            ) {
                val badge = when {
                    s.node.isGenesis -> "GENESIS · #1"
                    s.node.isPinned -> "PINNED · #${s.node.turnIndex}"
                    else -> "${s.node.role.uppercase()} · #${s.node.turnIndex}"
                }
                Text(
                    text = "$badge\n${s.node.contentMd.replace('\n', ' ').take(64)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Canvas(
            modifier = Modifier
                .width(18.dp)
                .fillMaxHeight()
                .padding(vertical = 32.dp)
                .pointerInput(slots) {
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            val idx = ((offset.y / size.height.coerceAtLeast(1)) * slots.lastIndex)
                                .toInt()
                                .coerceIn(0, slots.lastIndex)
                            previewIdx = idx
                            Haptics.tick(view)
                            onScrubToSlot(slots[idx])
                        },
                        onDragEnd = { isDragging = false; previewIdx = -1 },
                        onDragCancel = { isDragging = false; previewIdx = -1 },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            val idx = ((change.position.y / size.height.coerceAtLeast(1)) * slots.lastIndex)
                                .toInt()
                                .coerceIn(0, slots.lastIndex)
                            if (idx != previewIdx) {
                                previewIdx = idx
                                Haptics.tick(view)
                                onScrubToSlot(slots[idx])
                            }
                        },
                    )
                },
        ) {
            val h = size.height
            val cx = size.width - 5.dp.toPx()
            slots.forEachIndexed { idx, slot ->
                val y = if (slots.size == 1) h / 2f else (idx.toFloat() / slots.lastIndex) * h
                val isCurrent = idx == activeTurnIndex || (isDragging && idx == previewIdx)
                val color = when {
                    slot.node.isGenesis -> palette.genesisGold
                    slot.node.isPinned -> palette.brandBlue
                    slot.siblingCount > 1 -> palette.accentSage
                    slot.node.contentMd.contains("```") -> palette.accentGemini
                    else -> palette.textSecondary.copy(alpha = 0.28f)
                }
                val tickWidth = when {
                    isCurrent -> 9.dp.toPx()
                    slot.node.isGenesis || slot.node.isPinned -> 7.dp.toPx()
                    else -> 4.dp.toPx()
                }
                drawLine(
                    color = if (isCurrent) palette.brandBlue else color,
                    start = Offset(cx - tickWidth, y),
                    end = Offset(cx, y),
                    strokeWidth = if (isCurrent) 2.5.dp.toPx() else 1.5.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}
