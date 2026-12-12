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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.hermes.android.ui.theme.Tinta
import kotlin.math.PI
import kotlin.math.sin

/**
 * Live audio waveform visualizer driven by real-time mic amplitude bars (`amplitudeBars`).
 * Styled for Doomie Tinta: high-contrast vertical monochrome capsules with perceptual response
 * so conversational speech produces clear, lively bars.
 */
@Composable
fun AudioWaveformBar(
    amplitudes: List<Float>,
    modifier: Modifier = Modifier,
    barCount: Int = 28,
    barColor: Color = Tinta.colors.ink,
    inactiveColor: Color = Tinta.colors.inkMuted.copy(alpha = 0.34f),
    height: Dp = 32.dp,
    isActive: Boolean = true,
) {
    val transition = rememberInfiniteTransition(label = "audio-waveform-idle")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "waveform-phase",
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        val count = barCount.coerceAtLeast(8)
        val totalWidth = size.width
        val totalHeight = size.height
        val slotWidth = totalWidth / count
        val barWidth = (slotWidth * 0.50f).coerceIn(2.6.dp.toPx(), 4.dp.toPx())
        val corner = CornerRadius(barWidth / 2f, barWidth / 2f)
        val minBarHeight = (totalHeight * 0.16f).coerceAtLeast(3.5.dp.toPx())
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
            val idleRipple = if (isActive) {
                0.09f + 0.055f * ((sin(phase + i * 0.30f) + 1f) * 0.5f)
            } else {
                0.08f
            }
            val rawLevel = if (hasLiveSample) {
                val curr = recent[sampleIndex].coerceIn(0.08f, 1f)
                val prev = recent.getOrElse(sampleIndex - 1) { curr }.coerceIn(0.08f, 1f)
                val next = recent.getOrElse(sampleIndex + 1) { curr }.coerceIn(0.08f, 1f)
                // Light 12/76/12 smoothing preserves speech peaks without jitter
                (prev * 0.12f + curr * 0.76f + next * 0.12f).coerceIn(0.08f, 1f)
            } else {
                idleRipple
            }

            // Gentle edge tapering so outer bars stay legible while center peaks shine
            val normPos = (i.toFloat() / (count - 1).coerceAtLeast(1)) * 2f - 1f
            val envelope = (1f - 0.16f * normPos * normPos).coerceIn(0.80f, 1f)
            val level = (rawLevel * envelope).coerceIn(0.08f, 1f)

            val barHeight = minBarHeight + (maxBarHeight - minBarHeight) * level
            val left = i * slotWidth + (slotWidth - barWidth) / 2f
            val top = (totalHeight - barHeight) / 2f

            val color = when {
                !isActive -> inactiveColor
                hasLiveSample -> barColor.copy(alpha = (0.68f + 0.32f * level).coerceIn(0.68f, 1f))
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
