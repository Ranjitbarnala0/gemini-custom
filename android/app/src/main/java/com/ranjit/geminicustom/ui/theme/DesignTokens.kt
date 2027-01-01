package com.ranjit.geminicustom.ui.theme

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ranjit.geminicustom.R

val GoogleSansFlexFamily = FontFamily(
    Font(R.font.google_sans_flex_regular, FontWeight.Normal),
    Font(R.font.google_sans_flex_medium, FontWeight.Medium),
    Font(R.font.google_sans_flex_semibold, FontWeight.SemiBold),
    Font(R.font.google_sans_flex_semibold, FontWeight.Bold),
)

enum class SurfaceThemeMode(val id: String, val label: String) {
    PURE_BLACK("pure_black", "Pure Black"),
    SYSTEM("system", "System"),
    WARM_DIM("warm_dim", "Warm Dim");

    companion object {
        fun fromId(id: String): SurfaceThemeMode = when (id) {
            "pure_black", "obsidian" -> PURE_BLACK
            "warm_dim", "graphite" -> WARM_DIM
            "system", "dynamic" -> SYSTEM
            else -> PURE_BLACK
        }
    }
}

@Immutable
data class GeminiCustomPalette(
    val bgCanvas: Color,
    val surfaceCard: Color,      // #1C1C1C: Grouped cards, floating 56dp input bar, round buttons, source chips
    val surfaceBubble: Color,    // #141414: User message bubbles, attachment cards, selected sidebar pill
    val surfaceCode: Color,      // #111111: Code block surface (flat, borderless)
    val hairline: Color,         // #383838: 1dp inset card dividers
    val textPrimary: Color,      // #E1E1E1
    val textSecondary: Color,    // #8C8C8C
    val textMuted: Color,        // #9B9B9B
    val brandBlue: Color,        // #3185FF ("Chat" pill FAB & send circle)
    val voiceCircleBg: Color,    // #1D2667 (Deep navy voice button)
    val voiceCircleIcon: Color,  // #8AB4F8 (Speaking-person wave icon)
    val accentGemini: Color,     // #8AB4F8
    val accentKindred: Color,    // #3185FF
    val accentSage: Color,       // #81C995
    val accentOpenAi: Color,     // #65C9A8
    val accentDanger: Color,     // #F28B82
    val genesisGold: Color,      // #8AB4F8 (repurposed to soft Gemini blue — zero yellow)
    val searchHighlight: Color,

    // Compatibility aliases so existing sheets keep working seamlessly
    val surfaceBase: Color = surfaceBubble,
    val surfaceElevated: Color = surfaceCard,
)

val PureBlackPalette = GeminiCustomPalette(
    bgCanvas = Color(0xFF000000),
    surfaceCard = Color(0xFF1C1C1C),
    surfaceBubble = Color(0xFF141414),
    surfaceCode = Color(0xFF111111),
    hairline = Color(0xFF383838),
    textPrimary = Color(0xFFE1E1E1),
    textSecondary = Color(0xFF8C8C8C),
    textMuted = Color(0xFF9B9B9B),
    brandBlue = Color(0xFF3185FF),
    voiceCircleBg = Color(0xFF1D2667),
    voiceCircleIcon = Color(0xFF8AB4F8),
    accentGemini = Color(0xFF8AB4F8),
    accentKindred = Color(0xFF3185FF),
    accentSage = Color(0xFF81C995),
    accentOpenAi = Color(0xFF65C9A8),
    accentDanger = Color(0xFFF28B82),
    genesisGold = Color(0xFF8AB4F8),
    searchHighlight = Color(0x663185FF),
)

val WarmDimPalette = GeminiCustomPalette(
    bgCanvas = Color(0xFF0E0D0C),
    surfaceCard = Color(0xFF211F1D),
    surfaceBubble = Color(0xFF181715),
    surfaceCode = Color(0xFF141312),
    hairline = Color(0xFF3B3834),
    textPrimary = Color(0xFFEAE5DE),
    textSecondary = Color(0xFF9C948A),
    textMuted = Color(0xFFA8A095),
    brandBlue = Color(0xFF3B8BFF),
    voiceCircleBg = Color(0xFF222A5E),
    voiceCircleIcon = Color(0xFF9DC0F9),
    accentGemini = Color(0xFF9DC0F9),
    accentKindred = Color(0xFF4C94FF),
    accentSage = Color(0xFF8FB8A2),
    accentOpenAi = Color(0xFF6CC7A8),
    accentDanger = Color(0xFFE6857D),
    genesisGold = Color(0xFF9DC0F9),
    searchHighlight = Color(0x663185FF),
)

