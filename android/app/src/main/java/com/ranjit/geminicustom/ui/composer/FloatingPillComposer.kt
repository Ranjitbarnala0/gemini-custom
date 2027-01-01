package com.ranjit.geminicustom.ui.composer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalView
import com.ranjit.geminicustom.ui.theme.Haptics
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
import androidx.compose.ui.unit.sp
import com.ranjit.geminicustom.ui.theme.LocalGcPalette
import com.ranjit.geminicustom.ui.theme.PdfIcons
import com.ranjit.geminicustom.ui.theme.PdfSpacing

/**
 * Pixel-exact Screenshot 1 floating pill input bar:
 * - #1C1C1C background, ZERO borders, ZERO shadows
 * - 56.dp pill height (grows smoothly for multiline text)
 * - `+`, "Ask Gemini", mic icon, 40.dp deep-navy #1D2667 speaking-head voice circle
 *   morphing into #3185FF upward send circle when typing or red stop square when streaming.
 */
@Composable
fun FloatingPillComposer(
    draftText: String,
    attachedLabels: List<String>,
    isStreaming: Boolean,
    reasoningEffort: String = "high",
    onReasoningEffortChange: (String) -> Unit = {},
    onDraftChange: (String) -> Unit,
    onOpenMediaPicker: () -> Unit,
    onRemoveAttachment: (Int) -> Unit,
    onDictateMic: () -> Unit,
    onOpenLiveCall: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGcPalette.current
    val view = LocalView.current
    var showEffortBar by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PdfSpacing.ScreenHorizontal, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Compact Reasoning Effort selector strip above composer pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (!showEffortBar) {
                val effortLabel = when (reasoningEffort.lowercase()) {
                    "none" -> "Fast"
                    "low" -> "Low thinking"
                    "medium" -> "Medium thinking"
                    "xhigh" -> "Max thinking"
                    else -> "High thinking"
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.surfaceCard)
                        .clickable {
                            Haptics.segment(view)
                            showEffortBar = true
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        if (reasoningEffort == "none") Icons.Rounded.Bolt else Icons.Rounded.AutoAwesome,
                        contentDescription = "Reasoning effort",
                        tint = palette.brandBlue,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        effortLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = palette.textPrimary,
                    )
                }
            } else {
                listOf(
                    "none" to "Fast",
                    "low" to "Low",
                    "medium" to "Medium",
                    "high" to "High",
                    "xhigh" to "Max",
                ).forEach { (id, label) ->
                    val sel = reasoningEffort.equals(id, ignoreCase = true)
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (sel) FontWeight.Medium else FontWeight.Normal),
                        color = if (sel) Color.White else palette.textSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (sel) palette.brandBlue else palette.surfaceCard)
                            .clickable {
                                Haptics.segment(view)
                                onReasoningEffortChange(id)
                                showEffortBar = false
                            }
                            .padding(horizontal = 11.dp, vertical = 5.dp),
                    )
                }
            }
        }

        if (attachedLabels.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                attachedLabels.forEachIndexed { idx, name ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.surfaceBubble)
                            .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            name.take(24),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textPrimary,
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Remove attachment",
                            tint = palette.textSecondary,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { onRemoveAttachment(idx) }
                                .padding(2.dp),
                        )
                    }
                }
            }
        }

        // Exact 56.dp #1C1C1C borderless floating pill (pixel-aligned single-line vs multiline)
        val isMultiline = draftText.contains('\n') || draftText.length > 38
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = PdfSpacing.InputBarHeight)
                .clip(RoundedCornerShape(28.dp))
                .background(palette.surfaceCard)
                .padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = if (isMultiline) Alignment.Bottom else Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onOpenMediaPicker,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    Icons.Rounded.Add,
                    contentDescription = "Add attachment",
                    tint = palette.textPrimary,
                    modifier = Modifier.size(24.dp),
                )
            }

            BasicTextField(
                value = draftText,
                onValueChange = onDraftChange,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = palette.textPrimary,
                    fontSize = 17.sp,
                    lineHeight = 22.sp,
                ),
                cursorBrush = SolidColor(palette.brandBlue),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 24.dp, max = 140.dp)
                    .padding(horizontal = 6.dp, vertical = if (isMultiline) 9.dp else 0.dp),
                decorationBox = { inner ->
                    if (draftText.isEmpty()) {
                        Text(
                            "Ask Gemini",
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
                            color = palette.textSecondary,
                        )
                    }
                    inner()
                },
            )

            IconButton(
                onClick = onDictateMic,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    Icons.Rounded.Mic,
                    contentDescription = "Voice dictation",
                    tint = palette.textPrimary,
                    modifier = Modifier.size(22.dp),
                )
            }

            Spacer(Modifier.width(4.dp))

            when {
                isStreaming -> {
                    Box(
                        modifier = Modifier
                            .size(PdfSpacing.VoiceCircleSize)
                            .clip(CircleShape)
                            .background(palette.accentDanger)
                            .clickable { onStop() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.Stop,
                            contentDescription = "Stop generating",
                            tint = Color.Black,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                draftText.isNotBlank() || attachedLabels.isNotEmpty() -> {
                    Box(
                        modifier = Modifier
                            .size(PdfSpacing.VoiceCircleSize)
                            .clip(CircleShape)
                            .background(palette.brandBlue)
                            .clickable { onSend() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.ArrowUpward,
                            contentDescription = "Send",
                            tint = Color.White,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
                else -> {
                    Box(
                        modifier = Modifier
                            .size(PdfSpacing.VoiceCircleSize)
                            .clip(CircleShape)
                            .background(palette.voiceCircleBg)
                            .clickable { onOpenLiveCall() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            PdfIcons.SpeakingHeadWave,
                            contentDescription = "Live voice companion",
                            tint = palette.voiceCircleIcon,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}
