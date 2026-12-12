package dev.hermes.android.ui.theme

import androidx.compose.ui.graphics.Color

// Canonical Midnight Mint Palette — matte, zero glow, AA+ contrast
val MidnightBg = Color(0xFF0E1117)
val MidnightSurface = Color(0xFF171B24)
val MidnightSurfaceElevated = Color(0xFF222835) // Surface2
val MidnightHairline = Color(0x14FFFFFF) // white @ 8%
val MidnightHairlineStrong = Color(0x33FFFFFF) // white @ 20%

val MintPrimary = Color(0xFF46DCA8)
val MintOnPrimary = Color(0xFF06180F)
val MintSoft = Color(0x2446DCA8) // Mint @ 14% for active chips & banners
val MintSubtle = Color(0xFF152C26)

val AmberApproval = Color(0xFFF0B45A)
val AmberOnApproval = Color(0xFF2A1C00)
val AmberSurface = Color(0x17F0B45A) // Warn @ 9%
val AmberBorder = Color(0x57F0B45A) // Warn @ 34%

val UserBubble = Color(0xFF253041)

val InkPrimary = Color(0xFFE8EAEE)
val InkSecondary = Color(0xFFC5CDD8)
val InkMuted = Color(0xFF8E97A6)

// Buddy profile tints (from docs/03-design-system-ux.md §3.1)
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

@Deprecated("Midnight Mint omits red/coral; use MidnightSurfaceElevated or AmberApproval")
val CoralDanger = Color(0xFFF26B6B)

@Deprecated("Midnight Mint omits red/coral; use MidnightSurfaceElevated or AmberSurface")
val CoralSurface = Color(0xFF2B181B)
