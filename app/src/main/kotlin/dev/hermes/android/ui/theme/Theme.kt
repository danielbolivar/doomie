package dev.hermes.android.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val MidnightMintColorScheme = darkColorScheme(
    primary = MintPrimary,
    onPrimary = MintOnPrimary,
    primaryContainer = MintSubtle,
    onPrimaryContainer = MintPrimary,
    secondary = AmberApproval,
    onSecondary = AmberOnApproval,
    secondaryContainer = AmberSurface,
    onSecondaryContainer = AmberApproval,
    error = CoralDanger,
    onError = MidnightBg,
    errorContainer = CoralSurface,
    onErrorContainer = CoralDanger,
    background = MidnightBg,
    onBackground = InkPrimary,
    surface = MidnightSurface,
    onSurface = InkPrimary,
    surfaceVariant = MidnightSurfaceElevated,
    onSurfaceVariant = InkMuted,
    outline = MidnightHairline,
    outlineVariant = MidnightHairline,
)

@Composable
fun MidnightMintTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = MidnightMintColorScheme,
        typography = MidnightMintTypography,
        content = content,
    )
}
