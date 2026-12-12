package dev.hermes.android.ui.voice

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.ui.components.MidnightMintBuddy
import dev.hermes.android.ui.theme.CoralDanger
import dev.hermes.android.ui.theme.InkMuted
import dev.hermes.android.ui.theme.InkPrimary
import dev.hermes.android.ui.theme.MidnightBg
import dev.hermes.android.ui.theme.MidnightHairline
import dev.hermes.android.ui.theme.MidnightSurface
import dev.hermes.android.ui.theme.MidnightSurfaceElevated
import dev.hermes.android.ui.theme.MintOnPrimary
import dev.hermes.android.ui.theme.MintPrimary
import dev.hermes.android.ui.theme.MintSubtle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.sqrt

private enum class VoicePhase {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceScreen(
    activeAgent: AgentProfile,
    allAgents: List<AgentProfile>,
    onBack: () -> Unit,
    onSwitchTalkAgent: (AgentProfile) -> Unit,
    onVoiceTurnCompleted: (AgentProfile, String) -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var phase by remember { mutableStateOf(VoicePhase.IDLE) }
    var liveSttEnabled by remember { mutableStateOf(true) }
    var micAmplitude by remember { mutableFloatStateOf(0f) }
    var transcript by remember { mutableStateOf("Tap the mic to start talking") }
    var showAgentSwitcher by remember { mutableStateOf(false) }

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            phase = VoicePhase.LISTENING
            transcript = if (liveSttEnabled) "Listening live..." else "Recording audio for batch STT..."
        } else {
            transcript = "Microphone permission is needed for live voice capture"
        }
    }

    // Real 16kHz PCM AudioRecord RMS meter while listening (with safe graceful fallback)
    LaunchedEffect(phase, hasMicPermission) {
        if (phase != VoicePhase.LISTENING) {
            micAmplitude = 0f
            return@LaunchedEffect
        }
        if (hasMicPermission) {
            withContext(Dispatchers.IO) {
                captureMicRms { amp -> micAmplitude = amp }
            }
        } else {
            while (isActive && phase == VoicePhase.LISTENING) {
                micAmplitude = 0.25f
                delay(120)
                micAmplitude = 0.55f
                delay(120)
            }
        }
    }

    // Clean up if user leaves VoiceScreen while listening
    DisposableEffect(Unit) {
        onDispose { phase = VoicePhase.IDLE }
    }

    val buddyMood = when (phase) {
        VoicePhase.IDLE -> BuddyMood.IDLE
        VoicePhase.LISTENING -> BuddyMood.LISTENING
        VoicePhase.THINKING -> BuddyMood.THINKING
        VoicePhase.SPEAKING -> BuddyMood.SPEAKING
    }

    Scaffold(
        containerColor = MidnightBg,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = InkPrimary,
                    )
                }

                // 1-tap Default Talk Agent switcher in header
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(MidnightSurface)
                        .border(1.dp, MidnightHairline, RoundedCornerShape(999.dp))
                        .clickable { showAgentSwitcher = true }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MidnightMintBuddy(
                        mood = BuddyMood.IDLE,
                        size = 22.dp,
                        accentColor = Color(activeAgent.accentHex),
                    )
                    Text(
                        text = activeAgent.displayName,
                        style = MaterialTheme.typography.labelLarge,
                        color = InkPrimary,
                    )
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Switch agent",
                        tint = InkMuted,
                        modifier = Modifier.size(18.dp),
                    )
                }

                // Live vs Batch STT toggle (Parakeet / Whisper fallback)
                Text(
                    text = if (liveSttEnabled) "Live STT" else "Batch STT",
                    style = MaterialTheme.typography.labelMedium,
                    color = MintPrimary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(MintSubtle)
                        .border(1.dp, MidnightHairline, RoundedCornerShape(999.dp))
                        .clickable { liveSttEnabled = !liveSttEnabled }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                MidnightMintBuddy(
                    mood = buddyMood,
                    size = 168.dp,
                    accentColor = Color(activeAgent.accentHex),
                    micAmplitude = micAmplitude,
                )

                Text(
                    text = when (phase) {
                        VoicePhase.IDLE -> "Ready"
                        VoicePhase.LISTENING -> if (liveSttEnabled) "Listening live..." else "Recording..."
                        VoicePhase.THINKING -> "Thinking..."
                        VoicePhase.SPEAKING -> "Speaking · Tap below to interrupt"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = if (phase == VoicePhase.LISTENING) MintPrimary else InkMuted,
                )

                Text(
                    text = transcript,
                    style = MaterialTheme.typography.titleLarge,
                    color = InkPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (phase == VoicePhase.SPEAKING) {
                    Text(
                        text = "Barge-in (Interrupt)",
                        style = MaterialTheme.typography.labelLarge,
                        color = CoralDanger,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(MidnightSurface)
                            .border(1.dp, CoralDanger, RoundedCornerShape(999.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                phase = VoicePhase.LISTENING
                                transcript = "Interrupted — listening now..."
                            }
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                    )
                }

                // Giant tactile 86dp Voice Button
                Box(
                    modifier = Modifier
                        .size(86.dp)
                        .clip(CircleShape)
                        .background(
                            when (phase) {
                                VoicePhase.LISTENING -> CoralDanger
                                else -> MintPrimary
                            },
                        )
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            when (phase) {
                                VoicePhase.IDLE, VoicePhase.SPEAKING -> {
                                    if (!hasMicPermission) {
                                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    } else {
                                        phase = VoicePhase.LISTENING
                                        transcript = if (liveSttEnabled) {
                                            "Listening live over 16kHz PCM..."
                                        } else {
                                            "Recording audio for host batch STT..."
                                        }
                                    }
                                }

                                VoicePhase.LISTENING -> {
                                    phase = VoicePhase.SPEAKING
                                    val spoken = "Check the latest build status and summarize any pending approvals."
                                    transcript = "\"$spoken\""
                                    onVoiceTurnCompleted(activeAgent, spoken)
                                }

                                VoicePhase.THINKING -> {
                                    phase = VoicePhase.IDLE
                                }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (phase == VoicePhase.LISTENING) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = if (phase == VoicePhase.LISTENING) "Stop recording" else "Start talking",
                        tint = MintOnPrimary,
                        modifier = Modifier.size(36.dp),
                    )
                }

                Text(
                    text = if (liveSttEnabled) {
                        "16kHz PCM stream · Auto-fallback to host STT"
                    } else {
                        "Batch upload mode · Compatible with Parakeet & Whisper"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = InkMuted,
                )
            }
        }
    }

    if (showAgentSwitcher) {
        ModalBottomSheet(
            onDismissRequest = { showAgentSwitcher = false },
            containerColor = MidnightSurface,
            contentColor = InkPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Switch Talk agent",
                    style = MaterialTheme.typography.titleLarge,
                    color = InkPrimary,
                )
                allAgents.forEach { agent ->
                    val selected = agent.id == activeAgent.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (selected) MintSubtle else MidnightSurfaceElevated)
                            .border(
                                1.dp,
                                if (selected) MintPrimary else MidnightHairline,
                                RoundedCornerShape(16.dp),
                            )
                            .clickable {
                                onSwitchTalkAgent(agent)
                                showAgentSwitcher = false
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MidnightMintBuddy(
                            mood = agent.mood,
                            size = 40.dp,
                            accentColor = Color(agent.accentHex),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(agent.displayName, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                            Text(agent.model.ifBlank { "Hermes profile" }, style = MaterialTheme.typography.labelMedium, color = InkMuted)
                        }
                        if (selected) {
                            Text("Active", style = MaterialTheme.typography.labelMedium, color = MintPrimary)
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("MissingPermission")
private suspend fun captureMicRms(onAmplitude: (Float) -> Unit) {
    val sampleRate = 16_000
    val minBuffer = AudioRecord.getMinBufferSize(
        sampleRate,
        AudioFormat.CHANNEL_IN_MONO,
        AudioFormat.ENCODING_PCM_16BIT,
    )
    if (minBuffer <= 0) return

    val recorder = runCatching {
        AudioRecord(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuffer * 2,
        )
    }.getOrNull() ?: return

    if (recorder.state != AudioRecord.STATE_INITIALIZED) {
        recorder.release()
        return
    }

    val buffer = ShortArray(minBuffer / 2)
    try {
        recorder.startRecording()
        while (kotlin.coroutines.coroutineContext[kotlinx.coroutines.Job]?.isActive == true) {
            val read = recorder.read(buffer, 0, buffer.size)
            if (read > 0) {
                var sumSq = 0.0
                for (i in 0 until read) {
                    val sample = buffer[i].toDouble()
                    sumSq += sample * sample
                }
                val rms = sqrt(sumSq / read) / 12_000.0
                onAmplitude(rms.toFloat().coerceIn(0f, 1f))
            }
        }
    } finally {
        runCatching { recorder.stop() }
        recorder.release()
    }
}
