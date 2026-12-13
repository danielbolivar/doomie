package dev.hermes.android.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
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
    val isNearEar: Boolean = false,
)

/**
 * Injectable media playback backend for [VoiceNotePlayer].
 */
interface VoiceNoteMediaBackend {
    val isPlaying: Boolean
    val currentPosition: Int
    val duration: Int

    fun prepare(
        filePath: String,
        useEarpieceRouting: Boolean,
        speed: Float,
        onCompletion: () -> Unit,
    )

    fun start()
    fun pause()
    fun seekTo(positionMs: Int)
    fun setSpeed(speed: Float)
    fun setVolume(left: Float, right: Float)
    fun stopAndRelease()
}

/**
 * Injectable hardware audio focus, becoming-noisy, and proximity earpiece router for [VoiceNotePlayer].
 */
interface VoiceNoteAudioRouter {
    fun acquirePlaybackFocus(onFocusChange: (Int) -> Unit): Boolean
    fun abandonPlaybackFocus()
    fun registerNoisyReceiver(onBecomingNoisy: () -> Unit)
    fun unregisterNoisyReceiver()
    fun registerProximityListener(onNearEarChanged: (Boolean) -> Unit)
    fun unregisterProximityListener()
    fun setEarpieceRouting(nearEar: Boolean)
    fun restoreAudioRouting()
}

/**
 * Default [VoiceNoteMediaBackend] backed by [MediaPlayer].
 */
internal class AndroidVoiceNoteMediaBackend : VoiceNoteMediaBackend {
    private var mediaPlayer: MediaPlayer? = null

    override val isPlaying: Boolean
        get() = runCatching { mediaPlayer?.isPlaying == true }.getOrDefault(false)

    override val currentPosition: Int
        get() = runCatching { mediaPlayer?.currentPosition ?: 0 }.getOrDefault(0)

    override val duration: Int
        get() = runCatching { (mediaPlayer?.duration ?: 1).coerceAtLeast(1) }.getOrDefault(1)

    override fun prepare(
        filePath: String,
        useEarpieceRouting: Boolean,
        speed: Float,
        onCompletion: () -> Unit,
    ) {
        stopAndRelease()
        val mp = MediaPlayer()
        try {
            val usage = if (useEarpieceRouting) {
                AudioAttributes.USAGE_VOICE_COMMUNICATION
            } else {
                AudioAttributes.USAGE_MEDIA
            }
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(usage)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            mp.setDataSource(filePath)
            mp.prepare()
            setSpeedOnPlayer(mp, speed)
            mp.setOnCompletionListener { onCompletion() }
            mediaPlayer = mp
        } catch (t: Throwable) {
            runCatching { mp.release() }
            throw t
        }
    }

    override fun start() {
        mediaPlayer?.start()
    }

    override fun pause() {
        runCatching { mediaPlayer?.pause() }
    }

    override fun seekTo(positionMs: Int) {
        runCatching { mediaPlayer?.seekTo(positionMs) }
    }

    override fun setSpeed(speed: Float) {
        mediaPlayer?.let { setSpeedOnPlayer(it, speed) }
    }

    override fun setVolume(left: Float, right: Float) {
        runCatching { mediaPlayer?.setVolume(left, right) }
    }

    override fun stopAndRelease() {
        mediaPlayer?.let { mp ->
            runCatching {
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        }
        mediaPlayer = null
    }

    private fun setSpeedOnPlayer(mp: MediaPlayer, speed: Float) {
        runCatching {
            mp.playbackParams = PlaybackParams().setSpeed(speed)
        }
    }
}

/**
 * Real Android audio focus, `ACTION_AUDIO_BECOMING_NOISY`, and `TYPE_PROXIMITY` earpiece router.
 */
internal class AndroidVoiceNoteAudioRouter(
    context: Context,
) : VoiceNoteAudioRouter {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private var focusRequest: AudioFocusRequest? = null
    private var noisyReceiver: BroadcastReceiver? = null
    private var noisyReceiverRegistered = false

    private var proximityListener: SensorEventListener? = null
    private var proximityRegistered = false
    private var lastNearEar: Boolean? = null

    private var routingModified = false
    private var savedAudioMode: Int = AudioManager.MODE_NORMAL
    private var savedSpeakerphoneOn: Boolean = false

    override fun acquirePlaybackFocus(onFocusChange: (Int) -> Unit): Boolean {
        val manager = audioManager ?: return true
        abandonPlaybackFocus()
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(attrs)
            .setAcceptsDelayedFocusGain(false)
            .setOnAudioFocusChangeListener(onFocusChange)
            .build()
        val result = runCatching { manager.requestAudioFocus(request) }
            .getOrDefault(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        return if (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            focusRequest = request
            true
        } else {
            false
        }
    }

    override fun abandonPlaybackFocus() {
        val manager = audioManager ?: return
        val req = focusRequest ?: return
        focusRequest = null
        runCatching { manager.abandonAudioFocusRequest(req) }
    }

    override fun registerNoisyReceiver(onBecomingNoisy: () -> Unit) {
        if (noisyReceiverRegistered) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                    onBecomingNoisy()
                }
            }
        }
        val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        val registered = runCatching {
            ContextCompat.registerReceiver(
                appContext,
                receiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            true
        }.getOrDefault(false)
        if (registered) {
            noisyReceiver = receiver
            noisyReceiverRegistered = true
        }
    }

