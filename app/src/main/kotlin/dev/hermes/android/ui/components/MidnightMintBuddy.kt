package dev.hermes.android.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.StartOffsetType
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.core.model.DEFAULT_BUDDY_VISOR_HEX
import dev.hermes.android.ui.theme.DoomieBlue
import dev.hermes.android.ui.theme.LocalReducedMotion
import dev.hermes.android.ui.theme.MintHaptics
import dev.hermes.android.ui.theme.Tinta
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * App-wide global Buddy Visor color controlled from Settings -> Appearance.
 * When non-null, every [MidnightMintBuddy] / [AgentAvatar] / [GroupDuoBuddy]
 * adopts it seamlessly so all buddies stay cohesive across every screen.
 */
val LocalGlobalBuddyVisorColor = compositionLocalOf<Color?> { null }

/**
 * Per-agent deterministic animation timing profile so sibling buddies breathe, blink,
 * glance around, and twitch on independent organic rhythms rather than in unison.
 */
internal data class BuddyTimingProfile(
    val seedInt: Int,
    val initialBlinkDelayMs: Long,
    val minBlinkIntervalMs: Long,
    val maxBlinkIntervalMs: Long,
    val initialGazeDelayMs: Long,
    val minGazeIntervalMs: Long,
    val maxGazeIntervalMs: Long,
    val breatheDurationMs: Int,
    val breatheStartOffsetMs: Int,
    val idleSwayDurationMs: Int,
    val idleSwayStartOffsetMs: Int,
    val antennaDurationMs: Int,
    val antennaStartOffsetMs: Int,
)

internal fun computeBuddyTimingProfile(seedKey: String): BuddyTimingProfile {
    var hash = 2166136261L
    for (ch in seedKey) {
        hash = (hash xor ch.code.toLong()) * 16777619L
    }
    val seedInt = (hash xor (hash ushr 32)).toInt()
    val rng = Random(seedInt)

    val breatheDuration = 3200 + rng.nextInt(1100) // 3.2s..4.3s
    val idleSwayDuration = 4200 + rng.nextInt(1800) // 4.2s..6.0s
    val antennaDuration = 2600 + rng.nextInt(1200) // 2.6s..3.8s

    return BuddyTimingProfile(
        seedInt = seedInt,
        initialBlinkDelayMs = 450L + rng.nextLong(2900L),
        minBlinkIntervalMs = 2300L + rng.nextLong(700L),
        maxBlinkIntervalMs = 5000L + rng.nextLong(1600L),
        initialGazeDelayMs = 600L + rng.nextLong(2400L),
        minGazeIntervalMs = 2000L + rng.nextLong(900L),
        maxGazeIntervalMs = 4600L + rng.nextLong(1800L),
        breatheDurationMs = breatheDuration,
        breatheStartOffsetMs = rng.nextInt(breatheDuration),
        idleSwayDurationMs = idleSwayDuration,
        idleSwayStartOffsetMs = rng.nextInt(idleSwayDuration),
        antennaDurationMs = antennaDuration,
        antennaStartOffsetMs = rng.nextInt(antennaDuration),
    )
}

/**
 * Procedural Compose Canvas Midnight Mint Buddy matching docs/03-design-system-ux.md §4:
 * - 8 flat-matte geometric silhouettes ([BuddyShape]): Classic, Circle, Diamond, Triangle, Cube, Hex, Cloud, Cat
 * - Optional solid tinted disc (20% accent over Tinta.colors.bg)
 * - Soft rounded matte body with darker clipped bottom shade
 * - Shape-matched expressive ears & wiggling antenna (Tinta.colors.amber tip on WAITING_APPROVAL)
 * - Tinta.colors.bg matte faceplate with Tinta.colors.ink eyes/mouth across all 8 Hermes moods
 * - Per-agent desynchronized blinking (with occasional double-blinks), side-to-side gazing with
 *   subtle head-tilt parallax, independent breathing phase, and gentle ear/antenna micro-motion
 * - ZERO glow, ZERO blur, ZERO radial gradients
 */