// Backwards-compatible aliases
val ObsidianPalette = PureBlackPalette
val WarmGraphitePalette = WarmDimPalette

val LocalGcPalette = staticCompositionLocalOf { PureBlackPalette }

object PdfSpacing {
    val ReplyHorizontal = 24.dp
    val ScreenHorizontal = 16.dp
    val CardRadius = 24.dp
    val CardRowHeight = 56.dp
    val DividerInset = 16.dp
    val SectionTopSpacing = 24.dp
    val InputBarHeight = 56.dp
    val UserBubbleRadius = 32.dp
    val AttachmentCardRadius = 22.dp
    val AttachmentCardSize = 116.dp
    val SidebarRowHeight = 48.dp
    val FabSize = 48.dp
    val VoiceCircleSize = 40.dp
    val JumpButtonSize = 44.dp
}

object MotionSpecs {
    val SpatialSpring = spring<Float>(
        dampingRatio = 0.82f,
        stiffness = 380f,
    )
    val EffectsSpring = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 1400f,
    )
    val ComposerRadius = 28.dp
    val SheetRadius = 28.dp
}

object Haptics {
    fun tick(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    fun confirm(view: View) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        } else {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        }
    }

    fun segment(view: View) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_TICK)
        } else {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
    }
}

fun temperamentAccent(temperamentId: String, palette: GeminiCustomPalette): Color = when (temperamentId) {
    "rain_cedar" -> palette.accentSage
    "flint_iron" -> palette.voiceCircleIcon
    "spark" -> Color(0xFF9B72CB)
    else -> palette.brandBlue
}

/**
 * Pixel-exact Google Sans Flex type scale matching the Design PDF specification:
 * - App name (headlineMedium / titleLarge): 20.sp Medium
 * - Screen titles (titleMedium): 18.sp Medium
 * - Body / rows (bodyLarge): 17.sp Regular, 26.sp line height in replies
 * - Section labels (labelLarge): 15.sp Regular #8C8C8C
 */
val GcTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = GoogleSansFlexFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = GoogleSansFlexFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.1).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = GoogleSansFlexFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = GoogleSansFlexFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 17.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = GoogleSansFlexFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = GoogleSansFlexFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = GoogleSansFlexFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = GoogleSansFlexFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
)

@Composable
fun GeminiCustomTheme(
    mode: SurfaceThemeMode = SurfaceThemeMode.PURE_BLACK,
    temperamentId: String = "kindred",
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val basePalette = when (mode) {
        SurfaceThemeMode.WARM_DIM -> WarmDimPalette
        SurfaceThemeMode.SYSTEM -> if (systemDark) PureBlackPalette else WarmDimPalette
        SurfaceThemeMode.PURE_BLACK -> PureBlackPalette
    }

    val colorScheme: ColorScheme = if (mode == SurfaceThemeMode.SYSTEM && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && systemDark) {
        dynamicDarkColorScheme(context).copy(
            background = Color(0xFF000000),
            surface = Color(0xFF141414),
            surfaceVariant = Color(0xFF1C1C1C),
            outline = Color(0xFF383838),
        )
    } else {
        darkColorScheme(
            primary = basePalette.brandBlue,
            onPrimary = Color.White,
            secondary = basePalette.voiceCircleIcon,
            background = basePalette.bgCanvas,
            onBackground = basePalette.textPrimary,
            surface = basePalette.surfaceBubble,
            onSurface = basePalette.textPrimary,
            surfaceVariant = basePalette.surfaceCard,
            onSurfaceVariant = basePalette.textSecondary,
            outline = basePalette.hairline,
            error = basePalette.accentDanger,
        )
    }

    CompositionLocalProvider(LocalGcPalette provides basePalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = GcTypography,
            content = content,
        )
    }
}
