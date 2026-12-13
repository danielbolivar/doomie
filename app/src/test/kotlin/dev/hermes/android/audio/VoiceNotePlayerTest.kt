package dev.hermes.android.audio

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VoiceNotePlayerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `acquires focus and listeners on play and pauses on AUDIOFOCUS_LOSS and BECOMING_NOISY`() {
        val wavFile = createDummyWav("vn-1.wav")
        val router = FakeVoiceNoteAudioRouter()
        val backend = FakeVoiceNoteMediaBackend()
        val player = VoiceNotePlayer(
            audioRouter = router,
            mediaBackendFactory = { backend },
            dispatcher = Dispatchers.Unconfined,
        )

        try {
            player.togglePlay("msg-1", wavFile.absolutePath)
            assertTrue(player.state.value.isPlaying)
            assertEquals(1, router.focusAcquireCount)
            assertEquals(0, router.focusAbandonCount)
            assertTrue(router.noisyRegistered)
            assertTrue(router.proximityRegistered)

            // Headset unplug -> ACTION_AUDIO_BECOMING_NOISY pauses immediately & unregisters
            router.triggerBecomingNoisy()
            assertFalse(player.state.value.isPlaying)
            assertFalse(router.noisyRegistered)
            assertFalse(router.proximityRegistered)
            assertEquals(1, router.focusAbandonCount)

            // Resume -> re-acquires focus & listeners
            player.togglePlay("msg-1", wavFile.absolutePath)
            assertTrue(player.state.value.isPlaying)
            assertEquals(2, router.focusAcquireCount)
            assertTrue(router.noisyRegistered)
            assertTrue(router.proximityRegistered)

            // Transient audio focus loss -> pauses immediately & cleans up
            router.triggerAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
            assertFalse(player.state.value.isPlaying)
            assertFalse(router.noisyRegistered)
            assertFalse(router.proximityRegistered)
            assertEquals(2, router.focusAbandonCount)

            // Permanent audio focus loss after resume -> pauses immediately
            player.togglePlay("msg-1", wavFile.absolutePath)
            assertTrue(player.state.value.isPlaying)
            router.triggerAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS)
            assertFalse(player.state.value.isPlaying)
            assertEquals(3, router.focusAbandonCount)
        } finally {
            player.release()
        }
    }

    @Test
    fun `proximity near-ear switches to earpiece routing and restores on move-away or stop`() {
        val wavFile = createDummyWav("vn-prox.wav")
        val router = FakeVoiceNoteAudioRouter()
        val backend = FakeVoiceNoteMediaBackend()
        val player = VoiceNotePlayer(
            audioRouter = router,
            mediaBackendFactory = { backend },
            dispatcher = Dispatchers.Unconfined,
        )

        try {
            player.togglePlay("msg-2", wavFile.absolutePath)
            assertFalse(player.state.value.isNearEar)
            assertEquals(false, backend.lastUseEarpieceRouting)

            // Hold phone to ear
            backend.positionMs = 1200
            router.triggerProximity(nearEar = true)
            assertTrue(player.state.value.isNearEar)
            assertEquals(listOf(true), router.earpieceEvents)
            assertEquals(true, backend.lastUseEarpieceRouting)
            assertEquals(1200, backend.lastSeekPositionMs)

            // Move phone away from ear
            router.triggerProximity(nearEar = false)
            assertFalse(player.state.value.isNearEar)
            assertEquals(listOf(true, false), router.earpieceEvents)
            assertEquals(false, backend.lastUseEarpieceRouting)

            // Hold to ear again then stop -> routing restored and sensor unregistered
            router.triggerProximity(nearEar = true)
            assertTrue(player.state.value.isNearEar)
            player.stop()
            assertFalse(player.state.value.isPlaying)
            assertFalse(player.state.value.isNearEar)
            assertFalse(router.proximityRegistered)
            assertTrue(router.restoreCount >= 1)
        } finally {
            player.release()
        }
    }

    @Test
    fun `AndroidVoiceNoteAudioRouter registers noisy receiver and switches AudioManager communication mode`() {
        val context = RuntimeEnvironment.getApplication()
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val router = AndroidVoiceNoteAudioRouter(context)

        var noisyCalls = 0
        router.registerNoisyReceiver { noisyCalls++ }
        val noisyIntent = Intent(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            .setPackage(context.packageName)
        context.sendBroadcast(noisyIntent)
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertEquals(1, noisyCalls)

        router.unregisterNoisyReceiver()
        context.sendBroadcast(noisyIntent)
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertEquals(1, noisyCalls)

        router.setEarpieceRouting(nearEar = true)
        assertEquals(AudioManager.MODE_IN_COMMUNICATION, audioManager.mode)
        assertFalse(audioManager.isSpeakerphoneOn)

        router.restoreAudioRouting()
        assertEquals(AudioManager.MODE_NORMAL, audioManager.mode)
    }

    @Test
    fun `cleanupOrphanedWavFiles deletes stale orphaned WAVs while keeping active and recent files`() {
        val rootDir = tempFolder.newFolder("files")
        val voiceNotesDir = File(rootDir, "voice_notes").apply { mkdirs() }
        val now = 1_700_000_000_000L
        val maxAge = 24L * 60L * 60L * 1000L

        val activeOldWav = File(voiceNotesDir, "active-old.wav").apply {
            writeBytes(ByteArray(128))
            setLastModified(now - 10 * maxAge)
        }
        val orphanOldWav = File(voiceNotesDir, "orphan-old.wav").apply {
            writeBytes(ByteArray(128))
            setLastModified(now - 2 * maxAge)
        }
        val orphanFreshWav = File(voiceNotesDir, "orphan-fresh.wav").apply {
            writeBytes(ByteArray(128))
            setLastModified(now - 1_000L)
        }
        val orphanOtherExt = File(voiceNotesDir, "keep.txt").apply {
            writeText("not a wav")
            setLastModified(now - 10 * maxAge)
        }
        val rootOrphanOldWav = File(rootDir, "root-orphan.wav").apply {
            writeBytes(ByteArray(128))
            setLastModified(now - maxAge - 1L)
        }

        val deleted = VoiceNotePlayer.cleanupOrphanedWavFiles(
            cacheOrFilesDir = rootDir,
            activePaths = setOf(activeOldWav.absolutePath),
            maxAgeMillis = maxAge,
            nowMillis = now,
        )

        assertEquals(2, deleted)
        assertTrue(activeOldWav.exists())
        assertFalse(orphanOldWav.exists())
        assertTrue(orphanFreshWav.exists())
        assertTrue(orphanOtherExt.exists())
        assertFalse(rootOrphanOldWav.exists())
    }

    private fun createDummyWav(name: String): File =
        tempFolder.newFile(name).apply {
            writeBytes(ByteArray(128) { 0x11 })
        }
}