@Composable
fun MidnightMintBuddy(
    mood: BuddyMood,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    accentColor: Color = DoomieBlue,
    visorColor: Color = LocalGlobalBuddyVisorColor.current ?: Color(DEFAULT_BUDDY_VISOR_HEX),
    micAmplitude: Float = 0f,
    showDisc: Boolean = false,
    shape: BuddyShape = BuddyShape.CLASSIC,
    animationSeed: String = "",
    contentDescription: String? = null,
    interactiveBoop: Boolean = false,
    boopTriggerTick: Int = 0,
    forcedBoopReaction: BuddyBoopReaction? = null,
    onBoop: ((BuddyBoopReaction) -> Unit)? = null,
    animate: Boolean = true,
) {
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current
    val targetVisorColor = LocalGlobalBuddyVisorColor.current ?: visorColor
    val effectiveVisorColor = if (animate) {
        animateColorAsState(
            targetValue = targetVisorColor,
            animationSpec = tween(durationMillis = if (reducedMotion) 0 else 220),
            label = "buddyVisorColor",
        ).value
    } else {
        targetVisorColor
    }

    val effectiveSeed = remember(animationSeed, shape, accentColor) {
        animationSeed.ifBlank { "${shape.wireValue}:${accentColor.value}" }
    }

    // Tap-to-Boop state (only mounted when interactive or externally triggered so static chat rows stay zero-allocation)
    var localBoopTick by remember(effectiveSeed) { mutableIntStateOf(0) }
    var lastBoopReaction by remember(effectiveSeed) { mutableStateOf<BuddyBoopReaction?>(null) }
    var activeBoopReaction by remember(effectiveSeed) { mutableStateOf<BuddyBoopReaction?>(null) }
    var queuedTapReaction by remember(effectiveSeed) { mutableStateOf<BuddyBoopReaction?>(null) }
    val boopEnabled = animate || interactiveBoop || boopTriggerTick > 0
    val boopProgressAnim = if (boopEnabled) remember(effectiveSeed) { Animatable(0f) } else null

    val combinedBoopTick = localBoopTick + boopTriggerTick
    if (boopEnabled && boopProgressAnim != null) {
        LaunchedEffect(combinedBoopTick) {
            if (combinedBoopTick <= 0) return@LaunchedEffect
            val picked = queuedTapReaction?.also { queuedTapReaction = null }
                ?: forcedBoopReaction
                ?: BuddyDelightRandomizer.nextBoopReaction(lastBoopReaction)
            lastBoopReaction = picked
            activeBoopReaction = picked
            if (reducedMotion) {
                boopProgressAnim.snapTo(0.5f)
                delay(360L)
                activeBoopReaction = null
                boopProgressAnim.snapTo(0f)
            } else {
                boopProgressAnim.snapTo(0f)
                boopProgressAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = picked.durationMs.toInt(), easing = LinearEasing),
                )
                activeBoopReaction = null
                boopProgressAnim.snapTo(0f)
            }
        }
    }

    val anim = if (animate) {
        rememberBuddyAnimationState(
            mood = mood,
            micAmplitude = micAmplitude,
            reducedMotion = reducedMotion,
            seedKey = effectiveSeed,
        )
    } else {
        STATIC_BUDDY_ANIM_STATE
    }

    val tinta = Tinta.colors
    val discColor = remember(accentColor, tinta.bg) {
        lerp(tinta.bg, accentColor, 0.20f)
    }
    val groundShadowAlpha = if (tinta.isDark) 0.26f else 0.09f
    val bottomShade = remember(accentColor) {
        lerp(accentColor, Color.Black, 0.22f)
    }
    val earAndStemColor = remember(accentColor) {
        lerp(accentColor, Color.Black, 0.40f)
    }
    val highlightColor = remember(accentColor, tinta.isDark) {
        if (tinta.isDark) lerp(accentColor, Color.White, 0.72f) else lerp(accentColor, Color.Black, 0.14f)
    }
    val antennaTipColor = if (mood == BuddyMood.WAITING_APPROVAL) tinta.amber else highlightColor
    val isLightVisor = remember(effectiveVisorColor) { effectiveVisorColor.luminance() > 0.45f }
    val ledColor = if (isLightVisor) Color(0xFF09090B) else Color(0xFFF8FAFC)
    val baseBlushAlpha = if (!isLightVisor) 0.45f else 0.24f
    val baseBlushRgb = if (!isLightVisor) Color(0xFFFF8FA3) else Color(0xFFE11D48)

    val canvasModifier = modifier
        .size(size)
        .let { base ->
            if (interactiveBoop) {
                base.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    MintHaptics.boop(view)
                    val next = forcedBoopReaction ?: BuddyDelightRandomizer.nextBoopReaction(lastBoopReaction)
                    queuedTapReaction = next
                    localBoopTick++
                    onBoop?.invoke(next)
                }
            } else {
                base
            }
        }
        .let { base ->
            if (contentDescription != null) {
                base.semantics { this.contentDescription = contentDescription }
            } else {
                base
            }
        }

    Canvas(modifier = canvasModifier) {
        val w = this.size.width
        val h = this.size.height
        val s = minOf(w, h) / 120f
        val ox = (w - 120f * s) / 2f
        val oy = (h - 120f * s) / 2f

        val boopReaction = activeBoopReaction
        val boopPose = if (boopReaction != null && boopProgressAnim != null) {
            evaluateBoopPose(boopReaction, boopProgressAnim.value)
        } else {
            null
        }

        val workProgress = anim.workEnterProgress.value
        val workStyle = anim.workingStyle
        val workTimeSec = anim.workClockSec()
        val thinkStyle = anim.thinkingStyle
        val thinkTimeSec = anim.thinkClockSec()
        val isThinkingActive = mood == BuddyMood.THINKING && boopPose == null
        val idleMicroMode = anim.idleMicroMode
        val idleBridgeFrame = if (mood == BuddyMood.IDLE && boopPose == null) {
            evaluateIdleBlinkBridge(anim.idleBridgeElapsedMs.value)
        } else {
            IdleBlinkBridgeFrame(moodBlend = 1f, blinkScaleY = 1f, scaleX = 1f, scaleY = 1f, offsetY = 0f)
        }

        val workBodyBobY = if (workProgress > 0.01f) {
            when (workStyle) {
                BuddyWorkingStyle.CLASSIC_GEAR -> 0f
                BuddyWorkingStyle.LAPTOP_TYPING -> (-4.6f - abs(sin(workTimeSec * 7.25)).toFloat() * 1.4f) * workProgress
                BuddyWorkingStyle.MAGNIFYING_DETECTIVE -> (-1.8f + cos(workTimeSec * 4.6).toFloat() * 0.9f) * workProgress
                BuddyWorkingStyle.TWIN_GEARS -> (-1.9f * abs(sin(workTimeSec * 3.2)).toFloat()) * workProgress
                BuddyWorkingStyle.READING_NOTEBOOK -> (-3.4f - abs(sin(workTimeSec * 2.6)).toFloat() * 1.1f) * workProgress
                BuddyWorkingStyle.CHECKLIST_TICK -> (-2.8f - abs(sin(workTimeSec * 2.8)).toFloat() * 1.0f) * workProgress
                BuddyWorkingStyle.STACKING_BLOCKS -> (-2.4f - abs(sin(workTimeSec * 3.8)).toFloat() * 1.2f) * workProgress
                BuddyWorkingStyle.SKETCHING_PENCIL -> (-2.4f - abs(sin(workTimeSec * 6.0)).toFloat() * 1.1f) * workProgress
                BuddyWorkingStyle.LIGHTBULB_SPARK -> (6.2f - sin(workTimeSec * 2.4).toFloat() * 1.5f) * workProgress
            }
        } else {
            0f
        }
        val workTiltDeg = if (workProgress > 0.01f) {
            when (workStyle) {
                BuddyWorkingStyle.CLASSIC_GEAR -> 0f
                BuddyWorkingStyle.LAPTOP_TYPING -> sin(workTimeSec * 2.1).toFloat() * 1.8f * workProgress
                BuddyWorkingStyle.MAGNIFYING_DETECTIVE -> sin(workTimeSec * 2.3).toFloat() * 4.2f * workProgress
                BuddyWorkingStyle.TWIN_GEARS -> (1.6f + sin(workTimeSec * 2.2).toFloat() * 1.8f) * workProgress
                BuddyWorkingStyle.READING_NOTEBOOK -> sin(workTimeSec * 1.8).toFloat() * 1.6f * workProgress
                BuddyWorkingStyle.CHECKLIST_TICK -> sin(workTimeSec * 1.8).toFloat() * 1.8f * workProgress
                BuddyWorkingStyle.STACKING_BLOCKS -> sin(workTimeSec * 2.2).toFloat() * 2.4f * workProgress
                BuddyWorkingStyle.SKETCHING_PENCIL -> (-2.2f + sin(workTimeSec * 4.2).toFloat() * 2.6f) * workProgress
                BuddyWorkingStyle.LIGHTBULB_SPARK -> sin(workTimeSec * 1.7).toFloat() * 2.4f * workProgress
            }
        } else {
            0f
        }
        val workEyeScanX = if (workProgress > 0.01f) {
            when (workStyle) {
                BuddyWorkingStyle.CLASSIC_GEAR -> 0f
                BuddyWorkingStyle.LAPTOP_TYPING,
                BuddyWorkingStyle.READING_NOTEBOOK,
                -> {
                    val scanCycle = ((workTimeSec * 0.55f) % 1f + 1f) % 1f
                    val scan = if (scanCycle < 0.82f) {
                        -2.8f + (scanCycle / 0.82f) * 5.6f
                    } else {
                        2.8f - ((scanCycle - 0.82f) / 0.18f) * 5.6f
                    }
                    scan * workProgress
                }
                BuddyWorkingStyle.MAGNIFYING_DETECTIVE -> sin(workTimeSec * 2.3).toFloat() * 3.1f * workProgress
                BuddyWorkingStyle.TWIN_GEARS -> (2.0f + sin(workTimeSec * 2.2).toFloat() * 0.6f) * workProgress
                BuddyWorkingStyle.CHECKLIST_TICK -> sin(workTimeSec * 1.8).toFloat() * 1.2f * workProgress
                BuddyWorkingStyle.STACKING_BLOCKS -> {
                    val c = ((workTimeSec * 0.28f) % 1f + 1f) % 1f
                    fun smooth(a: Float, b: Float, x: Float): Float {
                        val t = ((x - a) / (b - a)).coerceIn(0f, 1f)
                        return t * t * (3f - 2f * t)
                    }
                    val toRight = smooth(0.18f, 0.30f, c)
                    val toCenter = smooth(0.44f, 0.56f, c)
                    val toLeftWrap = smooth(0.86f, 1.00f, c)
                    val tx = -1.8f + 3.6f * toRight - 1.8f * toCenter - 1.8f * toLeftWrap
                    tx * workProgress
                }
                BuddyWorkingStyle.SKETCHING_PENCIL -> (0.8f + sin(workTimeSec * 4.8).toFloat() * 2.4f) * workProgress
                BuddyWorkingStyle.LIGHTBULB_SPARK -> sin(workTimeSec * 1.4).toFloat() * 1.0f * workProgress
            }
        } else {
            0f
        }
        val workEyeScanY = if (workProgress > 0.01f) {
            when (workStyle) {
                BuddyWorkingStyle.CLASSIC_GEAR -> 0f
                BuddyWorkingStyle.LAPTOP_TYPING,
                BuddyWorkingStyle.READING_NOTEBOOK,
                -> 2.4f * workProgress
                BuddyWorkingStyle.STACKING_BLOCKS -> {
                    val c = ((workTimeSec * 0.28f) % 1f + 1f) % 1f
                    fun smooth(a: Float, b: Float, x: Float): Float {
                        val t = ((x - a) / (b - a)).coerceIn(0f, 1f)
                        return t * t * (3f - 2f * t)
                    }
                    val liftToTop = smooth(0.44f, 0.58f, c)
                    val backToBase = smooth(0.86f, 1.00f, c)
                    (2.5f - 1.0f * liftToTop + 1.0f * backToBase) * workProgress
                }
                BuddyWorkingStyle.MAGNIFYING_DETECTIVE -> 1.8f * workProgress
                BuddyWorkingStyle.TWIN_GEARS -> -1.6f * workProgress
                BuddyWorkingStyle.CHECKLIST_TICK -> {
                    val rowCycle = ((workTimeSec * 0.28f) % 1f + 1f) % 1f
                    fun smooth(a: Float, b: Float, x: Float): Float {
                        val t = ((x - a) / (b - a)).coerceIn(0f, 1f)
                        return t * t * (3f - 2f * t)
                    }
                    val toRow2 = smooth(0.28f, 0.42f, rowCycle)
                    val toRow3 = smooth(0.54f, 0.68f, rowCycle)
                    val wrapToTop = smooth(0.86f, 1.00f, rowCycle)
                    (1.4f + 0.85f * toRow2 + 0.85f * toRow3 - 1.70f * wrapToTop) * workProgress
                }
                BuddyWorkingStyle.SKETCHING_PENCIL -> 2.6f * workProgress
                BuddyWorkingStyle.LIGHTBULB_SPARK -> -2.4f * workProgress
            }
        } else {
            0f
        }

        // Subtle prop-free THINKING style overlays (4 additive introspective modes + classic)
        val thinkExtraBobY = if (isThinkingActive) {
            when (thinkStyle) {
                BuddyThinkingStyle.CLASSIC_THINKING -> 0f
                BuddyThinkingStyle.UPWARD_GAZE_DRIFT -> (-1.6f - sin(thinkTimeSec * 1.9).toFloat() * 1.1f)
                BuddyThinkingStyle.FLOATING_THOUGHT_PUFF -> (2.8f - sin(thinkTimeSec * 2.1).toFloat() * 1.2f)
                BuddyThinkingStyle.ANTENNA_BREATHE_GLOW -> (-1.6f - sin(thinkTimeSec * 2.0).toFloat() * 1.5f)
                BuddyThinkingStyle.COZY_SQUINT_BLINK -> (0.8f - sin(thinkTimeSec * 1.8).toFloat() * 1.0f)
            }
        } else {
            0f
        }
        val thinkExtraTiltDeg = if (isThinkingActive) {
            when (thinkStyle) {
                BuddyThinkingStyle.CLASSIC_THINKING -> 0f
                BuddyThinkingStyle.UPWARD_GAZE_DRIFT -> sin(thinkTimeSec * 1.35).toFloat() * 2.4f
                BuddyThinkingStyle.FLOATING_THOUGHT_PUFF -> sin(thinkTimeSec * 1.5).toFloat() * 1.8f
                BuddyThinkingStyle.ANTENNA_BREATHE_GLOW -> sin(thinkTimeSec * 1.3).toFloat() * 1.6f
                BuddyThinkingStyle.COZY_SQUINT_BLINK -> (-1.8f + sin(thinkTimeSec * 1.4).toFloat() * 1.6f)
            }
        } else {
            0f
        }
        val thinkExtraGazeX = if (isThinkingActive) {
            when (thinkStyle) {
                BuddyThinkingStyle.UPWARD_GAZE_DRIFT -> sin(thinkTimeSec * 1.35).toFloat() * 3.8f
                BuddyThinkingStyle.FLOATING_THOUGHT_PUFF -> sin(thinkTimeSec * 1.4).toFloat() * 1.2f
                BuddyThinkingStyle.ANTENNA_BREATHE_GLOW -> sin(thinkTimeSec * 1.2).toFloat() * 1.1f
                else -> 0f
            }
        } else {
            0f
        }
        val thinkExtraGazeY = if (isThinkingActive) {
            when (thinkStyle) {
                BuddyThinkingStyle.UPWARD_GAZE_DRIFT -> -2.0f
                BuddyThinkingStyle.FLOATING_THOUGHT_PUFF -> -1.6f
                BuddyThinkingStyle.ANTENNA_BREATHE_GLOW -> -1.2f
                BuddyThinkingStyle.COZY_SQUINT_BLINK -> 0.8f
                BuddyThinkingStyle.CLASSIC_THINKING -> 0f
            }
        } else {
            0f
        }
        val isRichAntennaGlow = isThinkingActive && thinkStyle == BuddyThinkingStyle.ANTENNA_BREATHE_GLOW
        val thinkGlowWave = if (isRichAntennaGlow) {
            (sin(thinkTimeSec * 2.4).toFloat() + 1f) * 0.5f
        } else {
            0f
        }
        val thinkAntennaPulse = if (isRichAntennaGlow) {
            0.55f + 0.45f * thinkGlowWave
        } else {
            0f
        }
        val thinkCozySquintWave = if (isThinkingActive && thinkStyle == BuddyThinkingStyle.COZY_SQUINT_BLINK) {
            sin(thinkTimeSec * 1.95).toFloat()
        } else {
            -1f
        }

        val idleBlend = idleBridgeFrame.moodBlend
        val gazeX = anim.gazeX.value * idleBlend + workEyeScanX + thinkExtraGazeX + (boopPose?.eyeOffsetX ?: 0f)
        val gazeY = anim.gazeY.value * idleBlend + workEyeScanY + thinkExtraGazeY + (boopPose?.eyeOffsetY ?: 0f)
        val blinkScaleY = if (boopPose?.overrideBlink == true) {
            1f
        } else {
            minOf(anim.blinkScaleY.value, idleBridgeFrame.blinkScaleY)
        }
        val leftEarDeg = anim.leftEarDeg.value + anim.idleEarTwitch.value * idleBlend + (boopPose?.earLDeg ?: 0f)
        val rightEarDeg = anim.rightEarDeg.value - anim.idleEarTwitch.value * 0.7f * idleBlend + (boopPose?.earRDeg ?: 0f)
        val bodyTiltDeg = anim.swayDeg() * idleBlend + gazeX * 0.85f + workTiltDeg + thinkExtraTiltDeg + (boopPose?.rotDeg ?: 0f)
        val totalOffsetX = boopPose?.offsetX ?: 0f
        val bobY = anim.bobY() + anim.hopY.value + workBodyBobY + thinkExtraBobY + idleBridgeFrame.offsetY + (boopPose?.offsetY ?: 0f)
        val scaleX = anim.scaleX() * idleBridgeFrame.scaleX * (boopPose?.scaleX ?: 1f)
        val scaleY = anim.scaleY() * idleBridgeFrame.scaleY * (boopPose?.scaleY ?: 1f)
        val rawSpinX = boopPose?.spinX ?: 1f
        val clampedSpinX = if (abs(rawSpinX) < 0.06f) (if (rawSpinX >= 0f) 0.06f else -0.06f) else rawSpinX
        val showFrontFace = rawSpinX > 0.08f
        val antennaDeg = anim.antennaDeg() * idleBlend + gazeX * 1.1f + (boopPose?.antennaDeg ?: 0f)
        val antennaGlow = maxOf(
            boopPose?.antennaGlow ?: 0f,
            thinkAntennaPulse,
            if (workProgress > 0.01f && (
                    workStyle == BuddyWorkingStyle.LAPTOP_TYPING ||
                        workStyle == BuddyWorkingStyle.LIGHTBULB_SPARK
                    )
            ) {
                (0.42f + 0.25f * sin(workTimeSec * 4.2).toFloat()) * workProgress
            } else {
                0f
            },
        )
        val gearDeg = anim.gearDeg()
        val speakAmp = anim.speakingAmplitude()
        val sleepZBob = anim.sleepZBob()
        val effectiveBlushAlpha = (
            baseBlushAlpha +
                (boopPose?.blushAlphaBoost ?: 0f) +
                if (isThinkingActive && thinkStyle == BuddyThinkingStyle.COZY_SQUINT_BLINK) 0.09f else 0f
            ).coerceIn(0f, 0.82f)
        val effectiveBlushScale = boopPose?.blushScale ?: 1f
        val blushColor = baseBlushRgb.copy(alpha = effectiveBlushAlpha)

        translate(left = ox, top = oy) {
            if (showDisc) {
                drawCircle(
                    color = discColor,
                    radius = 58f * s,
                    center = Offset(60f * s, 60f * s),
                )
            } else {
                val liftFactor = (-bobY / 22f).coerceIn(-0.2f, 1f)
                val shScale = (1f - liftFactor * 0.34f).coerceIn(0.55f, 1.15f)
                val shAlpha = (groundShadowAlpha * (1f - liftFactor * 0.45f)).coerceIn(0.05f, 0.30f)
                scale(scaleX = shScale, scaleY = 1f, pivot = Offset(60f * s, 109f * s)) {
                    drawOval(
                        color = Color.Black.copy(alpha = shAlpha),
                        topLeft = Offset(34f * s, 105f * s),
                        size = Size(52f * s, 8f * s),
                    )
                }
            }

            val pivot = Offset(60f * s, 104f * s)
            translate(left = totalOffsetX * s, top = bobY * s) {
                scale(scaleX = clampedSpinX, scaleY = 1f, pivot = Offset(60f * s, 67f * s)) {
                    rotate(degrees = bodyTiltDeg, pivot = pivot) {
                        scale(scaleX = scaleX, scaleY = scaleY, pivot = pivot) {
                            // 1. Shape-specific ears & antenna behind body (plus luminous antenna halo on delight/working/thinking)
                            val glowTipY = if (shape == BuddyShape.CAT) 22f else 16.5f
                            if (antennaGlow > 0.02f) {
                                rotate(degrees = antennaDeg, pivot = Offset(60f * s, 33f * s)) {
                                    if (isRichAntennaGlow) {
                                        // Rich multi-ring luminous halo unmistakable even at 48dp in both Dark & Light Tinta
                                        val outerR = (19.5f + thinkGlowWave * 5.5f) * s
                                        val coreGlowColor = if (tinta.isDark) {
                                            lerp(accentColor, Color.White, 0.82f)
                                        } else {
                                            lerp(accentColor, Color.White, 0.45f)
                                        }
                                        val ringColor = if (tinta.isDark) {
                                            lerp(accentColor, Color.White, 0.52f)
                                        } else {
                                            accentColor
                                        }
                                        drawCircle(
                                            brush = Brush.radialGradient(
                                                0.0f to coreGlowColor.copy(alpha = 0.96f * antennaGlow),
                                                0.40f to accentColor.copy(alpha = (if (tinta.isDark) 0.56f else 0.46f) * antennaGlow),
                                                0.75f to accentColor.copy(alpha = (if (tinta.isDark) 0.22f else 0.16f) * antennaGlow),
                                                1.0f to Color.Transparent,
                                                center = Offset(60f * s, glowTipY * s),
                                                radius = outerR,
                                            ),
                                            radius = outerR,
                                            center = Offset(60f * s, glowTipY * s),
                                        )
                                        // Two expanding rhythmic pulse rings
                                        for (ringIdx in 0..1) {
                                            val rp = ((thinkTimeSec * 0.48 + ringIdx * 0.5) % 1.0).toFloat()
                                            val ringRadius = (7.2f + rp * 12.8f) * s
                                            val ringAlpha = ((1f - rp) * (1f - rp) * (if (tinta.isDark) 0.72f else 0.58f)).coerceIn(0f, 0.85f)
                                            drawCircle(
                                                color = ringColor.copy(alpha = ringAlpha),
                                                radius = ringRadius,
                                                center = Offset(60f * s, glowTipY * s),
                                                style = Stroke(width = (1.8f - rp * 0.6f) * s),
                                            )
                                        }
                                    } else {
                                        drawCircle(
                                            brush = Brush.radialGradient(
                                                0.0f to highlightColor.copy(alpha = 0.85f * antennaGlow),
                                                0.55f to accentColor.copy(alpha = 0.36f * antennaGlow),
                                                1.0f to Color.Transparent,
                                                center = Offset(60f * s, glowTipY * s),
                                                radius = 13.5f * s,
                                            ),
                                            radius = 13.5f * s,
                                            center = Offset(60f * s, glowTipY * s),
                                        )
                                    }
                                }
                            }
                            val effectiveAntennaTipColor = if (isRichAntennaGlow) {
                                lerp(accentColor, Color.White, if (tinta.isDark) 0.78f else 0.58f)
                            } else {
                                antennaTipColor
                            }
                            drawBuddyAppendages(
                                shape = shape,
                                s = s,
                                earAndStemColor = earAndStemColor,
                                accentColor = accentColor,
                                antennaTipColor = effectiveAntennaTipColor,
                                amberColor = tinta.amber,
                                leftEarDeg = leftEarDeg,
                                rightEarDeg = rightEarDeg,
                                antennaDeg = antennaDeg,
                                isWaitingApproval = mood == BuddyMood.WAITING_APPROVAL,
                            )
                            if (isRichAntennaGlow) {
                                // Bright pulsing luminous tip core right over the antenna bulb
                                rotate(degrees = antennaDeg, pivot = Offset(60f * s, 33f * s)) {
                                    drawCircle(
                                        color = Color.White.copy(alpha = (0.55f + 0.38f * thinkGlowWave).coerceIn(0f, 0.95f)),
                                        radius = (3.4f + thinkGlowWave * 1.4f) * s,
                                        center = Offset(60f * s, glowTipY * s),
                                    )
                                }
                            }

                            // 2. Shape-specific flat matte body + clipped bottom shade (+ subtle top-crown radiance on ANTENNA_BREATHE_GLOW)
                            val bodyPath = buildBuddyBodyPath(shape = shape, s = s)
                            drawPath(path = bodyPath, color = accentColor)
                            clipPath(path = bodyPath) {
                                drawOval(
                                    color = bottomShade,
                                    topLeft = Offset((60f - 48f) * s, (112f - 22f) * s),
                                    size = Size(96f * s, 44f * s),
                                )
                                if (isRichAntennaGlow) {
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            0.0f to Color.White.copy(alpha = (0.34f + 0.24f * thinkGlowWave)),
                                            0.65f to lerp(accentColor, Color.White, 0.65f).copy(alpha = 0.14f + 0.12f * thinkGlowWave),
                                            1.0f to Color.Transparent,
                                            center = Offset(60f * s, 29f * s),
                                            radius = 28f * s,
                                        ),
                                        radius = 28f * s,
                                        center = Offset(60f * s, 29f * s),
                                    )
                                }
                            }

                            if (showFrontFace) {
                                // 3. Shape-specific faceplate layout
                                val faceSpec = buddyFaceplateSpec(shape)
                                val fpLeft = (faceSpec.centerX - faceSpec.width / 2f) * s
                                val fpTop = (faceSpec.centerY - faceSpec.height / 2f) * s
                                drawRoundRect(
                                    color = effectiveVisorColor,
                                    topLeft = Offset(fpLeft, fpTop),
                                    size = Size(faceSpec.width * s, faceSpec.height * s),
                                    cornerRadius = CornerRadius(faceSpec.cornerRadius * s, faceSpec.cornerRadius * s),
                                )
                                // Soft screen glow reflected on Buddy's visor during Laptop Working
                                if (workProgress > 0.02f && workStyle == BuddyWorkingStyle.LAPTOP_TYPING) {
                                    val shimmer = 0.78f + 0.22f * sin(workTimeSec * 9.5).toFloat() * sin(workTimeSec * 3.7).toFloat()
                                    val glowAlpha = (workProgress * shimmer * (if (isLightVisor) 0.56f else 0.44f)).coerceIn(0f, 0.65f)
                                    val visorClipPath = Path().apply {
                                        addRoundRect(
                                            RoundRect(
                                                left = fpLeft,
                                                top = fpTop,
                                                right = fpLeft + faceSpec.width * s,
                                                bottom = fpTop + faceSpec.height * s,
                                                cornerRadius = CornerRadius(faceSpec.cornerRadius * s, faceSpec.cornerRadius * s),
                                            ),
                                        )
                                    }
                                    clipPath(visorClipPath) {
                                        drawRect(
                                            brush = Brush.verticalGradient(
                                                0.0f to Color.Transparent,
                                                0.55f to Color(0xFFBAE6FD).copy(alpha = glowAlpha * 0.45f),
                                                1.0f to Color(0xFF93C5FD).copy(alpha = glowAlpha),
                                                startY = fpTop,
                                                endY = fpTop + faceSpec.height * s,
                                            ),
                                            topLeft = Offset(fpLeft, fpTop),
                                            size = Size(faceSpec.width * s, faceSpec.height * s),
                                        )
                                    }
                                }
                                if (isLightVisor) {
                                    drawRoundRect(
                                        color = Color(0x1F09090B),
                                        topLeft = Offset(fpLeft, fpTop),
                                        size = Size(faceSpec.width * s, faceSpec.height * s),
                                        cornerRadius = CornerRadius(faceSpec.cornerRadius * s, faceSpec.cornerRadius * s),
                                        style = Stroke(width = 1.1f * s),
                                    )
                                }

                                // 4. Expressive face features mapped cleanly into the faceplate center
                                val faceShiftX = (if (mood == BuddyMood.THINKING) -2.2f else 0f) + gazeX
                                val faceShiftY = (if (mood == BuddyMood.THINKING) -2.6f else 0f) + gazeY

                                translate(
                                    left = (faceSpec.centerX - 60f + faceShiftX * faceSpec.scale) * s,
                                    top = (faceSpec.centerY - 67.5f + faceShiftY * faceSpec.scale) * s,
                                ) {
                                    scale(
                                        scaleX = faceSpec.scale,
                                        scaleY = faceSpec.scale,
                                        pivot = Offset(60f * s, 67.5f * s),
                                    ) {
                                        // Soft rosy cheeks (scale & bloom on boop / hum)
                                        scale(scaleX = effectiveBlushScale, scaleY = effectiveBlushScale, pivot = Offset(38.5f * s, 75f * s)) {
                                            drawOval(
                                                color = blushColor,
                                                topLeft = Offset((38.5f - 3.4f) * s, (75f - 2f) * s),
                                                size = Size(6.8f * s, 4f * s),
                                            )
                                        }
                                        scale(scaleX = effectiveBlushScale, scaleY = effectiveBlushScale, pivot = Offset(81.5f * s, 75f * s)) {
                                            drawOval(
                                                color = blushColor,
                                                topLeft = Offset((81.5f - 3.4f) * s, (75f - 2f) * s),
                                                size = Size(6.8f * s, 4f * s),
                                            )
                                        }

                                        val overrideEyeStyle = when {
                                            boopPose != null && boopPose.eyeStyle != BuddyEyeStyle.DEFAULT -> boopPose.eyeStyle
                                            workProgress > 0.35f && workStyle != BuddyWorkingStyle.CLASSIC_GEAR -> BuddyEyeStyle.FOCUSED
                                            isThinkingActive && thinkStyle == BuddyThinkingStyle.COZY_SQUINT_BLINK && thinkCozySquintWave > 0.15f -> BuddyEyeStyle.COZY_CLOSED
                                            isThinkingActive && thinkStyle == BuddyThinkingStyle.ANTENNA_BREATHE_GLOW -> BuddyEyeStyle.FOCUSED
                                            else -> BuddyEyeStyle.DEFAULT
                                        }
                                        val overrideMouthStyle = when {
                                            boopPose != null && boopPose.mouthStyle != BuddyMouthStyle.DEFAULT -> boopPose.mouthStyle
                                            workProgress > 0.35f && workStyle != BuddyWorkingStyle.CLASSIC_GEAR -> BuddyMouthStyle.FOCUSED
                                            isThinkingActive && thinkStyle == BuddyThinkingStyle.COZY_SQUINT_BLINK -> BuddyMouthStyle.COZY
                                            isThinkingActive && thinkStyle == BuddyThinkingStyle.ANTENNA_BREATHE_GLOW -> BuddyMouthStyle.FOCUSED
                                            else -> BuddyMouthStyle.DEFAULT
                                        }

                                        // Eyes lead the gaze slightly for charming depth
                                        val eyeExtraX = gazeX * 0.25f * s
                                        val eyeExtraY = gazeY * 0.2f * s
                                        translate(left = eyeExtraX, top = eyeExtraY) {
                                            if (overrideEyeStyle != BuddyEyeStyle.DEFAULT) {
                                                drawDelightEyes(
                                                    style = overrideEyeStyle,
                                                    s = s,
                                                    ledColor = ledColor,
                                                    isLightVisor = isLightVisor,
                                                    blinkScaleY = blinkScaleY,
                                                )
                                            } else {
                                                drawBuddyEyes(
                                                    mood = mood,
                                                    s = s,
                                                    ledColor = ledColor,
                                                    blinkScaleY = blinkScaleY,
                                                )
                                            }
                                        }

                                        // Mouth
                                        if (overrideMouthStyle != BuddyMouthStyle.DEFAULT) {
                                            drawDelightMouth(
                                                style = overrideMouthStyle,
                                                s = s,
                                                ledColor = ledColor,
                                            )
                                        } else {
                                            drawBuddyMouth(
                                                mood = mood,
                                                s = s,
                                                ledColor = ledColor,
                                                speakingAmplitude = speakAmp,
                                            )
                                        }
                                    }
                                }
                            }

                            // 4b. Proud Salute paw (N2)
                            if ((boopPose?.saluteProgress ?: 0f) > 0.02f) {
                                drawSalutePaw(
                                    progress = boopPose!!.saluteProgress,
                                    s = s,
                                    accentColor = accentColor,
                                )
                            }

                            // 5. Mood accessories (classic THINKING dots when CLASSIC_THINKING, SLEEPING z; USING_TOOL uses rotating working props below)
                            val showClassicMoodAccessories = mood != BuddyMood.USING_TOOL &&
                                (mood != BuddyMood.THINKING || thinkStyle == BuddyThinkingStyle.CLASSIC_THINKING)
                            if (showClassicMoodAccessories) {
                                drawMoodAccessories(
                                    mood = mood,
                                    s = s,
                                    highlightColor = highlightColor,
                                    holeColor = if (showDisc) discColor else tinta.bg,
                                    gearDeg = gearDeg,
                                    sleepZBob = sleepZBob,
                                )
                            }
                        }
                    }
                }
            }

            // 5b. Minimalist floating 3-dot thought puff above head during FLOATING_THOUGHT_PUFF
            if (isThinkingActive && thinkStyle == BuddyThinkingStyle.FLOATING_THOUGHT_PUFF) {
                drawThinkingThoughtPuff(
                    tSec = thinkTimeSec,
                    s = s,
                    accentColor = accentColor,
                    highlightColor = highlightColor,
                )
            }

            // 6. Rotating 5-style WORKING overlay (smooth spring enter/exit)
            if (workProgress > 0.01f) {
                drawWorkingOverlay(
                    style = workStyle,
                    enterProgress = workProgress,
                    tSec = workTimeSec,
                    gearDeg = gearDeg,
                    s = s,
                    accentColor = accentColor,
                    highlightColor = highlightColor,
                    holeColor = if (showDisc) discColor else tinta.bg,
                    isDark = tinta.isDark,
                )
            }

            // 7. Floating Boop FX particles
            val activeFxStyle = if (boopPose != null && boopPose.fxStyle != BuddyFxStyle.NONE) {
                boopPose.fxStyle
            } else {
                BuddyFxStyle.NONE
            }
            if (activeFxStyle != BuddyFxStyle.NONE) {
                drawDelightFx(
                    style = activeFxStyle,
                    p = boopPose?.fxProgress ?: 0f,
                    loopPhaseRad = 0f,
                    s = s,
                    accentColor = accentColor,
                    highlightColor = highlightColor,
                )
            }
        }
    }
}

