package dev.hermes.android.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Complete pool of 15 adorable Buddy "Tap to Boop" reactions:
 * - 5 original liked reactions
 * - 5 Giggle redesigns (G1–G5)
 * - 5 new boop reactions (N1–N5)
 */
enum class BuddyBoopReaction(val durationMs: Long) {
    // Original 5 liked reactions
    HAPPY_WINK(1150L),
    JOYFUL_HOP(1350L),
    CURIOUS_TILT(1500L),
    COZY_SLEEPY_BLINK(1750L),
    STARRY_CHEER(1650L),

    // 5 Giggle redesigns (G1–G5)
    G1_SOFT_CHUCKLE(1550L),
    G2_SHY_BLUSH_TUCK(1800L),
    G3_TICKLISH_ANTENNA(1750L),
    G4_BELLY_LAUGH_JELLY(1850L),
    G5_PEEK_A_BOO(1700L),

    // 5 New Tap-to-Boop reactions (N1–N5)
    N1_CURIOUS_PEEK(1850L),
    N2_PROUD_SALUTE(1950L),
    N3_HAPPY_TWIRL(1450L),
    N4_COZY_STRETCH(2250L),
    N5_SURPRISED_DELIGHT(1950L),
}

/**
 * 4 calm, silky-smooth rotating IDLE micro-behaviors:
 * preserves the classic living IDLE alongside 3 clean additive micro-animations,
 * cycling on a 3-minute cadence via a 750ms organic blink-bridge transition.
 */
enum class BuddyIdleMicroMode {
    CLASSIC_LIVING_IDLE,
    BREATHE_DOUBLE_BLINK,
    CURIOUS_GLANCE,
    EAR_PERK_ANTENNA_SWAY,
}

/** 3-minute calm loop duration between seamless IDLE micro-behavior transitions. */
internal const val IDLE_LOOP_CADENCE_MS: Long = 180_000L

/** Total duration of the organic blink-bridge transition (`0..350ms` close + `350..750ms` reopen). */
internal const val IDLE_BLINK_BRIDGE_TOTAL_MS: Long = 750L

/** Midpoint when eyes are fully closed and mood motion reaches neutral for the invisible swap. */
internal const val IDLE_BLINK_BRIDGE_MIDPOINT_MS: Long = 350L

internal data class IdleBlinkBridgeFrame(
    val moodBlend: Float,
    val blinkScaleY: Float,
    val scaleX: Float,
    val scaleY: Float,
    val offsetY: Float,
)

/**
 * Pure frame evaluator for the 750ms organic IDLE blink-bridge transition:
 * - `0..350ms`: cubic smoothstep fades current IDLE motion to neutral while eyes close softly
 *   with a subtle cozy inhale squash.
 * - `350ms`: eyes fully closed (`0.08f`), motion at neutral (`0f`) — invisible mood swap point.
 * - `350..750ms`: damped spring exhale and smooth eye re-open into the next IDLE loop.
 */
internal fun evaluateIdleBlinkBridge(elapsedMs: Float): IdleBlinkBridgeFrame {
    if (elapsedMs < 0f || elapsedMs >= IDLE_BLINK_BRIDGE_TOTAL_MS.toFloat()) {
        return IdleBlinkBridgeFrame(
            moodBlend = 1f,
            blinkScaleY = 1f,
            scaleX = 1f,
            scaleY = 1f,
            offsetY = 0f,
        )
    }
    fun smoothstep(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }
    val mid = IDLE_BLINK_BRIDGE_MIDPOINT_MS.toFloat()
    val reopenDur = (IDLE_BLINK_BRIDGE_TOTAL_MS - IDLE_BLINK_BRIDGE_MIDPOINT_MS).toFloat()
    return if (elapsedMs <= mid) {
        val p = (elapsedMs / mid).coerceIn(0f, 1f)
        val u = smoothstep(p)
        val blinkClose = smoothstep(((p - 0.12f) / 0.84f).coerceIn(0f, 1f))
        IdleBlinkBridgeFrame(
            moodBlend = 1f - u,
            blinkScaleY = 1f - 0.92f * blinkClose,
            scaleX = 1f + 0.032f * u,
            scaleY = 1f - 0.028f * u,
            offsetY = 1.6f * u,
        )
    } else {
        val v = ((elapsedMs - mid) / reopenDur).coerceIn(0f, 1f)
        val springExhale = (1.0 - exp(-5.2 * v) * cos(v * PI * 1.5)).toFloat()
        val remainingSquash = (1f - springExhale).coerceIn(-0.18f, 1f)
        val blinkOpen = smoothstep(((v - 0.05f) / 0.68f).coerceIn(0f, 1f))
        IdleBlinkBridgeFrame(
            moodBlend = smoothstep(v),
            blinkScaleY = 0.08f + 0.92f * blinkOpen,
            scaleX = 1f + 0.032f * remainingSquash,
            scaleY = 1f - 0.028f * remainingSquash,
            offsetY = 1.6f * remainingSquash,
        )
    }
}

/**
 * 5 calm, introspective, prop-free THINKING animations (1 locked per thinking turn, never
 * repeating back-to-back): preserves the original classic thinking alongside 4 additive
 * prop-free variations so THINKING stays unmistakably distinct from WORKING's physical props.
 */
enum class BuddyThinkingStyle {
    CLASSIC_THINKING,
    UPWARD_GAZE_DRIFT,
    FLOATING_THOUGHT_PUFF,
    ANTENNA_BREATHE_GLOW,
    COZY_SQUINT_BLINK,
}

/**
 * Locks ONE [BuddyThinkingStyle] for the entire duration of each thinking turn so there is
 * zero mid-turn swapping, while each new thinking turn picks a fresh non-repeating style.
 */
internal class BuddyThinkingTurnLocker(
    initialStyle: BuddyThinkingStyle = BuddyThinkingStyle.CLASSIC_THINKING,
    private val random: Random = Random.Default,
) {
    var activeStyle: BuddyThinkingStyle = initialStyle
        private set
    private var lastTurnStyle: BuddyThinkingStyle? = null
    private var inThinkingTurn: Boolean = false

    fun onMood(mood: dev.hermes.android.core.model.BuddyMood): BuddyThinkingStyle {
        if (mood == dev.hermes.android.core.model.BuddyMood.THINKING) {
            if (!inThinkingTurn) {
                val next = BuddyDelightRandomizer.nextThinkingStyle(lastTurnStyle, random)
                activeStyle = next
                lastTurnStyle = next
                inThinkingTurn = true
            }
        } else {
            inThinkingTurn = false
        }
        return activeStyle
    }
}

/**
 * 9 flat-Tinta WORKING animations (1 locked per working turn, never repeating back-to-back):
 * preserves the original classic spinning gear alongside 8 cute flat-Tinta working styles.
 */
enum class BuddyWorkingStyle {
    CLASSIC_GEAR,
    LAPTOP_TYPING,
    MAGNIFYING_DETECTIVE,
    TWIN_GEARS,
    READING_NOTEBOOK,
    CHECKLIST_TICK,
    STACKING_BLOCKS,
    SKETCHING_PENCIL,
    LIGHTBULB_SPARK,
}

/**
 * Locks ONE [BuddyWorkingStyle] across an entire working turn (`THINKING` / `USING_TOOL` /
 * `SPEAKING`) so mid-turn tool transitions never swap animations, while each new turn picks
 * a fresh non-repeating style from all 10 [BuddyWorkingStyle] entries.
 */
internal class BuddyWorkingTurnLocker(
    initialStyle: BuddyWorkingStyle = BuddyWorkingStyle.CLASSIC_GEAR,
    private val random: Random = Random.Default,
) {
    var activeStyle: BuddyWorkingStyle = initialStyle
        private set
    private var lastTurnStyle: BuddyWorkingStyle? = null
    private var inWorkingTurn: Boolean = false

    fun onMood(mood: dev.hermes.android.core.model.BuddyMood): BuddyWorkingStyle {
        val isTurnActive = mood == dev.hermes.android.core.model.BuddyMood.THINKING ||
            mood == dev.hermes.android.core.model.BuddyMood.USING_TOOL ||
            mood == dev.hermes.android.core.model.BuddyMood.SPEAKING
        if (isTurnActive) {
            if (!inWorkingTurn) {
                val next = BuddyDelightRandomizer.nextWorkingStyle(lastTurnStyle, random)
                activeStyle = next
                lastTurnStyle = next
                inWorkingTurn = true
            }
        } else {
            inWorkingTurn = false
        }
        return activeStyle
    }
}

/**
 * Non-repeating randomizers for Buddy boops, idle micro-behaviors, and working animations.
 */
object BuddyDelightRandomizer {
    fun nextBoopReaction(
        last: BuddyBoopReaction?,
        random: Random = Random.Default,
    ): BuddyBoopReaction {
        val entries = BuddyBoopReaction.entries
        val pool = if (last == null) entries else entries.filter { it != last }
        return pool[random.nextInt(pool.size)]
    }

    fun nextIdleMicroMode(
        last: BuddyIdleMicroMode?,
        random: Random = Random.Default,
    ): BuddyIdleMicroMode {
        val entries = BuddyIdleMicroMode.entries
        val pool = if (last == null) entries else entries.filter { it != last }
        return pool[random.nextInt(pool.size)]
    }