    override fun unregisterNoisyReceiver() {
        if (!noisyReceiverRegistered) return
        val receiver = noisyReceiver
        noisyReceiver = null
        noisyReceiverRegistered = false
        if (receiver != null) {
            runCatching { appContext.unregisterReceiver(receiver) }
        }
    }

    override fun registerProximityListener(onNearEarChanged: (Boolean) -> Unit) {
        if (proximityRegistered) return
        val manager = sensorManager ?: return
        val sensor = manager.getDefaultSensor(Sensor.TYPE_PROXIMITY) ?: return
        lastNearEar = null
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val values = event?.values ?: return
                if (values.isEmpty()) return
                val distance = values[0]
                val near = distance < sensor.maximumRange && distance < PROXIMITY_NEAR_CM
                if (lastNearEar != near) {
                    lastNearEar = near
                    onNearEarChanged(near)
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        val registered = runCatching {
            manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        }.getOrDefault(false)
        if (registered) {
            proximityListener = listener
            proximityRegistered = true
        }
    }

    override fun unregisterProximityListener() {
        if (!proximityRegistered) return
        val listener = proximityListener
        proximityListener = null
        proximityRegistered = false
        lastNearEar = null
        if (listener != null) {
            runCatching { sensorManager?.unregisterListener(listener) }
        }
    }

    @Suppress("DEPRECATION")
    override fun setEarpieceRouting(nearEar: Boolean) {
        val manager = audioManager ?: return
        if (nearEar) {
            if (!routingModified) {
                savedAudioMode = runCatching { manager.mode }.getOrDefault(AudioManager.MODE_NORMAL)
                savedSpeakerphoneOn = runCatching { manager.isSpeakerphoneOn }.getOrDefault(false)
                routingModified = true
            }
            runCatching { manager.mode = AudioManager.MODE_IN_COMMUNICATION }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val earpiece = runCatching {
                    manager.availableCommunicationDevices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                    }
                }.getOrNull()
                if (earpiece != null) {
                    runCatching { manager.setCommunicationDevice(earpiece) }
                } else {
                    runCatching { manager.isSpeakerphoneOn = false }
                }
            } else {
                runCatching { manager.isSpeakerphoneOn = false }
            }
        } else {
            restoreAudioRouting()
        }
    }

    @Suppress("DEPRECATION")
    override fun restoreAudioRouting() {
        if (!routingModified) return
        val manager = audioManager
        if (manager != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching { manager.clearCommunicationDevice() }
            }
            runCatching { manager.isSpeakerphoneOn = savedSpeakerphoneOn }
            runCatching { manager.mode = savedAudioMode }
        }
        routingModified = false
    }

    private companion object {
        const val PROXIMITY_NEAR_CM = 5.0f
    }
}

/**
 * Lightweight local WAV voice-note playback controller supporting play/pause,
 * waveform scrubbing, 1x / 1.5x / 2x playback speed, `AudioFocusRequest`,
 * `ACTION_AUDIO_BECOMING_NOISY` headset unplug pause, proximity earpiece routing,
 * and orphaned WAV cache cleanup.
 *
 * Strictly playback-only for recorded WAV voice notes (NO Text-to-Speech).
 */