private data class BuddyFaceplateSpec(
    val centerX: Float,
    val centerY: Float,
    val width: Float,
    val height: Float,
    val cornerRadius: Float,
    val scale: Float,
)

private fun buddyFaceplateSpec(shape: BuddyShape): BuddyFaceplateSpec = when (shape) {
    BuddyShape.CLASSIC -> BuddyFaceplateSpec(
        centerX = 60f,
        centerY = 67.5f,
        width = 56f,
        height = 35f,
        cornerRadius = 17.5f,
        scale = 1.0f,
    )
    BuddyShape.CIRCLE -> BuddyFaceplateSpec(
        centerX = 60f,
        centerY = 65f,
        width = 52f,
        height = 34f,
        cornerRadius = 17f,
        scale = 0.94f,
    )
    BuddyShape.DIAMOND -> BuddyFaceplateSpec(
        centerX = 60f,
        centerY = 65f,
        width = 48f,
        height = 30f,
        cornerRadius = 15f,
        scale = 0.85f,
    )
    BuddyShape.TRIANGLE -> BuddyFaceplateSpec(
        centerX = 60f,
        centerY = 73.5f,
        width = 46f,
        height = 29f,
        cornerRadius = 14.5f,
        scale = 0.82f,
    )
    BuddyShape.CUBE -> BuddyFaceplateSpec(
        centerX = 60f,
        centerY = 66.5f,
        width = 58f,
        height = 35f,
        cornerRadius = 11.5f,
        scale = 1.0f,
    )
    BuddyShape.HEX -> BuddyFaceplateSpec(
        centerX = 60f,
        centerY = 66f,
        width = 52f,
        height = 33f,
        cornerRadius = 15.5f,
        scale = 0.92f,
    )
    BuddyShape.CLOUD -> BuddyFaceplateSpec(
        centerX = 60f,
        centerY = 68.5f,
        width = 50f,
        height = 31f,
        cornerRadius = 15.5f,
        scale = 0.88f,
    )
    BuddyShape.CAT -> BuddyFaceplateSpec(
        centerX = 60f,
        centerY = 70.5f,
        width = 54f,
        height = 34f,
        cornerRadius = 17f,
        scale = 0.95f,
    )
}