    fun nextWorkingStyle(
        last: BuddyWorkingStyle?,
        random: Random = Random.Default,
    ): BuddyWorkingStyle {
        val entries = BuddyWorkingStyle.entries
        val pool = if (last == null) entries else entries.filter { it != last }
        return pool[random.nextInt(pool.size)]
    }

    fun nextThinkingStyle(
        last: BuddyThinkingStyle?,
        random: Random = Random.Default,
    ): BuddyThinkingStyle {
        val entries = BuddyThinkingStyle.entries
        val pool = if (last == null) entries else entries.filter { it != last }
        return pool[random.nextInt(pool.size)]
    }
}

internal enum class BuddyEyeStyle {
    DEFAULT,
    HAPPY_ARC,
    SHY_SQUINT,
    GIGGLE_ARC,
    WINK_RIGHT,
    CURIOUS,
    PROUD,
    COZY_CLOSED,
    WIDE,
    STARRY,
    FOCUSED,
}

internal enum class BuddyMouthStyle {
    DEFAULT,
    D_SMILE,
    BIG_LAUGH,
    TINY_O,
    SHY,
    COZY,
    FOCUSED,
}

internal enum class BuddyFxStyle {
    NONE,
    G3_SPARKLES,
    G5_HEART,
    N1_DOTS,
    N2_STAR,
    N3_ORBIT,
    N4_SIGH,
    DELIGHT_SPARKS,
    SLEEPY_Z,
}

internal data class BuddyBoopPose(
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val rotDeg: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val spinX: Float = 1f,
    val earLDeg: Float = 0f,
    val earRDeg: Float = 0f,
    val antennaDeg: Float = 0f,
    val antennaGlow: Float = 0f,
    val eyeOffsetX: Float = 0f,
    val eyeOffsetY: Float = 0f,
    val blushScale: Float = 1f,
    val blushAlphaBoost: Float = 0f,
    val saluteProgress: Float = 0f,
    val eyeStyle: BuddyEyeStyle = BuddyEyeStyle.DEFAULT,
    val mouthStyle: BuddyMouthStyle = BuddyMouthStyle.DEFAULT,
    val fxStyle: BuddyFxStyle = BuddyFxStyle.NONE,
    val fxProgress: Float = 0f,
    val overrideBlink: Boolean = false,
)

private fun clamp01(v: Float): Float = v.coerceIn(0f, 1f)
private fun lerpF(a: Float, b: Float, t: Float): Float = a + (b - a) * t
private fun easeOutCubic(t: Float): Float = 1f - (1f - clamp01(t)).pow(3)
private fun easeInOutSine(t: Float): Float = (-(cos(PI * clamp01(t))) + 1.0).toFloat() * 0.5f

/**
 * Pure frame evaluator for all 15 Tap-to-Boop reactions at normalized progress `p` in `0f..1f`.
 * Mirrors the silky 60fps spring choreography approved in `v100-delight-preview-v2.html`.
 */
