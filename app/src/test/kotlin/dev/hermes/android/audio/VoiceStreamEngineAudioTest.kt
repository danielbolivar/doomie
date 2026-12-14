package dev.hermes.android.audio

import android.media.AudioManager
import dev.hermes.android.core.protocol.TranscribeBatchResponse
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VoiceStreamEngineAudioTest {

    @Test
    fun `stopListeningToVoiceClip drains remaining tail frames after stop instead of truncating`() = runBlocking {
        val initialFrame = ByteArray(1280) { 0x11 }
        val tailFrames = listOf(
            ByteArray(1280) { 0x22 },
            ByteArray(1280) { 0x33 },
            ByteArray(1280) { 0x44 },
        )
        val input = DrainingAudioInputSource(
            liveFrames = listOf(initialFrame),
            tailFramesAfterStop = tailFrames,
        )
        val router = FakeCaptureAudioRouter()
        val engine = VoiceStreamEngine(
            audioInput = input,
            audioOutput = NoOpAudioOutputSink(),
            transport = NoOpVoiceTransport(),
            captureAudioRouter = router,
            tailFlushDelayMs = 0L,
        )

        try {
            engine.startListening(
                baseUrl = "https://hermes.example:9120",
                forceBatchMode = true,
            )
            awaitCondition { input.liveFramesConsumed >= 1 }

            val clip = engine.stopListeningToVoiceClip()
            assertNotNull(clip)
            // Initial frame (1280) + 3 drained tail frames (3840) = 5120 bytes
            assertEquals(5120, clip!!.pcmBytes.size)
            assertEquals(0x11.toByte(), clip.pcmBytes[0])
            assertEquals(0x44.toByte(), clip.pcmBytes[5119])
            assertEquals(1, router.acquireCount)
            assertTrue(router.releaseCount >= 1)
            assertEquals(VoicePhase.IDLE, engine.state.value.phase)
        } finally {
            engine.release()
        }
    }

    @Test
    fun `startListening starts mic immediately while WS connects and flushes pre-roll plus tail frames in order`() = runBlocking {
        val frame1 = ByteArray(640) { 0x01 }
        val frame2 = ByteArray(640) { 0x02 }
        val tailFrame3 = ByteArray(640) { 0x03 }
        val tailFrame4 = ByteArray(640) { 0x04 }

        val input = DrainingAudioInputSource(
            liveFrames = listOf(frame1, frame2),
            tailFramesAfterStop = listOf(tailFrame3, tailFrame4),
        )
        val session = RecordingTranscribeStreamSession(finalTranscript = "complete sentence")
        val transport = SlowConnectVoiceTransport(
            connectDelayMs = 80L,
            session = session,
        )
        val router = FakeCaptureAudioRouter()
        val engine = VoiceStreamEngine(
            audioInput = input,
            audioOutput = NoOpAudioOutputSink(),
            transport = transport,
            captureAudioRouter = router,
            tailFlushDelayMs = 0L,
        )

        try {
            engine.startListening(baseUrl = "https://hermes.example:9120")
            // Capture starts immediately before WS finishes connecting
            awaitCondition { input.liveFramesConsumed >= 2 }

            val result = engine.stopListeningAndTranscribe()
            assertTrue(result.isSuccess)
            assertEquals("complete sentence", result.getOrThrow())

            // All 4 frames (2 pre-roll + 2 tail) were delivered in exact order
            assertEquals(4, session.sentFrames.size)
            assertArrayEquals(frame1, session.sentFrames[0])
            assertArrayEquals(frame2, session.sentFrames[1])
            assertArrayEquals(tailFrame3, session.sentFrames[2])
            assertArrayEquals(tailFrame4, session.sentFrames[3])
            assertTrue(session.sentEos)
            assertTrue(router.releaseCount >= 1)
        } finally {
            engine.release()
        }
    }

    @Test
    fun `capture stops cleanly on AudioFocus loss and reports error if initial focus is denied`() = runBlocking {
        val deniedRouter = FakeCaptureAudioRouter(grantFocus = false)
        val engineDenied = VoiceStreamEngine(
            audioInput = DrainingAudioInputSource(emptyList(), emptyList()),
            audioOutput = NoOpAudioOutputSink(),
            transport = NoOpVoiceTransport(),
            captureAudioRouter = deniedRouter,
            tailFlushDelayMs = 0L,
        )
        try {
            engineDenied.startListening(baseUrl = "https://hermes.example:9120", forceBatchMode = true)
            assertEquals(VoicePhase.ERROR, engineDenied.state.value.phase)
            assertEquals("Audio focus denied", engineDenied.state.value.errorMessage)
        } finally {
            engineDenied.release()
        }

        val input = DrainingAudioInputSource(
            liveFrames = listOf(ByteArray(640) { 0x10 }),
            tailFramesAfterStop = emptyList(),
        )
        val router = FakeCaptureAudioRouter(grantFocus = true)
        val engine = VoiceStreamEngine(
            audioInput = input,
            audioOutput = NoOpAudioOutputSink(),
            transport = NoOpVoiceTransport(),
            captureAudioRouter = router,
            tailFlushDelayMs = 0L,
        )
        try {
            engine.startListening(baseUrl = "https://hermes.example:9120", forceBatchMode = true)
            awaitCondition { engine.state.value.phase == VoicePhase.LISTENING }

            router.triggerFocusLost()
            awaitCondition { engine.state.value.phase == VoicePhase.IDLE }
            assertEquals(0f, engine.state.value.micRms, 0.0001f)
            assertTrue(router.releaseCount >= 1)
        } finally {
            engine.release()
        }
    }

    @Test
    fun `AndroidVoiceCaptureAudioRouter acquires and releases focus cleanly on Android context`() {
        val context = RuntimeEnvironment.getApplication()
        val audioManager = context.getSystemService(AudioManager::class.java)
        val router = AndroidVoiceCaptureAudioRouter(context)

        val acquired = router.acquireCaptureFocusAndRouting {}
        assertTrue(acquired)
        router.releaseCaptureFocusAndRouting()
        assertEquals(AudioManager.MODE_NORMAL, audioManager.mode)
    }

    @Test
    fun `AndroidVoiceCaptureAudioRouter preserves call audio mode and skips exclusive focus during active VoIP call`() {
        val context = RuntimeEnvironment.getApplication()
        val audioManager = context.getSystemService(AudioManager::class.java)
        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        val router = AndroidVoiceCaptureAudioRouter(context)

        try {
            val acquired = router.acquireCaptureFocusAndRouting {}
            assertTrue(acquired)
            assertEquals(AudioManager.MODE_IN_COMMUNICATION, audioManager.mode)
            router.releaseCaptureFocusAndRouting()
            // Never resets active VoIP call mode back to MODE_NORMAL
            assertEquals(AudioManager.MODE_IN_COMMUNICATION, audioManager.mode)
        } finally {
            audioManager.mode = AudioManager.MODE_NORMAL
        }
    }

    @Test
    fun `isActiveCallMode distinguishes normal audio from VoIP and phone call modes`() {
        org.junit.Assert.assertFalse(isActiveCallMode(AudioManager.MODE_NORMAL))
        org.junit.Assert.assertFalse(isActiveCallMode(AudioManager.MODE_RINGTONE))
        assertTrue(isActiveCallMode(AudioManager.MODE_IN_COMMUNICATION))
        assertTrue(isActiveCallMode(AudioManager.MODE_IN_CALL))
    }

    @Test
    fun `VoiceStreamEngine reports clear error when Android silences capture during an active call`() = runBlocking {
        val silentFrames = List(16) { ByteArray(640) { 0 } }
        val input = DrainingAudioInputSource(
            liveFrames = silentFrames,
            tailFramesAfterStop = emptyList(),
            silencedBySystem = true,
        )
        val router = FakeCaptureAudioRouter(grantFocus = true)
        val engine = VoiceStreamEngine(
            audioInput = input,
            audioOutput = NoOpAudioOutputSink(),
            transport = NoOpVoiceTransport(),
            captureAudioRouter = router,
            tailFlushDelayMs = 0L,
        )
        try {
            engine.startListening(baseUrl = "https://hermes.example:9120", forceBatchMode = true)
            awaitCondition { engine.state.value.phase == VoicePhase.ERROR }
            assertEquals("Microphone is in use by your active call", engine.state.value.errorMessage)
        } finally {
            engine.release()
        }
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
}

private class DrainingAudioInputSource(
    private val liveFrames: List<ByteArray>,
    private val tailFramesAfterStop: List<ByteArray>,
    private val silencedBySystem: Boolean = false,
) : AudioInputSource {
    private var liveIdx = 0
    private var tailIdx = 0
    @Volatile
    private var active = false
    @Volatile
    private var draining = false
    @Volatile
    var liveFramesConsumed = 0

    override fun start(sampleRateHz: Int) {
        active = true
        draining = false
        liveIdx = 0
        tailIdx = 0
        liveFramesConsumed = 0
    }

    override fun readPcmFrame(): ByteArray? {
        while (active && !draining) {
            if (liveIdx < liveFrames.size) {
                liveFramesConsumed++
                return liveFrames[liveIdx++]
            }
            Thread.sleep(10)
        }
        return if (draining && tailIdx < tailFramesAfterStop.size) {
            tailFramesAfterStop[tailIdx++]
        } else {
            null
        }
    }

    override fun isCaptureSilencedBySystem(): Boolean = silencedBySystem

    override fun stop() {
        active = false
        draining = true
    }

    override fun release() {
        stop()
    }
}

private class FakeCaptureAudioRouter(
    private val grantFocus: Boolean = true,
) : VoiceCaptureAudioRouter {
    var acquireCount = 0
    var releaseCount = 0
    private var onFocusLost: (() -> Unit)? = null

    override fun acquireCaptureFocusAndRouting(onAudioFocusLost: () -> Unit): Boolean {
        acquireCount++
        onFocusLost = onAudioFocusLost
        return grantFocus
    }

    override fun releaseCaptureFocusAndRouting() {
        releaseCount++
    }

    fun triggerFocusLost() {
        onFocusLost?.invoke()
    }
}

private class NoOpAudioOutputSink : AudioOutputSink {
    override fun configure(sampleRateHz: Int, channels: Int) = Unit
    override fun writePcm(pcmBytes: ByteArray) = Unit
    override fun pauseAndFlush() = Unit
    override fun release() = Unit
}

private class NoOpVoiceTransport : VoiceStreamTransport {
    override suspend fun acquireSttLease(baseUrl: String, bearerToken: String?, active: Boolean) = Unit
    override suspend fun acquireTtsLease(baseUrl: String, bearerToken: String?, active: Boolean) = Unit
    override suspend fun openTranscribeStream(
        baseUrl: String,
        profile: String,
        bearerToken: String?,
    ): TranscribeStreamSession = RecordingTranscribeStreamSession("")

    override suspend fun transcribeBatch(
        baseUrl: String,
        wavBytes: ByteArray,
        profile: String,
        bearerToken: String?,
    ): TranscribeBatchResponse = TranscribeBatchResponse()

    override suspend fun openSpeakStream(
        baseUrl: String,
        profile: String,
        bearerToken: String?,
    ): SpeakStreamSession = object : SpeakStreamSession {
        override val incoming: Flow<SpeakStreamEvent> = emptyFlow()
        override suspend fun sendText(text: String) = Unit
        override suspend fun sendDone() = Unit
        override suspend fun sendStop() = Unit
        override suspend fun close() = Unit
    }

    override suspend fun interruptSession(sessionId: String) = Unit
}

private class SlowConnectVoiceTransport(
    private val connectDelayMs: Long,
    private val session: TranscribeStreamSession,
) : VoiceStreamTransport {
    override suspend fun acquireSttLease(baseUrl: String, bearerToken: String?, active: Boolean) = Unit
    override suspend fun acquireTtsLease(baseUrl: String, bearerToken: String?, active: Boolean) = Unit

    override suspend fun openTranscribeStream(
        baseUrl: String,
        profile: String,
        bearerToken: String?,
    ): TranscribeStreamSession {
        delay(connectDelayMs)
        return session
    }

    override suspend fun transcribeBatch(
        baseUrl: String,
        wavBytes: ByteArray,
        profile: String,
        bearerToken: String?,
    ): TranscribeBatchResponse = TranscribeBatchResponse()

    override suspend fun openSpeakStream(
        baseUrl: String,
        profile: String,
        bearerToken: String?,
    ): SpeakStreamSession = NoOpVoiceTransport().openSpeakStream(baseUrl, profile, bearerToken)

    override suspend fun interruptSession(sessionId: String) = Unit
}

private class RecordingTranscribeStreamSession(
    private val finalTranscript: String,
) : TranscribeStreamSession {
    private val channel = Channel<TranscribeStreamEvent>(Channel.UNLIMITED)
    override val incoming: Flow<TranscribeStreamEvent> = channel.receiveAsFlow()
    val sentFrames = CopyOnWriteArrayList<ByteArray>()
    @Volatile
    var sentEos = false

    override suspend fun sendStart(sampleRateHz: Int) = Unit

    override suspend fun sendAudioFrame(pcmBytes: ByteArray) {
        sentFrames += pcmBytes
    }

    override suspend fun sendEndOfSpeech() {
        sentEos = true
        channel.send(TranscribeStreamEvent.Final(transcript = finalTranscript))
        channel.close()
    }

    override suspend fun close() {
        channel.close()
    }
}