private fun DrawScope.drawBuddyAppendages(
    shape: BuddyShape,
    s: Float,
    earAndStemColor: Color,
    accentColor: Color,
    antennaTipColor: Color,
    amberColor: Color,
    leftEarDeg: Float,
    rightEarDeg: Float,
    antennaDeg: Float,
    isWaitingApproval: Boolean,
) {
    when (shape) {
        BuddyShape.CLASSIC -> {
            // Side oval ears
            rotate(degrees = leftEarDeg, pivot = Offset(31f * s, 66f * s)) {
                drawOval(
                    color = earAndStemColor,
                    topLeft = Offset((25f - 7.5f) * s, (66f - 11.5f) * s),
                    size = Size(15f * s, 23f * s),
                )
            }
            rotate(degrees = rightEarDeg, pivot = Offset(89f * s, 66f * s)) {
                drawOval(
                    color = earAndStemColor,
                    topLeft = Offset((95f - 7.5f) * s, (66f - 11.5f) * s),
                    size = Size(15f * s, 23f * s),
                )
            }
            // Top antenna with gentle sway
            rotate(degrees = antennaDeg, pivot = Offset(60f * s, 33f * s)) {
                drawLine(
                    color = earAndStemColor,
                    start = Offset(60f * s, 33f * s),
                    end = Offset(60f * s, 20f * s),
                    strokeWidth = 3.2f * s,
                    cap = StrokeCap.Round,
                )
                drawCircle(
                    color = antennaTipColor,
                    radius = 5.2f * s,
                    center = Offset(60f * s, 16.5f * s),
                )
            }
        }

        BuddyShape.CIRCLE -> {
            // Pure plump orb: sleek short top sprout/antenna so the circular silhouette shines
            rotate(degrees = antennaDeg * 1.15f, pivot = Offset(60f * s, 28f * s)) {
                drawLine(
                    color = earAndStemColor,
                    start = Offset(60f * s, 29f * s),
                    end = Offset(60f * s, 19f * s),
                    strokeWidth = 3.0f * s,
                    cap = StrokeCap.Round,
                )
                drawCircle(
                    color = antennaTipColor,
                    radius = 4.6f * s,
                    center = Offset(60f * s, 16f * s),
                )
            }
        }

        BuddyShape.DIAMOND -> {
            // Mini floating facet-ears on upper slopes
            rotate(degrees = leftEarDeg * 0.7f, pivot = Offset(38f * s, 43f * s)) {
                val leftFacet = Path().apply {
                    moveTo(27f * s, 37f * s)
                    lineTo(36f * s, 32f * s)
                    lineTo(39f * s, 45f * s)
                    lineTo(29f * s, 48f * s)
                    close()
                }
                drawPath(leftFacet, color = earAndStemColor)
            }
            rotate(degrees = rightEarDeg * 0.7f, pivot = Offset(82f * s, 43f * s)) {
                val rightFacet = Path().apply {
                    moveTo(93f * s, 37f * s)
                    lineTo(84f * s, 32f * s)
                    lineTo(81f * s, 45f * s)
                    lineTo(91f * s, 48f * s)
                    close()
                }
                drawPath(rightFacet, color = earAndStemColor)
            }
            // Mini diamond gem tip on top
            rotate(degrees = antennaDeg, pivot = Offset(60f * s, 24f * s)) {
                drawLine(
                    color = earAndStemColor,
                    start = Offset(60f * s, 25f * s),
                    end = Offset(60f * s, 17f * s),
                    strokeWidth = 2.8f * s,
                    cap = StrokeCap.Round,
                )
                val gemTip = Path().apply {
                    moveTo(60f * s, 10f * s)
                    lineTo(65f * s, 15f * s)
                    lineTo(60f * s, 20f * s)
                    lineTo(55f * s, 15f * s)
                    close()
                }
                drawPath(gemTip, color = antennaTipColor)
            }
        }

        BuddyShape.TRIANGLE -> {
            // Small side cheek-fins near the lower-middle sides
            rotate(degrees = leftEarDeg * 0.8f, pivot = Offset(32f * s, 72f * s)) {
                drawOval(
                    color = earAndStemColor,
                    topLeft = Offset(19f * s, 64f * s),
                    size = Size(13f * s, 17f * s),
                )
            }
            rotate(degrees = rightEarDeg * 0.8f, pivot = Offset(88f * s, 72f * s)) {
                drawOval(
                    color = earAndStemColor,
                    topLeft = Offset(88f * s, 64f * s),
                    size = Size(13f * s, 17f * s),
                )
            }
            // Cute top pom antenna right at triangle apex
            rotate(degrees = antennaDeg * 1.1f, pivot = Offset(60f * s, 25f * s)) {
                drawLine(
                    color = earAndStemColor,
                    start = Offset(60f * s, 26f * s),
                    end = Offset(60f * s, 17.5f * s),
                    strokeWidth = 3.0f * s,
                    cap = StrokeCap.Round,
                )
                drawCircle(
                    color = antennaTipColor,
                    radius = 4.8f * s,
                    center = Offset(60f * s, 14.5f * s),
                )
            }
        }

        BuddyShape.CUBE -> {
            // Retro square-rounded robotic side knobs/headphones
            rotate(degrees = leftEarDeg * 0.6f, pivot = Offset(24f * s, 66f * s)) {
                drawRoundRect(
                    color = earAndStemColor,
                    topLeft = Offset(14.5f * s, 56f * s),
                    size = Size(11f * s, 20f * s),
                    cornerRadius = CornerRadius(4.5f * s, 4.5f * s),
                )
            }
            rotate(degrees = rightEarDeg * 0.6f, pivot = Offset(96f * s, 66f * s)) {
                drawRoundRect(
                    color = earAndStemColor,
                    topLeft = Offset(94.5f * s, 56f * s),
                    size = Size(11f * s, 20f * s),
                    cornerRadius = CornerRadius(4.5f * s, 4.5f * s),
                )
            }
            // Twin playful retro antennas
            rotate(degrees = antennaDeg - 3f, pivot = Offset(46f * s, 31f * s)) {
                drawLine(
                    color = earAndStemColor,
                    start = Offset(46f * s, 31f * s),
                    end = Offset(41f * s, 19.5f * s),
                    strokeWidth = 3.0f * s,
                    cap = StrokeCap.Round,
                )
                drawCircle(
                    color = antennaTipColor,
                    radius = 4.2f * s,
                    center = Offset(40f * s, 16.5f * s),
                )
            }
            rotate(degrees = antennaDeg + 3f, pivot = Offset(74f * s, 31f * s)) {
                drawLine(
                    color = earAndStemColor,
                    start = Offset(74f * s, 31f * s),
                    end = Offset(79f * s, 19.5f * s),
                    strokeWidth = 3.0f * s,
                    cap = StrokeCap.Round,
                )
                drawCircle(
                    color = antennaTipColor,
                    radius = 4.2f * s,
                    center = Offset(80f * s, 16.5f * s),
                )
            }
        }

        BuddyShape.HEX -> {
            // Sleek angled side ear pods
            rotate(degrees = leftEarDeg * 0.7f, pivot = Offset(24f * s, 66f * s)) {
                drawRoundRect(
                    color = earAndStemColor,
                    topLeft = Offset(13.5f * s, 57f * s),
                    size = Size(11f * s, 18f * s),
                    cornerRadius = CornerRadius(5f * s, 5f * s),
                )
            }
            rotate(degrees = rightEarDeg * 0.7f, pivot = Offset(96f * s, 66f * s)) {
                drawRoundRect(
                    color = earAndStemColor,
                    topLeft = Offset(95.5f * s, 57f * s),
                    size = Size(11f * s, 18f * s),
                    cornerRadius = CornerRadius(5f * s, 5f * s),
                )
            }
            // Top hex-tip antenna
            rotate(degrees = antennaDeg, pivot = Offset(60f * s, 30f * s)) {
                drawLine(
                    color = earAndStemColor,
                    start = Offset(60f * s, 30f * s),
                    end = Offset(60f * s, 19.5f * s),
                    strokeWidth = 3.0f * s,
                    cap = StrokeCap.Round,
                )
                val miniHex = buildRoundedPolygonPath(
                    points = (0 until 6).map { i ->
                        val angle = Math.toRadians(i * 60.0)
                        Offset(
                            (60f + 5.2f * cos(angle).toFloat()) * s,
                            (15.5f + 5.2f * sin(angle).toFloat()) * s,
                        )
                    },
                    cornerRadius = 1.6f * s,
                )
                drawPath(miniHex, color = antennaTipColor)
            }
        }

        BuddyShape.CLOUD -> {
            // Cute floating little raindrop/halo-free bubble dot above cloud
            rotate(degrees = antennaDeg * 1.2f, pivot = Offset(60f * s, 32f * s)) {
                drawCircle(
                    color = antennaTipColor,
                    radius = 4.6f * s,
                    center = Offset(60f * s, 17f * s),
                )
            }
        }

        BuddyShape.CAT -> {
            // Pointy rounded cat ears deeply anchored inside the head interior so no gap can ever
            // open during bob, tilt, ear wiggle, or squash-and-stretch.
            val clampedLeftDeg = (leftEarDeg * 0.42f).coerceIn(-10f, 10f)
            val clampedRightDeg = (rightEarDeg * 0.42f).coerceIn(-10f, 10f)
            rotate(degrees = clampedLeftDeg, pivot = Offset(42f * s, 52f * s)) {
                val leftOuter = Path().apply {
                    moveTo(28.5f * s, 62f * s)
                    cubicTo(26.8f * s, 48f * s, 26.8f * s, 29f * s, 32.5f * s, 21.5f * s)
                    quadraticTo(37.5f * s, 17.5f * s, 43.5f * s, 25.5f * s)
                    lineTo(54f * s, 48f * s)
                    lineTo(42f * s, 62f * s)
                    close()
                }
                val leftInner = Path().apply {
                    moveTo(32.5f * s, 49f * s)
                    quadraticTo(31.5f * s, 32f * s, 35.5f * s, 27.5f * s)
                    quadraticTo(38.0f * s, 25.8f * s, 41.2f * s, 30.8f * s)
                    lineTo(48f * s, 46f * s)
                    close()
                }
                drawPath(leftOuter, color = accentColor)
                drawPath(leftInner, color = earAndStemColor)
            }
            rotate(degrees = clampedRightDeg, pivot = Offset(78f * s, 52f * s)) {
                val rightOuter = Path().apply {
                    moveTo(91.5f * s, 62f * s)
                    cubicTo(93.2f * s, 48f * s, 93.2f * s, 29f * s, 87.5f * s, 21.5f * s)
                    quadraticTo(82.5f * s, 17.5f * s, 76.5f * s, 25.5f * s)
                    lineTo(66f * s, 48f * s)
                    lineTo(78f * s, 62f * s)
                    close()
                }
                val rightInner = Path().apply {
                    moveTo(87.5f * s, 49f * s)
                    quadraticTo(88.5f * s, 32f * s, 84.5f * s, 27.5f * s)
                    quadraticTo(82.0f * s, 25.8f * s, 78.8f * s, 30.8f * s)
                    lineTo(72f * s, 46f * s)
                    close()
                }
                drawPath(rightOuter, color = accentColor)
                drawPath(rightInner, color = earAndStemColor)
            }
            if (isWaitingApproval) {
                // Clear amber attention indicator perched between the cat ears
                drawCircle(
                    color = amberColor,
                    radius = 4.6f * s,
                    center = Offset(60f * s, 23f * s),
                )
            }
        }
    }
}

