package dev.hermes.android.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.ui.theme.AmberApproval
import dev.hermes.android.ui.theme.MidnightBg
import dev.hermes.android.ui.theme.MidnightHairline
import dev.hermes.android.ui.theme.MidnightSurfaceElevated
import dev.hermes.android.ui.theme.MintPrimary

/**
 * Procedural Compose Canvas Midnight Mint Buddy:
 * Flat matte rounded body, dark faceplate, expressive eyes, small antenna — ZERO glow.
 * Supports all 8 real-time Hermes moods + live mic amplitude reactivity.
 */
@Composable
fun MidnightMintBuddy(
    mood: BuddyMood,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    accentColor: Color = MintPrimary,
    micAmplitude: Float = 0f,
) {
    val infinite = rememberInfiniteTransition(label = "buddyLoop")
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )

    val reactiveScale by animateFloatAsState(
        targetValue = when (mood) {
            BuddyMood.LISTENING -> 1f + (micAmplitude.coerceIn(0f, 1f) * 0.10f)
            BuddyMood.HAPPY -> 1.04f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "scale",
    )

    val bodyColor = when (mood) {
        BuddyMood.WAITING_APPROVAL -> AmberApproval
        BuddyMood.SLEEPING -> MidnightSurfaceElevated
        else -> accentColor
    }
    val eyeColor = when (mood) {
        BuddyMood.WAITING_APPROVAL -> AmberApproval
        BuddyMood.SLEEPING -> Color(0xFF6B7484)
        else -> accentColor
    }

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f

        val hopOffsetY = when (mood) {
            BuddyMood.HAPPY -> -h * 0.04f * pulse
            BuddyMood.SPEAKING -> -h * 0.02f * pulse
            else -> 0f
        }

        // Antenna stem & tip (raised slightly when waiting for approval)
        val antennaTilt = if (mood == BuddyMood.WAITING_APPROVAL) w * 0.06f else 0f
        val antennaTopY = h * 0.09f + hopOffsetY
        val bodyTopY = h * 0.25f + hopOffsetY
        drawLine(
            color = bodyColor,
            start = Offset(cx, bodyTopY + h * 0.04f),
            end = Offset(cx + antennaTilt, antennaTopY + h * 0.04f),
            strokeWidth = w * 0.065f,
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = bodyColor,
            radius = w * 0.075f,
            center = Offset(cx + antennaTilt, antennaTopY + h * 0.03f),
        )

        // Flat matte rounded body (zero glow)
        val bodyW = w * 0.80f * reactiveScale.coerceAtMost(1.08f)
        val bodyH = h * 0.65f * reactiveScale.coerceAtMost(1.08f)
        val bodyLeft = cx - bodyW / 2f
        drawRoundRect(
            color = bodyColor,
            topLeft = Offset(bodyLeft, bodyTopY),
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(bodyW * 0.30f, bodyW * 0.30f),
        )

        // Dark matte faceplate
        val faceW = bodyW * 0.74f
        val faceH = bodyH * 0.56f
        val faceLeft = cx - faceW / 2f
        val faceTop = bodyTopY + bodyH * 0.22f
        drawRoundRect(
            color = MidnightBg,
            topLeft = Offset(faceLeft, faceTop),
            size = Size(faceW, faceH),
            cornerRadius = CornerRadius(faceH * 0.36f, faceH * 0.36f),
        )

        // Expressive eyes mapped to all 8 moods
        val eyeY = faceTop + faceH * 0.48f
        val leftEyeX = faceLeft + faceW * 0.31f
        val rightEyeX = faceLeft + faceW * 0.69f
        val eyeR = faceH * 0.16f

        when (mood) {
            BuddyMood.IDLE -> {
                drawCircle(color = eyeColor, radius = eyeR, center = Offset(leftEyeX, eyeY))
                drawCircle(color = eyeColor, radius = eyeR, center = Offset(rightEyeX, eyeY))
            }

            BuddyMood.LISTENING -> {
                val r = eyeR * (1.05f + micAmplitude.coerceIn(0f, 1f) * 0.35f)
                drawCircle(color = eyeColor, radius = r, center = Offset(leftEyeX, eyeY))
                drawCircle(color = eyeColor, radius = r, center = Offset(rightEyeX, eyeY))
            }

            BuddyMood.THINKING -> {
                val shiftY = -faceH * 0.12f
                val shiftX = faceW * 0.06f * (pulse - 0.5f)
                drawCircle(color = eyeColor, radius = eyeR * 0.9f, center = Offset(leftEyeX + shiftX, eyeY + shiftY))
                drawCircle(color = eyeColor, radius = eyeR * 0.9f, center = Offset(rightEyeX + shiftX, eyeY + shiftY))
            }

            BuddyMood.USING_TOOL -> {
                // Focused squinting bars
                val stroke = Stroke(width = faceH * 0.14f, cap = StrokeCap.Round)
                drawLine(
                    color = eyeColor,
                    start = Offset(leftEyeX - eyeR, eyeY),
                    end = Offset(leftEyeX + eyeR, eyeY - eyeR * 0.25f),
                    strokeWidth = stroke.width,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = eyeColor,
                    start = Offset(rightEyeX - eyeR, eyeY - eyeR * 0.25f),
                    end = Offset(rightEyeX + eyeR, eyeY),
                    strokeWidth = stroke.width,
                    cap = StrokeCap.Round,
                )
            }

            BuddyMood.WAITING_APPROVAL -> {
                // Alert rounded eyes + tiny question/wave dot
                drawCircle(color = eyeColor, radius = eyeR * 1.15f, center = Offset(leftEyeX, eyeY))
                drawCircle(color = eyeColor, radius = eyeR * 1.15f, center = Offset(rightEyeX, eyeY))
            }

            BuddyMood.SPEAKING -> {
                drawCircle(color = eyeColor, radius = eyeR * 0.85f, center = Offset(leftEyeX, eyeY - faceH * 0.08f))
                drawCircle(color = eyeColor, radius = eyeR * 0.85f, center = Offset(rightEyeX, eyeY - faceH * 0.08f))
                // Animated mouth capsule
                val mouthW = faceW * (0.20f + 0.12f * pulse)
                val mouthH = faceH * (0.14f + 0.10f * pulse)
                drawRoundRect(
                    color = eyeColor,
                    topLeft = Offset(cx - mouthW / 2f, faceTop + faceH * 0.68f - mouthH / 2f),
                    size = Size(mouthW, mouthH),
                    cornerRadius = CornerRadius(mouthH, mouthH),
                )
            }

            BuddyMood.HAPPY -> {
                // Happy upturned eye arcs
                val arcSize = Size(eyeR * 2.1f, eyeR * 1.6f)
                val stroke = Stroke(width = faceH * 0.13f, cap = StrokeCap.Round)
                drawArc(
                    color = eyeColor,
                    startAngle = 195f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(leftEyeX - arcSize.width / 2f, eyeY - arcSize.height / 2f),
                    size = arcSize,
                    style = stroke,
                )
                drawArc(
                    color = eyeColor,
                    startAngle = 195f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(rightEyeX - arcSize.width / 2f, eyeY - arcSize.height / 2f),
                    size = arcSize,
                    style = stroke,
                )
            }

            BuddyMood.SLEEPING -> {
                val strokeW = faceH * 0.12f
                drawLine(
                    color = eyeColor,
                    start = Offset(leftEyeX - eyeR, eyeY + eyeR * 0.1f),
                    end = Offset(leftEyeX + eyeR, eyeY + eyeR * 0.1f),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = eyeColor,
                    start = Offset(rightEyeX - eyeR, eyeY + eyeR * 0.1f),
                    end = Offset(rightEyeX + eyeR, eyeY + eyeR * 0.1f),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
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
) {
    Box(modifier = modifier.size(size)) {
        MidnightMintBuddy(
            mood = BuddyMood.IDLE,
            size = size * 0.68f,
            accentColor = secondaryAccent,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 1.dp, y = 0.dp),
        )
        MidnightMintBuddy(
            mood = BuddyMood.HAPPY,
            size = size * 0.72f,
            accentColor = primaryAccent,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset(x = (-1).dp, y = 1.dp),
        )
    }
}

/**
 * Rounded folder + mini Midnight Mint Buddy badge for Projects.
 */
@Composable
fun ProjectBuddyBadge(
    accentColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
) {
    Box(modifier = modifier.size(size)) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            // Folder tab
            drawRoundRect(
                color = MidnightHairline,
                topLeft = Offset(w * 0.08f, h * 0.16f),
                size = Size(w * 0.42f, h * 0.24f),
                cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
            )
            // Folder body
            drawRoundRect(
                color = MidnightSurfaceElevated,
                topLeft = Offset(w * 0.08f, h * 0.28f),
                size = Size(w * 0.84f, h * 0.58f),
                cornerRadius = CornerRadius(w * 0.16f, w * 0.16f),
            )
            drawRoundRect(
                color = MidnightHairline,
                topLeft = Offset(w * 0.08f, h * 0.28f),
                size = Size(w * 0.84f, h * 0.58f),
                cornerRadius = CornerRadius(w * 0.16f, w * 0.16f),
                style = Stroke(width = 2.5f),
            )
        }
        MidnightMintBuddy(
            mood = BuddyMood.IDLE,
            size = size * 0.50f,
            accentColor = accentColor,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 2.dp, y = 2.dp),
        )
    }
}