internal fun evaluateBoopPose(reaction: BuddyBoopReaction, rawP: Float): BuddyBoopPose {
    val p = clamp01(rawP)
    val env = sin(p * PI).toFloat()
    return when (reaction) {
        BuddyBoopReaction.HAPPY_WINK -> {
            BuddyBoopPose(
                offsetY = -env * 5.2f,
                rotDeg = -env * 7.2f,
                scaleX = 1f + env * 0.03f,
                scaleY = 1f - env * 0.02f,
                earLDeg = -env * 8f,
                earRDeg = env * 6f,
                antennaDeg = env * 10f,
                blushScale = 1f + env * 0.30f,
                blushAlphaBoost = env * 0.24f,
                eyeStyle = BuddyEyeStyle.WINK_RIGHT,
                mouthStyle = BuddyMouthStyle.D_SMILE,
                overrideBlink = true,
            )
        }

        BuddyBoopReaction.JOYFUL_HOP -> {
            val h1 = if (p < 0.55f) sin((p / 0.55f) * PI).toFloat() else 0f
            val h2 = if (p >= 0.50f) sin(((p - 0.50f) / 0.50f) * PI).toFloat() * 0.55f else 0f
            val hop = maxOf(h1, h2)
            BuddyBoopPose(
                offsetY = -hop * 16.5f,
                scaleX = 1f - hop * 0.07f,
                scaleY = 1f + hop * 0.09f,
                earLDeg = -hop * 16f,
                earRDeg = hop * 16f,
                antennaDeg = sin(p * PI * 3.0).toFloat() * 12f * env,
                blushScale = 1f + env * 0.30f,
                blushAlphaBoost = env * 0.24f,
                eyeStyle = BuddyEyeStyle.HAPPY_ARC,
                mouthStyle = BuddyMouthStyle.D_SMILE,
                fxStyle = BuddyFxStyle.DELIGHT_SPARKS,
                fxProgress = p,
                overrideBlink = true,
            )
        }

        BuddyBoopReaction.CURIOUS_TILT -> {
            val curve = when {
                p < 0.26f -> easeOutCubic(p / 0.26f)
                p < 0.76f -> 1f
                else -> 1f - easeInOutSine((p - 0.76f) / 0.24f)
            }
            BuddyBoopPose(
                offsetX = -curve * 2.5f,
                offsetY = -curve * 2.4f,
                rotDeg = -curve * 12.5f,
                earLDeg = curve * 10f,
                earRDeg = -curve * 20f,
                antennaDeg = -curve * 14f,
                eyeOffsetX = -curve * 2.0f,
                eyeOffsetY = -curve * 1.1f,
                blushAlphaBoost = env * 0.14f,
                eyeStyle = BuddyEyeStyle.CURIOUS,
                mouthStyle = BuddyMouthStyle.SHY,
            )
        }

        BuddyBoopReaction.COZY_SLEEPY_BLINK -> {
            val settle = sin(p * PI).toFloat()
            BuddyBoopPose(
                offsetY = settle * 3.2f,
                rotDeg = -settle * 4.5f,
                scaleX = 1f + settle * 0.055f,
                scaleY = 1f - settle * 0.055f,
                earLDeg = settle * 12f,
                earRDeg = -settle * 12f,
                antennaDeg = -settle * 8f,
                blushScale = 1f + settle * 0.20f,
                blushAlphaBoost = settle * 0.18f,
                eyeStyle = BuddyEyeStyle.COZY_CLOSED,
                mouthStyle = BuddyMouthStyle.COZY,
                fxStyle = BuddyFxStyle.SLEEPY_Z,
                fxProgress = p,
                overrideBlink = true,
            )
        }

        BuddyBoopReaction.STARRY_CHEER -> {
            val lift = sin(p * PI).toFloat()
            val pulse = abs(sin(p * PI * 2.0)).toFloat()
            BuddyBoopPose(
                offsetY = -lift * 10.5f - pulse * 3.5f,
                rotDeg = sin(p * PI * 2.0).toFloat() * 4.2f,
                scaleX = 1f - pulse * 0.04f,
                scaleY = 1f + pulse * 0.065f,
                earLDeg = -lift * 18f,
                earRDeg = lift * 18f,
                antennaDeg = sin(p * PI * 4.0).toFloat() * 14f * lift,
                antennaGlow = lift * 0.9f,
                blushScale = 1f + lift * 0.34f,
                blushAlphaBoost = lift * 0.28f,
                eyeStyle = BuddyEyeStyle.STARRY,
                mouthStyle = BuddyMouthStyle.BIG_LAUGH,
                fxStyle = BuddyFxStyle.DELIGHT_SPARKS,
                fxProgress = p,
                overrideBlink = true,
            )
        }

        // G1: Soft Chuckle Bounce
        BuddyBoopReaction.G1_SOFT_CHUCKLE -> {
            val h1 = if (p < 0.45f) sin((p / 0.45f) * PI).toFloat() else 0f
            val h2 = if (p in 0.42f..0.92f) sin(((p - 0.42f) / 0.50f) * PI).toFloat() else 0f
            val hop = maxOf(h1, h2 * 0.88f)
            val rot = (if (h1 > 0f) -3.5f else 3.5f) * hop
            BuddyBoopPose(
                offsetY = -hop * 14.0f + (1f - hop) * 2.2f * env,
                rotDeg = rot,
                scaleX = 1f - hop * 0.075f + (1f - hop) * 0.055f * env,
                scaleY = 1f + hop * 0.095f - (1f - hop) * 0.055f * env,
                earLDeg = -hop * 12f,
                earRDeg = hop * 12f,
                antennaDeg = -rot * 2.2f,
                blushScale = 1.16f + hop * 0.28f,
                blushAlphaBoost = 0.16f + hop * 0.20f,
                eyeStyle = BuddyEyeStyle.HAPPY_ARC,
                mouthStyle = BuddyMouthStyle.D_SMILE,
                overrideBlink = true,
            )
        }

        // G2: Shy Blush Tuck
        BuddyBoopReaction.G2_SHY_BLUSH_TUCK -> {
            val tuck = sin(clamp01(p / 0.92f) * PI).toFloat()
            val sway = sin(p * PI * 3.0).toFloat() * tuck
            BuddyBoopPose(
                offsetY = tuck * 5.2f,
                rotDeg = sway * 6.5f,
                scaleX = 1f + tuck * 0.09f,
                scaleY = 1f - tuck * 0.095f,
                earLDeg = tuck * 12f,
                earRDeg = -tuck * 12f,
                antennaDeg = -sway * 10f,
                blushScale = 1f + tuck * 0.48f,
                blushAlphaBoost = tuck * 0.34f,
                eyeStyle = BuddyEyeStyle.SHY_SQUINT,
                mouthStyle = BuddyMouthStyle.SHY,
                overrideBlink = true,
            )
        }

        // G3: Ticklish Antenna Wiggle
        BuddyBoopReaction.G3_TICKLISH_ANTENNA -> {
            val wig = sin(p * PI * 6.5).toFloat() * env
            BuddyBoopPose(
                offsetY = -env * 5.5f - abs(wig) * 2.5f,
                rotDeg = wig * 4.5f,
                scaleX = 1f + sin(p * PI * 6.5).toFloat() * 0.045f * env,
                scaleY = 1f - sin(p * PI * 6.5).toFloat() * 0.045f * env,
                earLDeg = -10f * env + wig * 10f,
                earRDeg = 10f * env + wig * 10f,
                antennaDeg = sin(p * PI * 7.5).toFloat() * 26f * env,
                antennaGlow = env * 0.65f,
                blushScale = 1f + env * 0.30f,
                blushAlphaBoost = env * 0.26f,
                eyeStyle = BuddyEyeStyle.GIGGLE_ARC,
                mouthStyle = BuddyMouthStyle.D_SMILE,
                fxStyle = BuddyFxStyle.G3_SPARKLES,
                fxProgress = p,
                overrideBlink = true,
            )
        }

        // G4: Belly Laugh Jelly
        BuddyBoopReaction.G4_BELLY_LAUGH_JELLY -> {
            val decay = (exp(-p * 2.4) * sin(clamp01(p / 0.12f) * PI * 0.5)).toFloat()
            val jelly = sin(p * PI * 5.8).toFloat() * decay
            BuddyBoopPose(
                offsetY = maxOf(0f, jelly) * 5.0f - maxOf(0f, -jelly) * 6.5f,
                rotDeg = sin(p * PI * 3.0).toFloat() * 5.0f * env,
                scaleX = 1f + jelly * 0.16f,
                scaleY = 1f - jelly * 0.15f,
                earLDeg = jelly * 18f,
                earRDeg = -jelly * 18f,
                antennaDeg = -sin(p * PI * 5.8 - 0.7).toFloat() * 18f * decay,
                blushScale = 1f + env * 0.35f,
                blushAlphaBoost = env * 0.28f,
                eyeStyle = BuddyEyeStyle.HAPPY_ARC,
                mouthStyle = BuddyMouthStyle.BIG_LAUGH,
                overrideBlink = true,
            )
        }

        // G5: Peek-a-Boo Giggle
        BuddyBoopReaction.G5_PEEK_A_BOO -> {
            val hop = sin(clamp01((p - 0.08f) / 0.65f) * PI).toFloat()
            val rot = if (p < 0.45f) {
                lerpF(0f, -11f, easeOutCubic(p / 0.45f))
            } else {
                lerpF(-11f, 4f, easeInOutSine((p - 0.45f) / 0.55f)) * env
            }
            BuddyBoopPose(
                offsetY = -hop * 12.0f,
                rotDeg = rot,
                scaleX = 1f - hop * 0.055f,
                scaleY = 1f + hop * 0.07f,
                earLDeg = -hop * 14f,
                earRDeg = hop * 8f,
                antennaDeg = -rot * 1.6f,
                blushScale = 1f + env * 0.34f,
                blushAlphaBoost = env * 0.26f,
                eyeStyle = BuddyEyeStyle.WINK_RIGHT,
                mouthStyle = BuddyMouthStyle.D_SMILE,
                fxStyle = BuddyFxStyle.G5_HEART,
                fxProgress = p,
                overrideBlink = true,
            )
        }

        // N1: Curious Peek
        BuddyBoopReaction.N1_CURIOUS_PEEK -> {
            val curve = when {
                p < 0.28f -> easeOutCubic(p / 0.28f)
                p < 0.76f -> 1f
                else -> 1f - easeInOutSine((p - 0.76f) / 0.24f)
            }
            BuddyBoopPose(
                offsetX = curve * 4.0f,
                offsetY = -curve * 3.5f,
                rotDeg = curve * 14.5f,
                scaleX = 1f - curve * 0.02f,
                scaleY = 1f + curve * 0.03f,
                earLDeg = -curve * 24f,
                earRDeg = curve * 8f,
                antennaDeg = curve * 12f,
                eyeOffsetX = curve * 2.2f,
                eyeOffsetY = -curve * 1.4f,
                blushAlphaBoost = env * 0.14f,
                eyeStyle = BuddyEyeStyle.CURIOUS,
                mouthStyle = BuddyMouthStyle.TINY_O,
                fxStyle = BuddyFxStyle.N1_DOTS,
                fxProgress = p,
            )
        }

        // N2: Proud Little Salute
        BuddyBoopReaction.N2_PROUD_SALUTE -> {
            val curve = when {
                p < 0.24f -> easeOutCubic(p / 0.24f)
                p < 0.76f -> 1f
                else -> 1f - easeInOutSine((p - 0.76f) / 0.24f)
            }
            BuddyBoopPose(
                offsetY = -curve * 5.5f,
                rotDeg = -curve * 3.0f,
                scaleX = 1f - curve * 0.035f,
                scaleY = 1f + curve * 0.065f,
                earLDeg = -curve * 10f,
                earRDeg = curve * 10f,
                antennaGlow = curve,
                saluteProgress = curve,
                blushScale = 1f + curve * 0.22f,
                blushAlphaBoost = curve * 0.20f,
                eyeStyle = BuddyEyeStyle.PROUD,
                mouthStyle = BuddyMouthStyle.D_SMILE,
                fxStyle = BuddyFxStyle.N2_STAR,
                fxProgress = p,
            )
        }

        // N3: Happy Twirl
        BuddyBoopReaction.N3_HAPPY_TWIRL -> {
            var y = 0f
            var sx = 1f
            var sy = 1f
            var spinX = 1f
            var ant = 0f
            var earL = 0f
            var earR = 0f
            when {
                p < 0.14f -> {
                    val sq = easeInOutSine(p / 0.14f)
                    y = sq * 4.5f
                    sx = 1f + sq * 0.11f
                    sy = 1f - sq * 0.11f
                }
                p < 0.76f -> {
                    val sp = (p - 0.14f) / 0.62f
                    val arc = sin(sp * PI).toFloat()
                    y = -arc * 18.0f
                    sx = 0.94f
                    sy = 1.07f
                    spinX = cos(sp * PI * 2.0).toFloat()
                    ant = sin(sp * PI * 2.0).toFloat() * 16f
                    earL = -arc * 16f
                    earR = arc * 16f
                }
                else -> {
                    val lp = (p - 0.76f) / 0.24f
                    val land = sin(lp * PI).toFloat()
                    y = land * 3.8f
                    sx = 1f + land * 0.095f
                    sy = 1f - land * 0.09f
                }
            }
            BuddyBoopPose(
                offsetY = y,
                scaleX = sx,
                scaleY = sy,
                spinX = spinX,
                earLDeg = earL,
                earRDeg = earR,
                antennaDeg = ant,
                blushScale = 1f + env * 0.30f,
                blushAlphaBoost = env * 0.24f,
                eyeStyle = BuddyEyeStyle.HAPPY_ARC,
                mouthStyle = BuddyMouthStyle.D_SMILE,
                fxStyle = BuddyFxStyle.N3_ORBIT,
                fxProgress = p,
                overrideBlink = true,
            )
        }

        // N4: Cozy Stretch & Sigh
        BuddyBoopReaction.N4_COZY_STRETCH -> {
            if (p < 0.52f) {
                val st = easeInOutSine(p / 0.52f)
                BuddyBoopPose(
                    offsetY = -st * 7.5f,
                    scaleX = 1f - st * 0.09f,
                    scaleY = 1f + st * 0.115f,
                    earLDeg = -st * 22f,
                    earRDeg = st * 22f,
                    antennaDeg = sin(st * PI).toFloat() * 8f,
                    blushScale = 1f + env * 0.30f,
                    blushAlphaBoost = env * 0.24f,
                    eyeStyle = BuddyEyeStyle.COZY_CLOSED,
                    mouthStyle = BuddyMouthStyle.COZY,
                    fxStyle = BuddyFxStyle.N4_SIGH,
                    fxProgress = p,
                    overrideBlink = true,
                )
            } else {
                val ex = (p - 0.52f) / 0.48f
                val melt = sin(ex * PI).toFloat()
                val y = lerpF(-7.5f, 4.2f, easeOutCubic((ex * 1.4f).coerceAtMost(1f))) *
                    (1f - maxOf(0f, ex - 0.72f) / 0.28f)
                BuddyBoopPose(
                    offsetY = y,
                    scaleX = 1f + melt * 0.085f,
                    scaleY = 1f - melt * 0.08f,
                    earLDeg = melt * 10f,
                    earRDeg = -melt * 10f,
                    blushScale = 1f + env * 0.30f,
                    blushAlphaBoost = env * 0.24f,
                    eyeStyle = if (ex < 0.72f) BuddyEyeStyle.COZY_CLOSED else BuddyEyeStyle.HAPPY_ARC,
                    mouthStyle = BuddyMouthStyle.COZY,
                    fxStyle = BuddyFxStyle.N4_SIGH,
                    fxProgress = p,
                    overrideBlink = true,
                )
            }
        }

        // N5: Surprised Delight
        BuddyBoopReaction.N5_SURPRISED_DELIGHT -> {
            if (p < 0.28f) {
                val sp = easeOutCubic(p / 0.28f)
                val pop = sin(sp * PI * 0.85).toFloat()
                BuddyBoopPose(
                    offsetY = -pop * 11.5f,
                    scaleX = 1f - pop * 0.06f,
                    scaleY = 1f + pop * 0.095f,
                    earLDeg = -pop * 24f,
                    earRDeg = pop * 24f,
                    antennaGlow = pop * 0.45f,
                    eyeStyle = BuddyEyeStyle.WIDE,
                    mouthStyle = BuddyMouthStyle.TINY_O,
                    overrideBlink = true,
                )
            } else {
                val bp = (p - 0.28f) / 0.72f
                val bounce = abs(sin(bp * PI * 2.0)).toFloat() * (1f - bp * 0.35f)
                val rot = sin(bp * PI * 2.0).toFloat() * 5.0f * (1f - bp * 0.5f)
                BuddyBoopPose(
                    offsetY = -bounce * 10.0f,
                    rotDeg = rot,
                    scaleX = 1f - bounce * 0.055f + (1f - bounce) * 0.04f * (1f - bp),
                    scaleY = 1f + bounce * 0.075f - (1f - bounce) * 0.04f * (1f - bp),
                    earLDeg = -bounce * 14f,
                    earRDeg = bounce * 14f,
                    antennaDeg = -rot * 1.8f,
                    blushScale = 1.25f + bounce * 0.25f,
                    blushAlphaBoost = 0.28f,
                    eyeStyle = BuddyEyeStyle.HAPPY_ARC,
                    mouthStyle = BuddyMouthStyle.BIG_LAUGH,
                    fxStyle = BuddyFxStyle.DELIGHT_SPARKS,
                    fxProgress = p,
                    overrideBlink = true,
                )
            }
        }
    }
}

