package dev.hermes.android.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

object MintShapes {
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 28.dp
}

object MintTouch {
    val icon = 48.dp
    val chip = 44.dp
    val row = 80.dp
    val std = 56.dp
    val key = 64.dp
    val voice = 88.dp
}

object MintMotion {
    val UiSpring = spring<Float>(
        dampingRatio = 1f,
        stiffness = Spring.StiffnessMedium,
    )
    val BuddyHop = spring<Float>(
        dampingRatio = 0.5f,
        stiffness = 380f,
    )
    val SheetEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
}

val LocalReducedMotion = staticCompositionLocalOf { false }

fun isReducedMotionEnabled(context: Context): Boolean = runCatching {
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    ) == 0f
}.getOrDefault(false)

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) { isReducedMotionEnabled(context) }
}

private val MidnightMintShapes = Shapes(
    extraSmall = RoundedCornerShape(MintShapes.sm),
    small = RoundedCornerShape(MintShapes.sm),
    medium = RoundedCornerShape(MintShapes.md),
    large = RoundedCornerShape(MintShapes.lg),
    extraLarge = RoundedCornerShape(MintShapes.xl),
)

private val MidnightMintColorScheme = darkColorScheme(
    primary = MintPrimary,
    onPrimary = MintOnPrimary,
    primaryContainer = MintSoft,
    onPrimaryContainer = MintPrimary,
    secondary = MidnightSurfaceElevated,
    onSecondary = InkPrimary,
    secondaryContainer = MidnightSurfaceElevated,
    onSecondaryContainer = InkSecondary,
    tertiary = AmberApproval,
    onTertiary = AmberOnApproval,
    tertiaryContainer = AmberSurface,
    onTertiaryContainer = AmberApproval,
    error = AmberApproval,
    onError = AmberOnApproval,
    errorContainer = MidnightSurfaceElevated,
    onErrorContainer = InkPrimary,
    background = MidnightBg,
    onBackground = InkPrimary,
    surface = MidnightSurface,
    onSurface = InkPrimary,
    surfaceVariant = MidnightSurfaceElevated,
    surfaceContainerHigh = MidnightSurfaceElevated,
    onSurfaceVariant = InkMuted,
    outline = MidnightHairline,
    outlineVariant = MidnightHairline,
)

@Composable
fun MidnightMintTheme(
    reducedMotion: Boolean? = null,
    content: @Composable () -> Unit,
) {
    val resolvedReducedMotion = reducedMotion ?: rememberReducedMotion()
    CompositionLocalProvider(LocalReducedMotion provides resolvedReducedMotion) {
        MaterialTheme(
            colorScheme = MidnightMintColorScheme,
            typography = MidnightMintTypography,
            shapes = MidnightMintShapes,
            content = content,
        )
    }
}
