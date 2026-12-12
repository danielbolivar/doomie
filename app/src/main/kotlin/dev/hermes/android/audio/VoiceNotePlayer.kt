package dev.hermes.android.audio

import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class VoiceNotePlaybackState(
    val activeMessageId: String? = null,
    val isPlaying: Boolean = false,
    val progress: Float = 0f,
    val currentPositionMs: Int = 0,
    val durationMs: Int = 0,
    val speed: Float = 1f,
)

/**
 * Lightweight local WAV voice-note playback controller supporting play/pause,
 * waveform scrubbing, and 1x / 1.5x / 2x playback speed.
 */
class VoiceNotePlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var tickerJob: Job? = null

    private val _state = MutableStateFlow(VoiceNotePlaybackState())
    val state: StateFlow<VoiceNotePlaybackState> = _state.asStateFlow()

    fun togglePlay(messageId: String, filePath: String) {
        val current = _state.value
        if (current.activeMessageId == messageId && mediaPlayer != null) {
            val mp = mediaPlayer ?: return
            if (current.isPlaying) {
                runCatching { mp.pause() }
                tickerJob?.cancel()
                _state.update { it.copy(isPlaying = false) }
            } else {
                runCatching {
                    applySpeed(mp, current.speed)
                    mp.start()
                }
                startProgressTicker()
                _state.update { it.copy(isPlaying = true) }
            }
            return
        }

        stop()
        val file = File(filePath)
        if (!file.exists() || file.length() <= 44L) return

        val mp = MediaPlayer()
        runCatching {
            mp.setDataSource(file.absolutePath)
            mp.prepare()
            val totalMs = mp.duration.coerceAtLeast(1)
            val desiredSpeed = _state.value.speed
            applySpeed(mp, desiredSpeed)
            mp.setOnCompletionListener {
                tickerJob?.cancel()
                _state.update {
                    it.copy(
                        isPlaying = false,
                        progress = 0f,
                        currentPositionMs = 0,
                    )
                }
            }
            mp.start()
            mediaPlayer = mp
            _state.value = VoiceNotePlaybackState(
                activeMessageId = messageId,
                isPlaying = true,
                progress = 0f,
                currentPositionMs = 0,
                durationMs = totalMs,
                speed = desiredSpeed,
            )
            startProgressTicker()
        }.onFailure {
            runCatching { mp.release() }
        }
    }

    fun seekToFraction(messageId: String, filePath: String, fraction: Float) {
        val clamped = fraction.coerceIn(0f, 1f)
        if (_state.value.activeMessageId != messageId || mediaPlayer == null) {
            togglePlay(messageId, filePath)
        }
        val mp = mediaPlayer ?: return
        val dur = mp.duration.coerceAtLeast(1)
        val targetMs = (dur * clamped).toInt().coerceIn(0, dur)
        runCatching { mp.seekTo(targetMs) }
        _state.update {
            it.copy(
                progress = clamped,
                currentPositionMs = targetMs,
                durationMs = dur,
            )
        }
    }

    fun cycleSpeed() {
        val next = when (_state.value.speed) {
            1f -> 1.5f
            1.5f -> 2f
            else -> 1f
        }
        mediaPlayer?.let { mp ->
            if (_state.value.isPlaying) {
                applySpeed(mp, next)
            }
        }
        _state.update { it.copy(speed = next) }
    }

    fun stop() {
        tickerJob?.cancel()
        tickerJob = null
        mediaPlayer?.let { mp ->
            runCatching {
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        }
        mediaPlayer = null
        _state.update {
            VoiceNotePlaybackState(speed = it.speed)
        }
    }

    private fun applySpeed(mp: MediaPlayer, speed: Float) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                mp.playbackParams = PlaybackParams().setSpeed(speed)
            }
        }
    }

    private fun startProgressTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                val mp = mediaPlayer ?: break
                val playing = runCatching { mp.isPlaying }.getOrDefault(false)
                if (!playing) break
                val pos = runCatching { mp.currentPosition }.getOrDefault(0)
                val dur = runCatching { mp.duration }.getOrDefault(1).coerceAtLeast(1)
                _state.update {
                    it.copy(
                        isPlaying = true,
                        currentPositionMs = pos,
                        durationMs = dur,
                        progress = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f),
                    )
                }
                delay(50L)
            }
        }
    }
}
