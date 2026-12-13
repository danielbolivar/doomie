package dev.hermes.android.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * Doomie "Tinta" Design System — pure monochrome ink & paper surfaces in Dark and Light modes,
 * leaving animated agent buddies to carry warmth and personality while soft amber marks
 * human-in-the-loop waiting states.
 */
@Immutable
data class TintaColors(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surface3: Color,
    val hairline: Color,
    val hairlineStrong: Color,
    val primary: Color,
    val onPrimary: Color,
    val primarySoft: Color,
    val accent: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val amber: Color,
    val onAmber: Color,
    val amberSurface: Color,
    val amberBorder: Color,
    val userBubble: Color,
    val onUserBubble: Color,
    val ink: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val inkDim: Color,
    val folderTab: Color,
    val folderBody: Color,
    val folderHighlight: Color,
    val scrim: Color,
    val danger: Color,
    val success: Color = if (isDark) Color(0xFF4ADE80) else Color(0xFF15803D),
)

val DarkTintaColors = TintaColors(
    isDark = true,
    bg = Color(0xFF09090B),
    surface = Color(0xFF141418),
    surfaceElevated = Color(0xFF202026),
    surface3 = Color(0xFF2B2B33),
    hairline = Color(0x13FFFFFF),       // white @ 7.5%
    hairlineStrong = Color(0x2EFFFFFF), // white @ 18%
    primary = Color(0xFFFAFAFA),
    onPrimary = Color(0xFF09090B),
    primarySoft = Color(0xFF202026),
    accent = Color(0xFF60A5FA),
    accentSoft = Color(0x2460A5FA),
    onAccent = Color(0xFF071324),
    amber = Color(0xFFE5AE58),
    onAmber = Color(0xFF1A1204),
    amberSurface = Color(0x1AE5AE58),
    amberBorder = Color(0x4DE5AE58),
    userBubble = Color(0xFF1E1E24),
    onUserBubble = Color(0xFFFAFAFA),
    ink = Color(0xFFFAFAFA),
    inkSecondary = Color(0xFFC2C2C8),
    inkMuted = Color(0xFF8E8E96),
    inkDim = Color(0xFF797982),         // WCAG AA >= 4.5:1 (4.61:1) on #09090B ink
    folderTab = Color(0xFF26262E),
    folderBody = Color(0xFF32323C),
    folderHighlight = Color(0x18FFFFFF),
    scrim = Color(0x9909090B),
    danger = Color(0xFFE06C6C),
    success = Color(0xFF4ADE80),
)

val LightTintaColors = TintaColors(
    isDark = false,
    bg = Color(0xFFFFFFFF),
    surface = Color(0xFFF3F3F6),
    surfaceElevated = Color(0xFFE6E6EC),
    surface3 = Color(0xFFD8D8E0),
    hairline = Color(0x1A09090B),       // ink @ 10% for crisp paper separation
    hairlineStrong = Color(0x2E09090B), // ink @ 18%
    primary = Color(0xFF09090B),
    onPrimary = Color(0xFFFFFFFF),
    primarySoft = Color(0xFFE6E6EC),
    accent = Color(0xFF2563EB),
    accentSoft = Color(0x1A2563EB),
    onAccent = Color(0xFFFFFFFF),
    amber = Color(0xFF9A5B06),          // WCAG AA >= 4.5:1 on #FFFFFF paper
    onAmber = Color(0xFFFFFFFF),
    amberSurface = Color(0x1A9A5B06),
    amberBorder = Color(0x4D9A5B06),
    userBubble = Color(0xFF111114),
    onUserBubble = Color(0xFFFFFFFF),
    ink = Color(0xFF09090B),
    inkSecondary = Color(0xFF4A4A52),
    inkMuted = Color(0xFF63636B),
    inkDim = Color(0xFF71717A),         // WCAG AA >= 4.5:1 on #FFFFFF paper
    folderTab = Color(0xFFD4D4DC),
    folderBody = Color(0xFFE4E4EC),
    folderHighlight = Color(0xB3FFFFFF),
    scrim = Color(0x6609090B),
    danger = Color(0xFFC63A3A),
    success = Color(0xFF15803D),
)