/**
 * Draws styled expressive eyes for Boop reactions, IDLE micro-modes, and WORKING states.
 */
internal fun DrawScope.drawDelightEyes(
    style: BuddyEyeStyle,
    s: Float,
    ledColor: Color,
    isLightVisor: Boolean,
    blinkScaleY: Float,
) {
    val glintColor = if (isLightVisor) Color.White.copy(alpha = 0.78f) else Color(0xFF09090B).copy(alpha = 0.78f)
    when (style) {
        BuddyEyeStyle.HAPPY_ARC -> {
            drawArcEye(43f, 66.8f, 48f, 60.2f, 53f, 66.8f, 3.0f, s, ledColor)
            drawArcEye(67f, 66.8f, 72f, 60.2f, 77f, 66.8f, 3.0f, s, ledColor)
        }
        BuddyEyeStyle.SHY_SQUINT -> {
            drawArcEye(43.5f, 67.5f, 48f, 62.8f, 52.5f, 67.5f, 2.8f, s, ledColor)
            drawArcEye(67.5f, 67.5f, 72f, 62.8f, 76.5f, 67.5f, 2.8f, s, ledColor)
        }
        BuddyEyeStyle.GIGGLE_ARC -> {
            drawArcEye(43f, 66.0f, 48f, 59.4f, 53f, 66.0f, 3.2f, s, ledColor)
            drawArcEye(67f, 66.0f, 72f, 59.4f, 77f, 66.0f, 3.2f, s, ledColor)
        }
        BuddyEyeStyle.WINK_RIGHT -> {
            drawRoundRect(
                color = ledColor,
                topLeft = Offset(44f * s, 59f * s),
                size = Size(8f * s, 12f * s),
                cornerRadius = CornerRadius(4f * s, 4f * s),
            )
            drawCircle(color = glintColor, radius = 1.4f * s, center = Offset(46.6f * s, 62.2f * s))
            drawArcEye(67f, 66.5f, 72f, 60.2f, 77f, 66.5f, 3.0f, s, ledColor)
        }
        BuddyEyeStyle.CURIOUS -> {
            scale(scaleX = 1f, scaleY = blinkScaleY, pivot = Offset(60f * s, 65f * s)) {
                drawRoundRect(
                    color = ledColor,
                    topLeft = Offset(44.4f * s, 60.2f * s),
                    size = Size(7.2f * s, 10.2f * s),
                    cornerRadius = CornerRadius(3.6f * s, 3.6f * s),
                )
                drawRoundRect(
                    color = ledColor,
                    topLeft = Offset(67.6f * s, 57.4f * s),
                    size = Size(9.0f * s, 13.8f * s),
                    cornerRadius = CornerRadius(4.5f * s, 4.5f * s),
                )
                drawCircle(color = glintColor, radius = 1.5f * s, center = Offset(70.5f * s, 61.2f * s))
            }
        }
        BuddyEyeStyle.PROUD -> {
            scale(scaleX = 1f, scaleY = blinkScaleY, pivot = Offset(60f * s, 65f * s)) {
                drawRoundRect(
                    color = ledColor,
                    topLeft = Offset(44f * s, 59f * s),
                    size = Size(8f * s, 11.5f * s),
                    cornerRadius = CornerRadius(4f * s, 4f * s),
                )
                drawRoundRect(
                    color = ledColor,
                    topLeft = Offset(68f * s, 59f * s),
                    size = Size(8f * s, 11.5f * s),
                    cornerRadius = CornerRadius(4f * s, 4f * s),
                )
                drawCircle(color = glintColor, radius = 1.5f * s, center = Offset(46.5f * s, 62f * s))
                drawCircle(color = glintColor, radius = 1.5f * s, center = Offset(70.5f * s, 62f * s))
            }
        }
        BuddyEyeStyle.COZY_CLOSED -> {
            drawArcEye(43f, 64.8f, 48f, 69.4f, 53f, 64.8f, 2.7f, s, ledColor)
            drawArcEye(67f, 64.8f, 72f, 69.4f, 77f, 64.8f, 2.7f, s, ledColor)
        }
        BuddyEyeStyle.WIDE -> {
            drawCircle(color = ledColor, radius = 5.6f * s, center = Offset(48f * s, 64.5f * s))
            drawCircle(color = ledColor, radius = 5.6f * s, center = Offset(72f * s, 64.5f * s))
            drawCircle(color = glintColor, radius = 1.7f * s, center = Offset(46.2f * s, 62.4f * s))
            drawCircle(color = glintColor, radius = 1.7f * s, center = Offset(70.2f * s, 62.4f * s))
        }
        BuddyEyeStyle.STARRY -> {
            drawFourPointStar(center = Offset(48f * s, 64.5f * s), radius = 6.2f * s, color = ledColor)
            drawFourPointStar(center = Offset(72f * s, 64.5f * s), radius = 6.2f * s, color = ledColor)
            drawCircle(color = Color(0xFFE5AE58), radius = 1.6f * s, center = Offset(48f * s, 64.5f * s))
            drawCircle(color = Color(0xFFE5AE58), radius = 1.6f * s, center = Offset(72f * s, 64.5f * s))
        }
        BuddyEyeStyle.FOCUSED -> {
            scale(scaleX = 1f, scaleY = blinkScaleY, pivot = Offset(60f * s, 65.5f * s)) {
                drawRoundRect(
                    color = ledColor,
                    topLeft = Offset(44f * s, 60.5f * s),
                    size = Size(8f * s, 10.2f * s),
                    cornerRadius = CornerRadius(4f * s, 4f * s),
                )
                drawRoundRect(
                    color = ledColor,
                    topLeft = Offset(68f * s, 60.5f * s),
                    size = Size(8f * s, 10.2f * s),
                    cornerRadius = CornerRadius(4f * s, 4f * s),
                )
                drawCircle(color = Color(0xFF93C5FD).copy(alpha = 0.9f), radius = 1.35f * s, center = Offset(46.6f * s, 63.4f * s))
                drawCircle(color = Color(0xFF93C5FD).copy(alpha = 0.9f), radius = 1.35f * s, center = Offset(70.6f * s, 63.4f * s))
            }
        }
        BuddyEyeStyle.DEFAULT -> Unit
    }
}

private fun DrawScope.drawArcEye(
    x0: Float,
    y0: Float,
    cx: Float,
    cy: Float,
    x1: Float,
    y1: Float,
    strokeW: Float,
    s: Float,
    color: Color,
) {
    val path = Path().apply {
        moveTo(x0 * s, y0 * s)
        quadraticTo(cx * s, cy * s, x1 * s, y1 * s)
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeW * s, cap = StrokeCap.Round),
    )
}

