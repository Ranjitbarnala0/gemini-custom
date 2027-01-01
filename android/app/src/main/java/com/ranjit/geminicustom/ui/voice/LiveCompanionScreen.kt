package com.ranjit.geminicustom.ui.voice

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ranjit.geminicustom.ui.theme.LocalGcPalette

@Composable
fun LiveCompanionScreen(
    temperamentName: String,
    accent: Color,
    isSpeaking: Boolean,
    isStreaming: Boolean,
    lastUserCaption: String,
    lastModelCaption: String,
    onTapSpeak: () -> Unit,
    onInterrupt: () -> Unit,
    onEndCall: () -> Unit,
) {
    val palette = LocalGcPalette.current
    val pulse = rememberInfiniteTransition(label = "orb")
    val radiusScale by pulse.animateFloat(
        initialValue = if (isSpeaking || isStreaming) 0.92f else 0.96f,
        targetValue = if (isSpeaking || isStreaming) 1.16f else 1.04f,
        animationSpec = infiniteRepeatable(tween(if (isSpeaking) 680 else 1800, easing = LinearEasing), RepeatMode.Reverse),
        label = "scale",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bgCanvas)
            .padding(horizontal = 24.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(temperamentName, style = MaterialTheme.typography.headlineSmall, color = palette.textPrimary)
            Text(
                when {
                    isStreaming -> "Thinking…"
                    isSpeaking -> "Speaking…"
                    else -> "Tap mic to speak · Full Memory Active"
                },
                style = MaterialTheme.typography.labelMedium,
                color = accent,
            )
        }

        // Organic ambient shader orb
        Box(modifier = Modifier.size(240.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(240.dp)) {
                val baseR = size.minDimension * 0.34f * radiusScale
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.75f), accent.copy(alpha = 0.18f), Color.Transparent),
                        radius = baseR * 1.65f,
                    ),
                    radius = baseR * 1.65f,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.85f), accent, accent.copy(alpha = 0.4f)),
                        radius = baseR,
                    ),
                    radius = baseR,
                )
            }
        }

        // 3-row rolling captions
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(palette.surfaceBase)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (lastUserCaption.isNotBlank()) {
                Text(
                    "You: $lastUserCaption",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    maxLines = 2,
                )
            }
            Text(
                lastModelCaption.ifBlank { "I'm here. Whenever you're ready, start talking." },
                style = MaterialTheme.typography.bodyLarge,
                color = palette.textPrimary,
                textAlign = TextAlign.Start,
                maxLines = 4,
            )
        }

        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
            if (isSpeaking || isStreaming) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(palette.surfaceElevated)
                        .clickable { onInterrupt() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Stop, "Interrupt", tint = palette.textPrimary, modifier = Modifier.size(28.dp))
                }
            }
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(palette.brandBlue)
                    .clickable { onTapSpeak() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Mic, "Speak", tint = Color.White, modifier = Modifier.size(32.dp))
            }
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(palette.accentDanger)
                    .clickable { onEndCall() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.CallEnd, "End Call", tint = Color.Black, modifier = Modifier.size(28.dp))
            }
        }
    }
}
