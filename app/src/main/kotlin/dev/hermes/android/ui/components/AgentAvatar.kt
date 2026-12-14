package dev.hermes.android.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.core.model.DEFAULT_BUDDY_VISOR_HEX
import dev.hermes.android.ui.theme.DoomieBlue
import dev.hermes.android.ui.theme.MintTouch
import dev.hermes.android.ui.theme.Tinta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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

val BuddyVisorSwatches: List<Long> = listOf(
    0xFFF4EFE6, // Cream (Default warm visor)
    0xFFFFFFFF, // Paper
    0xFF09090B, // Obsidian
    0xFF1E293B, // Slate
    0xFF172554, // Midnight
    0xFF271C19, // Espresso
)

private val avatarBitmapCache = LruCache<String, ImageBitmap>(48)

/**
 * Renders a bot's custom uploaded avatar photo when [avatarDataUrl] is available
 * (decoded off the main thread with LRU caching and downsampling), otherwise falls back
 * cleanly to [MidnightMintBuddy] in [buddyShape] tinted with [accentColor].
 */
@Composable
fun AgentAvatar(
    mood: BuddyMood,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    accentColor: Color = DoomieBlue,
    visorColor: Color = LocalGlobalBuddyVisorColor.current ?: Color(DEFAULT_BUDDY_VISOR_HEX),
    avatarDataUrl: String? = null,
    buddyShape: BuddyShape = BuddyShape.CLASSIC,
    animationSeed: String = "",
    showDisc: Boolean = false,
    micAmplitude: Float = 0f,
    contentDescription: String? = null,
    onClick: (() -> Unit)? = null,
    interactiveBoop: Boolean = false,
    boopTriggerTick: Int = 0,
    forcedBoopReaction: BuddyBoopReaction? = null,
    onBoop: ((BuddyBoopReaction) -> Unit)? = null,
    animate: Boolean = true,
) {
    val decodedBitmap: ImageBitmap? = if (avatarDataUrl.isNullOrBlank()) {
        null
    } else {
        val targetPx = with(LocalDensity.current) { size.roundToPx().coerceAtLeast(64) }
        val cacheKey = "${avatarDataUrl.hashCode()}:${avatarDataUrl.length}:$targetPx"
        val cachedNow = avatarBitmapCache.get(cacheKey)
        produceState<ImageBitmap?>(initialValue = cachedNow, key1 = cacheKey) {
            val existing = avatarBitmapCache.get(cacheKey)
            if (existing != null) {
                value = existing
                return@produceState
            }
            val decoded = withContext(Dispatchers.Default) {
                decodeAvatarDataUrl(avatarDataUrl, targetPx)
            }
            if (decoded != null) {
                avatarBitmapCache.put(cacheKey, decoded)
            }
            value = decoded
        }.value
    }

    val interactiveModifier = if (onClick != null) {
        modifier
            .tintaMinTouchTarget(MintTouch.icon)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
    } else {
        modifier
    }

    if (decodedBitmap != null) {
        val colors = Tinta.colors
        val borderWidth = if (size <= 24.dp) 1.dp else 1.5.dp
        val ringColor = when (mood) {
            BuddyMood.WAITING_APPROVAL -> colors.amber
            BuddyMood.USING_TOOL, BuddyMood.THINKING, BuddyMood.SPEAKING, BuddyMood.LISTENING -> colors.accent
            else -> if (colors.isDark) accentColor.copy(alpha = 0.65f) else colors.hairlineStrong
        }
        Box(
            modifier = interactiveModifier,
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(colors.surfaceElevated)
                    .border(borderWidth, ringColor, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = decodedBitmap!!,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    } else {
        Box(
            modifier = interactiveModifier,
            contentAlignment = Alignment.Center,
        ) {
            MidnightMintBuddy(
                mood = mood,
                size = size,
                accentColor = accentColor,
                visorColor = visorColor,
                micAmplitude = micAmplitude,
                showDisc = showDisc,
                shape = buddyShape,
                animationSeed = animationSeed,
                contentDescription = contentDescription,
                interactiveBoop = interactiveBoop && onClick == null,
                boopTriggerTick = boopTriggerTick,
                forcedBoopReaction = forcedBoopReaction,
                onBoop = onBoop,
                animate = animate,
            )
        }
    }
}

private fun decodeAvatarDataUrl(dataUrl: String, targetPx: Int): ImageBitmap? = runCatching {
    val base64Part = dataUrl.substringAfter("base64,", missingDelimiterValue = dataUrl).trim()
    val bytes = Base64.decode(base64Part, Base64.DEFAULT)
    if (bytes.isEmpty()) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
    if (maxDim > 0 && targetPx > 0) {
        while (maxDim / (sample * 2) >= targetPx * 2) {
            sample *= 2
        }
    }
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
}.getOrNull()
