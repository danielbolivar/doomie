package dev.hermes.android.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import dev.hermes.android.core.protocol.HermesGatewayClient
import dev.hermes.android.core.protocol.HermesHttpClient
import dev.hermes.android.core.protocol.HermesJson
import dev.hermes.android.core.protocol.TokenProvider
import dev.hermes.android.core.protocol.TranscribeBatchResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.atomic.AtomicLong
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLPeerUnverifiedException
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import kotlin.math.sqrt

/**
 * Injectable microphone capture seam (16 kHz mono PCM s16le).
 */
interface AudioInputSource {
    fun start(sampleRateHz: Int = VoiceStreamEngine.DEFAULT_STT_SAMPLE_RATE)
    fun readPcmFrame(): ByteArray?
    fun stop()
    fun release()
    fun isCaptureSilencedBySystem(): Boolean = false
}

internal fun isActiveCallMode(audioMode: Int): Boolean =
    audioMode == AudioManager.MODE_IN_COMMUNICATION ||
        audioMode == AudioManager.MODE_IN_CALL ||
        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            audioMode == AudioManager.MODE_CALL_SCREENING)

/**
 * Injectable low-latency speaker playback seam (PCM s16le).
 */
interface AudioOutputSink {
    fun configure(sampleRateHz: Int, channels: Int)
    fun writePcm(pcmBytes: ByteArray)
    fun pauseAndFlush()
    fun release()
}

sealed interface TranscribeStreamEvent {
    data class Partial(val text: String) : TranscribeStreamEvent
    data class Final(val transcript: String, val provider: String = "") : TranscribeStreamEvent
    data class Error(val message: String, val isNoLiveStt: Boolean) : TranscribeStreamEvent
}

interface TranscribeStreamSession {
    val incoming: Flow<TranscribeStreamEvent>
    suspend fun sendStart(sampleRateHz: Int)
    suspend fun sendAudioFrame(pcmBytes: ByteArray)
    suspend fun sendEndOfSpeech()
    suspend fun close()
}

sealed interface SpeakStreamEvent {
    data class Start(val sampleRateHz: Int, val channels: Int) : SpeakStreamEvent
    data class AudioChunk(val pcmBytes: ByteArray) : SpeakStreamEvent
    data object Done : SpeakStreamEvent
    data class Error(val message: String) : SpeakStreamEvent
}

interface SpeakStreamSession {
    val incoming: Flow<SpeakStreamEvent>
    suspend fun sendText(text: String)
    suspend fun sendDone()
    suspend fun sendStop()
    suspend fun close()
}

/**
 * Injectable transport seam abstracting `/api/audio/transcribe-stream`, `/api/audio/speak-stream`,
 * `/api/audio/transcribe`, leases, and `session.interrupt`.
 */
interface VoiceStreamTransport {
    suspend fun acquireSttLease(baseUrl: String, bearerToken: String?, active: Boolean)
    suspend fun acquireTtsLease(baseUrl: String, bearerToken: String?, active: Boolean)
    suspend fun openTranscribeStream(
        baseUrl: String,
        profile: String,
        bearerToken: String?,
    ): TranscribeStreamSession

    suspend fun transcribeBatch(
        baseUrl: String,
        wavBytes: ByteArray,
        profile: String,
        bearerToken: String?,
    ): TranscribeBatchResponse

    suspend fun openSpeakStream(
        baseUrl: String,
        profile: String,
        bearerToken: String?,
    ): SpeakStreamSession

    suspend fun interruptSession(sessionId: String)
}

enum class VoicePhase {
    IDLE,
    LISTENING,
    TRANSCRIBING,
    SPEAKING,
    ERROR,
}

data class VoiceEngineState(
    val phase: VoicePhase = VoicePhase.IDLE,
    val micRms: Float = 0f,
    val amplitudeBars: List<Float> = emptyList(),
    val partialTranscript: String = "",
    val finalTranscript: String = "",
    val isBatchFallback: Boolean = false,
    val ttsSampleRateHz: Int = VoiceStreamEngine.DEFAULT_TTS_SAMPLE_RATE,
    val ttsChannels: Int = 1,
    val turnGeneration: Long = 0L,
    val errorMessage: String? = null,
)

data class RecordedVoiceClip(
    val pcmBytes: ByteArray,
    val wavBytes: ByteArray,
    val durationSeconds: Int,
    val waveformBars: List<Float>,
    val useOnDeviceStt: Boolean,
    val baseUrl: String,
    val profile: String,
    val bearerToken: String?,
)

/**
 * Real Android [AudioInputSource] using [AudioRecord] (`VOICE_COMMUNICATION` + AEC + NS).
 * Supports Bluetooth SCO / BLE headset preferred device routing and non-blocking tail buffer
 * draining on [stop] so the final ~140ms of speech is never abruptly truncated.
 */
class AndroidAudioInputSource(
    context: Context? = null,
) : AudioInputSource {
    private val appContext = context?.applicationContext
    private var audioRecord: AudioRecord? = null
    private var aec: AcousticEchoCanceler? = null
    private var noiseSuppressor: NoiseSuppressor? = null
    private var frameSizeBytes: Int = 1280 // 40ms @ 16kHz 16-bit mono

    @Volatile
    private var isDraining: Boolean = false
    private var drainedFrameCount: Int = 0

    @SuppressLint("MissingPermission")
    override fun start(sampleRateHz: Int) {
        release()
        isDraining = false
        drainedFrameCount = 0
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRateHz,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(sampleRateHz / 5)
        frameSizeBytes = ((sampleRateHz * 2) / 25).coerceAtLeast(640) // ~40ms frame

        val audioManager = appContext?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val inActiveCall = audioManager != null && runCatching { isActiveCallMode(audioManager.mode) }.getOrDefault(false)

        val record = if (inActiveCall) {
            // During an active VoIP/phone call, use VOICE_RECOGNITION (fallback MIC) instead of
            // competing as a second VOICE_COMMUNICATION call stream.
            createInitializedAudioRecord(
                sources = intArrayOf(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    MediaRecorder.AudioSource.MIC,
                ),
                sampleRateHz = sampleRateHz,
                bufferSizeBytes = minBuf * 2,
            )
        } else {
            createInitializedAudioRecord(
                sources = intArrayOf(MediaRecorder.AudioSource.VOICE_COMMUNICATION),
                sampleRateHz = sampleRateHz,
                bufferSizeBytes = minBuf * 2,
            )
        } ?: throw IllegalStateException("AudioRecord failed to initialize")

        if (!inActiveCall) {
            val ctx = appContext
            if (ctx != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching {
                    val btInput = audioManager?.getDevices(AudioManager.GET_DEVICES_INPUTS)?.firstOrNull { device ->
                        device.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                                device.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
                    }
                    if (btInput != null) {
                        record.preferredDevice = btInput
                    }
                }
            }

            val sessionId = record.audioSessionId
            if (AcousticEchoCanceler.isAvailable()) {
                aec = runCatching {
                    AcousticEchoCanceler.create(sessionId)?.apply { enabled = true }
                }.getOrNull()
            }
            if (NoiseSuppressor.isAvailable()) {
                noiseSuppressor = runCatching {
                    NoiseSuppressor.create(sessionId)?.apply { enabled = true }
                }.getOrNull()
            }
        }

        record.startRecording()
        audioRecord = record
    }

    @SuppressLint("MissingPermission")
    private fun createInitializedAudioRecord(
        sources: IntArray,
        sampleRateHz: Int,
        bufferSizeBytes: Int,
    ): AudioRecord? {
        for (source in sources) {
            val candidate = runCatching {
                AudioRecord(
                    source,
                    sampleRateHz,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSizeBytes,
                )
            }.getOrNull() ?: continue
            if (candidate.state == AudioRecord.STATE_INITIALIZED) {
                return candidate
            }
            runCatching { candidate.release() }
        }
        return null
    }

    override fun isCaptureSilencedBySystem(): Boolean {
        val record = audioRecord ?: return false
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        return runCatching {
            record.activeRecordingConfiguration?.isClientSilenced == true
        }.getOrDefault(false)
    }

    override fun readPcmFrame(): ByteArray? {
        val record = audioRecord ?: return null
        val buffer = ByteArray(frameSizeBytes)
        if (!isDraining) {
            val read = record.read(buffer, 0, buffer.size, AudioRecord.READ_BLOCKING)
            if (read > 0) {
                return if (read == buffer.size) buffer else buffer.copyOf(read)
            }
            if (!isDraining) {
                return null
            }
        }
        if (drainedFrameCount >= MAX_DRAIN_FRAMES) {
            return null
        }
        val drained = record.read(buffer, 0, buffer.size, AudioRecord.READ_NON_BLOCKING)
        return if (drained > 0) {
            drainedFrameCount++
            if (drained == buffer.size) buffer else buffer.copyOf(drained)
        } else {
            null
        }
    }

    override fun stop() {
        isDraining = true
        runCatching {
            if (audioRecord?.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                audioRecord?.stop()
            }
        }
    }

    override fun release() {
        stop()
        runCatching { aec?.release() }
        aec = null
        runCatching { noiseSuppressor?.release() }
        noiseSuppressor = null
        runCatching { audioRecord?.release() }
        audioRecord = null
    }

    private companion object {
        const val MAX_DRAIN_FRAMES = 16
    }
}