class VoiceNotePlayer internal constructor(
    private val audioRouter: VoiceNoteAudioRouter?,
    private val mediaBackendFactory: () -> VoiceNoteMediaBackend,
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) {
    constructor(
        context: Context? = null,
    ) : this(
        audioRouter = context?.let { AndroidVoiceNoteAudioRouter(it) },
        mediaBackendFactory = { AndroidVoiceNoteMediaBackend() },
        dispatcher = Dispatchers.Main.immediate,
    )

    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private var mediaBackend: VoiceNoteMediaBackend? = null
    private var activeFilePath: String? = null
    private var tickerJob: Job? = null
    private var hasAudioFocus: Boolean = false
    private var hardwareListenersRegistered: Boolean = false

    private val _state = MutableStateFlow(VoiceNotePlaybackState())
    val state: StateFlow<VoiceNotePlaybackState> = _state.asStateFlow()

    fun togglePlay(messageId: String, filePath: String) {
        val current = _state.value
        if (current.activeMessageId == messageId && mediaBackend != null) {
            if (current.isPlaying) {
                pause()
            } else {
                resumeCurrent()
            }
            return
        }

        if (mediaBackend != null || current.activeMessageId != null || hasAudioFocus || hardwareListenersRegistered) {
            stop()
        }
        val file = File(filePath)
        if (!file.exists() || file.length() <= 44L) return

        val focusGranted = audioRouter?.acquirePlaybackFocus(::handleAudioFocusChange) ?: true
        if (!focusGranted) return
        if (audioRouter != null) {
            hasAudioFocus = true
        }

        val backend = mediaBackendFactory()
        val desiredSpeed = _state.value.speed
        runCatching {
            backend.prepare(
                filePath = file.absolutePath,
                useEarpieceRouting = false,
                speed = desiredSpeed,
                onCompletion = ::handlePlaybackCompleted,
            )
            val totalMs = backend.duration.coerceAtLeast(1)
            registerActiveHardwareListeners()
            backend.start()
            mediaBackend = backend
            activeFilePath = file.absolutePath
            _state.value = VoiceNotePlaybackState(
                activeMessageId = messageId,
                isPlaying = true,
                progress = 0f,
                currentPositionMs = 0,
                durationMs = totalMs,
                speed = desiredSpeed,
                isNearEar = false,
            )
            startProgressTicker()
        }.onFailure {
            runCatching { backend.stopAndRelease() }
            cleanupActiveHardwareListeners()
            mediaBackend = null
            activeFilePath = null
        }
    }

    fun pause() {
        val backend = mediaBackend
        val currentPos = backend?.currentPosition ?: _state.value.currentPositionMs
        val dur = backend?.duration?.coerceAtLeast(1) ?: _state.value.durationMs.coerceAtLeast(1)
        tickerJob?.cancel()
        tickerJob = null
        backend?.pause()
        cleanupActiveHardwareListeners()
        _state.update {
            it.copy(
                isPlaying = false,
                currentPositionMs = currentPos,
                durationMs = dur,
                progress = (currentPos.toFloat() / dur.toFloat()).coerceIn(0f, 1f),
                isNearEar = false,
            )
        }
    }

    fun seekToFraction(messageId: String, filePath: String, fraction: Float) {
        val clamped = fraction.coerceIn(0f, 1f)
        if (_state.value.activeMessageId != messageId || mediaBackend == null) {
            togglePlay(messageId, filePath)
        }
        val backend = mediaBackend ?: return
        val dur = backend.duration.coerceAtLeast(1)
        val targetMs = (dur * clamped).toInt().coerceIn(0, dur)
        backend.seekTo(targetMs)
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
        mediaBackend?.let { backend ->
            if (_state.value.isPlaying) {
                backend.setSpeed(next)
            }
        }
        _state.update { it.copy(speed = next) }
    }

    fun stop() {
        tickerJob?.cancel()
        tickerJob = null
        mediaBackend?.stopAndRelease()
        mediaBackend = null
        activeFilePath = null
        cleanupActiveHardwareListeners()
        _state.update {
            VoiceNotePlaybackState(speed = it.speed)
        }
    }

    fun release() {
        stop()
        scope.cancel()
    }

    private fun resumeCurrent() {
        val backend = mediaBackend ?: return
        val current = _state.value
        val focusGranted = audioRouter?.acquirePlaybackFocus(::handleAudioFocusChange) ?: true
        if (!focusGranted) return
        if (audioRouter != null) {
            hasAudioFocus = true
        }

        registerActiveHardwareListeners()
        backend.setVolume(1f, 1f)
        backend.setSpeed(current.speed)
        runCatching { backend.start() }
            .onFailure {
                cleanupActiveHardwareListeners()
                return
            }
        _state.update { it.copy(isPlaying = true) }
        startProgressTicker()
    }

    private fun handlePlaybackCompleted() {
        tickerJob?.cancel()
        tickerJob = null
        cleanupActiveHardwareListeners()
        _state.update {
            it.copy(
                isPlaying = false,
                progress = 0f,
                currentPositionMs = 0,
                isNearEar = false,
            )
        }
    }

    private fun handleAudioFocusChange(focusChange: Int) {
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            -> {
                scope.launch {
                    if (_state.value.isPlaying) {
                        pause()
                    }
                }
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                mediaBackend?.setVolume(0.25f, 0.25f)
            }

            AudioManager.AUDIOFOCUS_GAIN -> {
                mediaBackend?.setVolume(1f, 1f)
            }
        }
    }

    private fun handleBecomingNoisy() {
        scope.launch {
            if (_state.value.isPlaying) {
                pause()
            }
        }
    }

    private fun handleProximityChanged(nearEar: Boolean) {
        scope.launch {
            val current = _state.value
            if (!current.isPlaying || current.isNearEar == nearEar) return@launch

            audioRouter?.setEarpieceRouting(nearEar)
            _state.update { it.copy(isNearEar = nearEar) }

            val filePath = activeFilePath ?: return@launch
            val backend = mediaBackend ?: return@launch
            val resumePositionMs = backend.currentPosition.coerceAtLeast(current.currentPositionMs)
            val desiredSpeed = current.speed

            runCatching {
                backend.prepare(
                    filePath = filePath,
                    useEarpieceRouting = nearEar,
                    speed = desiredSpeed,
                    onCompletion = ::handlePlaybackCompleted,
                )
                if (resumePositionMs > 0) {
                    backend.seekTo(resumePositionMs)
                }
                backend.start()
            }
        }
    }

    private fun registerActiveHardwareListeners() {
        if (hardwareListenersRegistered) return
        audioRouter?.registerNoisyReceiver(::handleBecomingNoisy)
        audioRouter?.registerProximityListener(::handleProximityChanged)
        hardwareListenersRegistered = true
    }

    private fun cleanupActiveHardwareListeners() {
        if (hardwareListenersRegistered) {
            audioRouter?.unregisterNoisyReceiver()
            audioRouter?.unregisterProximityListener()
            audioRouter?.restoreAudioRouting()
            hardwareListenersRegistered = false
        }
        if (hasAudioFocus) {
            audioRouter?.abandonPlaybackFocus()
            hasAudioFocus = false
        }
    }

    private fun startProgressTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                val backend = mediaBackend ?: break
                if (!backend.isPlaying) break
                val pos = backend.currentPosition
                val dur = backend.duration.coerceAtLeast(1)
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

    companion object {
        const val DEFAULT_WAV_TTL_MILLIS = 7L * 24L * 60L * 60L * 1000L

        /**
         * Deletes orphaned voice-note `.wav` files in [cacheOrFilesDir] (and its `voice_notes`
         * subdirectory if present) that are not referenced in [activePaths] and whose age meets or
         * exceeds [maxAgeMillis].
         *
         * @return Number of stale `.wav` files deleted.
         */
        fun cleanupOrphanedWavFiles(
            cacheOrFilesDir: File,
            activePaths: Set<String>,
            maxAgeMillis: Long = DEFAULT_WAV_TTL_MILLIS,
            nowMillis: Long = System.currentTimeMillis(),
        ): Int {
            if (!cacheOrFilesDir.exists() || !cacheOrFilesDir.isDirectory) return 0

            val normalizedActive = buildSet {
                activePaths.forEach { raw ->
                    if (raw.isNotBlank()) {
                        add(raw)
                        runCatching { File(raw).absolutePath }.getOrNull()?.let(::add)
                        runCatching { File(raw).canonicalPath }.getOrNull()?.let(::add)
                    }
                }
            }

            val dirsToScan = buildList {
                add(cacheOrFilesDir)
                val nested = File(cacheOrFilesDir, "voice_notes")
                if (nested.exists() && nested.isDirectory && nested != cacheOrFilesDir) {
                    add(nested)
                }
            }

            var deletedCount = 0
            for (dir in dirsToScan) {
                val files = dir.listFiles() ?: continue
                for (file in files) {
                    if (!file.isFile || !file.extension.equals("wav", ignoreCase = true)) continue
                    val abs = file.absolutePath
                    val canon = runCatching { file.canonicalPath }.getOrNull()
                    if (abs in normalizedActive || (canon != null && canon in normalizedActive)) {
                        continue
                    }
                    val ageMillis = (nowMillis - file.lastModified()).coerceAtLeast(0L)
                    if (ageMillis >= maxAgeMillis && runCatching { file.delete() }.getOrDefault(false)) {
                        deletedCount++
                    }
                }
            }
            return deletedCount
        }
    }
}