/**
 * Returns a high-contrast foreground ink ([darkInk] or [lightInk]) for text/icons placed on
 * [background] (for example, checkmarks on bright pastel agent accent swatches).
 */
fun contrastInkOn(
    background: Color,
    darkInk: Color = Color(0xFF09090B),
    lightInk: Color = Color(0xFFFAFAFA),
): Color = if (background.luminance() > 0.45f) darkInk else lightInk

/**
 * Computes WCAG 2.1 relative luminance contrast ratio (1.0 .. 21.0) between two opaque colors.
 */
fun contrastRatio(foreground: Color, background: Color): Double {
    val fgLum = foreground.luminance().toDouble()
    val bgLum = background.luminance().toDouble()
    val lighter = maxOf(fgLum, bgLum)
    val darker = minOf(fgLum, bgLum)
    return (lighter + 0.05) / (darker + 0.05)
}

val LocalTintaColors = staticCompositionLocalOf { DarkTintaColors }

object Tinta {
    val colors: TintaColors
        @Composable
        @ReadOnlyComposable
        get() = LocalTintaColors.current
}

// Compatibility tokens mapped to Dark Tinta for non-composable callers and tests
val MidnightBg = DarkTintaColors.bg
val MidnightSurface = DarkTintaColors.surface
val MidnightSurfaceElevated = DarkTintaColors.surfaceElevated
val MidnightHairline = DarkTintaColors.hairline
val MidnightHairlineStrong = DarkTintaColors.hairlineStrong

val DoomieBlue = Color(0xFF60A5FA)
val MintPrimary = DarkTintaColors.primary
val MintOnPrimary = DarkTintaColors.onPrimary
val MintSoft = DarkTintaColors.primarySoft
val MintSubtle = DarkTintaColors.surfaceElevated

val AmberApproval = DarkTintaColors.amber
val AmberOnApproval = DarkTintaColors.onAmber
val AmberSurface = DarkTintaColors.amberSurface
val AmberBorder = DarkTintaColors.amberBorder

val UserBubble = DarkTintaColors.userBubble

val InkPrimary = DarkTintaColors.ink
val InkSecondary = DarkTintaColors.inkSecondary
val InkMuted = DarkTintaColors.inkMuted

// Buddy profile tints — colorful animated characters pop against monochrome Tinta
val BuddyPeach = Color(0xFFF2A88A)
val BuddyMint = Color(0xFF7FE0B6)
val BuddySky = Color(0xFF8EC3FF)
val BuddyButter = Color(0xFFFFD27A)
val BuddyRose = Color(0xFFF2A6B3)
val BuddyStone = Color(0xFFC9C2B8)

object MintColors {
    val Bg = MidnightBg
    val Surface = MidnightSurface
    val Surface2 = MidnightSurfaceElevated
    val Ink = InkPrimary
    val Ink2 = InkSecondary
    val Muted = InkMuted
    val Line = MidnightHairline
    val LineStrong = MidnightHairlineStrong
    val Accent = MintPrimary
    val OnAccent = MintOnPrimary
    val AccentSoft = MintSoft
    val Warn = AmberApproval
    val OnWarn = AmberOnApproval
    val WarnSoft = AmberSurface
    val WarnBorder = AmberBorder
    val Bubble = UserBubble
}

@Deprecated("Tinta omits bright red; use Tinta.colors.surfaceElevated or Tinta.colors.amber")
val CoralDanger = DarkTintaColors.danger

@Deprecated("Tinta omits bright red; use Tinta.colors.surfaceElevated or Tinta.colors.amberSurface")
val CoralSurface = Color(0xFF2B181B)