private fun buildBuddyBodyPath(shape: BuddyShape, s: Float): Path = when (shape) {
    BuddyShape.CLASSIC -> Path().apply {
        moveTo(60f * s, 31f * s)
        cubicTo(85f * s, 31f * s, 97f * s, 44f * s, 97f * s, 67f * s)
        cubicTo(97f * s, 89f * s, 82f * s, 103f * s, 60f * s, 103f * s)
        cubicTo(38f * s, 103f * s, 23f * s, 89f * s, 23f * s, 67f * s)
        cubicTo(23f * s, 44f * s, 35f * s, 31f * s, 60f * s, 31f * s)
        close()
    }

    BuddyShape.CIRCLE -> Path().apply {
        addOval(
            Rect(
                left = 22f * s,
                top = 27f * s,
                right = 98f * s,
                bottom = 103f * s,
            ),
        )
    }

    BuddyShape.DIAMOND -> buildRoundedPolygonPath(
        points = listOf(
            Offset(60f * s, 22f * s),
            Offset(103f * s, 65f * s),
            Offset(60f * s, 108f * s),
            Offset(17f * s, 65f * s),
        ),
        cornerRadius = 15f * s,
    )

    BuddyShape.TRIANGLE -> Path().apply {
        // Plump, soft-cornered onigiri-prism triangle so the face sits comfortably inside
        moveTo(60f * s, 23f * s)
        cubicTo(72f * s, 23f * s, 99f * s, 68f * s, 101f * s, 86f * s)
        cubicTo(102.5f * s, 97.5f * s, 93f * s, 103f * s, 80f * s, 103f * s)
        lineTo(40f * s, 103f * s)
        cubicTo(27f * s, 103f * s, 17.5f * s, 97.5f * s, 19f * s, 86f * s)
        cubicTo(21f * s, 68f * s, 48f * s, 23f * s, 60f * s, 23f * s)
        close()
    }

    BuddyShape.CUBE -> Path().apply {
        addRoundRect(
            RoundRect(
                left = 22f * s,
                top = 30f * s,
                right = 98f * s,
                bottom = 102f * s,
                cornerRadius = CornerRadius(20f * s, 20f * s),
            ),
        )
    }

    BuddyShape.HEX -> buildRoundedPolygonPath(
        points = listOf(
            Offset(39f * s, 29f * s),
            Offset(81f * s, 29f * s),
            Offset(101f * s, 66f * s),
            Offset(81f * s, 103f * s),
            Offset(39f * s, 103f * s),
            Offset(19f * s, 66f * s),
        ),
        cornerRadius = 12f * s,
    )

    BuddyShape.CLOUD -> Path().apply {
        // Continuous fluffy 6-puff mochi-cloud silhouette
        moveTo(41f * s, 38f * s)
        cubicTo(45f * s, 26f * s, 75f * s, 26f * s, 79f * s, 38f * s)
        cubicTo(93f * s, 37f * s, 102f * s, 48f * s, 97f * s, 61f * s)
        cubicTo(105f * s, 71f * s, 101f * s, 89f * s, 87f * s, 94f * s)
        cubicTo(80f * s, 102f * s, 67f * s, 103f * s, 60f * s, 99f * s)
        cubicTo(53f * s, 103f * s, 40f * s, 102f * s, 33f * s, 94f * s)
        cubicTo(19f * s, 89f * s, 15f * s, 71f * s, 23f * s, 61f * s)
        cubicTo(18f * s, 48f * s, 27f * s, 37f * s, 41f * s, 38f * s)
        close()
    }

    BuddyShape.CAT -> Path().apply {
        moveTo(60f * s, 37f * s)
        cubicTo(84f * s, 37f * s, 97f * s, 49f * s, 97f * s, 70f * s)
        cubicTo(97f * s, 91f * s, 82f * s, 103f * s, 60f * s, 103f * s)
        cubicTo(38f * s, 103f * s, 23f * s, 91f * s, 23f * s, 70f * s)
        cubicTo(23f * s, 49f * s, 36f * s, 37f * s, 60f * s, 37f * s)
        close()
    }
}

private fun buildRoundedPolygonPath(
    points: List<Offset>,
    cornerRadius: Float,
): Path = Path().apply {
    val n = points.size
    if (n < 3) return@apply
    for (i in 0 until n) {
        val prev = points[(i - 1 + n) % n]
        val curr = points[i]
        val next = points[(i + 1) % n]

        val v1x = prev.x - curr.x
        val v1y = prev.y - curr.y
        val len1 = kotlin.math.hypot(v1x.toDouble(), v1y.toDouble()).toFloat().coerceAtLeast(1f)
        val r1 = minOf(cornerRadius, len1 * 0.45f)

        val v2x = next.x - curr.x
        val v2y = next.y - curr.y
        val len2 = kotlin.math.hypot(v2x.toDouble(), v2y.toDouble()).toFloat().coerceAtLeast(1f)
        val r2 = minOf(cornerRadius, len2 * 0.45f)

        val startX = curr.x + v1x / len1 * r1
        val startY = curr.y + v1y / len1 * r1
        val endX = curr.x + v2x / len2 * r2
        val endY = curr.y + v2y / len2 * r2

        if (i == 0) {
            moveTo(startX, startY)
        } else {
            lineTo(startX, startY)
        }
        quadraticTo(curr.x, curr.y, endX, endY)
    }
    close()
}

