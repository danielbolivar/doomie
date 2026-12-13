package dev.hermes.android.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.hermes.android.ui.theme.LocalReducedMotion
import dev.hermes.android.ui.theme.Tinta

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
    if (reducedMotion) {
        Text(text = text, style = tabularStyle, color = color, modifier = modifier)
        return
    }
    Row(modifier = modifier) {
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
 * Subtle vertical dissolve gradient so scrolling lists melt cleanly behind the floating dock
 * or chat composer instead of clipping abruptly.
 */
@Composable
fun EdgeFadeOverlay(
    modifier: Modifier = Modifier,
    height: Dp = 26.dp,
    fromBottom: Boolean = true,
    color: Color = Tinta.colors.bg,
) {
    val colors = if (fromBottom) {
        listOf(Color.Transparent, color.copy(alpha = 0.88f), color)
    } else {
        listOf(color, color.copy(alpha = 0.88f), Color.Transparent)
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(Brush.verticalGradient(colors)),
    )
}
