package dev.hermes.android.platform

import dev.hermes.android.audio.AudioInputSource
import dev.hermes.android.audio.AudioOutputSink
import dev.hermes.android.audio.ParakeetOnDeviceStt
import dev.hermes.android.audio.SpeakStreamEvent
import dev.hermes.android.audio.SpeakStreamSession
import dev.hermes.android.audio.TranscribeStreamEvent
import dev.hermes.android.audio.TranscribeStreamSession
import dev.hermes.android.audio.VoicePhase
import dev.hermes.android.audio.VoiceStreamEngine
import dev.hermes.android.audio.VoiceStreamTransport
import dev.hermes.android.core.protocol.TranscribeBatchResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CopyOnWriteArrayList

class VoiceStreamEngineTest {

    @Test
    fun `live transcribe-stream sends PCM frames, updates smoothed RMS, and emits final transcript`() = runBlocking {
        val fakeInput = FakeAudioInputSource(
            frames = listOf(
                pcm16SineBurst(amplitude = 16000, samples = 320),
                pcm16SineBurst(amplitude = 16000, samples = 320),
            ),
        )
        val fakeOutput = FakeAudioOutputSink()
        val fakeTranscribeSession = FakeTranscribeStreamSession(emitFinalOnEos = "hello doomie")
        val fakeTransport = FakeVoiceStreamTransport(transcribeSession = fakeTranscribeSession)

        val engine = VoiceStreamEngine(fakeInput, fakeOutput, fakeTransport)
        try {
            engine.startListening(baseUrl = "https://hermes.example:9120", profile = "spark")
            awaitCondition { fakeTranscribeSession.sentFrames.size >= 2 }
            fakeTranscribeSession.emit(TranscribeStreamEvent.Partial("hello"))
            awaitCondition { engine.state.value.partialTranscript == "hello" }

            assertEquals(16_000, fakeTranscribeSession.startedSampleRate)
            assertEquals(2, fakeTranscribeSession.sentFrames.size)
            assertTrue(engine.state.value.micRms > 0f)
            assertEquals("hello", engine.state.value.partialTranscript)

            val result = engine.stopListeningAndTranscribe()
            assertTrue(result.isSuccess)
            assertEquals("hello doomie", result.getOrThrow())
            assertFalse(engine.state.value.isBatchFallback)
            assertTrue(fakeTranscribeSession.sentEos)
        } finally {
            engine.release()
        }
    }