internal fun DrawScope.drawDelightMouth(
    style: BuddyMouthStyle,
    s: Float,
    ledColor: Color,
) {
    when (style) {
        BuddyMouthStyle.D_SMILE -> {
            val path = Path().apply {
                moveTo(54.2f * s, 74.8f * s)
                lineTo(65.8f * s, 74.8f * s)
                arcTo(
                    rect = Rect(54.2f * s, 69.4f * s, 65.8f * s, 80.2f * s),
                    startAngleDegrees = 0f,
                    sweepAngleDegrees = 180f,
                    forceMoveTo = false,
                )
                close()
            }
            drawPath(path = path, color = ledColor)
        }
        BuddyMouthStyle.BIG_LAUGH -> {
            val path = Path().apply {
                moveTo(53f * s, 74.2f * s)
                lineTo(67f * s, 74.2f * s)
                arcTo(
                    rect = Rect(53f * s, 67.6f * s, 67f * s, 80.8f * s),
                    startAngleDegrees = 0f,
                    sweepAngleDegrees = 180f,
                    forceMoveTo = false,
                )
                close()
            }
            drawPath(path = path, color = ledColor)
        }
        BuddyMouthStyle.TINY_O -> {
            drawOval(
                color = ledColor,
                topLeft = Offset((60f - 2.6f) * s, (77.4f - 3.1f) * s),
                size = Size(5.2f * s, 6.2f * s),
            )
        }
        BuddyMouthStyle.SHY -> {
            drawArcEye(57f, 76.8f, 60f, 79.6f, 63f, 76.8f, 2.2f, s, ledColor)
        }
        BuddyMouthStyle.COZY -> {
            drawArcEye(56.2f, 77.2f, 60f, 80.4f, 63.8f, 77.2f, 2.2f, s, ledColor)
        }
        BuddyMouthStyle.FOCUSED -> {
            drawArcEye(57.2f, 76.6f, 60f, 78.1f, 62.8f, 76.6f, 2.1f, s, ledColor)
        }
        BuddyMouthStyle.DEFAULT -> Unit
    }
}

internal fun DrawScope.drawFourPointStar(
    center: Offset,
    radius: Float,
    color: Color,
) {
    val inner = radius * 0.28f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path = path, color = color)
}

/**
 * Draws flat-Tinta floating FX particles for Boop reactions and cozy IDLE motes.
 */
