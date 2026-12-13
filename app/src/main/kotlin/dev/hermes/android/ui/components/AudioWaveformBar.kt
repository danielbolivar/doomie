package dev.hermes.android.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.hermes.android.ui.theme.LocalReducedMotion
import dev.hermes.android.ui.theme.Tinta
import kotlin.math.PI
import kotlin.math.sin

/**
 * Live audio waveform visualizer driven by real-time mic amplitude bars (`amplitudeBars`).
 * Reads phase inside the Canvas draw pass and skips infinite animations when inactive or
 * Reduced Motion is enabled to guarantee zero unnecessary recompositions.
 */
@Composable
fun AudioWaveformBar(
    amplitudes: List<Float>,
    modifier: Modifier = Modifier,
    barCount: Int = 42,
    barColor: Color = Tinta.colors.ink,
    inactiveColor: Color = Tinta.colors.inkMuted.copy(alpha = 0.30f),
    height: Dp = 30.dp,
    isActive: Boolean = true,
) {
    val reducedMotion = LocalReducedMotion.current
    val phaseState: State<Float> = if (isActive && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "audio-waveform-idle")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "waveform-phase",
        )
    } else {
        rememberUpdatedState(0f)
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .semantics {
                contentDescription = if (isActive) "Recording audio waveform" else "Audio waveform"
            },
    ) {
        val phase = phaseState.value
        val count = barCount.coerceAtLeast(12)
        val totalWidth = size.width
        val totalHeight = size.height
        val slotWidth = totalWidth / count
        val barWidth = (slotWidth * 0.42f).coerceIn(1.4.dp.toPx(), 2.0.dp.toPx())
        val corner = CornerRadius(barWidth / 2f, barWidth / 2f)
        val minBarHeight = (totalHeight * 0.12f).coerceAtLeast(2.5.dp.toPx())
        val maxBarHeight = (totalHeight * 0.96f).coerceAtLeast(minBarHeight + 1f)

        val recent = if (amplitudes.size > count) {
            amplitudes.takeLast(count)
        } else {
            amplitudes
        }
        val emptyLeading = (count - recent.size).coerceAtLeast(0)

        for (i in 0 until count) {
            val sampleIndex = i - emptyLeading
            val hasLiveSample = sampleIndex >= 0 && sampleIndex < recent.size
            val idleRipple = if (isActive && !reducedMotion) {
                0.08f + 0.045f * ((sin(phase + i * 0.24f) + 1f) * 0.5f)
            } else {
                0.08f
            }
            val rawLevel = if (hasLiveSample) {
                val curr = recent[sampleIndex].coerceIn(0.08f, 1f)
                val prev = recent.getOrElse(sampleIndex - 1) { curr }.coerceIn(0.08f, 1f)
                val next = recent.getOrElse(sampleIndex + 1) { curr }.coerceIn(0.08f, 1f)
                (prev * 0.08f + curr * 0.84f + next * 0.08f).coerceIn(0.08f, 1f)
            } else {
                idleRipple
            }

            val normPos = (i.toFloat() / (count - 1).coerceAtLeast(1)) * 2f - 1f
            val envelope = (1f - 0.14f * normPos * normPos).coerceIn(0.84f, 1f)
            val level = (rawLevel * envelope).coerceIn(0.08f, 1f)

            val barHeight = minBarHeight + (maxBarHeight - minBarHeight) * level
            val left = i * slotWidth + (slotWidth - barWidth) / 2f
            val top = (totalHeight - barHeight) / 2f

            val color = when {
                !isActive -> inactiveColor
                hasLiveSample -> barColor.copy(alpha = (0.72f + 0.28f * level).coerceIn(0.72f, 1f))
                else -> inactiveColor
            }

            drawRoundRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = corner,
            )
        }
    }
}