    @Test
    fun `no live STT triggers transparent batch fallback with valid 44-byte RIFF WAV header`() = runBlocking {
        val pcmFrame1 = ByteArray(640) { 0x12 }
        val pcmFrame2 = ByteArray(640) { 0x34 }
        val fakeInput = FakeAudioInputSource(frames = listOf(pcmFrame1, pcmFrame2))
        val fakeOutput = FakeAudioOutputSink()
        val fakeTranscribeSession = FakeTranscribeStreamSession(emitNoLiveSttOnStart = true)
        val fakeTransport = FakeVoiceStreamTransport(
            transcribeSession = fakeTranscribeSession,
            batchResponse = TranscribeBatchResponse(transcript = "parakeet transcript", provider = "parakeet"),
        )

        val engine = VoiceStreamEngine(fakeInput, fakeOutput, fakeTransport)
        try {
            engine.startListening(baseUrl = "https://hermes.example:9120", profile = "default")
            awaitCondition { engine.state.value.isBatchFallback && fakeInput.exhausted }

            val result = engine.stopListeningAndTranscribe()
            assertTrue(result.isSuccess)
            assertEquals("parakeet transcript", result.getOrThrow())
            assertTrue(engine.state.value.isBatchFallback)

            val wav = fakeTransport.lastBatchWavBytes!!
            assertEquals(44 + 1280, wav.size)
            assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
            assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
            assertEquals("fmt ", String(wav, 12, 4, Charsets.US_ASCII))
            assertEquals("data", String(wav, 36, 4, Charsets.US_ASCII))

            val bb = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN)
            assertEquals(36 + 1280, bb.getInt(4))
            assertEquals(16, bb.getInt(16)) // PCM fmt chunk size
            assertEquals(1.toShort(), bb.getShort(20)) // PCM format
            assertEquals(1.toShort(), bb.getShort(22)) // mono
            assertEquals(16_000, bb.getInt(24)) // sample rate
            assertEquals(32_000, bb.getInt(28)) // byte rate
            assertEquals(2.toShort(), bb.getShort(32)) // block align
            assertEquals(16.toShort(), bb.getShort(34)) // bits per sample
            assertEquals(1280, bb.getInt(40)) // data chunk size
        } finally {
            engine.release()
        }
    }

    @Test
    fun `buildWavBytes enforces 25 MiB cap`() {
        val maxPcm = ByteArray(VoiceStreamEngine.MAX_BATCH_PCM_BYTES)
        val okWav = VoiceStreamEngine.buildWavBytes(maxPcm)
        assertEquals(VoiceStreamEngine.MAX_BATCH_AUDIO_BYTES, okWav.size)

        val oversizedPcm = ByteArray(VoiceStreamEngine.MAX_BATCH_PCM_BYTES + 2)
        var threw = false
        try {
            VoiceStreamEngine.buildWavBytes(oversizedPcm)
        } catch (_: IllegalArgumentException) {
            threw = true
        }
        assertTrue(threw)
    }

    @Test
    fun `speak-stream configures dynamic sample rate and bargeIn cancels playback and discards stale chunks`() = runBlocking {
        val fakeInput = FakeAudioInputSource(emptyList())
        val fakeOutput = FakeAudioOutputSink()
        val speakSession = FakeSpeakStreamSession()
        val fakeTransport = FakeVoiceStreamTransport(speakSession = speakSession)

        val engine = VoiceStreamEngine(fakeInput, fakeOutput, fakeTransport)
        try {
            engine.warmUpLeases("https://hermes.example:9120")
            assertEquals(true, fakeTransport.sttLeaseActive)
            assertEquals(true, fakeTransport.ttsLeaseActive)

            engine.startSpeakingSession(
                baseUrl = "https://hermes.example:9120",
                profile = "spark",
                sessionId = "sess-voice-1",
            )
            val genBefore = engine.state.value.turnGeneration
            assertEquals(VoicePhase.SPEAKING, engine.state.value.phase)

            // Server sends dynamic sample rate & first audio chunk
            speakSession.emit(SpeakStreamEvent.Start(sampleRateHz = 22_050, channels = 1))
            val chunk1 = byteArrayOf(1, 2, 3, 4)
            speakSession.emit(SpeakStreamEvent.AudioChunk(chunk1))
            awaitCondition { fakeOutput.writtenChunks.size >= 1 }

            assertEquals(22_050 to 1, fakeOutput.configuredRates.last())
            assertEquals(1, fakeOutput.writtenChunks.size)

            // User triggers barge-in: turnGeneration increments, pauseAndFlush() called, stop + interrupt sent
            engine.bargeIn(sessionId = "sess-voice-1")
            awaitCondition { speakSession.sentStop && fakeTransport.interruptedSessionId == "sess-voice-1" }

            assertEquals(genBefore + 1, engine.state.value.turnGeneration)
            assertTrue(fakeOutput.pauseAndFlushCount >= 1)
            assertTrue(speakSession.sentStop)
            assertEquals("sess-voice-1", fakeTransport.interruptedSessionId)
            assertEquals(VoicePhase.IDLE, engine.state.value.phase)

            // Delayed stale chunk arriving after barge-in MUST be discarded
            val chunkCountAfterBargeIn = fakeOutput.writtenChunks.size
            speakSession.emit(SpeakStreamEvent.AudioChunk(byteArrayOf(9, 9, 9, 9)))
            delay(40)
            assertEquals(chunkCountAfterBargeIn, fakeOutput.writtenChunks.size)
        } finally {
            engine.release()
        }
    }

    @Test
    fun `RMS smoothing uses alpha 0_35f`() {
        val smoothed = VoiceStreamEngine.smoothRms(previous = 0.0f, current = 1.0f)
        assertEquals(0.35f, smoothed, 0.001f)
    }

    @Test
    fun `stopActiveAudio and cancelTranscription reset state without cancelling scope`() = runBlocking {
        val fakeInput = FakeAudioInputSource(
            frames = listOf(
                pcm16SineBurst(amplitude = 16000, samples = 320),
                pcm16SineBurst(amplitude = 16000, samples = 320),
            ),
        )
        val fakeOutput = FakeAudioOutputSink()
        val sessions = CopyOnWriteArrayList<FakeTranscribeStreamSession>()
        val speakSession = FakeSpeakStreamSession()
        val fakeTransport = FakeVoiceStreamTransport(
            speakSession = speakSession,
            transcribeSessionFactory = {
                FakeTranscribeStreamSession(emitFinalOnEos = "second turn").also { sessions += it }
            },
        )

        val engine = VoiceStreamEngine(fakeInput, fakeOutput, fakeTransport)
        try {
            engine.startListening(baseUrl = "https://hermes.example:9120", profile = "default")
            awaitCondition { sessions.isNotEmpty() && sessions[0].sentFrames.isNotEmpty() }
            engine.cancelTranscription()
            assertEquals(VoicePhase.IDLE, engine.state.value.phase)
            assertEquals(0f, engine.state.value.micRms, 0.0001f)

            engine.startSpeakingSession(baseUrl = "https://hermes.example:9120", profile = "default", sessionId = "s-1")
            assertEquals(VoicePhase.SPEAKING, engine.state.value.phase)
            engine.stopActiveAudio()
            assertEquals(VoicePhase.IDLE, engine.state.value.phase)
            assertEquals(0f, engine.state.value.micRms, 0.0001f)

            // Scope is still alive so another listening turn on the same engine succeeds
            engine.startListening(baseUrl = "https://hermes.example:9120")
            awaitCondition { sessions.size >= 2 && sessions[1].sentFrames.size >= 2 }
            val res = engine.stopListeningAndTranscribe()
            assertTrue(res.isSuccess)
            assertEquals("second turn", res.getOrThrow())
        } finally {
            engine.release()
        }
    }

    @Test
    fun `non-fallback live STT error and empty Final do not fall through to transcribeBatch`() = runBlocking {
        // 1. Non-fallback error returns failure and does not invoke transcribeBatch
        val fakeInputErr = FakeAudioInputSource(frames = listOf(ByteArray(640) { 0x10 }))
        val fakeOutputErr = FakeAudioOutputSink()
        val errSession = FakeTranscribeStreamSession(emitErrorOnEos = "Audio decode error")
        val errTransport = FakeVoiceStreamTransport(
            transcribeSession = errSession,
            batchResponse = TranscribeBatchResponse(transcript = "should-not-run"),
        )
        val errEngine = VoiceStreamEngine(fakeInputErr, fakeOutputErr, errTransport)
        try {
            errEngine.startListening(baseUrl = "https://hermes.example:9120", profile = "default")
            awaitCondition { errSession.sentFrames.isNotEmpty() }
            val result = errEngine.stopListeningAndTranscribe()
            assertTrue(result.isFailure)
            assertEquals("Audio decode error", result.exceptionOrNull()?.message)
            assertEquals(null, errTransport.lastBatchWavBytes)
        } finally {
            errEngine.release()
        }

        // 2. Empty Final("") succeeds with "" and does not invoke transcribeBatch
        val fakeInputEmpty = FakeAudioInputSource(frames = listOf(ByteArray(640) { 0x10 }))
        val fakeOutputEmpty = FakeAudioOutputSink()
        val emptySession = FakeTranscribeStreamSession(emitFinalOnEos = "")
        val emptyTransport = FakeVoiceStreamTransport(
            transcribeSession = emptySession,
            batchResponse = TranscribeBatchResponse(transcript = "should-not-run"),
        )
        val emptyEngine = VoiceStreamEngine(fakeInputEmpty, fakeOutputEmpty, emptyTransport)
        try {
            emptyEngine.startListening(baseUrl = "https://hermes.example:9120", profile = "default")
            awaitCondition { emptySession.sentFrames.isNotEmpty() }
            val result = emptyEngine.stopListeningAndTranscribe()
            assertTrue(result.isSuccess)
            assertEquals("", result.getOrThrow())
            assertEquals(VoicePhase.IDLE, emptyEngine.state.value.phase)
            assertEquals(null, emptyTransport.lastBatchWavBytes)
        } finally {
            emptyEngine.release()
        }
    }

    @Test
    fun `cancelTranscription during TRANSCRIBING aborts cleanly without falling through to transcribeBatch`() = runBlocking {
        val fakeInput = FakeAudioInputSource(frames = listOf(ByteArray(640) { 0x10 }))
        val fakeOutput = FakeAudioOutputSink()
        val hangingSession = FakeTranscribeStreamSession(hangAfterEos = true)
        val fakeTransport = FakeVoiceStreamTransport(
            transcribeSession = hangingSession,
            batchResponse = TranscribeBatchResponse(transcript = "should-not-fallback"),
        )
        val engine = VoiceStreamEngine(fakeInput, fakeOutput, fakeTransport)
        val emitted = CopyOnWriteArrayList<String>()
        val collectJob = launch {
            engine.completedTranscripts.collect { emitted += it }
        }
        try {
            engine.startListening(baseUrl = "https://hermes.example:9120", profile = "default")
            awaitCondition { hangingSession.sentFrames.isNotEmpty() }

            val stopJob = async { engine.stopListeningAndTranscribe() }
            awaitCondition {
                engine.state.value.phase == VoicePhase.TRANSCRIBING && hangingSession.sentEos
            }

            engine.cancelTranscription()

            var wasCancelled = false
            try {
                stopJob.await()
            } catch (_: CancellationException) {
                wasCancelled = true
            }
            assertTrue(wasCancelled)
            assertEquals(VoicePhase.IDLE, engine.state.value.phase)
            assertEquals(null, fakeTransport.lastBatchWavBytes)
            assertTrue(emitted.isEmpty())
        } finally {
            collectJob.cancel()
            engine.release()
        }
    }

    @Test
    fun `on-device Parakeet STT captures calm downsampled waveform bars and transcribes locally without server requests`() = runBlocking {
        val fakeInput = FakeAudioInputSource(
            frames = listOf(
                pcm16SineBurst(amplitude = 14000, samples = 320),
                pcm16SineBurst(amplitude = 8000, samples = 320),
                pcm16SineBurst(amplitude = 12000, samples = 320),
                pcm16SineBurst(amplitude = 16000, samples = 320),
                pcm16SineBurst(amplitude = 20000, samples = 320),
            ),
        )
        val fakeOutput = FakeAudioOutputSink()
        val fakeTransport = FakeVoiceStreamTransport()
        var localCapturedBytes = 0
        var localCapturedSampleRate = 0

        val engine = VoiceStreamEngine(
            audioInput = fakeInput,
            audioOutput = fakeOutput,
            transport = fakeTransport,
            onDeviceTranscriber = { pcmBytes, sr ->
                localCapturedBytes = pcmBytes.size
                localCapturedSampleRate = sr
                Result.success("hola doomie local")
            },
        )
        try {
            engine.startListening(
                baseUrl = "https://hermes.example:9120",
                profile = "default",
                useOnDeviceStt = true,
            )
            awaitCondition { engine.state.value.amplitudeBars.size >= 2 && fakeInput.exhausted }
            // Frame 1 emits immediately, then every WAVEFORM_FRAMES_PER_BAR (4) frames -> 2 calm bars for 5 frames
            assertEquals(2, engine.state.value.amplitudeBars.size)
            assertTrue(engine.state.value.amplitudeBars.all { it in 0.08f..1f })

            val result = engine.stopListeningAndTranscribe()
            assertTrue(result.isSuccess)
            assertEquals("hola doomie local", result.getOrThrow())
            assertEquals(5 * 640, localCapturedBytes)
            assertEquals(16_000, localCapturedSampleRate)
            assertEquals(null, fakeTransport.lastBatchWavBytes)
            assertTrue(engine.state.value.amplitudeBars.isEmpty())
        } finally {
            engine.release()
        }
    }

    @Test
    fun `ParakeetOnDeviceStt converts PCM16 LE to normalized float samples`() {
        val pcm = ByteBuffer.allocate(6).order(ByteOrder.LITTLE_ENDIAN)
            .putShort(0)
            .putShort(16384)
            .putShort((-16384).toShort())
            .array()
        val floats = ParakeetOnDeviceStt.pcm16LeToFloatArray(pcm)
        assertEquals(3, floats.size)
        assertEquals(0f, floats[0], 0.001f)
        assertEquals(0.5f, floats[1], 0.001f)
        assertEquals(-0.5f, floats[2], 0.001f)
    }

    private suspend fun awaitCondition(
        timeoutMs: Long = 2_000L,
        predicate: () -> Boolean,
    ) {
        val deadlineNanos = System.nanoTime() + timeoutMs * 1_000_000L
        while (!predicate()) {
            if (System.nanoTime() >= deadlineNanos) {
                throw AssertionError("Timed out after ${timeoutMs}ms waiting for condition")
            }
            delay(10)
        }
    }

    private fun pcm16SineBurst(amplitude: Int, samples: Int): ByteArray {
        val buf = ByteBuffer.allocate(samples * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until samples) {
            val val16 = if (i % 2 == 0) amplitude else -amplitude
            buf.putShort(val16.toShort())
        }
        return buf.array()
    }
}