internal fun DrawScope.drawDelightFx(
    style: BuddyFxStyle,
    p: Float,
    loopPhaseRad: Float,
    s: Float,
    accentColor: Color,
    highlightColor: Color,
) {
    when (style) {
        BuddyFxStyle.NONE -> Unit

        BuddyFxStyle.G3_SPARKLES -> {
            val fade = sin(clamp01(p) * PI).toFloat()
            val lift = p * 14f
            drawCircle(Color(0xFFD2E6FE).copy(alpha = fade * 0.95f), 2.4f * s, Offset((42f - p * 8f) * s, (22f - lift) * s))
            drawCircle(Color(0xFFE5AE58).copy(alpha = fade * 0.92f), 2.8f * s, Offset((78f + p * 8f) * s, (20f - lift * 0.9f) * s))
            drawCircle(accentColor.copy(alpha = fade * 0.88f), 2.0f * s, Offset((52f - p * 4f) * s, (9f - lift * 0.7f) * s))
            drawCircle(Color(0xFF4ADE80).copy(alpha = fade * 0.85f), 1.9f * s, Offset((70f + p * 5f) * s, (11f - lift * 0.8f) * s))
        }

        BuddyFxStyle.G5_HEART -> {
            val fade = sin(clamp01((p - 0.1f) / 0.85f) * PI).toFloat()
            if (fade > 0.01f) {
                val hy = (30f - p * 16f) * s
                val hx = (94f + sin(p * 7.0).toFloat() * 3f) * s
                val hs = (0.65f + 0.45f * sin(p * PI).toFloat()) * s
                translate(left = hx, top = hy) {
                    val heart = Path().apply {
                        moveTo(0f, 3.2f * hs)
                        cubicTo(0f, 3.2f * hs, -5.8f * hs, -0.6f * hs, -5.8f * hs, -3.9f * hs)
                        cubicTo(-5.8f * hs, -5.9f * hs, -4.2f * hs, -7.3f * hs, -2.3f * hs, -7.3f * hs)
                        cubicTo(-1.1f * hs, -7.3f * hs, 0f, -6.4f * hs, 0f, -5.4f * hs)
                        cubicTo(0f, -6.4f * hs, 1.1f * hs, -7.3f * hs, 2.3f * hs, -7.3f * hs)
                        cubicTo(4.2f * hs, -7.3f * hs, 5.8f * hs, -5.9f * hs, 5.8f * hs, -3.9f * hs)
                        cubicTo(5.8f * hs, -0.6f * hs, 0f, 3.2f * hs, 0f, 3.2f * hs)
                        close()
                    }
                    drawPath(heart, color = Color(0xFFFB7185).copy(alpha = fade))
                }
                drawCircle(
                    color = Color(0xFFFDA4AF).copy(alpha = fade * 0.85f),
                    radius = 2.1f * s,
                    center = Offset((84f + p * 4f) * s, (24f - p * 11f) * s),
                )
            }
        }

        BuddyFxStyle.N1_DOTS -> {
            val fade = sin(clamp01(p) * PI).toFloat()
            drawCircle(Color(0xFFD2E6FE).copy(alpha = fade * 0.88f), 2.3f * s, Offset(92f * s, (26f - p * 8f) * s))
            drawCircle(accentColor.copy(alpha = fade * 0.92f), 3.4f * s, Offset(99f * s, (17f - p * 11f) * s))
        }

        BuddyFxStyle.N2_STAR -> {
            val fade = sin(clamp01(p) * PI).toFloat()
            if (fade > 0.01f) {
                drawFourPointStar(
                    center = Offset(88f * s, (22f - p * 8f) * s),
                    radius = (6.5f * (0.7f + 0.45f * fade)) * s,
                    color = Color(0xFFE5AE58).copy(alpha = fade),
                )
                drawCircle(Color(0xFFD2E6FE).copy(alpha = fade * 0.85f), 2.2f * s, Offset(32f * s, (26f - p * 7f) * s))
            }
        }

        BuddyFxStyle.N3_ORBIT -> {
            val fade = sin(clamp01(p) * PI).toFloat()
            val a1 = p * PI * 2.4
            val a2 = a1 + PI
            val x1 = (60f + cos(a1).toFloat() * 44f) * s
            val y1 = (54f + sin(a1).toFloat() * 14f - p * 12f) * s
            val x2 = (60f + cos(a2).toFloat() * 42f) * s
            val y2 = (58f + sin(a2).toFloat() * 12f - p * 10f) * s
            drawCircle(Color(0xFFE5AE58).copy(alpha = fade), 3.0f * s, Offset(x1, y1))
            drawCircle(Color(0xFF4ADE80).copy(alpha = fade), 2.5f * s, Offset(x2, y2))
        }

        BuddyFxStyle.N4_SIGH -> {
            val sighP = clamp01((p - 0.48f) / 0.46f)
            val fade = sin(sighP * PI).toFloat()
            if (fade > 0.01f) {
                val dx = sighP * 11f
                val dy = -sighP * 6f
                val path = Path().apply {
                    moveTo((88f + dx) * s, (48f + dy) * s)
                    quadraticTo((95f + dx) * s, (44f + dy) * s, (98f + dx) * s, (48f + dy) * s)
                }
                drawPath(
                    path = path,
                    color = Color(0xFF93C5FD).copy(alpha = fade * 0.82f),
                    style = Stroke(width = 2.2f * s, cap = StrokeCap.Round),
                )
                drawCircle(
                    color = Color(0xFFD2E6FE).copy(alpha = fade * 0.78f),
                    radius = 1.9f * s,
                    center = Offset((92f + dx * 1.1f) * s, (41f + dy * 1.1f) * s),
                )
            }
        }

        BuddyFxStyle.DELIGHT_SPARKS -> {
            val sp = clamp01((p - 0.18f) / 0.76f)
            val fade = sin(sp * PI).toFloat()
            if (fade > 0.01f) {
                drawFourPointStar(
                    center = Offset(22f * s, (28f - sp * 10f) * s),
                    radius = (5.8f * (0.6f + 0.48f * fade)) * s,
                    color = Color(0xFFE5AE58).copy(alpha = fade),
                )
                drawFourPointStar(
                    center = Offset(97f * s, (24f - sp * 10f) * s),
                    radius = (5.2f * (0.55f + 0.48f * fade)) * s,
                    color = accentColor.copy(alpha = fade),
                )
                drawCircle(Color(0xFF4ADE80).copy(alpha = fade * 0.9f), 2.3f * s, Offset(104f * s, (40f - sp * 8f) * s))
            }
        }

        BuddyFxStyle.SLEEPY_Z -> {
            val fade = sin(clamp01(p) * PI).toFloat()
            val lift = p * 8f
            val zPath = Path().apply {
                moveTo(86f * s, (24f - lift) * s)
                lineTo(92.5f * s, (24f - lift) * s)
                lineTo(86f * s, (31.5f - lift) * s)
                lineTo(92.5f * s, (31.5f - lift) * s)
            }
            drawPath(
                path = zPath,
                color = highlightColor.copy(alpha = fade * 0.9f),
                style = Stroke(width = 2.2f * s, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

/**
 * Draws the flat-Tinta paw salute overlay for N2 Proud Little Salute.
 */
internal fun DrawScope.drawSalutePaw(
    progress: Float,
    s: Float,
    accentColor: Color,
) {
    if (progress <= 0.02f) return
    val alpha = (progress * 1.4f).coerceIn(0f, 1f)
    val slideY = (1f - progress) * 18f * s
    val rot = -16f + progress * 4f
    translate(left = 0f, top = slideY) {
        rotate(degrees = rot, pivot = Offset(84f * s, 52f * s)) {
            drawRoundRect(
                color = accentColor.copy(alpha = alpha),
                topLeft = Offset(76f * s, 47f * s),
                size = Size(15f * s, 9f * s),
                cornerRadius = CornerRadius(4.5f * s, 4.5f * s),
            )
            drawOval(
                color = lerp(accentColor, Color.White, 0.35f).copy(alpha = alpha * 0.35f),
                topLeft = Offset((83f - 5.5f) * s, (51.5f - 3.2f) * s),
                size = Size(11f * s, 6.4f * s),
            )
        }
    }
}

/**
 * Draws the prop-free minimalist floating 3-dot thought puff drifting softly above Buddy's head
 * during [BuddyThinkingStyle.FLOATING_THOUGHT_PUFF].
 */
internal fun DrawScope.drawThinkingThoughtPuff(
    tSec: Float,
    s: Float,
    accentColor: Color,
    highlightColor: Color,
) {
    val baseXs = floatArrayOf(51.5f, 60f, 68.5f)
    val baseRadii = floatArrayOf(2.1f, 2.7f, 2.1f)
    val dotColors = arrayOf(highlightColor, accentColor, highlightColor)
    for (i in 0..2) {
        val wave = sin(tSec * 2.6 - i * 0.75).toFloat()
        val lift = wave * 2.2f
        val y = (if (i == 1) 5.8f else 8.4f) - lift
        val alpha = (0.42f + 0.52f * ((wave + 1f) * 0.5f)).coerceIn(0.25f, 0.96f)
        drawCircle(
            color = dotColors[i].copy(alpha = alpha),
            radius = baseRadii[i] * s,
            center = Offset(baseXs[i] * s, y * s),
        )
    }
}

/**
 * Draws all 9 flat-Tinta WORKING Buddy animations (zero harsh borders, silky smoothness):
 * 1. CLASSIC_GEAR: original classic single spinning gear
 * 2. LAPTOP_TYPING: flat-Tinta tiny laptop + typing nub-paws + floating progress dots
 * 3. MAGNIFYING_DETECTIVE: minimalist magnifying glass inspecting left-to-right
 * 4. TWIN_GEARS: two cleanly meshing interlocking gears spinning above-right
 * 5. READING_NOTEBOOK: cute open flat notebook with page-turn rhythm
 * 6. CHECKLIST_TICK: minimalist 3-line checklist with sequential popping checkmarks
 * 7. STACKING_BLOCKS: 3 cute rounded-square blocks stacking and snapping into a mini pyramid
 * 8. SKETCHING_PENCIL: rhythmic flat pencil drawing with tiny trailing sparkles
 * 9. LIGHTBULB_SPARK: minimalist glowing idea lightbulb pulsing above the antenna with soft rays
 */
internal fun DrawScope.drawWorkingOverlay(
    style: BuddyWorkingStyle,
    enterProgress: Float,
    tSec: Float,
    gearDeg: Float,
    s: Float,
    accentColor: Color,
    highlightColor: Color,
    holeColor: Color,
    isDark: Boolean,
) {
    val vis = enterProgress.coerceIn(0f, 1f)
    if (vis <= 0.01f) return
    val bottomShade = lerp(accentColor, Color.Black, 0.24f)

    when (style) {
        BuddyWorkingStyle.CLASSIC_GEAR -> {
            // Original classic USING_TOOL spinning gear preserved untouched
            val gearCenter = Offset(96f * s, 32f * s)
            rotate(degrees = gearDeg, pivot = gearCenter) {
                val gearPath = buildDelightGearPath(center = gearCenter, innerR = 6.2f * s, outerR = 8.4f * s)
                drawPath(path = gearPath, color = highlightColor.copy(alpha = vis))
                drawCircle(color = holeColor.copy(alpha = vis), radius = 2.4f * s, center = gearCenter)
            }
        }

        BuddyWorkingStyle.LAPTOP_TYPING -> {
            val slideY = (1f - vis) * 30f * s
            val sc = 0.76f + vis * 0.24f
            val lapLidColor = if (isDark) Color(0xFF252530) else Color(0xFF272730)
            val lapBaseColor = if (isDark) Color(0xFF343442) else Color(0xFF3F3F4B)
            val lapEmblemColor = if (isDark) accentColor else lerp(accentColor, Color.White, 0.35f)

            translate(left = 0f, top = slideY) {
                scale(scaleX = sc, scaleY = sc, pivot = Offset(60f * s, 104f * s)) {
                    // Soft upward screen light cone
                    val shimmer = 0.78f + 0.22f * sin(tSec * 9.5).toFloat() * sin(tSec * 3.7).toFloat()
                    val conePath = Path().apply {
                        moveTo(35f * s, 81f * s)
                        lineTo(85f * s, 81f * s)
                        lineTo(94f * s, 54f * s)
                        lineTo(26f * s, 54f * s)
                        close()
                    }
                    drawPath(
                        path = conePath,
                        brush = Brush.verticalGradient(
                            0f to Color.Transparent,
                            1f to Color(0xFF93C5FD).copy(alpha = 0.26f * vis * shimmer),
                            startY = 54f * s,
                            endY = 82f * s,
                        ),
                    )

                    // Cute nub-paws typing alternately
                    val tapL = maxOf(0f, sin(tSec * 14.5).toFloat()) * 3.6f * vis
                    val tapR = maxOf(0f, sin(tSec * 14.5 + PI).toFloat()) * 3.6f * vis
                    translate(left = tapL * 0.35f * s, top = -tapL * s) {
                        rotate(degrees = -tapL * 2.4f, pivot = Offset(31.5f * s, 87.5f * s)) {
                            drawOval(accentColor.copy(alpha = vis), Offset((31.5f - 6.2f) * s, (87.5f - 4.4f) * s), Size(12.4f * s, 8.8f * s))
                            drawOval(bottomShade.copy(alpha = vis * 0.65f), Offset((31.5f - 5.4f) * s, (89.4f - 2.2f) * s), Size(10.8f * s, 4.4f * s))
                        }
                    }
                    translate(left = -tapR * 0.35f * s, top = -tapR * s) {
                        rotate(degrees = tapR * 2.4f, pivot = Offset(88.5f * s, 87.5f * s)) {
                            drawOval(accentColor.copy(alpha = vis), Offset((88.5f - 6.2f) * s, (87.5f - 4.4f) * s), Size(12.4f * s, 8.8f * s))
                            drawOval(bottomShade.copy(alpha = vis * 0.65f), Offset((88.5f - 5.4f) * s, (89.4f - 2.2f) * s), Size(10.8f * s, 4.4f * s))
                        }
                    }

                    // Laptop base wedge + flat lid back + subtle catch-light + emblem
                    drawRoundRect(
                        color = lapBaseColor.copy(alpha = vis),
                        topLeft = Offset(27f * s, 101.5f * s),
                        size = Size(66f * s, 5.5f * s),
                        cornerRadius = CornerRadius(2.75f * s, 2.75f * s),
                    )
                    drawRoundRect(
                        color = lapLidColor.copy(alpha = vis),
                        topLeft = Offset(32.5f * s, 79f * s),
                        size = Size(55f * s, 24.5f * s),
                        cornerRadius = CornerRadius(6.5f * s, 6.5f * s),
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.11f * vis),
                        topLeft = Offset(37f * s, 80.5f * s),
                        size = Size(46f * s, 1.8f * s),
                        cornerRadius = CornerRadius(0.9f * s, 0.9f * s),
                    )
                    drawRoundRect(
                        color = lapEmblemColor.copy(alpha = 0.90f * vis),
                        topLeft = Offset(55.5f * s, 89.4f * s),
                        size = Size(9f * s, 4.2f * s),
                        cornerRadius = CornerRadius(2.1f * s, 2.1f * s),
                    )
                }
            }

            // 3 floating progress dots above the antenna
            val y0 = (6.5f - sin(tSec * 4.2).toFloat() * 2.2f) * s
            val y1 = (3.8f - sin(tSec * 4.2 - 0.85).toFloat() * 2.4f) * s
            val y2 = (6.5f - sin(tSec * 4.2 - 1.7).toFloat() * 2.2f) * s
            val o0 = (0.45f + 0.55f * (0.5f + 0.5f * sin(tSec * 4.2).toFloat())) * vis
            val o1 = (0.45f + 0.55f * (0.5f + 0.5f * sin(tSec * 4.2 - 0.85).toFloat())) * vis
            val o2 = (0.45f + 0.55f * (0.5f + 0.5f * sin(tSec * 4.2 - 1.7).toFloat())) * vis
            drawCircle(Color(0xFF93C5FD).copy(alpha = o0), 2.4f * s, Offset(49f * s, y0))
            drawCircle(accentColor.copy(alpha = o1), 2.9f * s, Offset(60f * s, y1))
            drawCircle(Color(0xFFD2E6FE).copy(alpha = o2), 2.4f * s, Offset(71f * s, y2))
        }

        BuddyWorkingStyle.MAGNIFYING_DETECTIVE -> {
            val sweep = sin(tSec * 2.3).toFloat()
            val lensX = (79f + sweep * 12f) * s
            val lensY = (79f + cos(tSec * 4.6).toFloat() * 2.5f + (1f - vis) * 20f) * s
            val rimColor = if (isDark) Color(0xFFD4D4DC) else Color(0xFF3F3F4B)
            val handleColor = if (isDark) Color(0xFF52525E) else Color(0xFF272730)

            rotate(degrees = sweep * 14f, pivot = Offset(lensX, lensY)) {
                // Handle
                drawLine(
                    color = handleColor.copy(alpha = vis),
                    start = Offset(lensX + 8.5f * s, lensY + 8.5f * s),
                    end = Offset(lensX + 17.5f * s, lensY + 17.5f * s),
                    strokeWidth = 4.6f * s,
                    cap = StrokeCap.Round,
                )
                // Translucent glass fill
                drawCircle(
                    color = Color(0xFF93C5FD).copy(alpha = 0.28f * vis),
                    radius = 12f * s,
                    center = Offset(lensX, lensY),
                )
                // Flat clean rim
                drawCircle(
                    color = rimColor.copy(alpha = vis),
                    radius = 12f * s,
                    center = Offset(lensX, lensY),
                    style = Stroke(width = 3.2f * s),
                )
                // Cute soft lens glint arc
                val glint = Path().apply {
                    moveTo(lensX - 5.8f * s, lensY - 4.2f * s)
                    quadraticTo(lensX - 2.5f * s, lensY - 7.5f * s, lensX + 2.2f * s, lensY - 6.8f * s)
                }
                drawPath(
                    path = glint,
                    color = Color.White.copy(alpha = 0.72f * vis),
                    style = Stroke(width = 2.0f * s, cap = StrokeCap.Round),
                )
            }
        }

        BuddyWorkingStyle.TWIN_GEARS -> {
            val slideY = (1f - vis) * 14f * s
            val sc = 0.72f + vis * 0.28f

            // Primary 8-tooth gear upper-right (clear of all silhouettes including CAT ears)
            val gear1Center = Offset(100.5f * s, (27.5f - slideY * 0.35f) * s)
            // Secondary 6-tooth meshing gear tucked neatly below-right, counter-rotating 8:6
            val gear2Center = Offset(106.0f * s, (39.2f - slideY * 0.2f) * s)
            val gear2Color = if (isDark) {
                lerp(accentColor, Color.White, 0.36f)
            } else {
                lerp(accentColor, Color(0xFF09090B), 0.08f)
            }

            scale(scaleX = sc, scaleY = sc, pivot = gear1Center) {
                rotate(degrees = gearDeg, pivot = gear1Center) {
                    val gear1Path = buildDelightGearPath(
                        center = gear1Center,
                        innerR = 6.0f * s,
                        outerR = 8.4f * s,
                        teeth = 8,
                    )
                    drawPath(path = gear1Path, color = highlightColor.copy(alpha = vis))
                    drawCircle(color = holeColor.copy(alpha = vis), radius = 2.5f * s, center = gear1Center)
                }

                rotate(degrees = -gearDeg * (8f / 6f) + 4.8f, pivot = gear2Center) {
                    val gear2Path = buildDelightGearPath(
                        center = gear2Center,
                        innerR = 4.3f * s,
                        outerR = 6.1f * s,
                        teeth = 6,
                    )
                    drawPath(path = gear2Path, color = gear2Color.copy(alpha = vis))
                    drawCircle(color = holeColor.copy(alpha = vis), radius = 1.9f * s, center = gear2Center)
                }
            }
        }

        BuddyWorkingStyle.READING_NOTEBOOK -> {
            val slideY = (1f - vis) * 26f * s
            val pageBounce = abs(sin(tSec * 2.6)).toFloat() * 1.4f * s
            val coverColor = if (isDark) Color(0xFF2B2B36) else Color(0xFF3A3A47)
            val pageColor = if (isDark) Color(0xFFF4EFE6) else Color(0xFFFFFFFF)
            val inkLine = Color(0xFF60A5FA).copy(alpha = 0.55f * vis)

            translate(left = 0f, top = slideY - pageBounce) {
                // Soft cover behind pages
                drawRoundRect(
                    color = coverColor.copy(alpha = vis),
                    topLeft = Offset(31f * s, 83f * s),
                    size = Size(58f * s, 23f * s),
                    cornerRadius = CornerRadius(5f * s, 5f * s),
                )
                // Left page
                drawRoundRect(
                    color = pageColor.copy(alpha = vis),
                    topLeft = Offset(33.5f * s, 81f * s),
                    size = Size(25.2f * s, 22f * s),
                    cornerRadius = CornerRadius(3.5f * s, 3.5f * s),
                )
                // Right page
                drawRoundRect(
                    color = pageColor.copy(alpha = vis),
                    topLeft = Offset(61.3f * s, 81f * s),
                    size = Size(25.2f * s, 22f * s),
                    cornerRadius = CornerRadius(3.5f * s, 3.5f * s),
                )
                // Center spine crease
                drawLine(
                    color = coverColor.copy(alpha = 0.35f * vis),
                    start = Offset(60f * s, 81.5f * s),
                    end = Offset(60f * s, 102.5f * s),
                    strokeWidth = 1.6f * s,
                    cap = StrokeCap.Round,
                )
                // Tiny flat ink lines on pages
                for (row in 0..2) {
                    val ly = (86.5f + row * 4.5f) * s
                    drawLine(inkLine, Offset(37.5f * s, ly), Offset((54.5f - row * 2f) * s, ly), 1.6f * s, StrokeCap.Round)
                    drawLine(inkLine, Offset(65.5f * s, ly), Offset((82.5f - row * 1.5f) * s, ly), 1.6f * s, StrokeCap.Round)
                }
                // Cute nub-paws holding notebook sides
                drawOval(accentColor.copy(alpha = vis), Offset(26.5f * s, 89f * s), Size(10f * s, 7.2f * s))
                drawOval(accentColor.copy(alpha = vis), Offset(83.5f * s, 89f * s), Size(10f * s, 7.2f * s))
            }
        }

        BuddyWorkingStyle.CHECKLIST_TICK -> {
            val slideY = (1f - vis) * 20f * s
            val cycle = ((tSec * 0.28f) % 1f + 1f) % 1f
            val cardBg = if (isDark) Color(0xFF1E1E26) else Color(0xFF272730)
            val clipColor = if (isDark) lerp(accentColor, Color.White, 0.25f) else accentColor
            val checkGreen = Color(0xFF4ADE80)
            val barLengths = floatArrayOf(19.5f, 15.5f, 17.5f)
            val thresholds = floatArrayOf(0.10f, 0.36f, 0.62f)

            translate(left = 0f, top = slideY) {
                // Tiny flat clipboard top clip
                drawRoundRect(
                    color = clipColor.copy(alpha = vis),
                    topLeft = Offset(51f * s, 77.5f * s),
                    size = Size(18f * s, 4.4f * s),
                    cornerRadius = CornerRadius(2.2f * s, 2.2f * s),
                )
                // Borderless dark-slate checklist card (high contrast on both Dark & Light Tinta)
                drawRoundRect(
                    color = cardBg.copy(alpha = vis),
                    topLeft = Offset(39f * s, 79.8f * s),
                    size = Size(42f * s, 25.2f * s),
                    cornerRadius = CornerRadius(6.2f * s, 6.2f * s),
                )

                for (row in 0..2) {
                    val ry = (86.2f + row * 6.4f) * s
                    val startT = thresholds[row]
                    val popRaw = if (cycle >= startT && cycle < 0.92f) {
                        ((cycle - startT) / 0.14f).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    // Smooth elastic overshoot on checkmark pop-in
                    val popScale = if (popRaw <= 0f) {
                        0f
                    } else if (popRaw < 0.7f) {
                        (popRaw / 0.7f) * 1.18f
                    } else {
                        1.18f - ((popRaw - 0.7f) / 0.3f) * 0.18f
                    }

                    // Muted unchecked dot
                    drawCircle(
                        color = Color.White.copy(alpha = (0.24f * (1f - popRaw * 0.7f)) * vis),
                        radius = 2.0f * s,
                        center = Offset(46.2f * s, ry),
                    )
                    // Popping mint checkmark tick
                    if (popScale > 0.02f) {
                        scale(scaleX = popScale, scaleY = popScale, pivot = Offset(46.2f * s, ry)) {
                            val tick = Path().apply {
                                moveTo(43.8f * s, ry + 0.1f * s)
                                lineTo(45.6f * s, ry + 1.9f * s)
                                lineTo(48.9f * s, ry - 1.9f * s)
                            }
                            drawPath(
                                path = tick,
                                color = checkGreen.copy(alpha = vis),
                                style = Stroke(width = 2.1f * s, cap = StrokeCap.Round, join = StrokeJoin.Round),
                            )
                        }
                    }

                    // Minimalist horizontal task line (brightens softly when checked)
                    val lineAlpha = (0.42f + popRaw * 0.44f) * vis
                    drawRoundRect(
                        color = Color(0xFFFAFAFA).copy(alpha = lineAlpha),
                        topLeft = Offset(52.5f * s, ry - 1.15f * s),
                        size = Size(barLengths[row] * s, 2.3f * s),
                        cornerRadius = CornerRadius(1.15f * s, 1.15f * s),
                    )
                }
            }
        }

        BuddyWorkingStyle.STACKING_BLOCKS -> {
            val slideY = (1f - vis) * 20f * s
            val cycle = ((tSec * 0.28f) % 1f + 1f) % 1f
            val fadeOut = if (cycle > 0.88f) (1f - ((cycle - 0.88f) / 0.12f)).coerceIn(0f, 1f) else 1f
            val alpha = vis * fadeOut
            val blockSize = 11.4f * s
            val blockR = 3.2f * s

            val blocks = arrayOf(
                Triple(46.6f, 95.6f, Color(0xFF60A5FA)), // base-left (Electric Sky)
                Triple(60.2f, 95.6f, Color(0xFFE5AE58)), // base-right (Warm Amber)
                Triple(53.4f, 83.2f, Color(0xFF4ADE80)), // top-center (Mint)
            )
            val dropStarts = floatArrayOf(0.02f, 0.24f, 0.48f)

            translate(left = 0f, top = slideY) {
                for (i in 0..2) {
                    val startT = dropStarts[i]
                    if (cycle < startT) continue
                    val p = ((cycle - startT) / 0.18f).coerceIn(0f, 1f)
                    val dropEase = 1f - (1f - p).pow(3)
                    val dropOffsetY = (1f - dropEase) * -14f * s
                    // Soft landing squash-and-stretch spring snap
                    val impact = if (p > 0.65f) {
                        val ip = ((p - 0.65f) / 0.35f).coerceIn(0f, 1f)
                        sin(ip * PI).toFloat() * (1f - ip * 0.4f)
                    } else {
                        0f
                    }
                    val sx = 1f + impact * 0.15f
                    val sy = 1f - impact * 0.14f
                    val blockAlpha = (p / 0.25f).coerceIn(0f, 1f) * alpha
                    val (bx, by, color) = blocks[i]
                    val cx = (bx + 5.7f) * s
                    val bottomY = (by + 11.4f) * s + dropOffsetY

                    scale(scaleX = sx, scaleY = sy, pivot = Offset(cx, bottomY)) {
                        drawRoundRect(
                            color = color.copy(alpha = blockAlpha),
                            topLeft = Offset(bx * s, by * s + dropOffsetY),
                            size = Size(blockSize, blockSize),
                            cornerRadius = CornerRadius(blockR, blockR),
                        )
                        // Subtle flat top catch-light strip
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.28f * blockAlpha),
                            topLeft = Offset((bx + 2.2f) * s, (by + 1.8f) * s + dropOffsetY),
                            size = Size(7.0f * s, 2.0f * s),
                            cornerRadius = CornerRadius(1.0f * s, 1.0f * s),
                        )
                    }
                }

                // 2 joyful sparkle dots when top block snaps into place
                if (cycle in 0.60f..0.88f) {
                    val sp = ((cycle - 0.60f) / 0.28f).coerceIn(0f, 1f)
                    val sa = sin(sp * PI).toFloat().coerceIn(0f, 1f) * 0.85f * alpha
                    val lift = sp * 4.5f * s
                    drawCircle(Color(0xFF4ADE80).copy(alpha = sa), 1.8f * s, Offset(47.5f * s - sp * 3f * s, 81f * s - lift))
                    drawCircle(Color(0xFFE5AE58).copy(alpha = sa), 1.8f * s, Offset(70.5f * s + sp * 3f * s, 81f * s - lift))
                }
            }
        }

        BuddyWorkingStyle.SKETCHING_PENCIL -> {
            val slideY = (1f - vis) * 16f * s
            val drawX = sin(tSec * 4.4).toFloat() * 7.5f * s
            val drawY = sin(tSec * 8.8).toFloat() * 2.2f * s
            val tilt = -28f + cos(tSec * 4.4).toFloat() * 8f
            val tipCenter = Offset(72f * s + drawX, 88f * s + slideY + drawY)

            // 3 tiny floating sparkle / ink dots trailing behind the tip
            for (i in 0..2) {
                val p = ((tSec * 1.1 + i * 0.33) % 1.0).toFloat()
                val dx = (46f + i * 8f - p * 4f) * s
                val dy = (95f - p * 8f + sin(p * PI * 2.0).toFloat() * 2f) * s
                val a = sin(p * PI).toFloat().coerceIn(0f, 1f) * 0.8f * vis
                drawCircle(
                    color = if (i == 1) Color(0xFFE5AE58).copy(alpha = a) else accentColor.copy(alpha = a),
                    radius = (1.6f + (1f - p) * 1.1f) * s,
                    center = Offset(dx, dy),
                )
            }

            rotate(degrees = tilt, pivot = tipCenter) {
                // Warm amber pencil body
                drawRoundRect(
                    color = Color(0xFFE5AE58).copy(alpha = vis),
                    topLeft = Offset(tipCenter.x - 2f * s, tipCenter.y - 19f * s),
                    size = Size(7f * s, 15.5f * s),
                    cornerRadius = CornerRadius(2f * s, 2f * s),
                )
                // Soft coral eraser cap
                drawRoundRect(
                    color = Color(0xFFE06C6C).copy(alpha = vis),
                    topLeft = Offset(tipCenter.x - 2f * s, tipCenter.y - 23.5f * s),
                    size = Size(7f * s, 4.8f * s),
                    cornerRadius = CornerRadius(2.2f * s, 2.2f * s),
                )
                // Cream wooden cone + ink lead tip
                val tipCone = Path().apply {
                    moveTo(tipCenter.x - 2f * s, tipCenter.y - 3.8f * s)
                    lineTo(tipCenter.x + 5f * s, tipCenter.y - 3.8f * s)
                    lineTo(tipCenter.x + 1.5f * s, tipCenter.y + 3.2f * s)
                    close()
                }
                drawPath(tipCone, color = Color(0xFFF4EFE6).copy(alpha = vis))
                drawCircle(
                    color = Color(0xFF09090B).copy(alpha = vis),
                    radius = 1.4f * s,
                    center = Offset(tipCenter.x + 1.5f * s, tipCenter.y + 2.4f * s),
                )
            }
        }

        BuddyWorkingStyle.LIGHTBULB_SPARK -> {
            val pulse = 0.5f + 0.5f * sin(tSec * 3.4).toFloat()
            val floatY = (-sin(tSec * 2.4).toFloat() * 1.4f - (1f - vis) * 10f) * s
            val bulbX = 60f * s
            val bulbY = 11.2f * s + floatY
            val bulbColor = if (isDark) Color(0xFFFCD34D) else Color(0xFFF59E0B)
            val bulbCore = if (isDark) Color(0xFFFEF3C7) else Color(0xFFFDE68A)
            val capColor = if (isDark) Color(0xFF8E8E96) else Color(0xFF52525B)
            val glowRadius = (13.5f + pulse * 3.2f) * s
            val sc = 0.78f + vis * 0.22f

            scale(scaleX = sc, scaleY = sc, pivot = Offset(bulbX, bulbY)) {
                // Soft warm radial idea glow
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to bulbCore.copy(alpha = (0.42f + pulse * 0.24f) * vis),
                        0.55f to bulbColor.copy(alpha = (0.18f + pulse * 0.14f) * vis),
                        1.0f to Color.Transparent,
                        center = Offset(bulbX, bulbY),
                        radius = glowRadius,
                    ),
                    radius = glowRadius,
                    center = Offset(bulbX, bulbY),
                )

                // 5 crisp minimalist light rays radiating around upper arc
                val rayAnglesDeg = floatArrayOf(-155f, -124f, -90f, -56f, -25f)
                val rayInner = (8.2f + pulse * 0.6f) * s
                val rayOuter = (10.6f + pulse * 1.8f) * s
                for (deg in rayAnglesDeg) {
                    val rad = Math.toRadians(deg.toDouble())
                    val cosA = cos(rad).toFloat()
                    val sinA = sin(rad).toFloat()
                    drawLine(
                        color = bulbColor.copy(alpha = (0.50f + pulse * 0.45f) * vis),
                        start = Offset(bulbX + cosA * rayInner, bulbY + sinA * rayInner),
                        end = Offset(bulbX + cosA * rayOuter, bulbY + sinA * rayOuter),
                        strokeWidth = 1.9f * s,
                        cap = StrokeCap.Round,
                    )
                }

                // Plump minimalist lightbulb globe + tapered neck
                drawCircle(
                    color = bulbColor.copy(alpha = vis),
                    radius = 5.8f * s,
                    center = Offset(bulbX, bulbY),
                )
                drawRoundRect(
                    color = bulbColor.copy(alpha = vis),
                    topLeft = Offset(bulbX - 3.2f * s, bulbY + 3.4f * s),
                    size = Size(6.4f * s, 3.6f * s),
                    cornerRadius = CornerRadius(1.8f * s, 1.8f * s),
                )
                // Soft warm highlight crescent inside bulb
                drawCircle(
                    color = bulbCore.copy(alpha = (0.72f + pulse * 0.22f) * vis),
                    radius = 2.2f * s,
                    center = Offset(bulbX - 1.6f * s, bulbY - 1.5f * s),
                )
                // Minimal flat screw base
                drawRoundRect(
                    color = capColor.copy(alpha = vis),
                    topLeft = Offset(bulbX - 2.6f * s, bulbY + 6.9f * s),
                    size = Size(5.2f * s, 2.3f * s),
                    cornerRadius = CornerRadius(1.15f * s, 1.15f * s),
                )
            }
        }
    }
}

private fun buildDelightGearPath(
    center: Offset,
    innerR: Float,
    outerR: Float,
    teeth: Int = 8,
): Path = Path().apply {
    val step = (2.0 * PI) / teeth
    val halfValley = step * 0.45
    val halfTip = step * 0.22
    for (i in 0 until teeth) {
        val a = i * step
        val pts = listOf(
            innerR to (a - halfValley),
            outerR to (a - halfTip),
            outerR to (a + halfTip),
            innerR to (a + halfValley),
        )
        pts.forEachIndexed { j, (r, t) ->
            val x = center.x + (r * cos(t)).toFloat()
            val y = center.y + (r * sin(t)).toFloat()
            if (i == 0 && j == 0) moveTo(x, y) else lineTo(x, y)
        }
    }
    close()
}
