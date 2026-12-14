package dev.hermes.android.ui.theme

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.hermes.android.core.model.ThemeMode

object MintShapes {
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 28.dp
}

object MintTouch {
    val icon = 44.dp
    val chip = 44.dp
    val row = 72.dp
    val std = 52.dp
    val key = 60.dp
    val voice = 84.dp
}

object MintMotion {
    val UiSpring = spring<Float>(
        dampingRatio = 0.86f,
        stiffness = Spring.StiffnessMediumLow,
    )
    val TactileSpring = spring<Float>(
        dampingRatio = 0.72f,
        stiffness = 520f,
    )
    val BuddyHop = spring<Float>(
        dampingRatio = 0.5f,
        stiffness = 380f,
    )
    val SheetEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
}

val LocalReducedMotion = staticCompositionLocalOf { false }
val LocalUse24HourClock = staticCompositionLocalOf { true }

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
    var reducedMotion by remember(context) { mutableStateOf(isReducedMotionEnabled(context)) }

    DisposableEffect(context) {
        val resolver = context.contentResolver
        val uri: Uri? = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                reducedMotion = isReducedMotionEnabled(context)
            }

            override fun onChange(selfChange: Boolean, uri: Uri?) {
                reducedMotion = isReducedMotionEnabled(context)
            }
        }
        reducedMotion = isReducedMotionEnabled(context)
        if (uri != null) {
            runCatching {
                resolver.registerContentObserver(uri, false, observer)
            }
        }
        onDispose {
            runCatching {
                resolver.unregisterContentObserver(observer)
            }
        }
    }

    return reducedMotion
}

/**
 * Tactile spring compression on touch — makes buttons, dock items, and rows feel
 * physically alive without flashy glass or glow.
 */
fun Modifier.tactilePress(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.95f,
): Modifier = composed {
    val reducedMotion = LocalReducedMotion.current
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) pressedScale else 1f,
        animationSpec = MintMotion.TactileSpring,
        label = "tactile-press-scale",
    )
    val pressAlpha = if (isPressed && reducedMotion) 0.76f else 1f
    graphicsLayer {
        scaleX = scale
        scaleY = scale
        alpha = pressAlpha
    }
}

private val TintaShapes = Shapes(
    extraSmall = RoundedCornerShape(MintShapes.sm),
    small = RoundedCornerShape(MintShapes.sm),
    medium = RoundedCornerShape(MintShapes.md),
    large = RoundedCornerShape(MintShapes.lg),
    extraLarge = RoundedCornerShape(MintShapes.xl),
)

private val TintaDarkColorScheme = darkColorScheme(
    primary = DarkTintaColors.primary,
    onPrimary = DarkTintaColors.onPrimary,
    primaryContainer = DarkTintaColors.primarySoft,
    onPrimaryContainer = DarkTintaColors.primary,
    secondary = DarkTintaColors.surfaceElevated,
    onSecondary = DarkTintaColors.ink,
    secondaryContainer = DarkTintaColors.surfaceElevated,
    onSecondaryContainer = DarkTintaColors.inkSecondary,
    tertiary = DarkTintaColors.amber,
    onTertiary = DarkTintaColors.onAmber,
    tertiaryContainer = DarkTintaColors.amberSurface,
    onTertiaryContainer = DarkTintaColors.amber,
    error = DarkTintaColors.amber,
    onError = DarkTintaColors.onAmber,
    errorContainer = DarkTintaColors.surfaceElevated,
    onErrorContainer = DarkTintaColors.ink,
    background = DarkTintaColors.bg,
    onBackground = DarkTintaColors.ink,
    surface = DarkTintaColors.surface,
    onSurface = DarkTintaColors.ink,
    surfaceVariant = DarkTintaColors.surfaceElevated,
    surfaceContainerHigh = DarkTintaColors.surfaceElevated,
    onSurfaceVariant = DarkTintaColors.inkMuted,
    outline = DarkTintaColors.hairline,
    outlineVariant = DarkTintaColors.hairline,
)

private val TintaLightColorScheme = lightColorScheme(
    primary = LightTintaColors.primary,
    onPrimary = LightTintaColors.onPrimary,
    primaryContainer = LightTintaColors.primarySoft,
    onPrimaryContainer = LightTintaColors.primary,
    secondary = LightTintaColors.surfaceElevated,
    onSecondary = LightTintaColors.ink,
    secondaryContainer = LightTintaColors.surfaceElevated,
    onSecondaryContainer = LightTintaColors.inkSecondary,
    tertiary = LightTintaColors.amber,
    onTertiary = LightTintaColors.onAmber,
    tertiaryContainer = LightTintaColors.amberSurface,
    onTertiaryContainer = LightTintaColors.amber,
    error = LightTintaColors.amber,
    onError = LightTintaColors.onAmber,
    errorContainer = LightTintaColors.surfaceElevated,
    onErrorContainer = LightTintaColors.ink,
    background = LightTintaColors.bg,
    onBackground = LightTintaColors.ink,
    surface = LightTintaColors.surface,
    onSurface = LightTintaColors.ink,
    surfaceVariant = LightTintaColors.surfaceElevated,
    surfaceContainerHigh = LightTintaColors.surfaceElevated,
    onSurfaceVariant = LightTintaColors.inkMuted,
    outline = LightTintaColors.hairline,
    outlineVariant = LightTintaColors.hairline,
)

@Composable
fun MidnightMintTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    reducedMotion: Boolean? = null,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }
    val tintaColors = if (useDark) DarkTintaColors else LightTintaColors
    val colorScheme = if (useDark) TintaDarkColorScheme else TintaLightColorScheme
    val resolvedReducedMotion = reducedMotion ?: rememberReducedMotion()
    CompositionLocalProvider(
        LocalReducedMotion provides resolvedReducedMotion,
        LocalTintaColors provides tintaColors,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MidnightMintTypography,
            shapes = TintaShapes,
            content = content,
        )
    }
}

@Composable
fun DoomieTintaTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    reducedMotion: Boolean? = null,
    content: @Composable () -> Unit,
) = MidnightMintTheme(
    themeMode = themeMode,
    reducedMotion = reducedMotion,
    content = content,
)