/**
 * Injectable hardware capture audio focus and Bluetooth SCO / communication device router
 * for [VoiceStreamEngine].
 */
interface VoiceCaptureAudioRouter {
    fun acquireCaptureFocusAndRouting(onAudioFocusLost: () -> Unit): Boolean
    fun releaseCaptureFocusAndRouting()
}

/**
 * Real Android capture audio focus + Bluetooth SCO / `setCommunicationDevice` (API 31+) router.
 */
internal class AndroidVoiceCaptureAudioRouter(
    context: Context,
) : VoiceCaptureAudioRouter {
    private val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val lock = Any()

    private var focusRequest: AudioFocusRequest? = null
    private var communicationDeviceApplied = false
    private var legacyScoApplied = false
    private var previousAudioMode: Int = AudioManager.MODE_NORMAL
    private var previousScoOn: Boolean = false

    @Suppress("DEPRECATION")
    override fun acquireCaptureFocusAndRouting(onAudioFocusLost: () -> Unit): Boolean {
        val manager = audioManager ?: return true
        synchronized(lock) {
            releaseLocked(manager)

            // Call-aware mode: when a VoIP (Discord, WhatsApp, Meet) or phone call is already active,
            // do NOT request exclusive AudioFocus or alter AudioManager.mode / BT routing so we never
            // drop the call audio or fail with "Audio focus denied".
            val currentMode = runCatching { manager.mode }.getOrDefault(AudioManager.MODE_NORMAL)
            if (isActiveCallMode(currentMode)) {
                return true
            }

            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                .setAudioAttributes(attrs)
                .setAcceptsDelayedFocusGain(false)
                .setOnAudioFocusChangeListener { change ->
                    if (change == AudioManager.AUDIOFOCUS_LOSS ||
                        change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
                    ) {
                        onAudioFocusLost()
                    }
                }
                .build()

            val focusResult = runCatching { manager.requestAudioFocus(req) }
                .getOrDefault(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
            if (focusResult != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                return false
            }
            focusRequest = req

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val btCommDevice = runCatching {
                    manager.availableCommunicationDevices.firstOrNull { dev ->
                        dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                            dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
                    }
                }.getOrNull()
                if (btCommDevice != null) {
                    previousAudioMode = runCatching { manager.mode }.getOrDefault(AudioManager.MODE_NORMAL)
                    runCatching {
                        manager.mode = AudioManager.MODE_IN_COMMUNICATION
                        manager.setCommunicationDevice(btCommDevice)
                        communicationDeviceApplied = true
                    }
                }
            } else {
                val hasBtSco = runCatching {
                    manager.isBluetoothScoAvailableOffCall &&
                        manager.getDevices(AudioManager.GET_DEVICES_INPUTS).any {
                            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
                        }
                }.getOrDefault(false)
                if (hasBtSco) {
                    previousAudioMode = runCatching { manager.mode }.getOrDefault(AudioManager.MODE_NORMAL)
                    previousScoOn = runCatching { manager.isBluetoothScoOn }.getOrDefault(false)
                    runCatching {
                        manager.mode = AudioManager.MODE_IN_COMMUNICATION
                        manager.isBluetoothScoOn = true
                        manager.startBluetoothSco()
                        legacyScoApplied = true
                    }
                }
            }
            return true
        }
    }

    override fun releaseCaptureFocusAndRouting() {
        val manager = audioManager ?: return
        synchronized(lock) {
            releaseLocked(manager)
        }
    }

    @Suppress("DEPRECATION")
    private fun releaseLocked(manager: AudioManager) {
        if (communicationDeviceApplied) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching { manager.clearCommunicationDevice() }
            }
            runCatching { manager.mode = previousAudioMode }
            communicationDeviceApplied = false
        }
        if (legacyScoApplied) {
            runCatching { manager.stopBluetoothSco() }
            runCatching { manager.isBluetoothScoOn = previousScoOn }
            runCatching { manager.mode = previousAudioMode }
            legacyScoApplied = false
        }
        focusRequest?.let { req ->
            runCatching { manager.abandonAudioFocusRequest(req) }
        }
        focusRequest = null
    }
}

/**
 * Real Android [AudioOutputSink] backed by low-latency streaming [AudioTrack] and transient ducking audio focus.
 */
class AndroidAudioOutputSink(
    context: Context,
) : AudioOutputSink {
    private val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var audioTrack: AudioTrack? = null
    private var focusRequest: AudioFocusRequest? = null
    private var currentSampleRate: Int = 0
    private var currentChannels: Int = 0

    override fun configure(sampleRateHz: Int, channels: Int) {
        if (audioTrack != null && currentSampleRate == sampleRateHz && currentChannels == channels) {
            if (audioTrack?.playState != AudioTrack.PLAYSTATE_PLAYING) {
                requestFocus()
                audioTrack?.play()
            }
            return
        }
        releaseTrackOnly()

        val channelMask = if (channels <= 1) {
            AudioFormat.CHANNEL_OUT_MONO
        } else {
            AudioFormat.CHANNEL_OUT_STEREO
        }
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRateHz,
            channelMask,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(sampleRateHz / 5)

        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

        val format = AudioFormat.Builder()
            .setSampleRate(sampleRateHz)
            .setChannelMask(channelMask)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .build()

        val track = AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(format)
            .setBufferSizeInBytes(minBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .build()

        requestFocus()
        track.play()
        audioTrack = track
        currentSampleRate = sampleRateHz
        currentChannels = channels
    }

    override fun writePcm(pcmBytes: ByteArray) {
        val track = audioTrack ?: return
        if (pcmBytes.isEmpty()) return
        if (track.playState != AudioTrack.PLAYSTATE_PLAYING) {
            track.play()
        }
        track.write(pcmBytes, 0, pcmBytes.size, AudioTrack.WRITE_BLOCKING)
    }

    override fun pauseAndFlush() {
        val track = audioTrack ?: return
        runCatching {
            track.pause()
            track.flush()
        }
        abandonFocus()
    }

    override fun release() {
        releaseTrackOnly()
        abandonFocus()
    }

    private fun releaseTrackOnly() {
        runCatching {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.release()
        }
        audioTrack = null
        currentSampleRate = 0
        currentChannels = 0
    }

    private fun requestFocus() {
        val manager = audioManager ?: return
        if (focusRequest == null) {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attrs)
                .setOnAudioFocusChangeListener { }
                .build()
        }
        focusRequest?.let { manager.requestAudioFocus(it) }
    }

    private fun abandonFocus() {
        val manager = audioManager ?: return
        focusRequest?.let { manager.abandonAudioFocusRequest(it) }
    }
}

/**
 * Lightweight RFC 6455 WebSocket connection supporting `ws://` and `wss://` with text and binary frames.
 */
