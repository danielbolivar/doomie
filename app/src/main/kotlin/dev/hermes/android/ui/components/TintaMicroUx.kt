package dev.hermes.android.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import dev.hermes.android.ui.theme.LocalReducedMotion
import dev.hermes.android.ui.theme.MintTouch
import dev.hermes.android.ui.theme.Tinta
import kotlin.math.abs
import kotlin.math.exp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

/**
 * Enforces an accessible minimum touch target (>= 44.dp by default) on interactive UI elements.
 */
fun Modifier.tintaMinTouchTarget(minSize: Dp = MintTouch.icon): Modifier =
    defaultMinSize(minWidth = minSize, minHeight = minSize)

/**
 * Mechanical odometer-style vertical rolling digits for timers, unread counts, and percentages.
 */
@Composable
fun RollingCounterText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalReducedMotion.current
    val tabularStyle = style.copy(fontFeatureSettings = "tnum")
    val semanticsModifier = modifier.semantics(mergeDescendants = true) {
        contentDescription = text
    }
    if (reducedMotion) {
        Text(text = text, style = tabularStyle, color = color, modifier = semanticsModifier)
        return
    }
    Row(modifier = semanticsModifier) {
        text.forEachIndexed { idx, ch ->
            // Key right-to-left so 9 -> 10 or 0:59 -> 1:00 never scrambles existing slots
            key(text.length - idx) {
                AnimatedContent(
                    targetState = ch,
                    transitionSpec = {
                        val isDigit = targetState.isDigit() && initialState.isDigit()
                        if (isDigit) {
                            val from = initialState.digitToInt()
                            val to = targetState.digitToInt()
                            val up = (to > from && !(from == 0 && to == 9)) || (from == 9 && to == 0)
                            (slideInVertically(tween(150)) { if (up) it / 2 else -it / 2 } + fadeIn(tween(120))) togetherWith
                                (slideOutVertically(tween(150)) { if (up) -it / 2 else it / 2 } + fadeOut(tween(100)))
                        } else {
                            fadeIn(tween(100)) togetherWith fadeOut(tween(100))
                        }
                    },
                    label = "rolling-digit-${text.length - idx}",
                ) { char ->
                    Text(
                        text = char.toString(),
                        style = tabularStyle,
                        color = color,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * Subtle vertical dissolve gradient so scrolling lists melt cleanly behind the floating dock,
 * chat composer, or system gesture bar instead of clipping abruptly.
 */
@Composable
fun EdgeFadeOverlay(
    modifier: Modifier = Modifier,
    height: Dp = 26.dp,
    fromBottom: Boolean = true,
    color: Color = Tinta.colors.bg,
    includeNavigationBar: Boolean = false,
) {
    val navBottom = if (includeNavigationBar && fromBottom) {
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    } else {
        0.dp
    }
    val totalHeight = height + navBottom
    val brush = if (fromBottom) {
        if (navBottom > 0.dp) {
            val fadeRatio = (height.value / totalHeight.value).coerceIn(0.25f, 0.95f)
            Brush.verticalGradient(
                0.0f to Color.Transparent,
                (fadeRatio * 0.65f) to color.copy(alpha = 0.80f),
                fadeRatio to color,
                1.0f to color,
            )
        } else {
            Brush.verticalGradient(listOf(Color.Transparent, color.copy(alpha = 0.88f), color))
        }
    } else {
        Brush.verticalGradient(listOf(color, color.copy(alpha = 0.88f), Color.Transparent))
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(totalHeight)
            .background(brush),
    )
}

/**
 * Full-bleed bottom scrim starting well above the floating Morph Dock and dissolving smoothly
 * into 100% opaque [color] well ABOVE the dock's top edge (8dp clearance above the 70dp dock
 * top) down through the system navigation/gesture bar.
 * Never wrap with navigationBarsPadding() so zero ghost strip leaks underneath (UX-03 / REM-03).
 */
@Composable
fun DockScrimOverlay(
    modifier: Modifier = Modifier,
    aboveNavBarHeight: Dp = 152.dp,
    solidFromBottomAboveNav: Dp = 78.dp,
    color: Color = Tinta.colors.bg,
) {
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val totalHeight = aboveNavBarHeight + navBottom
    val fadeHeight = (aboveNavBarHeight - solidFromBottomAboveNav).coerceAtLeast(24.dp)
    val solidStop = (fadeHeight.value / totalHeight.value).coerceIn(0.28f, 0.72f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(totalHeight)
            .background(
                Brush.verticalGradient(
                    0.0f to Color.Transparent,
                    (solidStop * 0.34f) to color.copy(alpha = 0.38f),
                    (solidStop * 0.68f) to color.copy(alpha = 0.82f),
                    (solidStop * 0.90f) to color.copy(alpha = 0.97f),
                    solidStop to color,
                    1.0f to color,
                ),
            ),
    )
}

/**
 * Consistent horizontal edge-fade container for scrolling rows (`LazyRow` or `horizontalScroll`).
 * Dynamically dissolves both leading and trailing edges into [color] whenever content overflows
 * on either side, using the exact same feathering width and timing across the entire app.
 */
@Composable
fun HorizontalEdgeFadeBox(
    showStartFade: Boolean,
    showEndFade: Boolean,
    modifier: Modifier = Modifier,
    color: Color = Tinta.colors.bg,
    fadeWidth: Dp = 26.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val startAlpha by animateFloatAsState(
        targetValue = if (showStartFade) 1f else 0f,
        animationSpec = tween(140),
        label = "horizontal-edge-fade-start",
    )
    val endAlpha by animateFloatAsState(
        targetValue = if (showEndFade) 1f else 0f,
        animationSpec = tween(140),
        label = "horizontal-edge-fade-end",
    )
    Box(
        modifier = modifier.drawWithContent {
            drawContent()
            val w = fadeWidth.toPx().coerceAtMost(size.width / 2f)
            if (w > 0f && startAlpha > 0.01f) {
                drawRect(
                    brush = Brush.horizontalGradient(
                        0.0f to color.copy(alpha = color.alpha * startAlpha),
                        0.42f to color.copy(alpha = color.alpha * 0.72f * startAlpha),
                        1.0f to Color.Transparent,
                        startX = 0f,
                        endX = w,
                    ),
                    topLeft = Offset.Zero,
                    size = Size(w, size.height),
                )
            }
            if (w > 0f && endAlpha > 0.01f) {
                val left = size.width - w
                drawRect(
                    brush = Brush.horizontalGradient(
                        0.0f to Color.Transparent,
                        0.58f to color.copy(alpha = color.alpha * 0.72f * endAlpha),
                        1.0f to color.copy(alpha = color.alpha * endAlpha),
                        startX = left,
                        endX = size.width,
                    ),
                    topLeft = Offset(left, 0f),
                    size = Size(w, size.height),
                )
            }
        },
        content = content,
    )
}

/**
 * Smooth iOS-style rubber-band elastic displacement curve with exponential asymptote.
 */
internal fun rubberBandDisplacement(rawOverscrollPx: Float, maxDispPx: Float): Float {
    if (rawOverscrollPx == 0f || maxDispPx <= 0f) return 0f
    val sign = if (rawOverscrollPx > 0f) 1f else -1f
    val magnitude = abs(rawOverscrollPx)
    return sign * maxDispPx * (1f - exp((-magnitude / (maxDispPx * 1.45f)).toDouble()).toFloat())
}

@Stable
class TintaElasticOverscrollState internal constructor(
    private val scope: CoroutineScope,
    private val maxTopDispPx: Float,
    private val maxBottomDispPx: Float,
    internal val topThresholdDispPx: Float,
    private val allowTop: Boolean,
    private val allowBottom: Boolean,
    private val reducedMotion: Boolean,
    private val onTopThresholdCrossedProvider: () -> (() -> Unit)?,
    private val onTopThresholdReleaseProvider: () -> (() -> Unit)?,
) {
    private val offsetAnim = Animatable(0f)
    private var rawAccumulatedPx by mutableFloatStateOf(0f)
    private var crossedTopThreshold by mutableStateOf(false)

    /** Current elastic translationY in pixels (positive = pulled down at top, negative = pulled up at bottom). */
    val offsetPx: Float
        get() = if (reducedMotion) 0f else offsetAnim.value

    /** Logical downward pull displacement in pixels (always populated even in reduced motion so Pull-to-Search works). */
    val topPullDispPx: Float
        get() = if (offsetAnim.value > 0f) offsetAnim.value else 0f

    val isTopThresholdReached: Boolean
        get() = topThresholdDispPx > 0f && topPullDispPx >= topThresholdDispPx

    fun resetImmediate() {
        rawAccumulatedPx = 0f
        crossedTopThreshold = false
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            offsetAnim.snapTo(0f)
        }
    }

    internal fun releaseSpring(triggerAction: Boolean) {
        val hadDisplacement = rawAccumulatedPx != 0f || abs(offsetAnim.value) > 0.5f
        val shouldTrigger = triggerAction && topThresholdDispPx > 0f && offsetAnim.value >= topThresholdDispPx
        rawAccumulatedPx = 0f
        crossedTopThreshold = false
        if (shouldTrigger) {
            onTopThresholdReleaseProvider()?.invoke()
        }
        if (hadDisplacement) {
            scope.launch {
                offsetAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = 0.70f,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                )
            }
        }
    }

    private fun snapToRaw(nextRaw: Float) {
        rawAccumulatedPx = nextRaw
        val disp = when {
            nextRaw > 0f -> rubberBandDisplacement(nextRaw, maxTopDispPx)
            nextRaw < 0f -> rubberBandDisplacement(nextRaw, maxBottomDispPx)
            else -> 0f
        }
        if (topThresholdDispPx > 0f) {
            if (!crossedTopThreshold && disp >= topThresholdDispPx) {
                crossedTopThreshold = true
                onTopThresholdCrossedProvider()?.invoke()
            } else if (crossedTopThreshold && disp < topThresholdDispPx * 0.75f) {
                crossedTopThreshold = false
            }
        }
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            offsetAnim.snapTo(disp)
        }
    }

    val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (source != NestedScrollSource.UserInput) return Offset.Zero
            val dy = available.y
            if (rawAccumulatedPx > 0f && dy < 0f) {
                val prevRaw = rawAccumulatedPx
                val nextRaw = (prevRaw + dy).coerceAtLeast(0f)
                snapToRaw(nextRaw)
                return Offset(0f, nextRaw - prevRaw)
            }
            if (rawAccumulatedPx < 0f && dy > 0f) {
                val prevRaw = rawAccumulatedPx
                val nextRaw = (prevRaw + dy).coerceAtMost(0f)
                snapToRaw(nextRaw)
                return Offset(0f, nextRaw - prevRaw)
            }
            return Offset.Zero
        }

        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource,
        ): Offset {
            if (source != NestedScrollSource.UserInput) return Offset.Zero
            val dy = available.y
            if (dy > 0f && allowTop) {
                snapToRaw(rawAccumulatedPx + dy)
                return Offset(0f, dy)
            }
            if (dy < 0f && allowBottom && !reducedMotion) {
                snapToRaw(rawAccumulatedPx + dy)
                return Offset(0f, dy)
            }
            return Offset.Zero
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
            if (rawAccumulatedPx != 0f || abs(offsetAnim.value) > 0.5f) {
                val wasTop = rawAccumulatedPx > 0f || offsetAnim.value > 0f
                releaseSpring(triggerAction = wasTop)
                return Velocity(0f, available.y)
            }
            return Velocity.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            if (rawAccumulatedPx != 0f || abs(offsetAnim.value) > 0.5f) {
                val wasTop = rawAccumulatedPx > 0f || offsetAnim.value > 0f
                releaseSpring(triggerAction = wasTop)
            }
            return Velocity.Zero
        }
    }

    internal fun onAllPointersUp() {
        if (rawAccumulatedPx != 0f || abs(offsetAnim.value) > 0.5f) {
            val wasTop = rawAccumulatedPx > 0f || offsetAnim.value > 0f
            releaseSpring(triggerAction = wasTop)
        }
    }
}

