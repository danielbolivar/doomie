package dev.hermes.android.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.ui.theme.AmberApproval
import dev.hermes.android.ui.theme.InkPrimary
import dev.hermes.android.ui.theme.LocalReducedMotion
import dev.hermes.android.ui.theme.MidnightBg
import dev.hermes.android.ui.theme.MidnightHairline
import dev.hermes.android.ui.theme.MidnightSurfaceElevated
import dev.hermes.android.ui.theme.MintPrimary
import dev.hermes.android.ui.theme.isReducedMotionEnabled
import kotlin.math.cos
import kotlin.math.sin

/**
 * Procedural Compose Canvas Midnight Mint Buddy matching docs/03-design-system-ux.md §4
 * and docs/prototype/index.html:
 * - Optional solid tinted disc (24% accent over MidnightBg)
 * - Soft rounded matte body with darker clipped bottom shade
 * - Two ears (wave/raise on WAITING_APPROVAL, tilt on LISTENING/HAPPY, down on SLEEPING)
 * - Antenna with round tip (AmberApproval on WAITING_APPROVAL)
 * - Dark matte faceplate (#0E1117) with all 8 Hermes moods
 * - ZERO glow, ZERO blur, ZERO radial gradients
 */
@Composable
fun MidnightMintBuddy(
    mood: BuddyMood,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    accentColor: Color = MintPrimary,
    micAmplitude: Float = 0f,
    showDisc: Boolean = false,
    contentDescription: String? = null,
) {
    val context = LocalContext.current
    val reducedMotion = LocalReducedMotion.current || remember(context) { isReducedMotionEnabled(context) }

    val anim = rememberBuddyAnimationValues(
        mood = mood,
        micAmplitude = micAmplitude,
        reducedMotion = reducedMotion,
    )

    val discColor = remember(accentColor) {
        lerp(MidnightBg, accentColor, 0.24f)
    }
    val bottomShade = remember(accentColor) {
        lerp(accentColor, Color.Black, 0.22f)
    }
    val earAndStemColor = remember(accentColor) {
        lerp(accentColor, Color.Black, 0.40f)
    }
    val highlightColor = remember(accentColor) {
        lerp(accentColor, Color.White, 0.72f)
    }
    val antennaTipColor = if (mood == BuddyMood.WAITING_APPROVAL) AmberApproval else highlightColor
    val ledColor = Color(0xFFF4FFFB)
    val blushColor = Color(0xFFFF8FA3).copy(alpha = 0.45f)

    val canvasModifier = modifier
        .size(size)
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

        translate(left = ox, top = oy) {
            if (showDisc) {
                drawCircle(
                    color = discColor,
                    radius = 58f * s,
                    center = Offset(60f * s, 60f * s),
                )
            } else {
                // Flat matte ground shadow
                drawOval(
                    color = Color.Black.copy(alpha = 0.35f),
                    topLeft = Offset(34f * s, 105f * s),
                    size = Size(52f * s, 8f * s),
                )
            }

            val pivot = Offset(60f * s, 104f * s)
            translate(left = 0f, top = (anim.bobY + anim.hopY) * s) {
                rotate(degrees = anim.swayDeg, pivot = pivot) {
                    scale(scaleX = anim.scaleX, scaleY = anim.scaleY, pivot = pivot) {
                        // Ears (behind body)
                        rotate(degrees = anim.leftEarDeg, pivot = Offset(31f * s, 66f * s)) {
                            drawOval(
                                color = earAndStemColor,
                                topLeft = Offset((25f - 7.5f) * s, (66f - 11.5f) * s),
                                size = Size(15f * s, 23f * s),
                            )
                        }
                        rotate(degrees = anim.rightEarDeg, pivot = Offset(89f * s, 66f * s)) {
                            drawOval(
                                color = earAndStemColor,
                                topLeft = Offset((95f - 7.5f) * s, (66f - 11.5f) * s),
                                size = Size(15f * s, 23f * s),
                            )
                        }

                        // Antenna stem & round tip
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

                        // Rounded body path (viewBox 120)
                        val bodyPath = Path().apply {
                            moveTo(60f * s, 31f * s)
                            cubicTo(85f * s, 31f * s, 97f * s, 44f * s, 97f * s, 67f * s)
                            cubicTo(97f * s, 89f * s, 82f * s, 103f * s, 60f * s, 103f * s)
                            cubicTo(38f * s, 103f * s, 23f * s, 89f * s, 23f * s, 67f * s)
                            cubicTo(23f * s, 44f * s, 35f * s, 31f * s, 60f * s, 31f * s)
                            close()
                        }
                        drawPath(path = bodyPath, color = accentColor)

                        // Darker flat matte bottom shade clipped to body
                        clipPath(path = bodyPath) {
                            drawOval(
                                color = bottomShade,
                                topLeft = Offset((60f - 46f) * s, (112f - 22f) * s),
                                size = Size(92f * s, 44f * s),
                            )
                        }

                        // Dark matte faceplate (#0E1117)
                        drawRoundRect(
                            color = MidnightBg,
                            topLeft = Offset(32f * s, 50f * s),
                            size = Size(56f * s, 35f * s),
                            cornerRadius = CornerRadius(17.5f * s, 17.5f * s),
                        )

                        // Face features (shift up-left while thinking)
                        val faceShiftX = if (mood == BuddyMood.THINKING) -3f * s else 0f
                        val faceShiftY = if (mood == BuddyMood.THINKING) -3f * s else 0f
                        translate(left = faceShiftX, top = faceShiftY) {
                            // Subtle flat cheek blush
                            drawOval(
                                color = blushColor,
                                topLeft = Offset((38.5f - 3.4f) * s, (75f - 2f) * s),
                                size = Size(6.8f * s, 4f * s),
                            )
                            drawOval(
                                color = blushColor,
                                topLeft = Offset((81.5f - 3.4f) * s, (75f - 2f) * s),
                                size = Size(6.8f * s, 4f * s),
                            )

                            // Eyes
                            when (mood) {
                                BuddyMood.IDLE, BuddyMood.THINKING, BuddyMood.SPEAKING -> {
                                    scale(scaleX = 1f, scaleY = anim.blinkScaleY, pivot = Offset(60f * s, 65f * s)) {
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
                                    scale(scaleX = 1f, scaleY = anim.blinkScaleY, pivot = Offset(60f * s, 64.5f * s)) {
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

                            // Mouth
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
                                    val mouthRy = (1.3f + anim.speakingAmplitude * 3.8f) * s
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

                        // Mood accessories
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
                                rotate(degrees = anim.gearDeg, pivot = gearCenter) {
                                    val gearPath = buildGearPath(
                                        center = gearCenter,
                                        innerR = 6.2f * s,
                                        outerR = 8.4f * s,
                                    )
                                    drawPath(path = gearPath, color = highlightColor)
                                    drawCircle(
                                        color = MidnightBg,
                                        radius = 2.4f * s,
                                        center = gearCenter,
                                    )
                                }
                            }

                            BuddyMood.SLEEPING -> {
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

                            else -> Unit
                        }
                    }
                }
            }
        }
    }
}

private data class BuddyAnimationValues(
    val scaleX: Float,
    val scaleY: Float,
    val swayDeg: Float,
    val bobY: Float,
    val hopY: Float,
    val leftEarDeg: Float,
    val rightEarDeg: Float,
    val blinkScaleY: Float,
    val gearDeg: Float,
    val speakingAmplitude: Float,
)

@Composable
private fun rememberBuddyAnimationValues(
    mood: BuddyMood,
    micAmplitude: Float,
    reducedMotion: Boolean,
): BuddyAnimationValues {
    val clampedAmp = micAmplitude.coerceIn(0f, 1f)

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

    val leftEarDeg by animateFloatAsState(
        targetValue = targetLeftEar,
        animationSpec = if (reducedMotion) snap() else tween(420, easing = FastOutSlowInEasing),
        label = "leftEar",
    )
    val rightEarBaseDeg by animateFloatAsState(
        targetValue = targetRightEarBase,
        animationSpec = if (reducedMotion) snap() else tween(420, easing = FastOutSlowInEasing),
        label = "rightEar",
    )
    val micScale by animateFloatAsState(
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
        return BuddyAnimationValues(
            scaleX = if (mood == BuddyMood.LISTENING) micScale else 1f,
            scaleY = if (mood == BuddyMood.LISTENING) micScale else 1f,
            swayDeg = 0f,
            bobY = 0f,
            hopY = 0f,
            leftEarDeg = leftEarDeg,
            rightEarDeg = rightEarBaseDeg,
            blinkScaleY = 1f,
            gearDeg = 0f,
            speakingAmplitude = if (mood == BuddyMood.SPEAKING) maxOf(clampedAmp, 0.55f) else 0f,
        )
    }

    val infinite = rememberInfiniteTransition(label = "buddyLoops")

    val breatheDuration = when (mood) {
        BuddyMood.SPEAKING -> 2400
        BuddyMood.SLEEPING -> 5200
        else -> 3600
    }
    val breathe by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = breatheDuration, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breathe",
    )

    val blinkPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "blink",
    )

    val sway by infinite.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "sway",
    )

    val workBob by infinite.animateFloat(
        initialValue = 0f,
        targetValue = -2.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "workBob",
    )

    val gearAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "gearAngle",
    )

    val waveAngle by infinite.animateFloat(
        initialValue = -40f,
        targetValue = -26f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "waveAngle",
    )

    val speakPulse by infinite.animateFloat(
        initialValue = 0.2f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 420, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "speakPulse",
    )

    val shouldBreathe = mood == BuddyMood.IDLE || mood == BuddyMood.SPEAKING || mood == BuddyMood.SLEEPING
    val scaleX = when {
        mood == BuddyMood.LISTENING -> micScale
        shouldBreathe -> 1f + 0.018f * breathe
        else -> 1f
    }
    val scaleY = when {
        mood == BuddyMood.LISTENING -> micScale
        shouldBreathe -> 1f + 0.03f * breathe
        else -> 1f
    }

    val shouldBlink = mood == BuddyMood.IDLE ||
        mood == BuddyMood.LISTENING ||
        mood == BuddyMood.THINKING ||
        mood == BuddyMood.WAITING_APPROVAL ||
        mood == BuddyMood.SPEAKING
    val blinkScaleY = if (shouldBlink && blinkPhase in 0.93f..0.98f) {
        val mid = 0.955f
        val dist = kotlin.math.abs(blinkPhase - mid) / 0.025f
        0.1f + 0.9f * dist.coerceIn(0f, 1f)
    } else {
        1f
    }

    val effectiveSpeakAmp = if (mood == BuddyMood.SPEAKING) {
        if (clampedAmp > 0.02f) clampedAmp else speakPulse
    } else {
        0f
    }

    return BuddyAnimationValues(
        scaleX = scaleX,
        scaleY = scaleY,
        swayDeg = if (mood == BuddyMood.THINKING) sway else 0f,
        bobY = if (mood == BuddyMood.USING_TOOL) workBob else 0f,
        hopY = hopAnim.value,
        leftEarDeg = leftEarDeg,
        rightEarDeg = if (mood == BuddyMood.WAITING_APPROVAL) waveAngle else rightEarBaseDeg,
        blinkScaleY = blinkScaleY,
        gearDeg = if (mood == BuddyMood.USING_TOOL) gearAngle else 0f,
        speakingAmplitude = effectiveSpeakAmp,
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
 * Duo buddy avatar for Group rooms — two matte buddies overlapped cleanly.
 */
@Composable
fun GroupDuoBuddy(
    primaryAccent: Color,
    secondaryAccent: Color,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    primaryMood: BuddyMood = BuddyMood.IDLE,
    secondaryMood: BuddyMood = BuddyMood.IDLE,
) {
    Box(modifier = modifier.size(size)) {
        MidnightMintBuddy(
            mood = secondaryMood,
            size = size * 0.64f,
            accentColor = secondaryAccent,
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = (-1).dp, y = (-1).dp),
        )
        MidnightMintBuddy(
            mood = primaryMood,
            size = size * 0.64f,
            accentColor = primaryAccent,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 1.dp, y = 1.dp),
        )
    }
}