private fun DrawScope.drawBuddyEyes(
    mood: BuddyMood,
    s: Float,
    ledColor: Color,
    blinkScaleY: Float,
) {
    when (mood) {
        BuddyMood.IDLE, BuddyMood.THINKING, BuddyMood.SPEAKING -> {
            scale(scaleX = 1f, scaleY = blinkScaleY, pivot = Offset(60f * s, 65f * s)) {
                drawRoundRect(
                    color = ledColor,
                    topLeft = Offset(44f * s, 59f * s),
                    size = Size(8f * s, 12f * s),
                    cornerRadius = CornerRadius(4f * s, 4f * s),
                )
                drawRoundRect(
                    color = ledColor,
                    topLeft = Offset(68f * s, 59f * s),
                    size = Size(8f * s, 12f * s),
                    cornerRadius = CornerRadius(4f * s, 4f * s),
                )
            }
        }

        BuddyMood.LISTENING, BuddyMood.WAITING_APPROVAL -> {
            scale(scaleX = 1f, scaleY = blinkScaleY, pivot = Offset(60f * s, 64.5f * s)) {
                drawRoundRect(
                    color = ledColor,
                    topLeft = Offset(43f * s, 57f * s),
                    size = Size(10f * s, 15f * s),
                    cornerRadius = CornerRadius(5f * s, 5f * s),
                )
                drawRoundRect(
                    color = ledColor,
                    topLeft = Offset(67f * s, 57f * s),
                    size = Size(10f * s, 15f * s),
                    cornerRadius = CornerRadius(5f * s, 5f * s),
                )
            }
            if (mood == BuddyMood.WAITING_APPROVAL) {
                val browStroke = Stroke(
                    width = 2f * s,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                )
                val leftBrow = Path().apply {
                    moveTo(43f * s, 53.5f * s)
                    quadraticTo(48f * s, 50.9f * s, 53f * s, 53.5f * s)
                }
                val rightBrow = Path().apply {
                    moveTo(67f * s, 53.5f * s)
                    quadraticTo(72f * s, 50.9f * s, 77f * s, 53.5f * s)
                }
                drawPath(leftBrow, color = ledColor, style = browStroke)
                drawPath(rightBrow, color = ledColor, style = browStroke)
            }
        }

        BuddyMood.USING_TOOL -> {
            drawRoundRect(
                color = ledColor,
                topLeft = Offset(43f * s, 63f * s),
                size = Size(10f * s, 5f * s),
                cornerRadius = CornerRadius(2.5f * s, 2.5f * s),
            )
            drawRoundRect(
                color = ledColor,
                topLeft = Offset(67f * s, 63f * s),
                size = Size(10f * s, 5f * s),
                cornerRadius = CornerRadius(2.5f * s, 2.5f * s),
            )
        }

        BuddyMood.HAPPY -> {
            val arcStroke = Stroke(
                width = 3f * s,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            )
            val leftArc = Path().apply {
                moveTo(43f * s, 67f * s)
                quadraticTo(48f * s, 60.5f * s, 53f * s, 67f * s)
            }
            val rightArc = Path().apply {
                moveTo(67f * s, 67f * s)
                quadraticTo(72f * s, 60.5f * s, 77f * s, 67f * s)
            }
            drawPath(leftArc, color = ledColor, style = arcStroke)
            drawPath(rightArc, color = ledColor, style = arcStroke)
        }

        BuddyMood.SLEEPING -> {
            val sleepStroke = Stroke(
                width = 2.6f * s,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            )
            val leftClosed = Path().apply {
                moveTo(43f * s, 65f * s)
                quadraticTo(48f * s, 69f * s, 53f * s, 65f * s)
            }
            val rightClosed = Path().apply {
                moveTo(67f * s, 65f * s)
                quadraticTo(72f * s, 69f * s, 77f * s, 65f * s)
            }
            drawPath(leftClosed, color = ledColor, style = sleepStroke)
            drawPath(rightClosed, color = ledColor, style = sleepStroke)
        }
    }
}

private fun DrawScope.drawBuddyMouth(
    mood: BuddyMood,
    s: Float,
    ledColor: Color,
    speakingAmplitude: Float,
) {
    when (mood) {
        BuddyMood.IDLE, BuddyMood.LISTENING -> {
            val mouthPath = Path().apply {
                moveTo(55.5f * s, 77f * s)
                quadraticTo(60f * s, 80.2f * s, 64.5f * s, 77f * s)
            }
            drawPath(
                path = mouthPath,
                color = ledColor,
                style = Stroke(width = 2.3f * s, cap = StrokeCap.Round),
            )
        }

        BuddyMood.THINKING -> {
            drawLine(
                color = ledColor,
                start = Offset(57f * s, 78f * s),
                end = Offset(63.5f * s, 78f * s),
                strokeWidth = 2.3f * s,
                cap = StrokeCap.Round,
            )
        }

        BuddyMood.USING_TOOL -> {
            drawLine(
                color = ledColor,
                start = Offset(56f * s, 77.5f * s),
                end = Offset(64f * s, 77.5f * s),
                strokeWidth = 2.3f * s,
                cap = StrokeCap.Round,
            )
        }

        BuddyMood.WAITING_APPROVAL -> {
            drawOval(
                color = ledColor,
                topLeft = Offset((60f - 2.3f) * s, (78f - 2.7f) * s),
                size = Size(4.6f * s, 5.4f * s),
            )
        }

        BuddyMood.SPEAKING -> {
            val mouthRy = (1.3f + speakingAmplitude * 3.8f) * s
            drawOval(
                color = ledColor,
                topLeft = Offset((60f - 5f) * s, 77.5f * s - mouthRy),
                size = Size(10f * s, mouthRy * 2f),
            )
        }

        BuddyMood.HAPPY -> {
            val smilePath = Path().apply {
                moveTo(54f * s, 75f * s)
                lineTo(66f * s, 75f * s)
                arcTo(
                    rect = Rect(54f * s, 69.5f * s, 66f * s, 80.5f * s),
                    startAngleDegrees = 0f,
                    sweepAngleDegrees = 180f,
                    forceMoveTo = false,
                )
                close()
            }
            drawPath(path = smilePath, color = ledColor)
        }

        BuddyMood.SLEEPING -> {
            val sleepMouth = Path().apply {
                moveTo(57.5f * s, 78f * s)
                quadraticTo(60f * s, 79.4f * s, 62.5f * s, 78f * s)
            }
            drawPath(
                path = sleepMouth,
                color = ledColor,
                style = Stroke(width = 2f * s, cap = StrokeCap.Round),
            )
        }
    }
}