private class FakeVoiceNoteMediaBackend : VoiceNoteMediaBackend {
    override var isPlaying: Boolean = false
    var positionMs: Int = 0
    override val currentPosition: Int get() = positionMs
    override val duration: Int = 5_000

    var lastUseEarpieceRouting: Boolean? = null
    var lastSeekPositionMs: Int? = null
    private var completionCallback: (() -> Unit)? = null

    override fun prepare(
        filePath: String,
        useEarpieceRouting: Boolean,
        speed: Float,
        onCompletion: () -> Unit,
    ) {
        lastUseEarpieceRouting = useEarpieceRouting
        completionCallback = onCompletion
    }

    override fun start() {
        isPlaying = true
    }

    override fun pause() {
        isPlaying = false
    }

    override fun seekTo(positionMs: Int) {
        this.positionMs = positionMs
        lastSeekPositionMs = positionMs
    }

    override fun setSpeed(speed: Float) = Unit
    override fun setVolume(left: Float, right: Float) = Unit

    override fun stopAndRelease() {
        isPlaying = false
        completionCallback = null
    }
}

private class FakeVoiceNoteAudioRouter : VoiceNoteAudioRouter {
    var focusAcquireCount = 0
    var focusAbandonCount = 0
    var noisyRegistered = false
    var proximityRegistered = false
    val earpieceEvents = mutableListOf<Boolean>()
    var restoreCount = 0

    private var onFocusChange: ((Int) -> Unit)? = null
    private var onNoisy: (() -> Unit)? = null
    private var onNearEar: ((Boolean) -> Unit)? = null

    override fun acquirePlaybackFocus(onFocusChange: (Int) -> Unit): Boolean {
        focusAcquireCount++
        this.onFocusChange = onFocusChange
        return true
    }

    override fun abandonPlaybackFocus() {
        focusAbandonCount++
        onFocusChange = null
    }

    override fun registerNoisyReceiver(onBecomingNoisy: () -> Unit) {
        noisyRegistered = true
        onNoisy = onBecomingNoisy
    }

    override fun unregisterNoisyReceiver() {
        noisyRegistered = false
        onNoisy = null
    }

    override fun registerProximityListener(onNearEarChanged: (Boolean) -> Unit) {
        proximityRegistered = true
        onNearEar = onNearEarChanged
    }

    override fun unregisterProximityListener() {
        proximityRegistered = false
        onNearEar = null
    }

    override fun setEarpieceRouting(nearEar: Boolean) {
        earpieceEvents += nearEar
    }

    override fun restoreAudioRouting() {
        restoreCount++
    }

    fun triggerAudioFocusChange(change: Int) {
        onFocusChange?.invoke(change)
    }

    fun triggerBecomingNoisy() {
        onNoisy?.invoke()
    }

    fun triggerProximity(nearEar: Boolean) {
        onNearEar?.invoke(nearEar)
    }
}