@Composable
fun rememberTintaElasticOverscrollState(
    allowTop: Boolean = true,
    allowBottom: Boolean = true,
    maxTopDisp: Dp = 64.dp,
    maxBottomDisp: Dp = 50.dp,
    topThresholdDisp: Dp = 0.dp,
    onTopThresholdCrossed: (() -> Unit)? = null,
    onTopThresholdRelease: (() -> Unit)? = null,
): TintaElasticOverscrollState {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val reducedMotion = LocalReducedMotion.current
    val latestCrossed by rememberUpdatedState(onTopThresholdCrossed)
    val latestRelease by rememberUpdatedState(onTopThresholdRelease)
    val maxTopPx = with(density) { maxTopDisp.toPx() }
    val maxBottomPx = with(density) { maxBottomDisp.toPx() }
    val topThresholdPx = with(density) { topThresholdDisp.toPx() }
    return remember(scope, maxTopPx, maxBottomPx, topThresholdPx, allowTop, allowBottom, reducedMotion) {
        TintaElasticOverscrollState(
            scope = scope,
            maxTopDispPx = maxTopPx,
            maxBottomDispPx = maxBottomPx,
            topThresholdDispPx = topThresholdPx,
            allowTop = allowTop,
            allowBottom = allowBottom,
            reducedMotion = reducedMotion,
            onTopThresholdCrossedProvider = { latestCrossed },
            onTopThresholdReleaseProvider = { latestRelease },
        )
    }
}

/**
 * Wraps a scrollable list with iOS-style rubber-band overscroll on top and/or bottom,
 * disabling Android's native stretch glow so the spring translation feels crisp and unified.
 */
@Composable
fun TintaElasticOverscrollContainer(
    state: TintaElasticOverscrollState,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    CompositionLocalProvider(LocalOverscrollFactory provides null) {
        Box(
            modifier = modifier
                .nestedScroll(state.nestedScrollConnection)
                .pointerInput(state) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Final)
                            if (event.changes.all { !it.pressed }) {
                                state.onAllPointersUp()
                            }
                        }
                    }
                }
                .graphicsLayer {
                    translationY = state.offsetPx
                },
            content = content,
        )
    }
}
