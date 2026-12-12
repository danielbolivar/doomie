package dev.hermes.android.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.ui.theme.DoomieBlue
import dev.hermes.android.ui.theme.Tinta

val AgentAccentSwatches: List<Long> = listOf(
    0xFF60A5FA, // Electric Sky (Default Doomie)
    0xFF4F8BFF, // Tinta Cobalt
    0xFFA78BFA, // Violet
    0xFFF0B45A, // Amber
    0xFFF472B6, // Rose
    0xFFFB7185, // Coral
    0xFF2DD4BF, // Teal
    0xFF818CF8, // Indigo
)

/**
 * Renders a bot's custom uploaded avatar photo when [avatarDataUrl] is available,
 * otherwise falls back cleanly to [MidnightMintBuddy] in [buddyShape] tinted with [accentColor].
 */
@Composable
fun AgentAvatar(
    mood: BuddyMood,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    accentColor: Color = DoomieBlue,
    avatarDataUrl: String? = null,
    buddyShape: BuddyShape = BuddyShape.CLASSIC,
    animationSeed: String = "",
    showDisc: Boolean = false,
    micAmplitude: Float = 0f,
    contentDescription: String? = null,
) {
    val decodedBitmap = remember(avatarDataUrl) {
        decodeAvatarDataUrl(avatarDataUrl)
    }

    if (decodedBitmap != null) {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(Tinta.colors.surfaceElevated)
                .border(1.5.dp, accentColor.copy(alpha = 0.72f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                bitmap = decodedBitmap,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    } else {
        MidnightMintBuddy(
            mood = mood,
            modifier = modifier,
            size = size,
            accentColor = accentColor,
            micAmplitude = micAmplitude,
            showDisc = showDisc,
            shape = buddyShape,
            animationSeed = animationSeed,
            contentDescription = contentDescription,
        )
    }
}

private fun decodeAvatarDataUrl(dataUrl: String?): ImageBitmap? {
    if (dataUrl.isNullOrBlank()) return null
    return runCatching {
        val base64Part = dataUrl.substringAfter("base64,", missingDelimiterValue = dataUrl).trim()
        val bytes = Base64.decode(base64Part, Base64.DEFAULT)
        if (bytes.isEmpty()) return null
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }.getOrNull()
}
