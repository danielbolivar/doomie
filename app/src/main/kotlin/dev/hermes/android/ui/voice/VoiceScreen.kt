package dev.hermes.android.ui.voice

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FrontHand
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import dev.hermes.android.audio.VoiceEngineState
import dev.hermes.android.audio.VoicePhase
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.ApprovalChoice
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.core.model.SttEngineMode
import dev.hermes.android.ui.chat.ApprovalCard
import dev.hermes.android.ui.components.AgentAvatar
import dev.hermes.android.ui.components.AudioWaveformBar
import dev.hermes.android.ui.components.MidnightMintBuddy
import dev.hermes.android.ui.theme.AmberApproval
import dev.hermes.android.ui.theme.InkMuted
import dev.hermes.android.ui.theme.InkPrimary
import dev.hermes.android.ui.theme.InkSecondary
import dev.hermes.android.ui.theme.MidnightBg
import dev.hermes.android.ui.theme.MidnightHairline
import dev.hermes.android.ui.theme.MidnightSurface
import dev.hermes.android.ui.theme.MidnightSurfaceElevated
import dev.hermes.android.ui.theme.MintHaptics
import dev.hermes.android.ui.theme.MintOnPrimary
import dev.hermes.android.ui.theme.MintPrimary
import dev.hermes.android.ui.theme.MintShapes
import dev.hermes.android.ui.theme.MintSoft
import dev.hermes.android.ui.theme.MintTouch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceScreen(
    activeAgent: AgentProfile,
    allAgents: List<AgentProfile>,
    defaultTalkAgent: AgentProfile = activeAgent,
    voiceState: VoiceEngineState = VoiceEngineState(),
    isVoiceMuted: Boolean = false,
    isLiveSttPreferred: Boolean = true,
    sttEngineMode: SttEngineMode = SttEngineMode.SERVER_HERMES,
    isParakeetReady: Boolean = false,
    activeSession: ChatSession? = null,
    onWarmUp: (String) -> Unit = {},
    onRelease: () -> Unit = {},
    onStartListening: (String) -> Unit = {},
    onStopAndSend: (String) -> Unit = {},
    onBargeIn: () -> Unit = {},
    onCancelTranscription: () -> Unit = {},
    onStopStreaming: () -> Unit = {},
    onToggleMute: () -> Unit = {},
    onToggleLiveStt: () -> Unit = {},
    onRespondApproval: (ApprovalChoice) -> Unit = {},
    onBack: () -> Unit,
    onSwitchTalkAgent: (AgentProfile) -> Unit,
    onOpenChat: (AgentProfile) -> Unit = {},
) {
    val context = LocalContext.current
    val view = LocalView.current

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
            MintHaptics.longPress(view)
            onStartListening(activeAgent.id)
        }
    }

    DisposableEffect(activeAgent.id) {
        onWarmUp(activeAgent.id)
        onDispose {
            onRelease()
        }
    }

    val pendingApproval = activeSession?.pendingApproval
    val sessionStreaming = activeSession?.isStreaming == true
    val buddyMood = when {
        pendingApproval != null -> BuddyMood.WAITING_APPROVAL
        voiceState.phase == VoicePhase.LISTENING -> BuddyMood.LISTENING
        voiceState.phase == VoicePhase.TRANSCRIBING -> BuddyMood.THINKING
        voiceState.phase == VoicePhase.SPEAKING -> BuddyMood.SPEAKING
        sessionStreaming -> activeSession.activeMood
        else -> BuddyMood.IDLE
    }

    val statusLabel = when {
        pendingApproval != null -> "Needs your OK"
        voiceState.phase == VoicePhase.LISTENING -> "Listening"
        voiceState.phase == VoicePhase.TRANSCRIBING -> "Transcribing"
        voiceState.phase == VoicePhase.SPEAKING -> if (isVoiceMuted) "Replying in text" else "Speaking"
        voiceState.phase == VoicePhase.ERROR -> voiceState.errorMessage ?: "Voice error"
        sessionStreaming -> activeSession.activeToolLabel ?: "Thinking"
        else -> "Ready"
    }

    val lastAgentReply = activeSession?.messages
        ?.lastOrNull { it.author == MessageAuthor.AGENT && it.text.isNotBlank() }
        ?.text
        .orEmpty()

    Scaffold(
        containerColor = MidnightBg,
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MidnightBg)
                    .windowInsetsPadding(
                        WindowInsets.statusBars.union(
                            WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                        ),
                    )
                    .testTag("top_app_bar")
                    .defaultMinSize(minHeight = 64.dp)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = {
                        MintHaptics.tap(view)
                        onBack()
                    },
                    modifier = Modifier.size(MintTouch.icon),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Close voice mode",
                        tint = InkPrimary,
                    )
                }

                // Agent switcher button in header
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(MintShapes.md))
                        .clickable {
                            MintHaptics.tap(view)
                            showAgentSwitcher = true
                        }
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .testTag("voice_agent_switcher"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = activeAgent.displayName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = InkPrimary,
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Switch agent",
                            tint = InkMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (pendingApproval != null) AmberApproval else InkMuted,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }

                // STT engine badge (On-device Parakeet vs Server STT)
                val usingLocalParakeet = sttEngineMode == SttEngineMode.ON_DEVICE_PARAKEET && isParakeetReady
                val sttText = when {
                    usingLocalParakeet -> "Parakeet"
                    isLiveSttPreferred && !voiceState.isBatchFallback -> "Server"
                    else -> "Server"
                }
                Text(
                    text = sttText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MintPrimary,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MintSoft)
                        .clickable {
                            MintHaptics.tap(view)
                            onToggleLiveStt()
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("voice_stt_badge"),
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Center stage: 208.dp MidnightMintBuddy on flat tinted disc
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                MidnightMintBuddy(
                    mood = buddyMood,
                    size = 208.dp,
                    accentColor = Color(activeAgent.accentHex),
                    micAmplitude = voiceState.micRms,
                    showDisc = true,
                    shape = activeAgent.buddyShape,
                    animationSeed = activeAgent.id,
                    contentDescription = "${activeAgent.displayName}: $statusLabel",
                )
            }

            // Captions (24.sp Bold)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 132.dp)
                    .padding(horizontal = 6.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val speakerLabel = when {
                    voiceState.phase == VoicePhase.LISTENING || voiceState.phase == VoicePhase.TRANSCRIBING -> "You"
                    voiceState.phase == VoicePhase.SPEAKING || (sessionStreaming && lastAgentReply.isNotBlank()) ->
                        activeAgent.displayName
                    voiceState.finalTranscript.isNotBlank() && lastAgentReply.isBlank() -> "You"
                    lastAgentReply.isNotBlank() -> activeAgent.displayName
                    else -> ""
                }
                if (speakerLabel.isNotBlank()) {
                    Text(
                        text = speakerLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = InkMuted,
                    )
                }

                var listeningSeconds by remember { mutableIntStateOf(0) }
                LaunchedEffect(voiceState.phase) {
                    if (voiceState.phase == VoicePhase.LISTENING) {
                        listeningSeconds = 0
                        while (true) {
                            delay(1_000L)
                            listeningSeconds += 1
                        }
                    } else {
                        listeningSeconds = 0
                    }
                }

                when {
                    voiceState.phase == VoicePhase.LISTENING -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .testTag("voice_waveform_stage"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AudioWaveformBar(
                                amplitudes = voiceState.amplitudeBars,
                                barCount = 32,
                                height = 46.dp,
                                isActive = true,
                            )
                            Text(
                                text = "%d:%02d".format(listeningSeconds / 60, listeningSeconds % 60),
                                style = MaterialTheme.typography.labelLarge,
                                color = InkMuted,
                            )
                        }
                    }

                    voiceState.phase == VoicePhase.TRANSCRIBING -> {
                        Text(
                            text = "Transcribing…",
                            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold),
                            color = InkMuted,
                            textAlign = TextAlign.Center,
                        )
                    }

                    (voiceState.phase == VoicePhase.SPEAKING || sessionStreaming) && lastAgentReply.isNotBlank() -> {
                        Text(
                            text = lastAgentReply,
                            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold),
                            color = InkPrimary,
                            textAlign = TextAlign.Center,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    voiceState.finalTranscript.isNotBlank() -> {
                        Text(
                            text = voiceState.finalTranscript,
                            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold),
                            color = InkPrimary,
                            textAlign = TextAlign.Center,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    voiceState.phase == VoicePhase.ERROR && !voiceState.errorMessage.isNullOrBlank() -> {
                        Text(
                            text = voiceState.errorMessage,
                            style = MaterialTheme.typography.titleMedium,
                            color = AmberApproval,
                            textAlign = TextAlign.Center,
                        )
                    }

                    else -> {
                        Text(
                            text = "Tap the button and talk to ${activeAgent.displayName}.",
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
                            color = InkSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Controls row: Left (64dp mute), Center (88dp Mint main), Right (64dp Open chat)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Top,
            ) {
                // Left: Voice on / Text only
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.width(88.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .padding(vertical = 12.dp)
                            .size(MintTouch.key)
                            .clip(CircleShape)
                            .background(if (isVoiceMuted) InkPrimary else MidnightSurfaceElevated)
                            .clickable {
                                MintHaptics.tap(view)
                                onToggleMute()
                            }
                            .testTag("voice_mute_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isVoiceMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = if (isVoiceMuted) "Unmute ${activeAgent.displayName}'s voice" else "Mute ${activeAgent.displayName}'s voice",
                            tint = if (isVoiceMuted) MidnightBg else InkPrimary,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Text(
                        text = if (isVoiceMuted) "Text only" else "Voice on",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkSecondary,
                        textAlign = TextAlign.Center,
                    )
                }

                // Center: 88.dp Mint main button with crisp RMS outline ring (NO glow)
                val isWait = voiceState.phase == VoicePhase.TRANSCRIBING ||
                    (voiceState.phase == VoicePhase.IDLE && sessionStreaming) ||
                    pendingApproval != null
                val mainLabel = when {
                    pendingApproval != null -> "Waiting for you"
                    voiceState.phase == VoicePhase.LISTENING -> "Tap to send"
                    voiceState.phase == VoicePhase.TRANSCRIBING || (voiceState.phase == VoicePhase.IDLE && sessionStreaming) -> "Tap to stop"
                    voiceState.phase == VoicePhase.SPEAKING -> "Tap to interrupt"
                    else -> "Tap to talk"
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.width(120.dp),
                ) {
                    Box(
                        modifier = Modifier.size(112.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        // Crisp outline ring scaled by voiceState.micRms (zero glow, zero blur)
                        val clampedRms = voiceState.micRms.coerceIn(0f, 1f)
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val baseRadius = 44.dp.toPx()
                            val ringRadius = baseRadius + (4.dp.toPx() + clampedRms * 10.dp.toPx())
                            drawCircle(
                                color = MintPrimary.copy(alpha = if (voiceState.phase == VoicePhase.LISTENING) 0.65f else 0.35f),
                                radius = ringRadius,
                                style = Stroke(width = 3.dp.toPx()),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(MintTouch.voice)
                                .clip(CircleShape)
                                .background(if (isWait) MidnightSurfaceElevated else MintPrimary)
                                .clickable(enabled = pendingApproval == null) {
                                    when {
                                        voiceState.phase == VoicePhase.LISTENING -> {
                                            MintHaptics.voiceSend(view)
                                            onStopAndSend(activeAgent.id)
                                        }
                                        voiceState.phase == VoicePhase.SPEAKING -> {
                                            MintHaptics.bargeIn(view)
                                            onBargeIn()
                                            if (hasMicPermission) {
                                                onStartListening(activeAgent.id)
                                            }
                                        }
                                        voiceState.phase == VoicePhase.TRANSCRIBING -> {
                                            MintHaptics.reject(view)
                                            onCancelTranscription()
                                        }
                                        sessionStreaming -> {
                                            MintHaptics.reject(view)
                                            onStopStreaming()
                                        }
                                        else -> {
                                            if (!hasMicPermission) {
                                                MintHaptics.tap(view)
                                                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            } else {
                                                MintHaptics.longPress(view)
                                                onStartListening(activeAgent.id)
                                            }
                                        }
                                    }
                                }
                                .semantics {
                                    contentDescription = mainLabel
                                }
                                .testTag("voice_main_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            when {
                                voiceState.phase == VoicePhase.TRANSCRIBING -> {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(28.dp),
                                        strokeWidth = 2.6.dp,
                                        color = InkPrimary,
                                    )
                                }
                                voiceState.phase == VoicePhase.LISTENING -> {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = null,
                                        tint = MintOnPrimary,
                                        modifier = Modifier.size(34.dp),
                                    )
                                }
                                voiceState.phase == VoicePhase.SPEAKING -> {
                                    Icon(
                                        imageVector = Icons.Rounded.FrontHand,
                                        contentDescription = null,
                                        tint = MintOnPrimary,
                                        modifier = Modifier.size(34.dp),
                                    )
                                }
                                sessionStreaming -> {
                                    Icon(
                                        imageVector = Icons.Rounded.Stop,
                                        contentDescription = null,
                                        tint = InkPrimary,
                                        modifier = Modifier.size(34.dp),
                                    )
                                }
                                else -> {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = null,
                                        tint = MintOnPrimary,
                                        modifier = Modifier.size(34.dp),
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = mainLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = InkSecondary,
                        textAlign = TextAlign.Center,
                    )
                }

                // Right: Open chat
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.width(88.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .padding(vertical = 12.dp)
                            .size(MintTouch.key)
                            .clip(CircleShape)
                            .background(MidnightSurfaceElevated)
                            .clickable {
                                MintHaptics.tap(view)
                                onOpenChat(activeAgent)
                            }
                            .testTag("voice_open_chat_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Chat,
                            contentDescription = "Open chat",
                            tint = InkPrimary,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Text(
                        text = "Open chat",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkSecondary,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }

    // "Talk to" agent switcher modal sheet
    if (showAgentSwitcher) {
        ModalBottomSheet(
            onDismissRequest = { showAgentSwitcher = false },
            containerColor = MidnightSurface,
            contentColor = InkPrimary,
            shape = RoundedCornerShape(topStart = MintShapes.xl, topEnd = MintShapes.xl),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Talk to",
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary,
                )
                Text(
                    text = "Switch agents without leaving voice.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                allAgents.forEach { agent ->
                    val selected = agent.id == activeAgent.id
                    val isDefault = agent.id == defaultTalkAgent.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 64.dp)
                            .clip(RoundedCornerShape(MintShapes.lg))
                            .background(if (selected) MintSoft else MidnightSurfaceElevated)
                            .clickable {
                                MintHaptics.tap(view)
                                onSwitchTalkAgent(agent)
                                showAgentSwitcher = false
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AgentAvatar(
                            mood = agent.mood,
                            size = 46.dp,
                            accentColor = Color(agent.accentHex),
                            avatarDataUrl = agent.avatarDataUrl,
                            buddyShape = agent.buddyShape,
                            animationSeed = agent.id,
                            showDisc = true,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = agent.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = InkPrimary,
                            )
                            Text(
                                text = if (isDefault) "Default Talk agent" else agent.description.ifBlank { agent.model.ifBlank { "Hermes agent" } },
                                style = MaterialTheme.typography.labelMedium,
                                color = InkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Active",
                                tint = MintPrimary,
                            )
                        }
                    }
                }
            }
        }
    }

    // In-call approval modal sheet respecting RiskLevel.HIGH guardrail
    if (pendingApproval != null) {
        ModalBottomSheet(
            onDismissRequest = { onRespondApproval(ApprovalChoice.DENY) },
            containerColor = MidnightSurface,
            contentColor = InkPrimary,
            shape = RoundedCornerShape(topStart = MintShapes.xl, topEnd = MintShapes.xl),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
            ) {
                ApprovalCard(
                    approval = pendingApproval,
                    agentName = activeAgent.displayName,
                    onChoose = { choice ->
                        if (choice == ApprovalChoice.DENY) {
                            MintHaptics.reject(view)
                        } else {
                            MintHaptics.confirm(view)
                        }
                        onRespondApproval(choice)
                    },
                )
            }
        }
    }
}