/**
 * Rounded folder tile (MidnightSurfaceElevated + 1.dp hairline) + mini Midnight Mint Buddy badge for Projects.
 */
@Composable
fun ProjectBuddyBadge(
    accentColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    mood: BuddyMood = BuddyMood.IDLE,
) {
    val tileShape = RoundedCornerShape(size * 0.31f)
    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(tileShape)
                .background(MidnightSurfaceElevated)
                .border(1.dp, MidnightHairline, tileShape),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(size * 0.46f)) {
                val w = this.size.width
                val h = this.size.height
                val path = Path().apply {
                    moveTo(w * 0.14f, h * 0.31f)
                    quadraticTo(w * 0.14f, h * 0.21f, w * 0.23f, h * 0.21f)
                    lineTo(w * 0.40f, h * 0.21f)
                    lineTo(w * 0.48f, h * 0.31f)
                    lineTo(w * 0.77f, h * 0.31f)
                    quadraticTo(w * 0.86f, h * 0.31f, w * 0.86f, h * 0.40f)
                    lineTo(w * 0.86f, h * 0.71f)
                    quadraticTo(w * 0.86f, h * 0.80f, w * 0.77f, h * 0.80f)
                    lineTo(w * 0.23f, h * 0.80f)
                    quadraticTo(w * 0.14f, h * 0.80f, w * 0.14f, h * 0.71f)
                    close()
                }
                drawPath(
                    path = path,
                    color = InkPrimary,
                    style = Stroke(
                        width = w * 0.08f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 4.dp, y = 4.dp)
                .size(size * 0.52f)
                .clip(CircleShape)
                .background(MidnightBg),
            contentAlignment = Alignment.Center,
        ) {
            MidnightMintBuddy(
                mood = mood,
                size = size * 0.48f,
                accentColor = accentColor,
            )
        }
    }
}
