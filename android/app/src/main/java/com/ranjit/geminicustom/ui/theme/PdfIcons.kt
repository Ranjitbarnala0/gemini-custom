package com.ranjit.geminicustom.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Pixel-exact thin-stroke (1.6f, rounded caps/joins) vector icons matching the 4-page Design PDF.
 */
object PdfIcons {

    private fun thinIcon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector {
        return ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply(block).build()
    }

    private val strokeBrush = SolidColor(Color.Black)

    /** Two-line "=" minimal menu icon (Screenshot 1 top-left) */
    val TwoLineMenu: ImageVector by lazy {
        thinIcon("TwoLineMenu") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(4f, 9f); lineTo(20f, 9f)
                moveTo(4f, 15f); lineTo(16f, 15f)
            }
        }
    }

    /** Circle-compose / new chat icon (Screenshot 1 top-right) */
    val ComposeCircle: ImageVector by lazy {
        thinIcon("ComposeCircle") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Rounded open square / circle-ish frame
                moveTo(12f, 4f)
                curveTo(6.8f, 4f, 4f, 6.8f, 4f, 12f)
                curveTo(4f, 17.2f, 6.8f, 20f, 12f, 20f)
                curveTo(17.2f, 20f, 20f, 17.2f, 20f, 12f)
                // Diagonal compose pencil
                moveTo(11f, 13f)
                lineTo(19.2f, 4.8f)
                lineTo(20.6f, 6.2f)
                lineTo(12.4f, 14.4f)
                lineTo(10.2f, 15f)
                close()
            }
        }
    }

    /** Speaking-head voice wave icon inside deep navy circle #1D2667 (Screenshot 1 bottom-right) */
    val SpeakingHeadWave: ImageVector by lazy {
        thinIcon("SpeakingHeadWave") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Stylized head profile
                moveTo(6.5f, 18.5f)
                lineTo(6.5f, 15.2f)
                curveTo(5.1f, 13.8f, 4.5f, 12f, 4.5f, 10.2f)
                curveTo(4.5f, 6.7f, 7.2f, 4.5f, 10.3f, 4.5f)
                curveTo(13.2f, 4.5f, 15.1f, 6.5f, 15.3f, 9.2f)
                lineTo(16.6f, 11.4f)
                lineTo(15.2f, 12.2f)
                lineTo(15.2f, 14.4f)
                curveTo(15.2f, 15.6f, 14.3f, 16.4f, 13f, 16.4f)
                lineTo(11.6f, 16.4f)
                lineTo(11.6f, 18.5f)
                // Voice waves radiating from mouth
                moveTo(18.2f, 9.2f)
                curveTo(19.1f, 10.3f, 19.1f, 12.1f, 18.2f, 13.2f)
                moveTo(20.4f, 7.4f)
                curveTo(22.1f, 9.5f, 22.1f, 12.9f, 20.4f, 15f)
            }
        }
    }

    /** Notebook outline icon (Screenshot 2 Mnemosyne Vault notebooks) */
    val NotebookOutline: ImageVector by lazy {
        thinIcon("NotebookOutline") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6.5f, 3.8f)
                lineTo(18f, 3.8f)
                curveTo(19.1f, 3.8f, 20f, 4.7f, 20f, 5.8f)
                lineTo(20f, 18.2f)
                curveTo(20f, 19.3f, 19.1f, 20.2f, 18f, 20.2f)
                lineTo(6.5f, 20.2f)
                curveTo(5.7f, 20.2f, 5f, 19.5f, 5f, 18.7f)
                lineTo(5f, 5.3f)
                curveTo(5f, 4.5f, 5.7f, 3.8f, 6.5f, 3.8f)
                close()
                // Spine & page lines
                moveTo(8.5f, 3.8f); lineTo(8.5f, 20.2f)
                moveTo(11.5f, 8.6f); lineTo(16.8f, 8.6f)
                moveTo(11.5f, 12f); lineTo(16.8f, 12f)
                moveTo(11.5f, 15.4f); lineTo(15f, 15.4f)
            }
        }
    }

    /** Funnel filter icon (Screenshot 2 "All" header right) */
    val FunnelFilter: ImageVector by lazy {
        thinIcon("FunnelFilter") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 6f)
                lineTo(20f, 6f)
                lineTo(14f, 13f)
                lineTo(14f, 19f)
                lineTo(10f, 17f)
                lineTo(10f, 13f)
                close()
            }
        }
    }

    /** Avatar sparkle icon (Screenshot 3 Preferences -> Avatar) */
    val AvatarSparkle: ImageVector by lazy {
        thinIcon("AvatarSparkle") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Circle frame
                moveTo(12f, 20.5f)
                curveTo(7.3f, 20.5f, 3.5f, 16.7f, 3.5f, 12f)
                curveTo(3.5f, 7.3f, 7.3f, 3.5f, 12f, 3.5f)
                curveTo(13.2f, 3.5f, 14.3f, 3.7f, 15.3f, 4.2f)
                moveTo(20.1f, 9.8f)
                curveTo(20.4f, 10.5f, 20.5f, 11.2f, 20.5f, 12f)
                curveTo(20.5f, 16.7f, 16.7f, 20.5f, 12f, 20.5f)
                // Friendly face inside
                moveTo(9f, 11f); lineTo(9f, 11.2f)
                moveTo(14.5f, 11f); lineTo(14.5f, 11.2f)
                moveTo(8.8f, 14.8f)
                curveTo(10f, 16.2f, 13.5f, 16.2f, 14.8f, 14.8f)
                // Top-right 4-point sparkle
                moveTo(18.5f, 3f); lineTo(19.2f, 5.1f); lineTo(21.3f, 5.8f); lineTo(19.2f, 6.5f)
                lineTo(18.5f, 8.6f); lineTo(17.8f, 6.5f); lineTo(15.7f, 5.8f); lineTo(17.8f, 5.1f)
                close()
            }
        }
    }

    /** Person sparkle icon (Screenshot 3 Preferences -> Personal context) */
    val PersonSparkle: ImageVector by lazy {
        thinIcon("PersonSparkle") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Head
                moveTo(10f, 12.2f)
                curveTo(8.1f, 12.2f, 6.6f, 10.7f, 6.6f, 8.8f)
                curveTo(6.6f, 6.9f, 8.1f, 5.4f, 10f, 5.4f)
                curveTo(11.9f, 5.4f, 13.4f, 6.9f, 13.4f, 8.8f)
                curveTo(13.4f, 10.7f, 11.9f, 12.2f, 10f, 12.2f)
                // Shoulders
                moveTo(3.8f, 19.6f)
                curveTo(3.8f, 16.4f, 6.6f, 14.6f, 10f, 14.6f)
                curveTo(13.4f, 14.6f, 16.2f, 16.4f, 16.2f, 19.6f)
                // Sparkle star top-right
                moveTo(18.5f, 3.2f); lineTo(19.1f, 5.1f); lineTo(21f, 5.7f); lineTo(19.1f, 6.3f)
                lineTo(18.5f, 8.2f); lineTo(17.9f, 6.3f); lineTo(16f, 5.7f); lineTo(17.9f, 5.1f)
                close()
            }
        }
    }

    /** Device sparkle icon (Screenshot 3 Preferences -> Device controls) */
    val DeviceSparkle: ImageVector by lazy {
        thinIcon("DeviceSparkle") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Phone outline
                moveTo(8f, 3.5f)
                lineTo(14.5f, 3.5f)
                curveTo(15.6f, 3.5f, 16.5f, 4.4f, 16.5f, 5.5f)
                lineTo(16.5f, 18.5f)
                curveTo(16.5f, 19.6f, 15.6f, 20.5f, 14.5f, 20.5f)
                lineTo(8f, 20.5f)
                curveTo(6.9f, 20.5f, 6f, 19.6f, 6f, 18.5f)
                lineTo(6f, 5.5f)
                curveTo(6f, 4.4f, 6.9f, 3.5f, 8f, 3.5f)
                close()
                moveTo(10f, 17.6f); lineTo(12.5f, 17.6f)
                // Sparkle accent
                moveTo(19.2f, 6.2f); lineTo(19.8f, 7.8f); lineTo(21.4f, 8.4f); lineTo(19.8f, 9f)
                lineTo(19.2f, 10.6f); lineTo(18.6f, 9f); lineTo(17f, 8.4f); lineTo(18.6f, 7.8f)
                close()
            }
        }
    }

    /** Upload tray import icon (Screenshot 3 Data & privacy -> Import memory) */
    val UploadTrayImport: ImageVector by lazy {
        thinIcon("UploadTrayImport") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Up arrow
                moveTo(12f, 15.2f); lineTo(12f, 4.5f)
                moveTo(8f, 8.5f); lineTo(12f, 4.5f); lineTo(16f, 8.5f)
                // Bottom tray
                moveTo(4.5f, 14.5f)
                lineTo(4.5f, 18.2f)
                curveTo(4.5f, 19.3f, 5.4f, 20.2f, 6.5f, 20.2f)
                lineTo(17.5f, 20.2f)
                curveTo(18.6f, 20.2f, 19.5f, 19.3f, 19.5f, 18.2f)
                lineTo(19.5f, 14.5f)
            }
        }
    }

    /** Up-down chevron pair icon (inline Theme switcher row) */
    val SortArrows: ImageVector by lazy {
        thinIcon("SortArrows") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(8f, 9.5f); lineTo(12f, 5.5f); lineTo(16f, 9.5f)
                moveTo(8f, 14.5f); lineTo(12f, 18.5f); lineTo(16f, 14.5f)
            }
        }
    }

    /** Thin back arrow */
    val ArrowBackThin: ImageVector by lazy {
        thinIcon("ArrowBackThin") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(19f, 12f); lineTo(5f, 12f)
                moveTo(11f, 6f); lineTo(5f, 12f); lineTo(11f, 18f)
            }
        }
    }

    /** Thin downward jump arrow */
    val ArrowDownThin: ImageVector by lazy {
        thinIcon("ArrowDownThin") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 5f); lineTo(12f, 19f)
                moveTo(6.5f, 13.5f); lineTo(12f, 19f); lineTo(17.5f, 13.5f)
            }
        }
    }

    /** Thin search magnifying glass */
    val SearchThin: ImageVector by lazy {
        thinIcon("SearchThin") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(10.8f, 4.2f)
                curveTo(14.4f, 4.2f, 17.4f, 7.2f, 17.4f, 10.8f)
                curveTo(17.4f, 14.4f, 14.4f, 17.4f, 10.8f, 17.4f)
                curveTo(7.2f, 17.4f, 4.2f, 14.4f, 4.2f, 10.8f)
                curveTo(4.2f, 7.2f, 7.2f, 4.2f, 10.8f, 4.2f)
                close()
                moveTo(15.6f, 15.6f); lineTo(20f, 20f)
            }
        }
    }

    /** Thin close X */
    val CloseThin: ImageVector by lazy {
        thinIcon("CloseThin") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(6f, 6f); lineTo(18f, 18f)
                moveTo(18f, 6f); lineTo(6f, 18f)
            }
        }
    }

    /** Thin gear outline icon (Screenshot 2 bottom-left floating button) */
    val GearOutline: ImageVector by lazy {
        thinIcon("GearOutline") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Inner circle
                moveTo(12f, 9f)
                curveTo(13.7f, 9f, 15f, 10.3f, 15f, 12f)
                curveTo(15f, 13.7f, 13.7f, 15f, 12f, 15f)
                curveTo(10.3f, 15f, 9f, 13.7f, 9f, 12f)
                curveTo(9f, 10.3f, 10.3f, 9f, 12f, 9f)
                close()
                // Clean octagonal gear ring
                moveTo(10.4f, 3.6f); lineTo(13.6f, 3.6f); lineTo(14.3f, 6f); lineTo(16.3f, 7f)
                lineTo(18.6f, 5.9f); lineTo(20.6f, 8.2f); lineTo(19f, 10.2f); lineTo(19f, 13.8f)
                lineTo(20.6f, 15.8f); lineTo(18.6f, 18.1f); lineTo(16.3f, 17f); lineTo(14.3f, 18f)
                lineTo(13.6f, 20.4f); lineTo(10.4f, 20.4f); lineTo(9.7f, 18f); lineTo(7.7f, 17f)
                lineTo(5.4f, 18.1f); lineTo(3.4f, 15.8f); lineTo(5f, 13.8f); lineTo(5f, 10.2f)
                lineTo(3.4f, 8.2f); lineTo(5.4f, 5.9f); lineTo(7.7f, 7f); lineTo(9.7f, 6f)
                close()
            }
        }
    }

    /** Thin bell outline (Notifications) */
    val BellOutline: ImageVector by lazy {
        thinIcon("BellOutline") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3.5f)
                curveTo(8.5f, 3.5f, 6.2f, 6.1f, 6.2f, 9.5f)
                lineTo(6.2f, 14.2f)
                lineTo(4.2f, 16.8f)
                lineTo(19.8f, 16.8f)
                lineTo(17.8f, 14.2f)
                lineTo(17.8f, 9.5f)
                curveTo(17.8f, 6.1f, 15.5f, 3.5f, 12f, 3.5f)
                close()
                moveTo(10f, 19.2f)
                curveTo(10.6f, 20.2f, 13.4f, 20.2f, 14f, 19.2f)
            }
        }
    }

    /** Thin gauge / usage limits icon */
    val UsageGauge: ImageVector by lazy {
        thinIcon("UsageGauge") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4.5f, 16.5f)
                curveTo(4.5f, 11.4f, 7.8f, 7f, 12f, 7f)
                curveTo(16.2f, 7f, 19.5f, 11.4f, 19.5f, 16.5f)
                moveTo(12f, 15.5f); lineTo(15.6f, 11.2f)
                moveTo(7.5f, 18.2f); lineTo(16.5f, 18.2f)
            }
        }
    }

    /** Thin voice waveform icon */
    val VoiceWaveThin: ImageVector by lazy {
        thinIcon("VoiceWaveThin") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(4.5f, 10f); lineTo(4.5f, 14f)
                moveTo(8.2f, 6.5f); lineTo(8.2f, 17.5f)
                moveTo(12f, 4f); lineTo(12f, 20f)
                moveTo(15.8f, 7.5f); lineTo(15.8f, 16.5f)
                moveTo(19.5f, 10f); lineTo(19.5f, 14f)
            }
        }
    }

    /** Thin media gallery icon */
    val MediaOutline: ImageVector by lazy {
        thinIcon("MediaOutline") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(5f, 5f); lineTo(19f, 5f)
                curveTo(20.1f, 5f, 21f, 5.9f, 21f, 7f)
                lineTo(21f, 17f)
                curveTo(21f, 18.1f, 20.1f, 19f, 19f, 19f)
                lineTo(5f, 19f)
                curveTo(3.9f, 19f, 3f, 18.1f, 3f, 17f)
                lineTo(3f, 7f)
                curveTo(3f, 5.9f, 3.9f, 5f, 5f, 5f)
                close()
                moveTo(3f, 15.8f); lineTo(8.5f, 11f); lineTo(13.2f, 15.2f)
                lineTo(16.2f, 12.6f); lineTo(21f, 16.5f)
            }
        }
    }

    /** Thin contact info icon */
    val ContactInfo: ImageVector by lazy {
        thinIcon("ContactInfo") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 6f); lineTo(20f, 6f)
                curveTo(20.8f, 6f, 21.5f, 6.7f, 21.5f, 7.5f)
                lineTo(21.5f, 16.5f)
                curveTo(21.5f, 17.3f, 20.8f, 18f, 20f, 18f)
                lineTo(4f, 18f)
                curveTo(3.2f, 18f, 2.5f, 17.3f, 2.5f, 16.5f)
                lineTo(2.5f, 7.5f)
                curveTo(2.5f, 6.7f, 3.2f, 6f, 4f, 6f)
                close()
                moveTo(8.5f, 11.4f)
                curveTo(9.4f, 11.4f, 10.1f, 10.7f, 10.1f, 9.8f)
                curveTo(10.1f, 8.9f, 9.4f, 8.2f, 8.5f, 8.2f)
                curveTo(7.6f, 8.2f, 6.9f, 8.9f, 6.9f, 9.8f)
                curveTo(6.9f, 10.7f, 7.6f, 11.4f, 8.5f, 11.4f)
                moveTo(5.6f, 15.2f); curveTo(6.4f, 13.6f, 10.6f, 13.6f, 11.4f, 15.2f)
                moveTo(13.8f, 10.2f); lineTo(18.4f, 10.2f)
                moveTo(13.8f, 13.6f); lineTo(17.2f, 13.6f)
            }
        }
    }

    /** Thin theme / sun-moon half-circle icon */
    val ThemeMode: ImageVector by lazy {
        thinIcon("ThemeMode") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3.5f)
                curveTo(16.7f, 3.5f, 20.5f, 7.3f, 20.5f, 12f)
                curveTo(20.5f, 16.7f, 16.7f, 20.5f, 12f, 20.5f)
                curveTo(7.3f, 20.5f, 3.5f, 16.7f, 3.5f, 12f)
                curveTo(3.5f, 7.3f, 7.3f, 3.5f, 12f, 3.5f)
                close()
                moveTo(12f, 3.5f); lineTo(12f, 20.5f)
                moveTo(12f, 7.5f); lineTo(16.8f, 7.5f)
                moveTo(12f, 12f); lineTo(19.5f, 12f)
                moveTo(12f, 16.5f); lineTo(16.8f, 16.5f)
            }
        }
    }

    /** Clean Gemini 4-point sparkle */
    val SparkleStar: ImageVector by lazy {
        thinIcon("SparkleStar") {
            path(fill = strokeBrush) {
                moveTo(12f, 2f)
                curveTo(12.6f, 8f, 16f, 11.4f, 22f, 12f)
                curveTo(16f, 12.6f, 12.6f, 16f, 12f, 22f)
                curveTo(11.4f, 16f, 8f, 12.6f, 2f, 12f)
                curveTo(8f, 11.4f, 11.4f, 8f, 12f, 2f)
                close()
            }
        }
    }
}

