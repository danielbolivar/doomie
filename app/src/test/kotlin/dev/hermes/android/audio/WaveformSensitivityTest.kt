package dev.hermes.android.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WaveformSensitivityTest {

    @Test
    fun `silence stays at baseline while conversational speech clearly lifts bars`() {
        val silence = VoiceStreamEngine.rmsToWaveformBar(0.001f)
        val softVoice = VoiceStreamEngine.rmsToWaveformBar(0.015f)
        val normalVoice = VoiceStreamEngine.rmsToWaveformBar(0.04f)
        val clearSpeech = VoiceStreamEngine.rmsToWaveformBar(0.10f)
        val strongPeak = VoiceStreamEngine.rmsToWaveformBar(0.25f)

        assertEquals(0.08f, silence, 0.001f)
        assertTrue("Expected softVoice ($softVoice) >= 0.40", softVoice >= 0.40f)
        assertTrue("Expected normalVoice ($normalVoice) >= 0.60", normalVoice >= 0.60f)
        assertTrue("Expected clearSpeech ($clearSpeech) >= 0.80", clearSpeech >= 0.80f)
        assertTrue("Expected strongPeak ($strongPeak) >= 0.95", strongPeak >= 0.95f)
        assertTrue(softVoice < normalVoice && normalVoice < clearSpeech && clearSpeech <= strongPeak)
    }
}