internal class Rfc6455WebSocketConnection private constructor(
    private val socket: Socket,
    private val input: BufferedInputStream,
    private val output: OutputStream,
) {
    private val writeMutex = Mutex()
    private val random = SecureRandom()

    suspend fun sendText(text: String) {
        sendFrame(OPCODE_TEXT, text.toByteArray(StandardCharsets.UTF_8))
    }

    suspend fun sendBinary(bytes: ByteArray) {
        sendFrame(OPCODE_BINARY, bytes)
    }

    suspend fun close() {
        runCatching { sendFrame(OPCODE_CLOSE, ByteArray(0)) }
        runCatching { socket.close() }
    }

    fun readFrames(): Flow<Pair<Boolean, ByteArray>> = flow {
        val fragmentedPayload = ByteArrayOutputStream()
        var fragmentedIsText = true

        while (!socket.isClosed) {
            val firstByte = input.read()
            if (firstByte < 0) break
            val secondByte = input.read()
            if (secondByte < 0) break

            val fin = (firstByte and 0x80) != 0
            val opcode = firstByte and 0x0F
            val masked = (secondByte and 0x80) != 0
            var payloadLen = (secondByte and 0x7F).toLong()

            if (payloadLen == 126L) {
                val b1 = readByteOrThrow(input)
                val b2 = readByteOrThrow(input)
                payloadLen = ((b1 shl 8) or b2).toLong()
            } else if (payloadLen == 127L) {
                val lenBytes = readExact(input, 8)
                payloadLen = ByteBuffer.wrap(lenBytes).order(ByteOrder.BIG_ENDIAN).long
            }

            val maskKey = if (masked) readExact(input, 4) else null
            require(payloadLen in 0..MAX_FRAME_BYTES) { "WebSocket frame too large: $payloadLen" }
            val payload = readExact(input, payloadLen.toInt())
            if (maskKey != null) {
                for (i in payload.indices) {
                    payload[i] = (payload[i].toInt() xor maskKey[i % 4].toInt()).toByte()
                }
            }

            when (opcode) {
                OPCODE_CLOSE -> break
                OPCODE_PING -> sendFrame(OPCODE_PONG, payload)
                OPCODE_PONG -> Unit
                OPCODE_TEXT, OPCODE_BINARY -> {
                    if (fin) {
                        emit((opcode == OPCODE_TEXT) to payload)
                    } else {
                        fragmentedPayload.reset()
                        fragmentedPayload.write(payload)
                        fragmentedIsText = (opcode == OPCODE_TEXT)
                    }
                }
                OPCODE_CONTINUATION -> {
                    fragmentedPayload.write(payload)
                    if (fin) {
                        val assembled = fragmentedPayload.toByteArray()
                        fragmentedPayload.reset()
                        emit(fragmentedIsText to assembled)
                    }
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun sendFrame(opcode: Int, payload: ByteArray) = writeMutex.withLock {
        withContext(Dispatchers.IO) {
            val out = ByteArrayOutputStream(payload.size + 14)
            out.write(0x80 or (opcode and 0x0F))

            val len = payload.size
            when {
                len <= 125 -> out.write(0x80 or len)
                len <= 65_535 -> {
                    out.write(0x80 or 126)
                    out.write((len ushr 8) and 0xFF)
                    out.write(len and 0xFF)
                }
                else -> {
                    out.write(0x80 or 127)
                    val lenBuf = ByteBuffer.allocate(8).order(ByteOrder.BIG_ENDIAN).putLong(len.toLong()).array()
                    out.write(lenBuf)
                }
            }

            val mask = ByteArray(4)
            random.nextBytes(mask)
            out.write(mask)

            val maskedPayload = ByteArray(len)
            for (i in 0 until len) {
                maskedPayload[i] = (payload[i].toInt() xor mask[i % 4].toInt()).toByte()
            }
            out.write(maskedPayload)

            output.write(out.toByteArray())
            output.flush()
        }
    }

    companion object {
        private const val OPCODE_CONTINUATION = 0x0
        private const val OPCODE_TEXT = 0x1
        private const val OPCODE_BINARY = 0x2
        private const val OPCODE_CLOSE = 0x8
        private const val OPCODE_PING = 0x9
        private const val OPCODE_PONG = 0xA
        private const val MAX_FRAME_BYTES = 16L * 1024L * 1024L
        private const val WS_MAGIC_GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"

        suspend fun connect(
            wsUrl: String,
            bearerToken: String? = null,
            connectTimeoutMs: Int = 10_000,
        ): Rfc6455WebSocketConnection = withContext(Dispatchers.IO) {
            val uri = URI(wsUrl)
            val isSecure = uri.scheme.equals("wss", ignoreCase = true)
            val host = uri.host ?: throw IllegalArgumentException("Missing host in WS URL: $wsUrl")
            val port = if (uri.port > 0) uri.port else if (isSecure) 443 else 80
            val pathAndQuery = buildString {
                append(uri.rawPath?.takeIf { it.isNotEmpty() } ?: "/")
                if (!uri.rawQuery.isNullOrEmpty()) {
                    append('?').append(uri.rawQuery)
                }
            }

            val rawSocket = Socket()
            rawSocket.connect(InetSocketAddress(host, port), connectTimeoutMs)
            val socket: Socket = if (isSecure) {
                val ssl = (SSLSocketFactory.getDefault() as SSLSocketFactory)
                    .createSocket(rawSocket, host, port, true) as SSLSocket
                ssl.sslParameters = ssl.sslParameters.apply {
                    endpointIdentificationAlgorithm = "HTTPS"
                }
                ssl.startHandshake()
                if (!HttpsURLConnection.getDefaultHostnameVerifier().verify(host, ssl.session)) {
                    runCatching { ssl.close() }
                    throw SSLPeerUnverifiedException("Hostname verification failed for $host")
                }
                ssl
            } else {
                rawSocket
            }

            val keyBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
            val secKey = Base64.getEncoder().encodeToString(keyBytes)
            val expectedAccept = Base64.getEncoder().encodeToString(
                MessageDigest.getInstance("SHA-1")
                    .digest((secKey + WS_MAGIC_GUID).toByteArray(StandardCharsets.US_ASCII)),
            )

            val hostHeader = if ((isSecure && port == 443) || (!isSecure && port == 80)) host else "$host:$port"
            val handshake = buildString {
                append("GET $pathAndQuery HTTP/1.1\r\n")
                append("Host: $hostHeader\r\n")
                append("Upgrade: websocket\r\n")
                append("Connection: Upgrade\r\n")
                append("Sec-WebSocket-Key: $secKey\r\n")
                append("Sec-WebSocket-Version: 13\r\n")
                if (!bearerToken.isNullOrBlank()) {
                    append("Authorization: Bearer $bearerToken\r\n")
                }
                append("\r\n")
            }

            val out = socket.getOutputStream()
            out.write(handshake.toByteArray(StandardCharsets.US_ASCII))
            out.flush()

            val input = BufferedInputStream(socket.getInputStream())
            val statusLine = readHeaderLine(input)
            if (!statusLine.contains("101")) {
                socket.close()
                throw IllegalStateException("WebSocket upgrade failed: $statusLine")
            }
            var acceptHeader: String? = null
            while (true) {
                val line = readHeaderLine(input)
                if (line.isEmpty()) break
                if (line.startsWith("Sec-WebSocket-Accept:", ignoreCase = true)) {
                    acceptHeader = line.substringAfter(':').trim()
                }
            }
            if (acceptHeader != null && acceptHeader != expectedAccept) {
                socket.close()
                throw IllegalStateException("Invalid Sec-WebSocket-Accept header")
            }

            Rfc6455WebSocketConnection(socket = socket, input = input, output = out)
        }

        private fun readHeaderLine(input: InputStream): String {
            val bytes = ByteArrayOutputStream()
            while (true) {
                val b = input.read()
                if (b < 0) break
                if (b == '\n'.code) break
                if (b != '\r'.code) bytes.write(b)
            }
            return String(bytes.toByteArray(), StandardCharsets.US_ASCII)
        }

        private fun readByteOrThrow(input: InputStream): Int {
            val b = input.read()
            if (b < 0) throw EOFException("Unexpected EOF in WebSocket frame")
            return b
        }

        private fun readExact(input: InputStream, count: Int): ByteArray {
            val buf = ByteArray(count)
            var offset = 0
            while (offset < count) {
                val read = input.read(buf, offset, count - offset)
                if (read < 0) throw EOFException("Unexpected EOF in WebSocket payload")
                offset += read
            }
            return buf
        }
    }
}

/**
 * Real Hermes Gateway `:9120` transport using [HermesHttpClient] for REST leases/tickets/batch STT
 * and [Rfc6455WebSocketConnection] for `/api/audio/transcribe-stream` and `/api/audio/speak-stream`.
 */
class GatewayVoiceStreamTransport(
    private val httpClient: HermesHttpClient,
    private val gatewayClient: HermesGatewayClient? = null,
    private val tokenProvider: TokenProvider? = null,
) : VoiceStreamTransport {

    override suspend fun acquireSttLease(baseUrl: String, bearerToken: String?, active: Boolean) {
        val token = resolveToken(bearerToken)
        httpClient.acquireSttLease(baseUrl = baseUrl, bearerToken = token, active = active)
    }

    override suspend fun acquireTtsLease(baseUrl: String, bearerToken: String?, active: Boolean) {
        val token = resolveToken(bearerToken)
        httpClient.acquireTtsLease(baseUrl = baseUrl, bearerToken = token, active = active)
    }

    override suspend fun openTranscribeStream(
        baseUrl: String,
        profile: String,
        bearerToken: String?,
    ): TranscribeStreamSession {
        val token = resolveToken(bearerToken)
        val ticket = if (!token.isNullOrBlank()) {
            runCatching {
                httpClient.requestSocketTickets(baseUrl, token, listOf("transcribe-stream"))["transcribe-stream"]
            }.getOrNull()
        } else {
            null
        }
        val wsUrl = HermesHttpClient.buildTranscribeStreamUrl(
            baseUrl = baseUrl,
            profile = profile,
            ticket = ticket,
            token = if (ticket.isNullOrBlank()) token else null,
        )
        val conn = Rfc6455WebSocketConnection.connect(wsUrl = wsUrl, bearerToken = token)
        return GatewayTranscribeStreamSession(conn)
    }

    override suspend fun transcribeBatch(
        baseUrl: String,
        wavBytes: ByteArray,
        profile: String,
        bearerToken: String?,
    ): TranscribeBatchResponse {
        val token = resolveToken(bearerToken)
        return httpClient.transcribeBatch(
            baseUrl = baseUrl,
            audioBytes = wavBytes,
            mimeType = "audio/wav",
            profile = profile,
            bearerToken = token,
        )
    }

    override suspend fun openSpeakStream(
        baseUrl: String,
        profile: String,
        bearerToken: String?,
    ): SpeakStreamSession {
        val token = resolveToken(bearerToken)
        val ticket = if (!token.isNullOrBlank()) {
            runCatching {
                httpClient.requestSocketTickets(baseUrl, token, listOf("speak-stream"))["speak-stream"]
            }.getOrNull()
        } else {
            null
        }
        val wsUrl = HermesHttpClient.buildSpeakStreamUrl(
            baseUrl = baseUrl,
            profile = profile,
            ticket = ticket,
            token = if (ticket.isNullOrBlank()) token else null,
        )
        val conn = Rfc6455WebSocketConnection.connect(wsUrl = wsUrl, bearerToken = token)
        return GatewaySpeakStreamSession(conn)
    }

    override suspend fun interruptSession(sessionId: String) {
        if (sessionId.isNotBlank()) {
            runCatching { gatewayClient?.interruptSession(sessionId) }
        }
    }

    private suspend fun resolveToken(explicit: String?): String? =
        explicit?.takeIf { it.isNotBlank() } ?: tokenProvider?.currentAccessToken()

    private class GatewayTranscribeStreamSession(
        private val conn: Rfc6455WebSocketConnection,
    ) : TranscribeStreamSession {
        override val incoming: Flow<TranscribeStreamEvent> = flow {
            conn.readFrames().collect { (isText, data) ->
                if (isText) {
                    parseTranscribeMessage(String(data, StandardCharsets.UTF_8))?.let { emit(it) }
                }
            }
        }

        override suspend fun sendStart(sampleRateHz: Int) {
            val payload = buildJsonObject { put("sample_rate", sampleRateHz) }.toString()
            conn.sendText(payload)
        }

        override suspend fun sendAudioFrame(pcmBytes: ByteArray) {
            conn.sendBinary(pcmBytes)
        }

        override suspend fun sendEndOfSpeech() {
            val payload = buildJsonObject { put("eos", true) }.toString()
            conn.sendText(payload)
        }

        override suspend fun close() {
            conn.close()
        }
    }

    private class GatewaySpeakStreamSession(
        private val conn: Rfc6455WebSocketConnection,
    ) : SpeakStreamSession {
        override val incoming: Flow<SpeakStreamEvent> = flow {
            conn.readFrames().collect { (isText, data) ->
                if (isText) {
                    parseSpeakMessage(String(data, StandardCharsets.UTF_8))?.let { emit(it) }
                } else {
                    emit(SpeakStreamEvent.AudioChunk(data))
                }
            }
        }

        override suspend fun sendText(text: String) {
            val payload = buildJsonObject { put("text", text) }.toString()
            conn.sendText(payload)
        }

        override suspend fun sendDone() {
            val payload = buildJsonObject { put("done", true) }.toString()
            conn.sendText(payload)
        }

        override suspend fun sendStop() {
            val payload = buildJsonObject { put("stop", true) }.toString()
            conn.sendText(payload)
        }

        override suspend fun close() {
            conn.close()
        }
    }

    companion object {
        fun parseTranscribeMessage(raw: String): TranscribeStreamEvent? {
            val obj = runCatching { HermesJson.decodeFromString<JsonObject>(raw) }.getOrNull() ?: return null
            val type = (obj["type"] as? JsonPrimitive)?.contentOrNull?.lowercase() ?: return null
            return when (type) {
                "partial" -> TranscribeStreamEvent.Partial(
                    text = (obj["text"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                )
                "final" -> TranscribeStreamEvent.Final(
                    transcript = (obj["transcript"] as? JsonPrimitive)?.contentOrNull
                        ?: (obj["text"] as? JsonPrimitive)?.contentOrNull
                        ?: "",
                    provider = (obj["provider"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                )
                "error" -> {
                    val message = (obj["message"] as? JsonPrimitive)?.contentOrNull ?: "STT stream error"
                    TranscribeStreamEvent.Error(
                        message = message,
                        isNoLiveStt = message.contains("no live stt", ignoreCase = true),
                    )
                }
                else -> null
            }
        }

        fun parseSpeakMessage(raw: String): SpeakStreamEvent? {
            val obj = runCatching { HermesJson.decodeFromString<JsonObject>(raw) }.getOrNull() ?: return null
            val type = (obj["type"] as? JsonPrimitive)?.contentOrNull?.lowercase() ?: return null
            return when (type) {
                "start" -> SpeakStreamEvent.Start(
                    sampleRateHz = (obj["sample_rate"] as? JsonPrimitive)?.intOrNull
                        ?: VoiceStreamEngine.DEFAULT_TTS_SAMPLE_RATE,
                    channels = (obj["channels"] as? JsonPrimitive)?.intOrNull ?: 1,
                )
                "done", "end", "complete" -> SpeakStreamEvent.Done
                "error" -> SpeakStreamEvent.Error(
                    message = (obj["message"] as? JsonPrimitive)?.contentOrNull ?: "TTS stream error",
                )
                else -> null
            }
        }
    }
}

/**
 * Coordinates low-latency Hermes voice input/output:
 * - 16 kHz mono PCM streaming over `WS /api/audio/transcribe-stream` with smoothed RMS (`alpha = 0.35f`)
 * - Transparent automatic fallback to `POST /api/audio/transcribe` (44-byte RIFF/WAV header, 25 MiB cap)
 * - Streaming TTS over `WS /api/audio/speak-stream` with dynamic sample-rate configuration
 * - Instant `<20ms` barge-in guarded by [turnGeneration]
 */
class VoiceStreamEngine(
    private val audioInput: AudioInputSource,
    private val audioOutput: AudioOutputSink,
    private val transport: VoiceStreamTransport,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val onDeviceTranscriber: (suspend (ByteArray, Int) -> Result<String>)? = null,
    context: Context? = null,
    private val captureAudioRouter: VoiceCaptureAudioRouter? = context?.let { AndroidVoiceCaptureAudioRouter(it) },
    private val tailFlushDelayMs: Long = DEFAULT_TAIL_FLUSH_DELAY_MS,
) {
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val turnGeneration = AtomicLong(0L)
    private val transcriptionGeneration = AtomicLong(0L)

    private val _state = MutableStateFlow(VoiceEngineState())
    val state: StateFlow<VoiceEngineState> = _state.asStateFlow()

    private val _completedTranscripts = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val completedTranscripts: Flow<String> = _completedTranscripts

    private var captureJob: Job? = null
    private var streamConnectJob: Job? = null
    private var transcribeIncomingJob: Job? = null
    private var speakJob: Job? = null
    @Volatile
    private var activeTranscribeAttemptJob: Job? = null
    @Volatile
    private var skipStreamConnectWaitOnStop: Boolean = false

    @Volatile
    private var activeTranscribeSession: TranscribeStreamSession? = null
    @Volatile
    private var activeSpeakSession: SpeakStreamSession? = null
    @Volatile
    private var activeSessionId: String = ""
    @Volatile
    private var activeBaseUrl: String = ""
    @Volatile
    private var activeProfile: String = "default"
    @Volatile
    private var activeBearerToken: String? = null
    @Volatile
    private var activeBatchFallback: Boolean = false
    @Volatile
    private var activeUseOnDeviceStt: Boolean = false
    @Volatile
    private var liveTerminalFinal: String? = null
    @Volatile
    private var liveTerminalError: String? = null
    @Volatile
    private var smoothedRms: Float = 0f

    private val recordedPcmBuffer = ByteArrayOutputStream()
    private val pendingStreamFrames = ArrayDeque<ByteArray>()
    private var pendingStreamBytes = 0
    private val streamSendMutex = Mutex()
    private val amplitudeHistory = ArrayDeque<Float>(MAX_WAVEFORM_BARS)
    private var waveformWindowFrameCount = 0
    private var waveformWindowPeakRms = 0f
    private var lastWaveformBar = 0.1f
    private val bufferLock = Any()

    suspend fun warmUpLeases(
        baseUrl: String,
        bearerToken: String? = null,
    ) = withContext(ioDispatcher) {
        runCatching { transport.acquireSttLease(baseUrl, bearerToken, active = true) }
        runCatching { transport.acquireTtsLease(baseUrl, bearerToken, active = true) }
    }

    suspend fun releaseLeases(
        baseUrl: String,
        bearerToken: String? = null,
    ) = withContext(ioDispatcher) {
        runCatching { transport.acquireSttLease(baseUrl, bearerToken, active = false) }
        runCatching { transport.acquireTtsLease(baseUrl, bearerToken, active = false) }
    }

    fun startListening(
        baseUrl: String,
        profile: String = "default",
        bearerToken: String? = null,
        forceBatchMode: Boolean = false,
        useOnDeviceStt: Boolean = false,
        sampleRateHz: Int = DEFAULT_STT_SAMPLE_RATE,
    ) {
        transcriptionGeneration.incrementAndGet()
        stopListeningOnly()
        activeBaseUrl = baseUrl
        activeProfile = profile
        activeBearerToken = bearerToken
        activeBatchFallback = forceBatchMode || useOnDeviceStt
        activeUseOnDeviceStt = useOnDeviceStt
        liveTerminalFinal = null
        liveTerminalError = null
        skipStreamConnectWaitOnStop = false
        smoothedRms = 0f
        synchronized(bufferLock) {
            recordedPcmBuffer.reset()
            pendingStreamFrames.clear()
            pendingStreamBytes = 0
            amplitudeHistory.clear()
            waveformWindowFrameCount = 0
            waveformWindowPeakRms = 0f
            lastWaveformBar = 0.1f
        }

        val focusGranted = captureAudioRouter?.acquireCaptureFocusAndRouting {
            handleCaptureAudioFocusLost()
        } ?: true
        if (!focusGranted) {
            _state.update {
                it.copy(
                    phase = VoicePhase.ERROR,
                    micRms = 0f,
                    amplitudeBars = emptyList(),
                    errorMessage = "Audio focus denied",
                )
            }
            return
        }

        _state.update {
            it.copy(
                phase = VoicePhase.LISTENING,
                micRms = 0f,
                amplitudeBars = emptyList(),
                partialTranscript = "",
                finalTranscript = "",
                isBatchFallback = forceBatchMode || useOnDeviceStt,
                errorMessage = null,
            )
        }

        captureJob = scope.launch {
            if (!forceBatchMode && !useOnDeviceStt) {
                streamConnectJob = scope.launch {
                    val streamSession = runCatching {
                        transport.openTranscribeStream(baseUrl, profile, bearerToken).also { session ->
                            session.sendStart(sampleRateHz)
                        }
                    }.onFailure {
                        activeBatchFallback = true
                        synchronized(bufferLock) {
                            pendingStreamFrames.clear()
                            pendingStreamBytes = 0
                        }
                        _state.update { st -> st.copy(isBatchFallback = true) }
                    }.getOrNull()

                    if (streamSession != null) {
                        try {
                            transcribeIncomingJob = scope.launch {
                                streamSession.incoming.collect { evt ->
                                    when (evt) {
                                        is TranscribeStreamEvent.Partial -> {
                                            _state.update { it.copy(partialTranscript = evt.text) }
                                        }
                                        is TranscribeStreamEvent.Final -> {
                                            val clean = evt.transcript.trim()
                                            liveTerminalFinal = clean
                                            _state.update {
                                                it.copy(
                                                    phase = VoicePhase.IDLE,
                                                    finalTranscript = clean,
                                                    partialTranscript = clean,
                                                    micRms = 0f,
                                                )
                                            }
                                            if (clean.isNotEmpty()) {
                                                _completedTranscripts.tryEmit(clean)
                                            }
                                            this@launch.cancel()
                                        }
                                        is TranscribeStreamEvent.Error -> {
                                            if (evt.isNoLiveStt) {
                                                activeBatchFallback = true
                                                activeTranscribeSession = null
                                                synchronized(bufferLock) {
                                                    pendingStreamFrames.clear()
                                                    pendingStreamBytes = 0
                                                }
                                                runCatching { streamSession.close() }
                                                _state.update { it.copy(isBatchFallback = true) }
                                                this@launch.cancel()
                                            } else {
                                                liveTerminalError = evt.message
                                                _state.update {
                                                    it.copy(
                                                        phase = VoicePhase.ERROR,
                                                        errorMessage = evt.message,
                                                    )
                                                }
                                                this@launch.cancel()
                                            }
                                        }
                                    }
                                }
                            }

                            streamSendMutex.withLock {
                                while (true) {
                                    val buffered = synchronized(bufferLock) {
                                        if (pendingStreamFrames.isEmpty()) {
                                            null
                                        } else {
                                            val next = pendingStreamFrames.removeFirst()
                                            pendingStreamBytes = (pendingStreamBytes - next.size).coerceAtLeast(0)
                                            next
                                        }
                                    } ?: break
                                    if (activeBatchFallback) break
                                    runCatching { streamSession.sendAudioFrame(buffered) }
                                }
                                if (!activeBatchFallback) {
                                    activeTranscribeSession = streamSession
                                } else {
                                    runCatching { streamSession.close() }
                                }
                            }
                        } catch (ce: CancellationException) {
                            if (activeTranscribeSession !== streamSession) {
                                runCatching { streamSession.close() }
                            }
                            throw ce
                        }
                    }
                }
            }

            try {
                // Start microphone capture immediately without waiting for network WS handshake
                audioInput.start(sampleRateHz)
                var consecutiveSystemSilencedFrames = 0
                while (isActive) {
                    val frame = audioInput.readPcmFrame() ?: break
                    val instantRms = computePcm16Rms(frame)
                    if (instantRms < 0.0001f && audioInput.isCaptureSilencedBySystem()) {
                        consecutiveSystemSilencedFrames++
                        if (consecutiveSystemSilencedFrames >= MAX_CONSECUTIVE_SILENCED_FRAMES) {
                            throw IllegalStateException("Microphone is in use by your active call")
                        }
                    } else {
                        consecutiveSystemSilencedFrames = 0
                    }
                    smoothedRms = smoothRms(smoothedRms, instantRms)
                    val barsSnapshot = synchronized(bufferLock) {
                        if (recordedPcmBuffer.size() + frame.size <= MAX_BATCH_PCM_BYTES) {
                            recordedPcmBuffer.write(frame)
                        }
                        if (activeTranscribeSession == null && !activeBatchFallback) {
                            if (pendingStreamBytes + frame.size <= MAX_BATCH_PCM_BYTES) {
                                pendingStreamFrames.addLast(frame)
                                pendingStreamBytes += frame.size
                            }
                        }
                        if (instantRms > waveformWindowPeakRms) {
                            waveformWindowPeakRms = instantRms
                        }
                        waveformWindowFrameCount += 1
                        val shouldEmitBar = amplitudeHistory.isEmpty() ||
                            waveformWindowFrameCount >= WAVEFORM_FRAMES_PER_BAR
                        if (shouldEmitBar) {
                            val blendedRms = (waveformWindowPeakRms * 0.72f + smoothedRms * 0.28f)
                            val rawBar = rmsToWaveformBar(blendedRms)
                            val calmBar = (lastWaveformBar * 0.18f + rawBar * 0.82f).coerceIn(0.08f, 1f)
                            lastWaveformBar = calmBar
                            waveformWindowFrameCount = 0
                            waveformWindowPeakRms = 0f
                            if (amplitudeHistory.size >= MAX_WAVEFORM_BARS) {
                                amplitudeHistory.removeFirst()
                            }
                            amplitudeHistory.addLast(calmBar)
                            amplitudeHistory.toList()
                        } else {
                            null
                        }
                    }
                    _state.update { current ->
                        current.copy(
                            micRms = smoothedRms,
                            amplitudeBars = barsSnapshot ?: current.amplitudeBars,
                        )
                    }

                    val liveSession = activeTranscribeSession
                    if (liveSession != null && !activeBatchFallback) {
                        flushPendingAndSendFrame(liveSession, frame)
                    }
                }

                // Wait briefly for any in-flight WS connect & flush remaining buffered pre-roll/tail frames
                if (!skipStreamConnectWaitOnStop) {
                    withTimeoutOrNull(STREAM_CONNECT_FLUSH_TIMEOUT_MS) {
                        streamConnectJob?.join()
                    }
                }
                val liveSession = activeTranscribeSession
                if (liveSession != null && !activeBatchFallback) {
                    flushPendingFramesOnly(liveSession)
                }
            } catch (err: CancellationException) {
                throw err
            } catch (err: Throwable) {
                _state.update {
                    it.copy(
                        phase = VoicePhase.ERROR,
                        errorMessage = err.message ?: "Audio capture failed",
                        micRms = 0f,
                    )
                }
            } finally {
                audioInput.stop()
                captureAudioRouter?.releaseCaptureFocusAndRouting()
            }
        }
    }

    private suspend fun flushPendingAndSendFrame(
        liveSession: TranscribeStreamSession,
        frame: ByteArray,
    ) {
        streamSendMutex.withLock {
            while (true) {
                val buffered = synchronized(bufferLock) {
                    if (pendingStreamFrames.isEmpty()) {
                        null
                    } else {
                        val next = pendingStreamFrames.removeFirst()
                        pendingStreamBytes = (pendingStreamBytes - next.size).coerceAtLeast(0)
                        next
                    }
                } ?: break
                if (activeBatchFallback) break
                runCatching { liveSession.sendAudioFrame(buffered) }
            }
            if (!activeBatchFallback) {
                runCatching { liveSession.sendAudioFrame(frame) }
            }
        }
    }

    private suspend fun flushPendingFramesOnly(liveSession: TranscribeStreamSession) {
        streamSendMutex.withLock {
            while (true) {
                val buffered = synchronized(bufferLock) {
                    if (pendingStreamFrames.isEmpty()) {
                        null
                    } else {
                        val next = pendingStreamFrames.removeFirst()
                        pendingStreamBytes = (pendingStreamBytes - next.size).coerceAtLeast(0)
                        next
                    }
                } ?: break
                if (activeBatchFallback) break
                runCatching { liveSession.sendAudioFrame(buffered) }
            }
        }
    }

    private suspend fun stopAndDrainCaptureJob(cancelStreamConnect: Boolean = false) {
        val activeCapture = captureJob
        if (activeCapture?.isActive == true && tailFlushDelayMs > 0L) {
            delay(tailFlushDelayMs)
        }
        if (cancelStreamConnect) {
            skipStreamConnectWaitOnStop = true
            streamConnectJob?.cancel()
        }
        audioInput.stop()
        if (activeCapture != null) {
            val drainedCleanly = withTimeoutOrNull(TAIL_DRAIN_TIMEOUT_MS) {
                activeCapture.join()
                true
            } ?: false
            if (!drainedCleanly) {
                activeCapture.cancel()
                activeCapture.join()
            }
        }
        captureJob = null
        streamConnectJob = null
        captureAudioRouter?.releaseCaptureFocusAndRouting()
    }

    private fun handleCaptureAudioFocusLost() {
        if (_state.value.phase != VoicePhase.LISTENING) return
        transcriptionGeneration.incrementAndGet()
        stopListeningOnly()
        _state.update {
            it.copy(
                phase = VoicePhase.IDLE,
                micRms = 0f,
                amplitudeBars = emptyList(),
            )
        }
    }

    /**
     * Stops recording cleanly (with tail buffer drain so the final ~140ms of speech is preserved),
     * unlocks the UI composer, and returns the captured audio clip + downsampled waveform so the
     * chat can render a WhatsApp/Telegram-style Voice Note bubble while transcription runs
     * asynchronously in the background.
     */
    suspend fun stopListeningToVoiceClip(
        sampleRateHz: Int = DEFAULT_STT_SAMPLE_RATE,
    ): RecordedVoiceClip? = withContext(ioDispatcher) {
        stopAndDrainCaptureJob(cancelStreamConnect = true)

        val oldLive = activeTranscribeSession
        activeTranscribeSession = null
        transcribeIncomingJob?.cancel()
        transcribeIncomingJob = null
        if (oldLive != null) {
            runCatching { oldLive.close() }
        }

        val (pcmBytes, barsSnapshot) = synchronized(bufferLock) {
            val bytes = recordedPcmBuffer.toByteArray()
            val bars = amplitudeHistory.toList()
            recordedPcmBuffer.reset()
            pendingStreamFrames.clear()
            pendingStreamBytes = 0
            amplitudeHistory.clear()
            waveformWindowFrameCount = 0
            waveformWindowPeakRms = 0f
            bytes to bars
        }

        _state.update {
            it.copy(
                phase = VoicePhase.IDLE,
                micRms = 0f,
                amplitudeBars = emptyList(),
            )
        }

        if (pcmBytes.isEmpty()) return@withContext null
        val wavBytes = buildWavBytes(pcmBytes, sampleRateHz = sampleRateHz, channels = 1, bitsPerSample = 16)
        val durationSec = ((pcmBytes.size.toDouble() / (sampleRateHz * 2.0)).toInt()).coerceAtLeast(1)
        val staticBars = downsampleWaveform(barsSnapshot, targetCount = 32)
        RecordedVoiceClip(
            pcmBytes = pcmBytes,
            wavBytes = wavBytes,
            durationSeconds = durationSec,
            waveformBars = staticBars,
            useOnDeviceStt = activeUseOnDeviceStt,
            baseUrl = activeBaseUrl,
            profile = activeProfile,
            bearerToken = activeBearerToken,
        )
    }

    /**
     * Transcribes a previously captured [RecordedVoiceClip] in the background without blocking
     * the composer or interfering with new recordings.
     */
    suspend fun transcribeVoiceClip(
        clip: RecordedVoiceClip,
        sampleRateHz: Int = DEFAULT_STT_SAMPLE_RATE,
    ): Result<String> = withContext(ioDispatcher) {
        runCatching {
            if (clip.useOnDeviceStt) {
                val transcriber = onDeviceTranscriber
                    ?: throw IllegalStateException("On-device speech recognition is not configured")
                if (clip.pcmBytes.isEmpty()) {
                    ""
                } else {
                    transcriber.invoke(clip.pcmBytes, sampleRateHz).getOrThrow().trim()
                }
            } else {
                require(clip.wavBytes.size <= MAX_BATCH_AUDIO_BYTES) {
                    "Recorded audio (${clip.wavBytes.size} bytes) exceeds 25 MiB limit"
                }
                transport.transcribeBatch(
                    baseUrl = clip.baseUrl,
                    wavBytes = clip.wavBytes,
                    profile = clip.profile,
                    bearerToken = clip.bearerToken,
                ).transcript.trim()
            }
        }
    }

    suspend fun stopListeningAndTranscribe(
        sampleRateHz: Int = DEFAULT_STT_SAMPLE_RATE,
    ): Result<String> = withContext(ioDispatcher) {
        val myGen = transcriptionGeneration.get()
        activeTranscribeAttemptJob = coroutineContext[Job]
        try {
            runCatching {
                if (transcriptionGeneration.get() != myGen) {
                    throw CancellationException("Transcription cancelled")
                }
                stopAndDrainCaptureJob()

                val pcmBytes = synchronized(bufferLock) { recordedPcmBuffer.toByteArray() }
                val liveSession = activeTranscribeSession

                if (transcriptionGeneration.get() != myGen) {
                    throw CancellationException("Transcription cancelled")
                }
                _state.update { it.copy(phase = VoicePhase.TRANSCRIBING, micRms = 0f) }

                if (liveSession != null && !activeBatchFallback) {
                    if (transcriptionGeneration.get() != myGen) {
                        throw CancellationException("Transcription cancelled")
                    }
                    if (liveTerminalFinal == null && liveTerminalError == null) {
                        liveSession.sendEndOfSpeech()
                        withTimeoutOrNull(5_000L) {
                            transcribeIncomingJob?.join()
                        }
                    }
                    runCatching { liveSession.close() }
                    transcribeIncomingJob?.cancel()
                    transcribeIncomingJob = null
                    activeTranscribeSession = null

                    if (transcriptionGeneration.get() != myGen) {
                        throw CancellationException("Transcription cancelled")
                    }
                    val terminalError = liveTerminalError
                    if (terminalError != null && !activeBatchFallback) {
                        throw IllegalStateException(terminalError)
                    }
                    val terminalFinal = liveTerminalFinal
                    if (terminalFinal != null && !activeBatchFallback) {
                        _state.update {
                            it.copy(
                                phase = VoicePhase.IDLE,
                                finalTranscript = terminalFinal,
                                partialTranscript = terminalFinal,
                            )
                        }
                        return@runCatching terminalFinal
                    }
                }

                if (transcriptionGeneration.get() != myGen) {
                    throw CancellationException("Transcription cancelled")
                }

                // On-device Parakeet STT path (zero server round-trip)
                if (activeUseOnDeviceStt) {
                    val transcriber = onDeviceTranscriber
                        ?: throw IllegalStateException("On-device speech recognition is not configured")
                    val localTranscript = if (pcmBytes.isEmpty()) {
                        ""
                    } else {
                        transcriber.invoke(pcmBytes, sampleRateHz).getOrThrow().trim()
                    }
                    if (transcriptionGeneration.get() != myGen) {
                        throw CancellationException("Transcription cancelled")
                    }
                    _state.update {
                        it.copy(
                            phase = VoicePhase.IDLE,
                            micRms = 0f,
                            amplitudeBars = emptyList(),
                            isBatchFallback = true,
                            finalTranscript = localTranscript,
                            partialTranscript = localTranscript,
                        )
                    }
                    if (localTranscript.isNotEmpty()) {
                        _completedTranscripts.tryEmit(localTranscript)
                    }
                    return@runCatching localTranscript
                }

                // Batch fallback (`POST /api/audio/transcribe` with 44-byte RIFF/WAV header, <= 25 MiB)
                val wavBytes = buildWavBytes(pcmBytes, sampleRateHz = sampleRateHz, channels = 1, bitsPerSample = 16)
                require(wavBytes.size <= MAX_BATCH_AUDIO_BYTES) {
                    "Recorded audio (${wavBytes.size} bytes) exceeds 25 MiB limit"
                }
                val response = transport.transcribeBatch(
                    baseUrl = activeBaseUrl,
                    wavBytes = wavBytes,
                    profile = activeProfile,
                    bearerToken = activeBearerToken,
                )
                if (transcriptionGeneration.get() != myGen) {
                    throw CancellationException("Transcription cancelled")
                }
                val transcript = response.transcript.trim()
                _state.update {
                    it.copy(
                        phase = VoicePhase.IDLE,
                        micRms = 0f,
                        amplitudeBars = emptyList(),
                        isBatchFallback = true,
                        finalTranscript = transcript,
                        partialTranscript = transcript,
                    )
                }
                if (transcript.isNotEmpty()) {
                    _completedTranscripts.tryEmit(transcript)
                }
                transcript
            }.onFailure { err ->
                if (err is CancellationException) {
                    if (_state.value.phase == VoicePhase.TRANSCRIBING) {
                        _state.update { it.copy(phase = VoicePhase.IDLE, micRms = 0f) }
                    }
                    throw err
                }
                _state.update {
                    it.copy(
                        phase = VoicePhase.ERROR,
                        errorMessage = err.message ?: "Transcription failed",
                        micRms = 0f,
                    )
                }
            }
        } finally {
            if (activeTranscribeAttemptJob === coroutineContext[Job]) {
                activeTranscribeAttemptJob = null
            }
        }
    }

    suspend fun startSpeakingSession(
        baseUrl: String,
        profile: String = "default",
        sessionId: String = "",
        bearerToken: String? = null,
    ): SpeakStreamSession = withContext(ioDispatcher) {
        stopSpeakingOnly()
        activeBaseUrl = baseUrl
        activeProfile = profile
        activeSessionId = sessionId
        activeBearerToken = bearerToken

        val myGeneration = turnGeneration.incrementAndGet()
        val session = transport.openSpeakStream(baseUrl, profile, bearerToken)
        activeSpeakSession = session

        _state.update {
            it.copy(
                phase = VoicePhase.SPEAKING,
                turnGeneration = myGeneration,
                errorMessage = null,
            )
        }

        speakJob = scope.launch {
            var configured = false
            try {
                session.incoming.collect { evt ->
                    if (turnGeneration.get() != myGeneration) {
                        // Stale generation after barge-in: discard immediately
                        return@collect
                    }
                    when (evt) {
                        is SpeakStreamEvent.Start -> {
                            audioOutput.configure(evt.sampleRateHz, evt.channels)
                            configured = true
                            _state.update {
                                it.copy(
                                    ttsSampleRateHz = evt.sampleRateHz,
                                    ttsChannels = evt.channels,
                                )
                            }
                        }
                        is SpeakStreamEvent.AudioChunk -> {
                            if (turnGeneration.get() != myGeneration) return@collect
                            if (!configured) {
                                audioOutput.configure(DEFAULT_TTS_SAMPLE_RATE, 1)
                                configured = true
                            }
                            audioOutput.writePcm(evt.pcmBytes)
                        }
                        is SpeakStreamEvent.Done -> {
                            if (turnGeneration.get() == myGeneration) {
                                _state.update { it.copy(phase = VoicePhase.IDLE) }
                            }
                        }
                        is SpeakStreamEvent.Error -> {
                            if (turnGeneration.get() == myGeneration) {
                                _state.update {
                                    it.copy(
                                        phase = VoicePhase.ERROR,
                                        errorMessage = evt.message,
                                    )
                                }
                            }
                        }
                    }
                }
            } finally {
                if (turnGeneration.get() == myGeneration && _state.value.phase == VoicePhase.SPEAKING) {
                    _state.update { it.copy(phase = VoicePhase.IDLE) }
                }
            }
        }

        session
    }

    suspend fun streamTtsText(text: String) {
        if (text.isEmpty()) return
        activeSpeakSession?.sendText(text)
    }

    suspend fun finishTtsText() {
        activeSpeakSession?.sendDone()
    }

    /**
     * Instant barge-in (<20 ms): increments [turnGeneration] so any in-flight chunks are discarded,
     * immediately pauses & flushes [audioOutput], and notifies `speak-stream` (`{"stop":true}`) +
     * `session.interrupt`.
     */
    fun bargeIn(sessionId: String = activeSessionId) {
        val nextGen = turnGeneration.incrementAndGet()
        audioOutput.pauseAndFlush()
        _state.update {
            it.copy(
                phase = VoicePhase.IDLE,
                turnGeneration = nextGen,
            )
        }
        val speakSession = activeSpeakSession
        activeSpeakSession = null
        speakJob?.cancel()
        speakJob = null

        scope.launch {
            runCatching { speakSession?.sendStop() }
            runCatching { speakSession?.close() }
            if (sessionId.isNotBlank()) {
                runCatching { transport.interruptSession(sessionId) }
            }
        }
    }

    fun stopActiveAudio() {
        transcriptionGeneration.incrementAndGet()
        activeTranscribeAttemptJob?.cancel()
        activeTranscribeAttemptJob = null
        stopListeningOnly()
        stopSpeakingOnly()
        _state.update { it.copy(phase = VoicePhase.IDLE, micRms = 0f, amplitudeBars = emptyList()) }
    }

    fun cancelTranscription() {
        transcriptionGeneration.incrementAndGet()
        activeTranscribeAttemptJob?.cancel()
        activeTranscribeAttemptJob = null
        stopListeningOnly()
        _state.update { it.copy(phase = VoicePhase.IDLE, micRms = 0f, amplitudeBars = emptyList()) }
    }

    fun release() {
        transcriptionGeneration.incrementAndGet()
        activeTranscribeAttemptJob?.cancel()
        activeTranscribeAttemptJob = null
        stopListeningOnly()
        stopSpeakingOnly()
        audioInput.release()
        audioOutput.release()
        scope.cancel()
    }

    private fun stopListeningOnly() {
        streamConnectJob?.cancel()
        streamConnectJob = null
        captureJob?.cancel()
        captureJob = null
        transcribeIncomingJob?.cancel()
        transcribeIncomingJob = null
        val old = activeTranscribeSession
        activeTranscribeSession = null
        if (old != null) {
            scope.launch { runCatching { old.close() } }
        }
        audioInput.stop()
        captureAudioRouter?.releaseCaptureFocusAndRouting()
    }

    private fun stopSpeakingOnly() {
        turnGeneration.incrementAndGet()
        speakJob?.cancel()
        speakJob = null
        val old = activeSpeakSession
        activeSpeakSession = null
        if (old != null) {
            scope.launch { runCatching { old.close() } }
        }
        audioOutput.pauseAndFlush()
    }

    companion object {
        const val DEFAULT_STT_SAMPLE_RATE = 16_000
        const val DEFAULT_TTS_SAMPLE_RATE = 24_000
        const val DEFAULT_TAIL_FLUSH_DELAY_MS = 140L
        private const val TAIL_DRAIN_TIMEOUT_MS = 300L
        private const val STREAM_CONNECT_FLUSH_TIMEOUT_MS = 400L
        const val WAV_HEADER_SIZE = 44
        const val MAX_BATCH_AUDIO_BYTES = 25 * 1024 * 1024 // 25 MiB
        const val MAX_BATCH_PCM_BYTES = MAX_BATCH_AUDIO_BYTES - WAV_HEADER_SIZE
        private const val MAX_CONSECUTIVE_SILENCED_FRAMES = 12 // ~480ms confirmed OS-silenced capture
        const val RMS_SMOOTHING_ALPHA = 0.35f
        const val MAX_WAVEFORM_BARS = 56
        const val WAVEFORM_FRAMES_PER_BAR = 1

        fun downsampleWaveform(bars: List<Float>, targetCount: Int = 32): List<Float> {
            if (bars.isEmpty()) return List(targetCount) { 0.22f }
            if (bars.size <= targetCount) {
                return List(targetCount) { i ->
                    val mapped = (i.toFloat() / (targetCount - 1).coerceAtLeast(1)) * (bars.size - 1)
                    bars[mapped.toInt().coerceIn(0, bars.lastIndex)].coerceIn(0.12f, 1f)
                }
            }
            val step = bars.size.toFloat() / targetCount
            return List(targetCount) { idx ->
                val start = (idx * step).toInt().coerceIn(0, bars.lastIndex)
                val end = (((idx + 1) * step).toInt()).coerceIn(start + 1, bars.size)
                var peak = 0.12f
                for (i in start until end) {
                    if (bars[i] > peak) peak = bars[i]
                }
                peak.coerceIn(0.12f, 1f)
            }
        }

        fun rmsToWaveformBar(rms: Float): Float {
            val clamped = rms.coerceIn(0f, 1f)
            if (clamped <= 0.003f) return 0.08f
            // Perceptual dB mapping (-48 dB ambient floor .. -12 dB conversational speech peak)
            // so normal phone microphone voice clearly animates vertical bars.
            val db = (20.0 * kotlin.math.log10(clamped.toDouble())).toFloat()
            val normalized = ((db + 48f) / 36f).coerceIn(0f, 1f)
            val shaped = Math.pow(normalized.toDouble(), 0.80).toFloat()
            return (0.12f + shaped * 0.88f).coerceIn(0.08f, 1f)
        }

        /**
         * Prepends a valid 44-byte RIFF/WAV header for PCM s16le audio.
         */
        fun buildWavBytes(
            pcmBytes: ByteArray,
            sampleRateHz: Int = DEFAULT_STT_SAMPLE_RATE,
            channels: Int = 1,
            bitsPerSample: Int = 16,
        ): ByteArray {
            val dataSize = pcmBytes.size
            val totalSize = WAV_HEADER_SIZE + dataSize
            require(totalSize <= MAX_BATCH_AUDIO_BYTES) {
                "WAV payload ($totalSize bytes) exceeds 25 MiB batch upload cap"
            }
            val byteRate = sampleRateHz * channels * (bitsPerSample / 8)
            val blockAlign = channels * (bitsPerSample / 8)

            val buffer = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN)
            buffer.put("RIFF".toByteArray(Charsets.US_ASCII))
            buffer.putInt(36 + dataSize)
            buffer.put("WAVE".toByteArray(Charsets.US_ASCII))
            buffer.put("fmt ".toByteArray(Charsets.US_ASCII))
            buffer.putInt(16)
            buffer.putShort(1.toShort())
            buffer.putShort(channels.toShort())
            buffer.putInt(sampleRateHz)
            buffer.putInt(byteRate)
            buffer.putShort(blockAlign.toShort())
            buffer.putShort(bitsPerSample.toShort())
            buffer.put("data".toByteArray(Charsets.US_ASCII))
            buffer.putInt(dataSize)
            buffer.put(pcmBytes)
            return buffer.array()
        }

        fun computePcm16Rms(pcmBytes: ByteArray): Float {
            val sampleCount = pcmBytes.size / 2
            if (sampleCount == 0) return 0f
            var sumSq = 0.0
            var i = 0
            while (i + 1 < pcmBytes.size) {
                val low = pcmBytes[i].toInt() and 0xFF
                val high = pcmBytes[i + 1].toInt()
                val sample = ((high shl 8) or low).toShort().toDouble() / 32768.0
                sumSq += sample * sample
                i += 2
            }
            return sqrt(sumSq / sampleCount).toFloat().coerceIn(0f, 1f)
        }

        fun smoothRms(previous: Float, current: Float, alpha: Float = RMS_SMOOTHING_ALPHA): Float =
            (previous + alpha * (current - previous)).coerceIn(0f, 1f)
    }
}