private class FakeAudioInputSource(
    private val frames: List<ByteArray>,
) : AudioInputSource {
    private var idx = 0
    @Volatile
    private var active = false
    @Volatile
    var exhausted = false

    override fun start(sampleRateHz: Int) {
        active = true
        idx = 0
        exhausted = false
    }

    override fun readPcmFrame(): ByteArray? {
        if (!active || idx >= frames.size) {
            if (idx >= frames.size) {
                exhausted = true
            }
            Thread.sleep(10)
            return null
        }
        return frames[idx++]
    }

    override fun stop() {
        active = false
    }

    override fun release() {
        active = false
    }
}

private class FakeAudioOutputSink : AudioOutputSink {
    val configuredRates = CopyOnWriteArrayList<Pair<Int, Int>>()
    val writtenChunks = CopyOnWriteArrayList<ByteArray>()
    @Volatile
    var pauseAndFlushCount = 0

    override fun configure(sampleRateHz: Int, channels: Int) {
        configuredRates += sampleRateHz to channels
    }

    override fun writePcm(pcmBytes: ByteArray) {
        writtenChunks += pcmBytes
    }

    override fun pauseAndFlush() {
        pauseAndFlushCount++
    }

    override fun release() = Unit
}

private class FakeTranscribeStreamSession(
    private val emitNoLiveSttOnStart: Boolean = false,
    private val emitFinalOnEos: String = "",
    private val emitErrorOnEos: String? = null,
    private val hangAfterEos: Boolean = false,
) : TranscribeStreamSession {
    private val channel = Channel<TranscribeStreamEvent>(Channel.UNLIMITED)
    override val incoming: Flow<TranscribeStreamEvent> = channel.receiveAsFlow()

    @Volatile
    var startedSampleRate: Int? = null
    val sentFrames = CopyOnWriteArrayList<ByteArray>()
    @Volatile
    var sentEos = false

    suspend fun emit(event: TranscribeStreamEvent) {
        channel.send(event)
    }

    override suspend fun sendStart(sampleRateHz: Int) {
        startedSampleRate = sampleRateHz
        if (emitNoLiveSttOnStart) {
            channel.send(
                TranscribeStreamEvent.Error(
                    message = "no live STT for the configured provider",
                    isNoLiveStt = true,
                ),
            )
        }
    }

    override suspend fun sendAudioFrame(pcmBytes: ByteArray) {
        sentFrames += pcmBytes
    }

    override suspend fun sendEndOfSpeech() {
        sentEos = true
        if (!emitNoLiveSttOnStart && !hangAfterEos) {
            if (emitErrorOnEos != null) {
                channel.send(TranscribeStreamEvent.Error(message = emitErrorOnEos, isNoLiveStt = false))
            } else {
                channel.send(TranscribeStreamEvent.Final(transcript = emitFinalOnEos))
            }
            channel.close()
        }
    }

    override suspend fun close() {
        channel.close()
    }
}