/**
 * Multi-color rainbow arch "Gemini Notebook" icon matching Screenshot 3 Preferences.
 */
@Composable
fun GeminiNotebookArchIcon(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val strokeOuter = Stroke(width = w * 0.11f, cap = StrokeCap.Round)
        val strokeInner = Stroke(width = w * 0.09f, cap = StrokeCap.Round)

        val archBrush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF3185FF),
                Color(0xFF5E97F6),
                Color(0xFF8AB4F8),
                Color(0xFF9B72CB),
            ),
            start = Offset(0f, h),
            end = Offset(w, 0f),
        )

        // Outer arch
        drawArc(
            brush = archBrush,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.1f, h * 0.22f),
            size = Size(w * 0.8f, h * 0.95f),
            style = strokeOuter,
        )
        // Middle arch
        drawArc(
            brush = archBrush,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.26f, h * 0.42f),
            size = Size(w * 0.48f, h * 0.62f),
            style = strokeInner,
        )
        // Base line
        val p = Path().apply {
            moveTo(w * 0.1f, h * 0.78f)
            lineTo(w * 0.9f, h * 0.78f)
        }
        drawPath(p, color = Color(0xFFE1E1E1).copy(alpha = 0.35f), style = Stroke(width = w * 0.06f, cap = StrokeCap.Round))
    }
}