private fun DrawScope.drawMoodAccessories(
    mood: BuddyMood,
    s: Float,
    highlightColor: Color,
    holeColor: Color,
    gearDeg: Float,
    sleepZBob: Float,
) {
    when (mood) {
        BuddyMood.THINKING -> {
            drawCircle(
                color = highlightColor,
                radius = 2.6f * s,
                center = Offset(85f * s, 31f * s),
            )
            drawCircle(
                color = highlightColor,
                radius = 3.8f * s,
                center = Offset(93f * s, 23f * s),
            )
        }

        BuddyMood.USING_TOOL -> {
            val gearCenter = Offset(96f * s, 32f * s)
            rotate(degrees = gearDeg, pivot = gearCenter) {
                val gearPath = buildGearPath(
                    center = gearCenter,
                    innerR = 6.2f * s,
                    outerR = 8.4f * s,
                )
                drawPath(path = gearPath, color = highlightColor)
                drawCircle(
                    color = holeColor,
                    radius = 2.4f * s,
                    center = gearCenter,
                )
            }
        }

        BuddyMood.SLEEPING -> {
            translate(left = 0f, top = sleepZBob * s) {
                val zPath = Path().apply {
                    moveTo(86f * s, 22f * s)
                    lineTo(92.5f * s, 22f * s)
                    lineTo(86f * s, 29.5f * s)
                    lineTo(92.5f * s, 29.5f * s)
                }
                drawPath(
                    path = zPath,
                    color = highlightColor,
                    style = Stroke(
                        width = 2.2f * s,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            }
        }

        else -> Unit
    }
}

private class BuddyAnimationState(
    val scaleX: () -> Float,
    val scaleY: () -> Float,
    val swayDeg: () -> Float,
    val bobY: () -> Float,
    val hopY: State<Float>,
    val leftEarDeg: State<Float>,
    val rightEarDeg: State<Float>,
    val idleEarTwitch: State<Float>,
    val blinkScaleY: State<Float>,
    val gazeX: State<Float>,
    val gazeY: State<Float>,
    val antennaDeg: () -> Float,
    val gearDeg: () -> Float,
    val speakingAmplitude: () -> Float,
    val sleepZBob: () -> Float,
    val workEnterProgress: State<Float>,
    val workingStyle: BuddyWorkingStyle,
    val workClockSec: () -> Float,
    val thinkingStyle: BuddyThinkingStyle,
    val thinkClockSec: () -> Float,
    val idleMicroMode: BuddyIdleMicroMode,
    val idleBridgeElapsedMs: State<Float>,
)

private val STATIC_FLOAT_ZERO = object : State<Float> {
    override val value: Float = 0f
}
private val STATIC_FLOAT_ONE = object : State<Float> {
    override val value: Float = 1f
}
private val STATIC_FLOAT_NEG_ONE = object : State<Float> {
    override val value: Float = -1f
}

private val STATIC_BUDDY_ANIM_STATE = BuddyAnimationState(
    scaleX = { 1f },
    scaleY = { 1f },
    swayDeg = { 0f },
    bobY = { 0f },
    hopY = STATIC_FLOAT_ZERO,
    leftEarDeg = STATIC_FLOAT_ZERO,
    rightEarDeg = STATIC_FLOAT_ZERO,
    idleEarTwitch = STATIC_FLOAT_ZERO,
    blinkScaleY = STATIC_FLOAT_ONE,
    gazeX = STATIC_FLOAT_ZERO,
    gazeY = STATIC_FLOAT_ZERO,
    antennaDeg = { 0f },
    gearDeg = { 0f },
    speakingAmplitude = { 0f },
    sleepZBob = { 0f },
    workEnterProgress = STATIC_FLOAT_ZERO,
    workingStyle = BuddyWorkingStyle.CLASSIC_GEAR,
    workClockSec = { 0f },
    thinkingStyle = BuddyThinkingStyle.CLASSIC_THINKING,
    thinkClockSec = { 0f },
    idleMicroMode = BuddyIdleMicroMode.CLASSIC_LIVING_IDLE,
    idleBridgeElapsedMs = STATIC_FLOAT_NEG_ONE,
)

@Composable
private fun rememberBuddyAnimationState(
    mood: BuddyMood,
    micAmplitude: Float,
    reducedMotion: Boolean,
    seedKey: String,
): BuddyAnimationState {
    val clampedAmp = micAmplitude.coerceIn(0f, 1f)
    val timing = remember(seedKey) { computeBuddyTimingProfile(seedKey) }

    // Lock ONE of all 9 WORKING styles for the entire duration of each working turn
    // (never swaps mid-turn across THINKING <-> USING_TOOL <-> SPEAKING; picks a fresh style next turn).
    val workingTurnLocker = remember(seedKey) {
        val initialIdx = abs(timing.seedInt) % BuddyWorkingStyle.entries.size
        BuddyWorkingTurnLocker(initialStyle = BuddyWorkingStyle.entries[initialIdx])
    }
    var activeWorkingStyle by remember(seedKey) { mutableStateOf(workingTurnLocker.activeStyle) }
    val workEnterAnim = remember(seedKey) { Animatable(if (mood == BuddyMood.USING_TOOL) 1f else 0f) }

    // Lock ONE of all 5 prop-free THINKING styles for each thinking turn (zero mid-turn swapping).
    val thinkingTurnLocker = remember(seedKey) {
        val initialIdx = abs(timing.seedInt xor 0x3D17) % BuddyThinkingStyle.entries.size
        BuddyThinkingTurnLocker(initialStyle = BuddyThinkingStyle.entries[initialIdx])
    }
    var activeThinkingStyle by remember(seedKey) { mutableStateOf(thinkingTurnLocker.activeStyle) }

    LaunchedEffect(mood, reducedMotion) {
        activeWorkingStyle = workingTurnLocker.onMood(mood)
        activeThinkingStyle = thinkingTurnLocker.onMood(mood)
        if (mood == BuddyMood.USING_TOOL) {
            if (reducedMotion) {
                workEnterAnim.snapTo(1f)
            } else {
                workEnterAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.68f, stiffness = 220f),
                )
            }
        } else {
            if (reducedMotion) {
                workEnterAnim.snapTo(0f)
            } else {
                workEnterAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                )
            }
        }
    }

    // Seamless 3-minute (180s) IDLE loop cadence across the 4 clean IDLE micro-behaviors with a
    // 750ms organic blink-bridge transition (0..350ms smoothstep to neutral + cozy blink ->
    // invisible swap at 350ms -> 350..750ms damped spring exhale & reopen).
    var activeIdleMicroMode by remember(seedKey) { mutableStateOf(BuddyIdleMicroMode.CLASSIC_LIVING_IDLE) }
    val idleBridgeAnim = remember(seedKey) { Animatable(-1f) }
    LaunchedEffect(mood, reducedMotion, seedKey) {
        if (mood != BuddyMood.IDLE || reducedMotion) {
            activeIdleMicroMode = BuddyIdleMicroMode.CLASSIC_LIVING_IDLE
            idleBridgeAnim.snapTo(-1f)
            return@LaunchedEffect
        }
        val rng = Random(timing.seedInt xor 0x2B71)
        idleBridgeAnim.snapTo(-1f)
        // Stagger the first 3-min transition slightly across Buddies so avatars never blink in lockstep
        delay(IDLE_LOOP_CADENCE_MS + rng.nextLong(15_000L))
        while (true) {
            val next = BuddyDelightRandomizer.nextIdleMicroMode(activeIdleMicroMode, rng)
            idleBridgeAnim.snapTo(0f)
            idleBridgeAnim.animateTo(
                targetValue = IDLE_BLINK_BRIDGE_MIDPOINT_MS.toFloat(),
                animationSpec = tween(
                    durationMillis = IDLE_BLINK_BRIDGE_MIDPOINT_MS.toInt(),
                    easing = LinearEasing,
                ),
            )
            activeIdleMicroMode = next
            idleBridgeAnim.animateTo(
                targetValue = IDLE_BLINK_BRIDGE_TOTAL_MS.toFloat(),
                animationSpec = tween(
                    durationMillis = (IDLE_BLINK_BRIDGE_TOTAL_MS - IDLE_BLINK_BRIDGE_MIDPOINT_MS).toInt(),
                    easing = LinearEasing,
                ),
            )
            idleBridgeAnim.snapTo(-1f)
            delay(IDLE_LOOP_CADENCE_MS)
        }
    }

    val targetLeftEar = when (mood) {
        BuddyMood.LISTENING -> 14f
        BuddyMood.HAPPY -> 22f
        BuddyMood.SLEEPING -> -18f
        else -> 0f
    }
    val targetRightEarBase = when (mood) {
        BuddyMood.LISTENING -> -14f
        BuddyMood.HAPPY -> -22f
        BuddyMood.SLEEPING -> 18f
        BuddyMood.WAITING_APPROVAL -> -34f
        else -> 0f
    }

    val leftEarState = animateFloatAsState(
        targetValue = targetLeftEar,
        animationSpec = if (reducedMotion) snap() else tween(420, easing = FastOutSlowInEasing),
        label = "leftEar",
    )
    val rightEarBaseState = animateFloatAsState(
        targetValue = targetRightEarBase,
        animationSpec = if (reducedMotion) snap() else tween(420, easing = FastOutSlowInEasing),
        label = "rightEar",
    )
    val micScaleState = animateFloatAsState(
        targetValue = if (mood == BuddyMood.LISTENING) 1f + clampedAmp * 0.06f else 1f,
        animationSpec = if (reducedMotion) snap() else tween(90, easing = LinearEasing),
        label = "micScale",
    )

    val hopAnim = remember { Animatable(0f) }
    LaunchedEffect(mood, reducedMotion) {
        if (mood == BuddyMood.HAPPY && !reducedMotion) {
            hopAnim.snapTo(-10f)
            hopAnim.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.5f, stiffness = 380f),
            )
        } else {
            hopAnim.snapTo(0f)
        }
    }

    if (reducedMotion) {
        val zeroState = remember { mutableFloatStateOf(0f) }
        val oneState = remember { mutableFloatStateOf(1f) }
        return BuddyAnimationState(
            scaleX = { if (mood == BuddyMood.LISTENING) micScaleState.value else 1f },
            scaleY = { if (mood == BuddyMood.LISTENING) micScaleState.value else 1f },
            swayDeg = { 0f },
            bobY = { 0f },
            hopY = zeroState,
            leftEarDeg = leftEarState,
            rightEarDeg = rightEarBaseState,
            idleEarTwitch = zeroState,
            blinkScaleY = oneState,
            gazeX = zeroState,
            gazeY = zeroState,
            antennaDeg = { 0f },
            gearDeg = { 0f },
            speakingAmplitude = { if (mood == BuddyMood.SPEAKING) maxOf(clampedAmp, 0.55f) else 0f },
            sleepZBob = { 0f },
            workEnterProgress = workEnterAnim.asState(),
            workingStyle = activeWorkingStyle,
            workClockSec = { 0f },
            thinkingStyle = activeThinkingStyle,
            thinkClockSec = { 0f },
            idleMicroMode = BuddyIdleMicroMode.BREATHE_DOUBLE_BLINK,
            idleBridgeElapsedMs = idleBridgeAnim.asState(),
        )
    }

    // Independent organic blinking (variable intervals + occasional double-blink)
    val blinkAnim = remember(seedKey) { Animatable(1f) }
    val shouldBlink = mood == BuddyMood.IDLE ||
        mood == BuddyMood.LISTENING ||
        mood == BuddyMood.THINKING ||
        mood == BuddyMood.WAITING_APPROVAL ||
        mood == BuddyMood.SPEAKING

    LaunchedEffect(mood, seedKey, shouldBlink) {
        blinkAnim.snapTo(1f)
        if (!shouldBlink) return@LaunchedEffect
        val rng = Random(timing.seedInt xor mood.ordinal.shl(16) xor 0x51A7)
        delay(timing.initialBlinkDelayMs)
        while (true) {
            blinkAnim.animateTo(0.08f, animationSpec = tween(72, easing = FastOutSlowInEasing))
            blinkAnim.animateTo(1f, animationSpec = tween(92, easing = FastOutSlowInEasing))
            if (rng.nextFloat() < 0.18f) {
                delay(110L + rng.nextLong(70L))
                blinkAnim.animateTo(0.08f, animationSpec = tween(65, easing = FastOutSlowInEasing))
                blinkAnim.animateTo(1f, animationSpec = tween(88, easing = FastOutSlowInEasing))
            }
            val span = (timing.maxBlinkIntervalMs - timing.minBlinkIntervalMs).coerceAtLeast(400L)
            delay(timing.minBlinkIntervalMs + rng.nextLong(span))
        }
    }

    // Independent organic looking-around (side glances, curious tilts, occasional ear perks)
    val gazeXAnim = remember(seedKey) { Animatable(0f) }
    val gazeYAnim = remember(seedKey) { Animatable(0f) }
    val idleEarTwitchAnim = remember(seedKey) { Animatable(0f) }

    LaunchedEffect(mood, seedKey) {
        val rng = Random(timing.seedInt xor mood.ordinal.shl(8) xor 0x3C9E)
        val canLookAround = mood == BuddyMood.IDLE ||
            mood == BuddyMood.THINKING ||
            mood == BuddyMood.LISTENING ||
            mood == BuddyMood.SPEAKING
        if (!canLookAround) {
            launch { gazeXAnim.animateTo(0f, tween(220, easing = FastOutSlowInEasing)) }
            launch { gazeYAnim.animateTo(0f, tween(220, easing = FastOutSlowInEasing)) }
            launch { idleEarTwitchAnim.animateTo(0f, tween(180, easing = FastOutSlowInEasing)) }
            return@LaunchedEffect
        }

        delay(timing.initialGazeDelayMs)
        var lastDir = 0
        while (true) {
            val (targetX, targetY) = when (mood) {
                BuddyMood.IDLE -> {
                    val roll = rng.nextFloat()
                    when {
                        roll < 0.30f -> {
                            // Look back to center
                            lastDir = 0
                            0f to 0f
                        }
                        roll < 0.65f -> {
                            // Glance left or right (prefer alternating sides)
                            val dir = if (lastDir == 0) {
                                if (rng.nextBoolean()) 1 else -1
                            } else {
                                -lastDir
                            }
                            lastDir = dir
                            val mag = 2.1f + rng.nextFloat() * 1.6f
                            val yDrift = (rng.nextFloat() - 0.55f) * 1.6f
                            (dir * mag) to yDrift
                        }
                        roll < 0.85f -> {
                            // Curious look slightly up-left or up-right
                            val dir = if (rng.nextBoolean()) 1 else -1
                            lastDir = dir
                            (dir * (1.5f + rng.nextFloat() * 1.4f)) to (-1.3f - rng.nextFloat() * 0.7f)
                        }
                        else -> {
                            // Soft downward peek
                            lastDir = 0
                            ((rng.nextFloat() - 0.5f) * 1.8f) to (0.9f + rng.nextFloat() * 0.6f)
                        }
                    }
                }
                BuddyMood.THINKING -> {
                    val dir = if (lastDir <= 0) 1 else -1
                    lastDir = dir
                    (dir * (1.2f + rng.nextFloat() * 1.4f)) to (-0.6f - rng.nextFloat() * 0.7f)
                }
                BuddyMood.LISTENING, BuddyMood.SPEAKING -> {
                    if (rng.nextFloat() < 0.45f) {
                        0f to 0f
                    } else {
                        val dir = if (rng.nextBoolean()) 1 else -1
                        (dir * (0.9f + rng.nextFloat() * 1.1f)) to ((rng.nextFloat() - 0.5f) * 0.9f)
                    }
                }
                BuddyMood.USING_TOOL,
                BuddyMood.WAITING_APPROVAL,
                BuddyMood.HAPPY,
                BuddyMood.SLEEPING,
                -> 0f to 0f
            }

            val moveMs = 260 + rng.nextInt(190)
            val moveSpec = tween<Float>(durationMillis = moveMs, easing = FastOutSlowInEasing)
            launch { gazeXAnim.animateTo(targetX, moveSpec) }
            launch { gazeYAnim.animateTo(targetY, moveSpec) }

            // Occasional cute ear perk when glancing in IDLE
            if (mood == BuddyMood.IDLE && targetX != 0f && rng.nextFloat() < 0.34f) {
                launch {
                    val perk = if (targetX > 0f) 9f else -7f
                    idleEarTwitchAnim.animateTo(perk, tween(170, easing = FastOutSlowInEasing))
                    delay(180L + rng.nextLong(220L))
                    idleEarTwitchAnim.animateTo(0f, tween(260, easing = FastOutSlowInEasing))
                }
            }

            val span = (timing.maxGazeIntervalMs - timing.minGazeIntervalMs).coerceAtLeast(500L)
            val holdMs = if (targetX == 0f && targetY == 0f) {
                timing.minGazeIntervalMs + rng.nextLong(span)
            } else {
                950L + rng.nextLong(1550L)
            }
            delay(holdMs)
        }
    }

    val shouldBreathe = mood == BuddyMood.IDLE || mood == BuddyMood.SPEAKING || mood == BuddyMood.SLEEPING || mood == BuddyMood.HAPPY
    val shouldIdleSway = mood == BuddyMood.IDLE || mood == BuddyMood.LISTENING || mood == BuddyMood.SPEAKING

    val infinite = rememberInfiniteTransition(label = "buddyLoops")

    val breatheDuration = when (mood) {
        BuddyMood.SPEAKING -> (timing.breatheDurationMs * 0.68f).toInt().coerceAtLeast(1800)
        BuddyMood.HAPPY -> (timing.breatheDurationMs * 0.56f).toInt().coerceAtLeast(1200)
        BuddyMood.SLEEPING -> (timing.breatheDurationMs * 1.45f).toInt()
        else -> timing.breatheDurationMs
    }
    val breatheState = if (shouldBreathe) {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = breatheDuration, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
                initialStartOffset = StartOffset(
                    offsetMillis = timing.breatheStartOffsetMs % breatheDuration,
                    offsetType = StartOffsetType.FastForward,
                ),
            ),
            label = "breathe",
        )
    } else {
        null
    }

    val idleSwayState = if (shouldIdleSway) {
        infinite.animateFloat(
            initialValue = -1.6f,
            targetValue = 1.6f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = timing.idleSwayDurationMs, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
                initialStartOffset = StartOffset(
                    offsetMillis = timing.idleSwayStartOffsetMs,
                    offsetType = StartOffsetType.FastForward,
                ),
            ),
            label = "idleSway",
        )
    } else {
        null
    }

    val antennaSwayState = if (mood != BuddyMood.SLEEPING) {
        infinite.animateFloat(
            initialValue = -5.5f,
            targetValue = 5.5f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = timing.antennaDurationMs, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
                initialStartOffset = StartOffset(
                    offsetMillis = timing.antennaStartOffsetMs,
                    offsetType = StartOffsetType.FastForward,
                ),
            ),
            label = "antennaSway",
        )
    } else {
        null
    }

    val thinkSwayState = if (mood == BuddyMood.THINKING) {
        infinite.animateFloat(
            initialValue = -3.2f,
            targetValue = 3.2f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
                initialStartOffset = StartOffset(
                    offsetMillis = timing.idleSwayStartOffsetMs % 3000,
                    offsetType = StartOffsetType.FastForward,
                ),
            ),
            label = "thinkSway",
        )
    } else {
        null
    }

    val workBobState = if (mood == BuddyMood.USING_TOOL) {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = -2.5f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "workBob",
        )
    } else {
        null
    }

    val gearAngleState = if (mood == BuddyMood.USING_TOOL) {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "gearAngle",
        )
    } else {
        null
    }

    val waveAngleState = if (mood == BuddyMood.WAITING_APPROVAL) {
        infinite.animateFloat(
            initialValue = -40f,
            targetValue = -26f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "waveAngle",
        )
    } else {
        null
    }

    val speakPulseState = if (mood == BuddyMood.SPEAKING) {
        infinite.animateFloat(
            initialValue = 0.2f,
            targetValue = 0.85f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "speakPulse",
        )
    } else {
        null
    }

    val sleepZState = if (mood == BuddyMood.SLEEPING) {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = -3.2f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
                initialStartOffset = StartOffset(
                    offsetMillis = timing.breatheStartOffsetMs % 2600,
                    offsetType = StartOffsetType.FastForward,
                ),
            ),
            label = "sleepZ",
        )
    } else {
        null
    }

    val happyBobState = if (mood == BuddyMood.HAPPY) {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = -3.4f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 640, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
                initialStartOffset = StartOffset(
                    offsetMillis = timing.breatheStartOffsetMs % 640,
                    offsetType = StartOffsetType.FastForward,
                ),
            ),
            label = "happyBob",
        )
    } else {
        null
    }

    val happySwayState = if (mood == BuddyMood.HAPPY) {
        infinite.animateFloat(
            initialValue = -4.2f,
            targetValue = 4.2f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 920, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
                initialStartOffset = StartOffset(
                    offsetMillis = timing.idleSwayStartOffsetMs % 920,
                    offsetType = StartOffsetType.FastForward,
                ),
            ),
            label = "happySway",
        )
    } else {
        null
    }

    val happyEarBounceState = if (mood == BuddyMood.HAPPY) {
        infinite.animateFloat(
            initialValue = -5f,
            targetValue = 6f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 540, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "happyEarBounce",
        )
    } else {
        null
    }

    val isWorkClockActive by remember(mood, workEnterAnim) {
        derivedStateOf { mood == BuddyMood.USING_TOOL || workEnterAnim.value > 0.01f }
    }
    val workClockState = if (isWorkClockActive) {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 12f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "workClockSec",
        )
    } else {
        null
    }

    val thinkClockState = if (mood == BuddyMood.THINKING) {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 16f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 16000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
                initialStartOffset = StartOffset(
                    offsetMillis = timing.breatheStartOffsetMs % 16000,
                    offsetType = StartOffsetType.FastForward,
                ),
            ),
            label = "thinkClockSec",
        )
    } else {
        null
    }

    return BuddyAnimationState(
        scaleX = {
            when {
                mood == BuddyMood.LISTENING -> micScaleState.value
                mood == BuddyMood.HAPPY -> 1f + 0.032f * (breatheState?.value ?: 0f)
                shouldBreathe -> 1f + 0.018f * (breatheState?.value ?: 0f)
                else -> 1f
            }
        },
        scaleY = {
            when {
                mood == BuddyMood.LISTENING -> micScaleState.value
                mood == BuddyMood.HAPPY -> 1f + 0.042f * (breatheState?.value ?: 0f)
                shouldBreathe -> 1f + 0.03f * (breatheState?.value ?: 0f)
                else -> 1f
            }
        },
        swayDeg = {
            when (mood) {
                BuddyMood.THINKING -> thinkSwayState?.value ?: 0f
                BuddyMood.HAPPY -> happySwayState?.value ?: 0f
                BuddyMood.IDLE, BuddyMood.LISTENING -> idleSwayState?.value ?: 0f
                BuddyMood.SPEAKING -> (idleSwayState?.value ?: 0f) * 1.15f
                else -> 0f
            }
        },
        bobY = {
            when (mood) {
                BuddyMood.USING_TOOL -> workBobState?.value ?: 0f
                BuddyMood.HAPPY -> happyBobState?.value ?: 0f
                BuddyMood.SPEAKING -> -0.9f * (speakPulseState?.value ?: 0.5f)
                else -> 0f
            }
        },
        hopY = hopAnim.asState(),
        leftEarDeg = leftEarState,
        rightEarDeg = waveAngleState ?: rightEarBaseState,
        idleEarTwitch = happyEarBounceState ?: idleEarTwitchAnim.asState(),
        blinkScaleY = blinkAnim.asState(),
        gazeX = gazeXAnim.asState(),
        gazeY = gazeYAnim.asState(),
        antennaDeg = {
            val sway = antennaSwayState?.value ?: 0f
            when (mood) {
                BuddyMood.WAITING_APPROVAL -> sway * 1.6f
                BuddyMood.HAPPY -> sway * 1.75f
                BuddyMood.SLEEPING -> sway * 0.35f
                BuddyMood.IDLE -> if (activeIdleMicroMode == BuddyIdleMicroMode.EAR_PERK_ANTENNA_SWAY) sway * 1.85f else sway
                else -> sway
            }
        },
        gearDeg = { if (mood == BuddyMood.USING_TOOL) gearAngleState?.value ?: 0f else 0f },
        speakingAmplitude = {
            if (mood == BuddyMood.SPEAKING) {
                if (clampedAmp > 0.02f) clampedAmp else (speakPulseState?.value ?: 0.5f)
            } else {
                0f
            }
        },
        sleepZBob = { if (mood == BuddyMood.SLEEPING) sleepZState?.value ?: 0f else 0f },
        workEnterProgress = workEnterAnim.asState(),
        workingStyle = activeWorkingStyle,
        workClockSec = { workClockState?.value ?: 0f },
        thinkingStyle = activeThinkingStyle,
        thinkClockSec = { thinkClockState?.value ?: 0f },
        idleMicroMode = activeIdleMicroMode,
        idleBridgeElapsedMs = idleBridgeAnim.asState(),
    )
}