private class FakeSpeakStreamSession : SpeakStreamSession {
    private val _incoming = MutableSharedFlow<SpeakStreamEvent>(
        replay = 16,
        extraBufferCapacity = 16,
    )
    override val incoming: Flow<SpeakStreamEvent> = _incoming.asSharedFlow()
    @Volatile
    var sentStop = false
    @Volatile
    var isClosed = false

    suspend fun emit(event: SpeakStreamEvent) {
        _incoming.emit(event)
    }

    override suspend fun sendText(text: String) = Unit
    override suspend fun sendDone() = Unit
    override suspend fun sendStop() {
        sentStop = true
    }
    override suspend fun close() {
        isClosed = true
    }
}

private class FakeVoiceStreamTransport(
    private val transcribeSession: TranscribeStreamSession = FakeTranscribeStreamSession(),
    private val speakSession: SpeakStreamSession = FakeSpeakStreamSession(),
    private val batchResponse: TranscribeBatchResponse = TranscribeBatchResponse(),
    private val transcribeSessionFactory: () -> TranscribeStreamSession = { transcribeSession },
) : VoiceStreamTransport {
    @Volatile
    var sttLeaseActive: Boolean? = null
    @Volatile
    var ttsLeaseActive: Boolean? = null
    @Volatile
    var lastBatchWavBytes: ByteArray? = null
    @Volatile
    var interruptedSessionId: String? = null

    override suspend fun acquireSttLease(baseUrl: String, bearerToken: String?, active: Boolean) {
        sttLeaseActive = active
    }

    override suspend fun acquireTtsLease(baseUrl: String, bearerToken: String?, active: Boolean) {
        ttsLeaseActive = active
    }

    override suspend fun openTranscribeStream(
        baseUrl: String,
        profile: String,
        bearerToken: String?,
    ): TranscribeStreamSession = transcribeSessionFactory()

    override suspend fun transcribeBatch(
        baseUrl: String,
        wavBytes: ByteArray,
        profile: String,
        bearerToken: String?,
    ): TranscribeBatchResponse {
        lastBatchWavBytes = wavBytes
        return batchResponse
    }

    override suspend fun openSpeakStream(
        baseUrl: String,
        profile: String,
        bearerToken: String?,
    ): SpeakStreamSession = speakSession

    override suspend fun interruptSession(sessionId: String) {
        interruptedSessionId = sessionId
    }
}