private fun buildGearPath(
    center: Offset,
    innerR: Float,
    outerR: Float,
): Path = Path().apply {
    for (i in 0 until 8) {
        val a = i * (Math.PI / 4.0)
        val pts = listOf(
            innerR to (a - 0.36),
            outerR to (a - 0.18),
            outerR to (a + 0.18),
            innerR to (a + 0.36),
        )
        pts.forEachIndexed { j, (r, t) ->
            val x = center.x + (r * cos(t)).toFloat()
            val y = center.y + (r * sin(t)).toFloat()
            if (i == 0 && j == 0) moveTo(x, y) else lineTo(x, y)
        }
    }
    close()
}

/**
 * Duo buddy avatar for Group rooms — two matte buddies overlapped cleanly with distinct
 * silhouettes and independent animation rhythms.
 */
@Composable
fun GroupDuoBuddy(
    primaryAccent: Color,
    secondaryAccent: Color,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    primaryMood: BuddyMood = BuddyMood.IDLE,
    secondaryMood: BuddyMood = BuddyMood.IDLE,
    primaryShape: BuddyShape = BuddyShape.CLASSIC,
    secondaryShape: BuddyShape = BuddyShape.CIRCLE,
    primaryVisorColor: Color = LocalGlobalBuddyVisorColor.current ?: Color(DEFAULT_BUDDY_VISOR_HEX),
    secondaryVisorColor: Color = LocalGlobalBuddyVisorColor.current ?: Color(DEFAULT_BUDDY_VISOR_HEX),
    animationSeed: String = "",
) {
    val baseSeed = animationSeed.ifBlank { "${primaryAccent.value}:${secondaryAccent.value}" }
    Box(modifier = modifier.size(size)) {
        MidnightMintBuddy(
            mood = secondaryMood,
            size = size * 0.64f,
            accentColor = secondaryAccent,
            visorColor = secondaryVisorColor,
            shape = secondaryShape,
            animationSeed = "$baseSeed:secondary",
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = (-1).dp, y = (-1).dp),
        )
        MidnightMintBuddy(
            mood = primaryMood,
            size = size * 0.64f,
            accentColor = primaryAccent,
            visorColor = primaryVisorColor,
            shape = primaryShape,
            animationSeed = "$baseSeed:primary",
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 1.dp, y = 1.dp),
        )
    }
}

/**
 * "Carpeta Mate" — clean 2-tone solid flat matte folder silhouette in neutral Tinta grays
 * (darker tab + softer rounded body + subtle top hairline highlight, zero mini-buddy overlay).
 */
@Composable
fun ProjectBuddyBadge(
    accentColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    mood: BuddyMood = BuddyMood.IDLE,
    buddyShape: BuddyShape = BuddyShape.CLASSIC,
    animationSeed: String = "",
) {
    val tinta = Tinta.colors
    val tabColor = tinta.folderTab
    val bodyColor = tinta.folderBody
    val highlightColor = tinta.folderHighlight
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size * 0.88f)) {
            val w = this.size.width
            val h = this.size.height

            // Back folder tab silhouette (darker neutral gray)
            val backPath = Path().apply {
                val r = w * 0.11f
                moveTo(w * 0.08f, h * 0.25f)
                quadraticTo(w * 0.08f, h * 0.14f, w * 0.08f + r, h * 0.14f)
                lineTo(w * 0.39f, h * 0.14f)
                quadraticTo(w * 0.45f, h * 0.14f, w * 0.49f, h * 0.20f)
                lineTo(w * 0.54f, h * 0.27f)
                lineTo(w * 0.82f, h * 0.27f)
                quadraticTo(w * 0.92f, h * 0.27f, w * 0.92f, h * 0.37f)
                lineTo(w * 0.92f, h * 0.78f)
                quadraticTo(w * 0.92f, h * 0.88f, w * 0.82f, h * 0.88f)
                lineTo(w * 0.18f, h * 0.88f)
                quadraticTo(w * 0.08f, h * 0.88f, w * 0.08f, h * 0.78f)
                close()
            }
            drawPath(path = backPath, color = tabColor)

            // Front rounded matte folder body
            val bodyTop = h * 0.31f
            val bodyHeight = h * 0.57f
            val corner = CornerRadius(w * 0.12f, w * 0.12f)
            drawRoundRect(
                color = bodyColor,
                topLeft = Offset(w * 0.08f, bodyTop),
                size = Size(w * 0.84f, bodyHeight),
                cornerRadius = corner,
            )

            // Subtle matte top ridge highlight
            drawLine(
                color = highlightColor,
                start = Offset(w * 0.16f, bodyTop + h * 0.025f),
                end = Offset(w * 0.84f, bodyTop + h * 0.025f),
                strokeWidth = (h * 0.024f).coerceAtLeast(1f),
                cap = StrokeCap.Round,
            )
        }
    }
}
