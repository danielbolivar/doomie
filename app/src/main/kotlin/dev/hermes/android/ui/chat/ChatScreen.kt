package dev.hermes.android.ui.chat

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.password
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil3.compose.AsyncImage
import dev.hermes.android.audio.VoiceEngineState
import dev.hermes.android.audio.VoicePhase
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.AgentProfileDetails
import dev.hermes.android.core.model.AgentSessionSummary
import dev.hermes.android.core.model.ApprovalChoice
import dev.hermes.android.core.model.ApprovalRequest
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.core.model.ChatAttachment
import dev.hermes.android.core.model.ChatMessage
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.ClarifyQuestionKind
import dev.hermes.android.core.model.ClarifyRequest
import dev.hermes.android.core.model.GroupMemberStatus
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.core.model.RiskLevel
import dev.hermes.android.core.model.SensitivePromptRequest
import dev.hermes.android.core.model.ToolStep
import dev.hermes.android.ui.components.AgentAvatar
import dev.hermes.android.ui.components.AudioWaveformBar
import dev.hermes.android.ui.components.GroupDuoBuddy
import dev.hermes.android.ui.components.MidnightMintBuddy
import dev.hermes.android.ui.components.ProjectBuddyBadge
import dev.hermes.android.ui.components.RichMarkdown
import dev.hermes.android.ui.components.rememberCoilImageModel
import dev.hermes.android.ui.theme.HermesMonoStyle
import dev.hermes.android.ui.theme.LocalReducedMotion
import dev.hermes.android.ui.theme.MintHaptics
import dev.hermes.android.ui.theme.MintPrimary
import dev.hermes.android.ui.theme.MintShapes
import dev.hermes.android.ui.theme.MintTouch
import dev.hermes.android.ui.theme.Tinta
import dev.hermes.android.ui.theme.tactilePress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    session: ChatSession,
    allAgents: List<AgentProfile> = emptyList(),
    onBack: () -> Unit,
    onNewSession: () -> Unit = {},
    onSendMessage: (String, List<String>) -> Unit,
    onSteer: (String) -> Unit,
    onStop: () -> Unit,
    onRespondApproval: (ApprovalChoice) -> Unit,
    onLockClarifyAnswer: (requestId: String, questionId: String, answer: String) -> Unit = { _, _, _ -> },
    onRespondClarify: (requestId: String, answers: Map<String, String>) -> Unit = { _, _ -> },
    onRespondSensitivePrompt: (requestId: String, value: String, cancelled: Boolean) -> Unit = { _, _, _ -> },
    onStageImage: (name: String, mimeType: String, bytes: ByteArray, previewUri: String?) -> Unit = { _, _, _, _ -> },
    onStageFile: (name: String, mimeType: String, bytes: ByteArray, previewUri: String?) -> Unit = { _, _, _, _ -> },
    onRemoveStagedAttachment: (String) -> Unit = {},
    onRenameGroup: (String, String) -> Unit = { _, _ -> },
    onUpdateGroupMembers: (String, List<String>) -> Unit = { _, _ -> },
    onStopGroup: (String) -> Unit = {},
    onContinueGroup: (String) -> Unit = {},
    onRetryGroup: (String) -> Unit = {},
    profileDetails: AgentProfileDetails? = null,
    isSavingProfile: Boolean = false,
    onLoadProfileDetails: (String) -> Unit = {},
    onUpdateAgentProfile: (profileId: String, displayName: String, accentHex: Long, description: String, soul: String?, buddyShape: BuddyShape?) -> Unit = { _, _, _, _, _, _ -> },
    onUploadAgentAvatar: (profileId: String, dataUrl: String) -> Unit = { _, _ -> },
    onClearAgentAvatar: (profileId: String) -> Unit = {},
    voiceState: VoiceEngineState = VoiceEngineState(),
    onStartDictation: () -> Unit = {},
    onFinishDictation: ((String) -> Unit) -> Unit = {},
    onCancelDictation: () -> Unit = {},
    agentSessions: List<AgentSessionSummary> = emptyList(),
    isLoadingAgentSessions: Boolean = false,
    onLoadAgentSessions: () -> Unit = {},
    onSelectAgentSession: (AgentSessionSummary) -> Unit = {},
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = Tinta.colors
    val scope = rememberCoroutineScope()
    var draft by remember { mutableStateOf("") }
    val trackedMentions = remember(session.id) { mutableStateListOf<String>() }
    val listState = rememberLazyListState()

    var showAttachSheet by remember { mutableStateOf(false) }
    var showGroupManageSheet by remember { mutableStateOf(false) }
    var showProfileSheet by remember { mutableStateOf(false) }
    var showSessionsSheet by remember { mutableStateOf(false) }
    var isDictating by remember { mutableStateOf(false) }
    var dictationSeconds by remember { mutableIntStateOf(0) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            isDictating = true
            dictationSeconds = 0
            onStartDictation()
        }
    }

    LaunchedEffect(isDictating, voiceState.phase) {
        if (isDictating && voiceState.phase == VoicePhase.ERROR) {
            isDictating = false
            return@LaunchedEffect
        }
        if (isDictating && voiceState.phase != VoicePhase.TRANSCRIBING) {
            while (isDictating && voiceState.phase != VoicePhase.TRANSCRIBING) {
                delay(1_000L)
                dictationSeconds += 1
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (isDictating) {
                onCancelDictation()
            }
        }
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val loaded = withContext(Dispatchers.IO) { readUriBytes(context, uri, "image.jpg", "image/jpeg") }
                if (loaded != null) {
                    onStageImage(loaded.first, loaded.second, loaded.third, uri.toString())
                }
            }
        }
    }

    val cameraPreviewLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview(),
    ) { bitmap: Bitmap? ->
        if (bitmap != null) {
            scope.launch {
                val bytes = withContext(Dispatchers.IO) {
                    ByteArrayOutputStream().use { out ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
                        out.toByteArray()
                    }
                }
                onStageImage("camera-${System.currentTimeMillis()}.jpg", "image/jpeg", bytes, null)
            }
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val loaded = withContext(Dispatchers.IO) {
                    readUriBytes(context, uri, "document.bin", "application/octet-stream")
                }
                if (loaded != null) {
                    onStageFile(loaded.first, loaded.second, loaded.third, uri.toString())
                }
            }
        }
    }

    LaunchedEffect(
        session.messages.size,
        session.pendingApproval?.requestId,
        session.pendingClarify?.requestId,
    ) {
        val total = session.messages.size +
            (if (session.pendingApproval != null) 1 else 0) +
            (if (session.pendingClarify != null) 1 else 0)
        if (total > 0) {
            listState.animateScrollToItem((total - 1).coerceAtLeast(0))
        }
    }

    val activeAgent = allAgents.firstOrNull { it.id == session.agentProfileId }
    val agentAccent = Color(activeAgent?.accentHex ?: 0xFF46DCA8)
    val activeAgentShape = activeAgent?.buddyShape ?: BuddyShape.defaultFor(session.agentProfileId)
    val effectiveMood = when {
        session.pendingApproval != null || session.pendingClarify != null || session.pendingSensitivePrompt != null ->
            BuddyMood.WAITING_APPROVAL
        else -> session.activeMood
    }
    val isHeaderWorking = effectiveMood == BuddyMood.THINKING ||
        effectiveMood == BuddyMood.USING_TOOL ||
        effectiveMood == BuddyMood.SPEAKING ||
        session.isStreaming ||
        !session.activeToolLabel.isNullOrBlank()

    val statusText = when {
        session.pendingApproval != null || session.pendingClarify != null || session.pendingSensitivePrompt != null ->
            "Needs your OK"
        !session.activeToolLabel.isNullOrBlank() -> "Using ${session.activeToolLabel}…"
        effectiveMood == BuddyMood.SPEAKING -> "Writing…"
        effectiveMood == BuddyMood.THINKING || effectiveMood == BuddyMood.USING_TOOL || session.isStreaming ->
            "Thinking…"
        session.kind == HomeItemKind.GROUP && session.groupMembers.isNotEmpty() ->
            session.groupMembers.joinToString(", ") { it.displayName }
        else -> session.subtitle.ifBlank { "Ready" }
    }

    // Inline @mention detection for group chats
    val mentionQuery = remember(draft, session.kind) {
        if (session.kind != HomeItemKind.GROUP) null else extractActiveMentionQuery(draft)
    }
    val matchingMentionMembers = remember(mentionQuery, session.groupMembers) {
        if (mentionQuery == null) {
            emptyList()
        } else {
            session.groupMembers.filter {
                mentionQuery.isEmpty() ||
                    it.displayName.contains(mentionQuery, ignoreCase = true) ||
                    it.agentId.contains(mentionQuery, ignoreCase = true)
            }
        }
    }

    fun insertMention(member: GroupMemberStatus) {
        val atIdx = draft.lastIndexOf('@')
        val prefix = if (atIdx >= 0 && mentionQuery != null) {
            draft.substring(0, atIdx)
        } else {
            if (draft.isEmpty() || draft.endsWith(" ")) draft else "$draft "
        }
        draft = "$prefix@${member.displayName} "
        if (member.agentId !in trackedMentions) {
            trackedMentions.add(member.agentId)
        }
    }

    Scaffold(
        containerColor = colors.bg,
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.bg)
                    .windowInsetsPadding(
                        WindowInsets.statusBars.union(
                            WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                        ),
                    )
                    .testTag("top_app_bar"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val backInteraction = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = {
                            MintHaptics.tap(view)
                            onBack()
                        },
                        interactionSource = backInteraction,
                        modifier = Modifier
                            .size(MintTouch.icon)
                            .tactilePress(backInteraction, 0.90f),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.ink,
                            modifier = Modifier.size(21.dp),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(MintShapes.md))
                            .then(
                                if (session.kind == HomeItemKind.AGENT && activeAgent != null) {
                                    Modifier
                                        .clickable {
                                            MintHaptics.tap(view)
                                            showProfileSheet = true
                                        }
                                        .testTag("chat_profile_header")
                                } else {
                                    Modifier
                                },
                            )
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        when (session.kind) {
                            HomeItemKind.AGENT -> AgentAvatar(
                                mood = effectiveMood,
                                size = 38.dp,
                                accentColor = agentAccent,
                                avatarDataUrl = activeAgent?.avatarDataUrl,
                                buddyShape = activeAgentShape,
                                animationSeed = activeAgent?.id ?: session.agentProfileId,
                                showDisc = false,
                            )
                            HomeItemKind.GROUP -> {
                                val firstMember = session.groupMembers.getOrNull(0)
                                val secondMember = session.groupMembers.getOrNull(1)
                                val firstAgent = allAgents.firstOrNull { it.id == firstMember?.agentId }
                                val secondAgent = allAgents.firstOrNull { it.id == secondMember?.agentId }
                                GroupDuoBuddy(
                                    primaryAccent = Color(firstAgent?.accentHex ?: firstMember?.accentHex ?: 0xFF46DCA8),
                                    secondaryAccent = Color(secondAgent?.accentHex ?: secondMember?.accentHex ?: 0xFF8EC3FF),
                                    size = 38.dp,
                                    primaryMood = firstMember?.mood ?: effectiveMood,
                                    secondaryMood = secondMember?.mood ?: BuddyMood.IDLE,
                                    primaryShape = firstAgent?.buddyShape ?: firstMember?.buddyShape ?: BuddyShape.CLASSIC,
                                    secondaryShape = secondAgent?.buddyShape ?: secondMember?.buddyShape ?: BuddyShape.CIRCLE,
                                    animationSeed = session.groupId ?: session.targetId,
                                )
                            }
                            HomeItemKind.PROJECT -> ProjectBuddyBadge(
                                accentColor = agentAccent,
                                size = 38.dp,
                                mood = effectiveMood,
                                buddyShape = activeAgentShape,
                                animationSeed = session.projectId ?: session.targetId,
                            )
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = session.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            AnimatedHeaderStatusText(
                                text = statusText,
                                isAnimating = isHeaderWorking && effectiveMood != BuddyMood.WAITING_APPROVAL,
                                isAmber = effectiveMood == BuddyMood.WAITING_APPROVAL,
                            )
                        }
                    }

                    if (session.kind == HomeItemKind.AGENT) {
                        val historyInteraction = remember { MutableInteractionSource() }
                        IconButton(
                            onClick = {
                                MintHaptics.tap(view)
                                onLoadAgentSessions()
                                showSessionsSheet = true
                            },
                            interactionSource = historyInteraction,
                            modifier = Modifier
                                .size(MintTouch.icon)
                                .tactilePress(historyInteraction, 0.90f)
                                .testTag("session_history_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = "Conversation history",
                                tint = colors.ink,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }

                    val newChatInteraction = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = {
                            MintHaptics.tap(view)
                            onNewSession()
                        },
                        interactionSource = newChatInteraction,
                        modifier = Modifier
                            .size(MintTouch.icon)
                            .tactilePress(newChatInteraction, 0.90f)
                            .testTag("new_session_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = "New conversation",
                            tint = colors.ink,
                            modifier = Modifier.size(21.dp),
                        )
                    }

                    if (session.kind == HomeItemKind.GROUP) {
                        val groupInteraction = remember { MutableInteractionSource() }
                        IconButton(
                            onClick = {
                                MintHaptics.tap(view)
                                showGroupManageSheet = true
                            },
                            interactionSource = groupInteraction,
                            modifier = Modifier
                                .size(MintTouch.icon)
                                .tactilePress(groupInteraction, 0.90f)
                                .testTag("group_manage_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Group,
                                contentDescription = "Manage group",
                                tint = colors.ink,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                }

                HorizontalDivider(color = colors.hairline, thickness = 0.75.dp)

                if (session.kind == HomeItemKind.GROUP && session.groupMembers.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .testTag("group_roster"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        session.groupMembers.forEach { member ->
                            val memberAgent = allAgents.firstOrNull { it.id == member.agentId }
                            GroupRosterChip(
                                member = member,
                                avatarDataUrl = memberAgent?.avatarDataUrl,
                                buddyShape = memberAgent?.buddyShape ?: member.buddyShape,
                                onClick = {
                                    MintHaptics.tap(view)
                                    insertMention(member)
                                },
                            )
                        }
                    }
                    HorizontalDivider(color = colors.hairline, thickness = 0.75.dp)
                }
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.bg)
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                // Inline @mention picker popup above composer
                if (session.kind == HomeItemKind.GROUP && matchingMentionMembers.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(MintShapes.md))
                            .background(colors.surface)
                            .testTag("mention_picker"),
                    ) {
                        matchingMentionMembers.forEachIndexed { idx, member ->
                            if (idx > 0) {
                                HorizontalDivider(color = colors.hairline, thickness = 0.75.dp)
                            }
                            val mentionAgent = allAgents.firstOrNull { it.id == member.agentId }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        MintHaptics.tap(view)
                                        insertMention(member)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                AgentAvatar(
                                    mood = member.mood,
                                    size = 24.dp,
                                    accentColor = Color(mentionAgent?.accentHex ?: member.accentHex),
                                    avatarDataUrl = mentionAgent?.avatarDataUrl,
                                    buddyShape = mentionAgent?.buddyShape ?: member.buddyShape,
                                    animationSeed = member.agentId,
                                )
                                Text(
                                    text = member.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.ink,
                                )
                                Text(
                                    text = "@${member.agentId}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.inkMuted,
                                )
                            }
                        }
                    }
                }

                // Staged attachments strip
                if (session.stagedAttachments.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        session.stagedAttachments.forEach { att ->
                            StagedAttachmentChip(
                                attachment = att,
                                onRemove = {
                                    MintHaptics.tap(view)
                                    onRemoveStagedAttachment(att.id)
                                },
                            )
                        }
                    }
                }

                // Unified Single-Pill Composer (C1 — inline Stop replaces Mic/Send while streaming)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    if (isDictating) {
                        val isTranscribing = voiceState.phase == VoicePhase.TRANSCRIBING
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .clip(RoundedCornerShape(26.dp))
                                .background(colors.surface)
                                .padding(horizontal = 6.dp, vertical = 6.dp)
                                .testTag("dictation_status_bar"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            val cancelInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .tactilePress(cancelInteraction, 0.90f)
                                    .clip(CircleShape)
                                    .background(colors.surfaceElevated)
                                    .clickable(interactionSource = cancelInteraction, indication = null) {
                                        MintHaptics.reject(view)
                                        isDictating = false
                                        dictationSeconds = 0
                                        onCancelDictation()
                                    }
                                    .testTag("dictation_cancel_button"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Cancel dictation",
                                    tint = colors.ink,
                                    modifier = Modifier.size(19.dp),
                                )
                            }

                            val mins = dictationSeconds / 60
                            val secs = dictationSeconds % 60
                            val timerLabel = String.format("%d:%02d", mins, secs)
                            if (isTranscribing) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = colors.ink,
                                    )
                                    Text(
                                        text = "Transcribing…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.inkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            } else {
                                AudioWaveformBar(
                                    amplitudes = voiceState.amplitudeBars,
                                    barCount = 26,
                                    barColor = colors.ink,
                                    inactiveColor = colors.inkMuted.copy(alpha = 0.34f),
                                    height = 32.dp,
                                    isActive = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("dictation_waveform"),
                                )
                                Text(
                                    text = timerLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.inkMuted,
                                    maxLines = 1,
                                )
                            }

                            val doneInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .tactilePress(doneInteraction, 0.90f)
                                    .clip(CircleShape)
                                    .background(colors.primary)
                                    .clickable(
                                        enabled = !isTranscribing,
                                        interactionSource = doneInteraction,
                                        indication = null,
                                    ) {
                                        MintHaptics.confirm(view)
                                        onFinishDictation { transcript ->
                                            val cleanTranscript = transcript.trim()
                                            if (cleanTranscript.isNotEmpty()) {
                                                draft = if (draft.isBlank()) {
                                                    cleanTranscript
                                                } else {
                                                    "${draft.trimEnd()} $cleanTranscript"
                                                }
                                            }
                                            isDictating = false
                                            dictationSeconds = 0
                                        }
                                    }
                                    .testTag("dictation_done_button"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Finish dictation",
                                    tint = colors.onPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    } else {
                        val hasText = draft.isNotBlank()
                        val hasContent = hasText || session.stagedAttachments.isNotEmpty()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .clip(RoundedCornerShape(26.dp))
                                .background(colors.surface)
                                .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val attachInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .tactilePress(attachInteraction, 0.90f)
                                    .clip(CircleShape)
                                    .clickable(interactionSource = attachInteraction, indication = null) {
                                        MintHaptics.tap(view)
                                        showAttachSheet = true
                                    }
                                    .testTag("attach_button"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Attach a photo or file",
                                    tint = colors.inkSecondary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 40.dp)
                                    .padding(vertical = 8.dp, horizontal = 2.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (draft.isEmpty()) {
                                    Text(
                                        text = if (session.isStreaming) "Steer or wait…" else "Message ${session.title}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.inkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                BasicTextField(
                                    value = draft,
                                    onValueChange = { draft = it },
                                    maxLines = 4,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = colors.ink,
                                        fontSize = 15.sp,
                                        lineHeight = 21.sp,
                                    ),
                                    cursorBrush = SolidColor(colors.primary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("chat_composer_input"),
                                )
                            }

                            when {
                                session.isStreaming && hasText -> {
                                    val steerInteraction = remember { MutableInteractionSource() }
                                    Box(
                                        modifier = Modifier
                                            .height(40.dp)
                                            .tactilePress(steerInteraction, 0.92f)
                                            .clip(CircleShape)
                                            .background(colors.primary)
                                            .clickable(interactionSource = steerInteraction, indication = null) {
                                                MintHaptics.tick(view)
                                                onSteer(draft)
                                                draft = ""
                                                trackedMentions.clear()
                                            }
                                            .padding(horizontal = 14.dp)
                                            .testTag("steer_button"),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "Steer",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = colors.onPrimary,
                                        )
                                    }
                                }

                                session.isStreaming -> {
                                    val stopInteraction = remember { MutableInteractionSource() }
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .tactilePress(stopInteraction, 0.90f)
                                            .clip(CircleShape)
                                            .background(colors.primary)
                                            .clickable(interactionSource = stopInteraction, indication = null) {
                                                MintHaptics.reject(view)
                                                onStop()
                                            }
                                            .testTag("stop_streaming_button"),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Stop,
                                            contentDescription = "Stop",
                                            tint = colors.onPrimary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }

                                hasContent -> {
                                    val sendInteraction = remember { MutableInteractionSource() }
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .tactilePress(sendInteraction, 0.90f)
                                            .clip(CircleShape)
                                            .background(colors.primary)
                                            .clickable(interactionSource = sendInteraction, indication = null) {
                                                MintHaptics.tap(view)
                                                val resolvedMentions = resolveGroupMentions(draft, session.groupMembers)
                                                onSendMessage(draft, resolvedMentions)
                                                draft = ""
                                                trackedMentions.clear()
                                            }
                                            .testTag("send_button"),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Send,
                                            contentDescription = "Send",
                                            tint = colors.onPrimary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }

                                else -> {
                                    val micInteraction = remember { MutableInteractionSource() }
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .tactilePress(micInteraction, 0.90f)
                                            .clip(CircleShape)
                                            .clickable(interactionSource = micInteraction, indication = null) {
                                                MintHaptics.tap(view)
                                                val hasMic = ContextCompat.checkSelfPermission(
                                                    context,
                                                    Manifest.permission.RECORD_AUDIO,
                                                ) == PackageManager.PERMISSION_GRANTED
                                                if (hasMic) {
                                                    isDictating = true
                                                    dictationSeconds = 0
                                                    onStartDictation()
                                                } else {
                                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                }
                                            }
                                            .testTag("composer_mic_button"),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Mic,
                                            contentDescription = "Dictate message",
                                            tint = colors.ink,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (session.messages.isEmpty() && session.pendingApproval == null && session.pendingClarify == null) {
                item(key = "empty-chat") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 64.dp, horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        when (session.kind) {
                            HomeItemKind.AGENT -> AgentAvatar(
                                mood = BuddyMood.IDLE,
                                size = 112.dp,
                                accentColor = agentAccent,
                                avatarDataUrl = activeAgent?.avatarDataUrl,
                                buddyShape = activeAgentShape,
                                animationSeed = activeAgent?.id ?: session.agentProfileId,
                                showDisc = false,
                            )
                            HomeItemKind.GROUP -> {
                                val firstMember = session.groupMembers.getOrNull(0)
                                val secondMember = session.groupMembers.getOrNull(1)
                                val firstAgent = allAgents.firstOrNull { it.id == firstMember?.agentId }
                                val secondAgent = allAgents.firstOrNull { it.id == secondMember?.agentId }
                                GroupDuoBuddy(
                                    primaryAccent = Color(firstAgent?.accentHex ?: firstMember?.accentHex ?: 0xFF46DCA8),
                                    secondaryAccent = Color(secondAgent?.accentHex ?: secondMember?.accentHex ?: 0xFF8EC3FF),
                                    size = 104.dp,
                                    primaryShape = firstAgent?.buddyShape ?: firstMember?.buddyShape ?: BuddyShape.CLASSIC,
                                    secondaryShape = secondAgent?.buddyShape ?: secondMember?.buddyShape ?: BuddyShape.CIRCLE,
                                    animationSeed = session.groupId ?: session.targetId,
                                )
                            }
                            HomeItemKind.PROJECT -> ProjectBuddyBadge(
                                accentColor = agentAccent,
                                size = 88.dp,
                                buddyShape = activeAgentShape,
                                animationSeed = session.projectId ?: session.targetId,
                            )
                        }
                        Text(
                            text = session.title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = colors.ink,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "Write a message, or tap the mic to record a voice note.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkMuted,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            itemsIndexed(session.messages, key = { _, msg -> msg.id }) { index, msg ->
                val prev = session.messages.getOrNull(index - 1)
                val currentSpeakerKey = msg.senderId.ifBlank { msg.senderName.ifBlank { session.agentProfileId } }
                val prevSpeakerKey = prev?.let { it.senderId.ifBlank { it.senderName.ifBlank { session.agentProfileId } } }
                val isFirstInAgentRun = msg.author == MessageAuthor.AGENT && (
                    prev == null ||
                        prev.author != MessageAuthor.AGENT ||
                        (session.kind == HomeItemKind.GROUP && currentSpeakerKey != prevSpeakerKey)
                )

                val matchedMember = session.groupMembers.firstOrNull {
                    it.agentId.equals(msg.senderId, ignoreCase = true) ||
                        it.displayName.equals(msg.senderName, ignoreCase = true)
                }
                val matchedAgent = allAgents.firstOrNull {
                    it.id.equals(msg.senderId, ignoreCase = true) ||
                        it.displayName.equals(msg.senderName, ignoreCase = true)
                }
                val speakerColor = Color(
                    matchedMember?.accentHex
                        ?: matchedAgent?.accentHex
                        ?: msg.senderAccentHex,
                )
                val speakerName = msg.senderName.ifBlank {
                    matchedMember?.displayName
                        ?: matchedAgent?.displayName
                        ?: session.title
                }

                val speakerShape = matchedAgent?.buddyShape
                    ?: matchedMember?.buddyShape
                    ?: activeAgentShape
                val speakerAvatarDataUrl = matchedAgent?.avatarDataUrl
                    ?: if (session.kind != HomeItemKind.GROUP) activeAgent?.avatarDataUrl else null
                val speakerSeed = matchedAgent?.id
                    ?: matchedMember?.agentId
                    ?: currentSpeakerKey

                ChatMessageRow(
                    message = msg,
                    showTurnHeader = isFirstInAgentRun,
                    isGroupChat = session.kind == HomeItemKind.GROUP,
                    speakerName = speakerName,
                    speakerColor = speakerColor,
                    speakerShape = speakerShape,
                    speakerAvatarDataUrl = speakerAvatarDataUrl,
                    speakerAnimationSeed = speakerSeed,
                    activeToolLabel = if (msg.isStreaming) session.activeToolLabel else null,
                )
            }

            val lastMsg = session.messages.lastOrNull()
            val showStandaloneThinking = session.isStreaming &&
                session.pendingApproval == null &&
                session.pendingClarify == null &&
                (lastMsg == null || lastMsg.author != MessageAuthor.AGENT)
            if (showStandaloneThinking) {
                item(key = "streaming-thinking") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("streaming_thinking_indicator"),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AgentAvatar(
                                mood = BuddyMood.THINKING,
                                size = 24.dp,
                                accentColor = agentAccent,
                                avatarDataUrl = activeAgent?.avatarDataUrl,
                                buddyShape = activeAgentShape,
                                animationSeed = activeAgent?.id ?: session.agentProfileId,
                                showDisc = false,
                            )
                            Text(
                                text = session.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.inkSecondary,
                            )
                        }
                        C1ThinkingInline(
                            label = session.activeToolLabel?.let { "Using $it…" } ?: "Thinking…",
                        )
                    }
                }
            }

            session.pendingApproval?.let { approval ->
                item(key = "approval-${approval.requestId}") {
                    val approvalAgent = approval.memberId?.let { mid ->
                        allAgents.firstOrNull { it.id == mid }
                    } ?: activeAgent
                    val approvalAgentName = approval.memberId?.let { mid ->
                        session.groupMembers.firstOrNull { it.agentId == mid }?.displayName
                            ?: approvalAgent?.displayName
                    } ?: session.title
                    ApprovalCard(
                        approval = approval,
                        agentName = approvalAgentName,
                        agentAccent = Color(approvalAgent?.accentHex ?: activeAgent?.accentHex ?: 0xFF46DCA8),
                        agentShape = approvalAgent?.buddyShape ?: activeAgentShape,
                        animationSeed = approvalAgent?.id ?: session.agentProfileId,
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

            session.pendingClarify?.let { clarify ->
                item(key = "clarify-${clarify.requestId}") {
                    ClarifyCard(
                        clarify = clarify,
                        agentName = session.title,
                        agentAccent = agentAccent,
                        agentShape = activeAgentShape,
                        animationSeed = activeAgent?.id ?: session.agentProfileId,
                        onLockAnswer = { questionId, answer ->
                            MintHaptics.tap(view)
                            onLockClarifyAnswer(clarify.requestId, questionId, answer)
                        },
                        onSubmitAnswers = { answers ->
                            MintHaptics.confirm(view)
                            onRespondClarify(clarify.requestId, answers)
                        },
                    )
                }
            }
        }
    }

    // Sudo / Secret modal bottom sheet
    session.pendingSensitivePrompt?.let { sensitivePrompt ->
        SudoSecretSheet(
            prompt = sensitivePrompt,
            onSubmit = { secretValue ->
                MintHaptics.confirm(view)
                onRespondSensitivePrompt(sensitivePrompt.requestId, secretValue, false)
            },
            onCancel = {
                MintHaptics.reject(view)
                onRespondSensitivePrompt(sensitivePrompt.requestId, "", true)
            },
        )
    }

    // Compact rounded-icon Attach modal bottom sheet
    if (showAttachSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAttachSheet = false },
            containerColor = colors.surface,
            contentColor = colors.ink,
            shape = RoundedCornerShape(topStart = MintShapes.xl, topEnd = MintShapes.xl),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp)
                    .padding(top = 4.dp, bottom = 28.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AttachIconButton(
                    icon = Icons.Rounded.PhotoCamera,
                    label = "Camera",
                    onClick = {
                        MintHaptics.tap(view)
                        showAttachSheet = false
                        cameraPreviewLauncher.launch(null)
                    },
                )
                AttachIconButton(
                    icon = Icons.Rounded.PhotoLibrary,
                    label = "Photos",
                    onClick = {
                        MintHaptics.tap(view)
                        showAttachSheet = false
                        imagePickerLauncher.launch("image/*")
                    },
                )
                AttachIconButton(
                    icon = Icons.Rounded.Description,
                    label = "Files",
                    onClick = {
                        MintHaptics.tap(view)
                        showAttachSheet = false
                        filePickerLauncher.launch(arrayOf("*/*"))
                    },
                )
            }
        }
    }

    // Bot Profile viewer & editor sheet
    if (showProfileSheet && session.kind == HomeItemKind.AGENT && activeAgent != null) {
        AgentProfileSheet(
            agent = activeAgent,
            details = profileDetails,
            isSaving = isSavingProfile,
            onDismiss = { showProfileSheet = false },
            onLoadDetails = { onLoadProfileDetails(activeAgent.id) },
            onSaveProfile = { displayName, accentHex, description, soul, buddyShape ->
                onUpdateAgentProfile(activeAgent.id, displayName, accentHex, description, soul, buddyShape)
            },
            onUploadAvatar = { dataUrl ->
                onUploadAgentAvatar(activeAgent.id, dataUrl)
            },
            onClearAvatar = {
                onClearAgentAvatar(activeAgent.id)
            },
        )
    }

    // Agent Session History sheet (Bot Chat + Telegram / cron / side chats)
    if (showSessionsSheet && session.kind == HomeItemKind.AGENT) {
        ModalBottomSheet(
            onDismissRequest = { showSessionsSheet = false },
            containerColor = colors.surface,
            contentColor = colors.ink,
            shape = RoundedCornerShape(topStart = MintShapes.xl, topEnd = MintShapes.xl),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
            ) {
                Text(
                    text = "${session.title} · Conversations",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Switch between the main Bot Chat and past threads from Telegram, routines, or Desktop.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkMuted,
                )
                Spacer(modifier = Modifier.height(14.dp))

                if (isLoadingAgentSessions && agentSessions.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = colors.ink,
                            strokeWidth = 2.dp,
                        )
                    }
                } else if (agentSessions.isEmpty()) {
                    Text(
                        text = "No saved sessions yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkMuted,
                        modifier = Modifier.padding(vertical = 20.dp),
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        agentSessions.forEach { summary ->
                            val isSelected = session.id == summary.resolvedId || session.id == summary.id
                            val sourceBadge = when {
                                summary.isCanonical -> "Main · Briefs & Routines"
                                summary.source.isNotBlank() -> summary.source.replaceFirstChar { it.uppercase() }
                                else -> "Chat"
                            }
                            Surface(
                                shape = RoundedCornerShape(MintShapes.md),
                                color = if (isSelected) colors.surface3 else colors.surfaceElevated,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(MintShapes.md))
                                    .clickable {
                                        MintHaptics.tap(view)
                                        showSessionsSheet = false
                                        onSelectAgentSession(summary)
                                    },
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = summary.title,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                            ),
                                            color = colors.ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (summary.lastActiveLabel.isNotBlank()) {
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = summary.lastActiveLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.inkMuted,
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = sourceBadge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (summary.isCanonical) colors.ink else colors.inkMuted,
                                        )
                                        if (summary.messageCount > 0) {
                                            Text(
                                                text = "· ${summary.messageCount} msgs",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.inkMuted,
                                            )
                                        }
                                    }
                                    if (summary.preview.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = summary.preview,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.inkSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Group Management sheet
    if (showGroupManageSheet && session.kind == HomeItemKind.GROUP) {
        val groupId = session.groupId ?: session.targetId
        var renameDraft by remember(session.title) { mutableStateOf(session.title) }
        val selectedMemberIds = remember(session.groupMembers) {
            mutableStateListOf<String>().apply {
                addAll(session.groupMembers.map { it.agentId })
            }
        }

        ModalBottomSheet(
            onDismissRequest = { showGroupManageSheet = false },
            containerColor = colors.surface,
            contentColor = colors.ink,
            shape = RoundedCornerShape(topStart = MintShapes.xl, topEnd = MintShapes.xl),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Manage group",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.ink,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = renameDraft,
                        onValueChange = { renameDraft = it },
                        label = { Text("Group name", color = colors.inkMuted) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(MintShapes.md),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.ink),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colors.surfaceElevated,
                            unfocusedContainerColor = colors.surfaceElevated,
                            focusedBorderColor = colors.hairlineStrong,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = colors.ink,
                            unfocusedTextColor = colors.ink,
                            cursorColor = colors.primary,
                        ),
                    )
                    Button(
                        onClick = {
                            MintHaptics.tap(view)
                            onRenameGroup(groupId, renameDraft.trim())
                        },
                        enabled = renameDraft.isNotBlank() && renameDraft.trim() != session.title,
                        modifier = Modifier.height(MintTouch.std),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                        ),
                    ) {
                        Text("Save", style = MaterialTheme.typography.labelLarge)
                    }
                }

                if (allAgents.isNotEmpty()) {
                    Text(
                        text = "Members",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkSecondary,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        allAgents.forEach { ag ->
                            val picked = ag.id in selectedMemberIds
                            Surface(
                                shape = CircleShape,
                                color = if (picked) colors.primary else colors.surfaceElevated,
                                modifier = Modifier
                                    .height(40.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        MintHaptics.tap(view)
                                        if (picked) selectedMemberIds.remove(ag.id) else selectedMemberIds.add(ag.id)
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    AgentAvatar(
                                        mood = ag.mood,
                                        size = 22.dp,
                                        accentColor = Color(ag.accentHex),
                                        avatarDataUrl = ag.avatarDataUrl,
                                        buddyShape = ag.buddyShape,
                                        animationSeed = ag.id,
                                    )
                                    Text(
                                        text = ag.displayName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (picked) colors.onPrimary else colors.ink,
                                    )
                                }
                            }
                        }
                    }
                    Button(
                        onClick = {
                            MintHaptics.tap(view)
                            onUpdateGroupMembers(groupId, selectedMemberIds.toList())
                            showGroupManageSheet = false
                        },
                        enabled = selectedMemberIds.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(MintTouch.std),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.surfaceElevated,
                            contentColor = colors.ink,
                        ),
                    ) {
                        Text("Update members", style = MaterialTheme.typography.labelLarge)
                    }
                }

                HorizontalDivider(color = colors.hairline, thickness = 0.75.dp)

                Text(
                    text = "Turn controls",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.inkSecondary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            MintHaptics.reject(view)
                            onStopGroup(groupId)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.surfaceElevated,
                            contentColor = colors.ink,
                        ),
                    ) {
                        Text("Stop", style = MaterialTheme.typography.labelMedium)
                    }
                    Button(
                        onClick = {
                            MintHaptics.tap(view)
                            onContinueGroup(groupId)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.surfaceElevated,
                            contentColor = colors.ink,
                        ),
                    ) {
                        Text("Continue", style = MaterialTheme.typography.labelMedium)
                    }
                    Button(
                        onClick = {
                            MintHaptics.tap(view)
                            onRetryGroup(groupId)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.surfaceElevated,
                            contentColor = colors.ink,
                        ),
                    ) {
                        Text("Retry", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

/**
 * Animated shimmering top-bar status line under the agent's name so Thinking/Writing feels alive.
 */
@Composable
private fun AnimatedHeaderStatusText(
    text: String,
    isAnimating: Boolean,
    isAmber: Boolean,
) {
    val colors = Tinta.colors
    val reducedMotion = LocalReducedMotion.current
    if (!isAnimating || reducedMotion) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
            color = when {
                isAmber -> colors.amber
                isAnimating -> colors.inkSecondary
                else -> colors.inkMuted
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        return
    }

    val transition = rememberInfiniteTransition(label = "header-status-shimmer")
    val shimmerX by transition.animateFloat(
        initialValue = -120f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1700, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "header-shimmer-x",
    )
    val brush = Brush.linearGradient(
        colors = listOf(colors.inkMuted, colors.ink, colors.inkMuted),
        start = Offset(shimmerX - 90f, 0f),
        end = Offset(shimmerX + 90f, 0f),
    )

    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall.copy(
            fontSize = 12.5.sp,
            brush = brush,
        ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/**
 * C1 Inline Thinking — directly on canvas (zero bordered pill box):
 * 3 subtle monochrome fading dots + shimmering "Thinking…" text.
 */
@Composable
private fun C1ThinkingInline(
    label: String,
    modifier: Modifier = Modifier,
) {
    val colors = Tinta.colors
    val reducedMotion = LocalReducedMotion.current
    val dotPhase = if (reducedMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "c1-thinking-dots")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 3f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "c1-dot-phase",
        )
        value
    }
    val shimmerX = if (reducedMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "c1-thinking-shimmer")
        val value by transition.animateFloat(
            initialValue = -100f,
            targetValue = 340f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1650, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "c1-shimmer-x",
        )
        value
    }

    Row(
        modifier = modifier.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            repeat(3) { idx ->
                val dist = abs(dotPhase - idx)
                val alpha = if (reducedMotion) 0.55f else (1f - (dist.coerceAtMost(1.25f) / 1.25f) * 0.72f)
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(colors.inkSecondary.copy(alpha = alpha)),
                )
            }
        }
        if (reducedMotion) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkMuted,
            )
        } else {
            val brush = Brush.linearGradient(
                colors = listOf(colors.inkMuted, colors.ink, colors.inkMuted),
                start = Offset(shimmerX - 80f, 0f),
                end = Offset(shimmerX + 80f, 0f),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(brush = brush),
            )
        }
    }
}

@Composable
private fun GroupRosterChip(
    member: GroupMemberStatus,
    avatarDataUrl: String? = null,
    buddyShape: BuddyShape = member.buddyShape,
    onClick: () -> Unit,
) {
    val colors = Tinta.colors
    val dotColor = when (member.mood) {
        BuddyMood.WAITING_APPROVAL -> colors.amber
        BuddyMood.THINKING, BuddyMood.USING_TOOL, BuddyMood.SPEAKING, BuddyMood.LISTENING -> colors.ink
        else -> colors.inkMuted
    }
    Surface(
        shape = CircleShape,
        color = colors.surface,
        modifier = Modifier
            .height(34.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AgentAvatar(
                mood = member.mood,
                size = 22.dp,
                accentColor = Color(member.accentHex),
                avatarDataUrl = avatarDataUrl,
                buddyShape = buddyShape,
                animationSeed = member.agentId,
            )
            Text(
                text = member.displayName,
                style = MaterialTheme.typography.labelSmall,
                color = colors.ink,
            )
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
        }
    }
}

@Composable
private fun StagedAttachmentChip(
    attachment: ChatAttachment,
    onRemove: () -> Unit,
) {
    val colors = Tinta.colors
    val shape = RoundedCornerShape(MintShapes.md)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(colors.surface)
            .padding(start = 8.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (attachment.isImage && !attachment.previewUri.isNullOrBlank()) {
            AsyncImage(
                model = rememberCoilImageModel(attachment.previewUri!!),
                contentDescription = attachment.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp)),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Description,
                contentDescription = null,
                tint = colors.inkSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
        Text(
            text = attachment.name,
            style = MaterialTheme.typography.labelSmall,
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 140.dp),
        )
        IconButton(
            onClick = onRemove,
            modifier = Modifier.size(22.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Remove ${attachment.name}",
                tint = colors.inkMuted,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

@Composable
private fun AttachIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val colors = Tinta.colors
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .tactilePress(interaction, 0.92f)
            .clip(RoundedCornerShape(MintShapes.md))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(colors.surfaceElevated),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = colors.ink,
                modifier = Modifier.size(24.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.inkSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun ChatMessageRow(
    message: ChatMessage,
    showTurnHeader: Boolean,
    isGroupChat: Boolean,
    speakerName: String,
    speakerColor: Color,
    speakerShape: BuddyShape = BuddyShape.CLASSIC,
    speakerAvatarDataUrl: String? = null,
    speakerAnimationSeed: String = "",
    activeToolLabel: String? = null,
) {
    val colors = Tinta.colors
    if (message.author == MessageAuthor.USER) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp))
                    .background(colors.userBubble)
                    .padding(horizontal = 16.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (message.isSteer) {
                    Text(
                        text = "Steer",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onUserBubble.copy(alpha = 0.72f),
                    )
                }
                if (message.attachments.isNotEmpty()) {
                    MessageAttachmentsView(attachments = message.attachments)
                }
                if (message.text.isNotBlank()) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.onUserBubble,
                    )
                }
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (showTurnHeader) {
                Row(
                    modifier = if (isGroupChat) {
                        Modifier.testTag("group_turn_header")
                    } else {
                        Modifier
                    },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AgentAvatar(
                        mood = if (message.isStreaming) BuddyMood.SPEAKING else BuddyMood.IDLE,
                        size = 24.dp,
                        accentColor = speakerColor,
                        avatarDataUrl = speakerAvatarDataUrl,
                        buddyShape = speakerShape,
                        animationSeed = speakerAnimationSeed,
                        showDisc = false,
                    )
                    Text(
                        text = speakerName,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkSecondary,
                    )
                }
            }

            if (!message.resolvedApprovalSummary.isNullOrBlank()) {
                val isDenied = message.resolvedApprovalSummary!!.startsWith("Denied", ignoreCase = true) ||
                    message.resolvedApprovalSummary!!.contains("said no", ignoreCase = true)
                Row(
                    modifier = Modifier.defaultMinSize(minHeight = 36.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceElevated),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isDenied) Icons.Rounded.Close else Icons.Rounded.Check,
                            contentDescription = null,
                            tint = if (isDenied) colors.inkMuted else colors.ink,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    Text(
                        text = message.resolvedApprovalSummary!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary,
                    )
                }
            }

            val hasThinking = !message.thinkingText.isNullOrBlank()
            val hasTools = message.toolSteps.isNotEmpty()
            val isActivelyWorking = message.isStreaming || message.toolSteps.any { it.isRunning }

            if (message.isStreaming && message.text.isBlank() && !hasTools && !hasThinking) {
                // C1 Before first token: clean inline dots + shimmering text directly on canvas
                val liveLabel = activeToolLabel?.let { "Using $it…" } ?: "Thinking…"
                C1ThinkingInline(label = liveLabel)
            } else if (hasThinking || hasTools) {
                // C1 Quiet 1-line tool & reasoning summary expanding 1 single flat level (thin left rail)
                C1QuietActivityRow(
                    messageId = message.id,
                    thinkingText = message.thinkingText,
                    toolSteps = message.toolSteps,
                    isActive = isActivelyWorking,
                    activeToolLabel = activeToolLabel,
                )
            }

            if (message.attachments.isNotEmpty()) {
                MessageAttachmentsView(attachments = message.attachments)
            }

            if (message.text.isNotBlank()) {
                RichMarkdown(
                    markdown = message.text,
                    modifier = Modifier.fillMaxWidth(),
                    textColor = colors.ink,
                )
            }
        }
    }
}

@Composable
private fun MessageAttachmentsView(attachments: List<ChatAttachment>) {
    val colors = Tinta.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        attachments.forEach { att ->
            val modelSource = att.previewUri ?: att.stagedServerPath
            if (att.isImage && !modelSource.isNullOrBlank()) {
                AsyncImage(
                    model = rememberCoilImageModel(modelSource),
                    contentDescription = att.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(MintShapes.md)),
                )
            } else {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(MintShapes.sm))
                        .background(colors.surface)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = null,
                        tint = colors.inkSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = att.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * C1 Quiet Activity Summary — eliminates the 3-level nested dropdown!
 * Shows 1 quiet summary line directly on canvas (`Used read_file, run_tests · 2.1 s ›`),
 * expanding 1 single flat level with a thin left rail listing tool name + duration + real preview only.
 */
@Composable
private fun C1QuietActivityRow(
    messageId: String,
    thinkingText: String?,
    toolSteps: List<ToolStep>,
    isActive: Boolean,
    activeToolLabel: String? = null,
) {
    val colors = Tinta.colors
    var expanded by rememberSaveable(messageId) { mutableStateOf(false) }

    val runningStep = toolSteps.lastOrNull { it.isRunning }
    val totalDuration = toolSteps.mapNotNull { it.durationSeconds }.sum()

    val summaryLabel = remember(toolSteps, thinkingText, isActive, activeToolLabel) {
        when {
            runningStep != null -> "Using ${runningStep.name}…"
            isActive && !activeToolLabel.isNullOrBlank() -> "Using $activeToolLabel…"
            isActive -> "Thinking…"
            toolSteps.isNotEmpty() -> {
                val names = toolSteps.map { it.name }.distinct()
                val shown = if (names.size <= 2) {
                    names.joinToString(", ")
                } else {
                    "${names.take(2).joinToString(", ")} +${names.size - 2}"
                }
                val dur = if (totalDuration > 0.05) String.format(" · %.1f s", totalDuration) else ""
                "Used $shown$dur"
            }
            !thinkingText.isNullOrBlank() -> "Thought"
            else -> "Activity"
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (isActive && !expanded) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { expanded = !expanded }
                    .padding(vertical = 2.dp)
                    .testTag("agent_activity_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                C1ThinkingInline(label = summaryLabel)
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Show details",
                    tint = colors.inkMuted,
                    modifier = Modifier.size(16.dp),
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { expanded = !expanded }
                    .padding(vertical = 3.dp)
                    .testTag("agent_activity_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = summaryLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandMore else Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = if (expanded) "Hide details" else "Show details",
                    tint = colors.inkMuted,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        // Single flat level with thin left rail (never nested sub-dropdowns or empty name-repeating boxes!)
        AnimatedVisibility(visible = expanded) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .padding(start = 4.dp, top = 2.dp, bottom = 4.dp)
                    .testTag("agent_activity_details"),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(1.5.dp)
                        .fillMaxHeight()
                        .background(colors.hairlineStrong),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!thinkingText.isNullOrBlank()) {
                        Text(
                            text = thinkingText.trim(),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkMuted,
                        )
                    }
                    toolSteps.forEach { step ->
                        val detail = step.summary.trim()
                            .ifBlank { step.preview.trim() }
                            .takeIf { it.isNotBlank() && !it.equals(step.name.trim(), ignoreCase = true) }
                        val durationText = step.durationSeconds?.let { String.format("%.1f s", it) }
                            ?: if (step.isRunning) "running" else ""
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = step.name,
                                    style = HermesMonoStyle.copy(fontSize = 12.5.sp),
                                    color = if (step.riskFlagged) colors.amber else colors.inkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (durationText.isNotBlank()) {
                                    Text(
                                        text = durationText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.inkMuted,
                                    )
                                }
                                if (step.riskFlagged) {
                                    Text(
                                        text = "Check output",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.amber,
                                    )
                                }
                            }
                            if (detail != null) {
                                Text(
                                    text = detail,
                                    style = HermesMonoStyle.copy(fontSize = 12.sp, lineHeight = 17.sp),
                                    color = colors.inkMuted,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ApprovalCard(
    approval: ApprovalRequest,
    agentName: String = "Doomie",
    onChoose: (ApprovalChoice) -> Unit,
    modifier: Modifier = Modifier,
    agentAccent: Color = MintPrimary,
    agentShape: BuddyShape = BuddyShape.CLASSIC,
    animationSeed: String = "",
) {
    val colors = Tinta.colors
    var detailsExpanded by remember(approval.requestId) { mutableStateOf(false) }
    val isHighRisk = approval.risk == RiskLevel.HIGH
    val secondaryChoices = approval.effectiveSecondaryChoices()
    val fontScale = LocalDensity.current.fontScale

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MintShapes.lg))
            .background(colors.amberSurface)
            .border(1.dp, colors.amberBorder, RoundedCornerShape(MintShapes.lg))
            .padding(18.dp)
            .testTag("approval_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MidnightMintBuddy(
                mood = BuddyMood.WAITING_APPROVAL,
                size = 44.dp,
                accentColor = agentAccent,
                shape = agentShape,
                animationSeed = animationSeed,
                showDisc = false,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$agentName wants to ${approval.toolName}",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink,
                )
                if (approval.description.isNotBlank()) {
                    Text(
                        text = approval.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 46.dp)
                    .clip(RoundedCornerShape(MintShapes.md))
                    .background(colors.surface)
                    .clickable { detailsExpanded = !detailsExpanded }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .testTag("approval_details_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Terminal,
                    contentDescription = null,
                    tint = colors.inkSecondary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = approval.command,
                    style = HermesMonoStyle,
                    color = colors.ink,
                    modifier = Modifier.weight(1f),
                    maxLines = if (detailsExpanded) Int.MAX_VALUE else 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (detailsExpanded) "Hide" else "Details",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkMuted,
                )
            }

            AnimatedVisibility(visible = detailsExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(MintShapes.md))
                        .background(colors.surface)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!approval.path.isNullOrBlank()) {
                        DetailRow(label = "Folder", value = approval.path!!)
                    }
                    DetailRow(label = "Tool", value = approval.toolName)
                    val riskText = buildString {
                        append(approval.risk.name.lowercase().replaceFirstChar { it.uppercase() })
                        if (!approval.riskReason.isNullOrBlank()) {
                            append(": ").append(approval.riskReason)
                        }
                    }
                    DetailRow(label = "Risk", value = riskText)
                }
            }
        }

        if (isHighRisk) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = colors.amber,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "High risk${approval.riskReason?.let { ": $it" } ?: ""}. Can only be approved this once.",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = colors.amber,
                )
            }
        }

        if (fontScale >= 1.4f) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { onChoose(ApprovalChoice.ONCE) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(MintTouch.std),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Yes, this once", style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = { onChoose(ApprovalChoice.DENY) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(MintTouch.std),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.surfaceElevated,
                        contentColor = colors.ink,
                    ),
                ) {
                    Text("No", style = MaterialTheme.typography.labelLarge)
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { onChoose(ApprovalChoice.ONCE) },
                    modifier = Modifier
                        .weight(1.35f)
                        .height(MintTouch.std),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Yes, this once", style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = { onChoose(ApprovalChoice.DENY) },
                    modifier = Modifier
                        .weight(1f)
                        .height(MintTouch.std),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.surfaceElevated,
                        contentColor = colors.ink,
                    ),
                ) {
                    Text("No", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        if (!isHighRisk && secondaryChoices.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                secondaryChoices.forEach { choice ->
                    val label = when (choice) {
                        ApprovalChoice.SESSION -> "This session"
                        ApprovalChoice.ALWAYS -> "Always"
                        else -> choice.wireValue
                    }
                    Button(
                        onClick = { onChoose(choice) },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.surfaceElevated,
                            contentColor = colors.ink,
                        ),
                    ) {
                        Text(label, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    val colors = Tinta.colors
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.inkMuted,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkSecondary,
        )
    }
}

@Composable
private fun ClarifyCard(
    clarify: ClarifyRequest,
    agentName: String,
    onLockAnswer: (questionId: String, answer: String) -> Unit,
    onSubmitAnswers: (Map<String, String>) -> Unit,
    agentAccent: Color = MintPrimary,
    agentShape: BuddyShape = BuddyShape.CLASSIC,
    animationSeed: String = "",
) {
    val colors = Tinta.colors
    val answersMap = remember(clarify.requestId) {
        mutableStateMapOf<String, String>().apply {
            clarify.questions.forEach { q ->
                if (!q.lockedAnswer.isNullOrBlank()) {
                    put(q.id, q.lockedAnswer!!)
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MintShapes.lg))
            .background(colors.amberSurface)
            .border(1.dp, colors.amberBorder, RoundedCornerShape(MintShapes.lg))
            .padding(18.dp)
            .testTag("clarify_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MidnightMintBuddy(
                mood = BuddyMood.WAITING_APPROVAL,
                size = 44.dp,
                accentColor = agentAccent,
                shape = agentShape,
                animationSeed = animationSeed,
                showDisc = false,
            )
            Column {
                Text(
                    text = "$agentName has a question",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink,
                )
                Text(
                    text = "Pick an option or write your own answer.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                )
            }
        }

        clarify.questions.forEach { question ->
            var customAnswer by remember(clarify.requestId, question.id) { mutableStateOf("") }
            val selectedMulti = remember(clarify.requestId, question.id) { mutableStateListOf<String>() }
            val currentAnswer = answersMap[question.id] ?: question.lockedAnswer

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = question.prompt,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.ink,
                )
                question.options.forEach { option ->
                    val selected = if (question.kind == ClarifyQuestionKind.MULTI_CHOICE) {
                        option.label in selectedMulti || currentAnswer?.split(", ")?.contains(option.label) == true
                    } else {
                        currentAnswer == option.label
                    }
                    Button(
                        onClick = {
                            if (question.kind == ClarifyQuestionKind.MULTI_CHOICE) {
                                if (option.label in selectedMulti) {
                                    selectedMulti.remove(option.label)
                                } else {
                                    selectedMulti.add(option.label)
                                }
                                customAnswer = ""
                                if (selectedMulti.isEmpty()) {
                                    answersMap.remove(question.id)
                                } else {
                                    val joined = selectedMulti.joinToString(", ")
                                    answersMap[question.id] = joined
                                    onLockAnswer(question.id, joined)
                                }
                            } else {
                                answersMap[question.id] = option.label
                                customAnswer = ""
                                onLockAnswer(question.id, option.label)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 46.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selected) colors.primary else colors.surfaceElevated,
                            contentColor = if (selected) colors.onPrimary else colors.ink,
                        ),
                    ) {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
                OutlinedTextField(
                    value = customAnswer,
                    onValueChange = { text ->
                        customAnswer = text
                        if (text.isBlank()) {
                            answersMap.remove(question.id)
                        } else {
                            selectedMulti.clear()
                            answersMap[question.id] = text
                        }
                    },
                    placeholder = { Text("Write another answer", color = colors.inkMuted) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("clarify_custom_input_${question.id}"),
                    shape = RoundedCornerShape(MintShapes.md),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.ink),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.surface,
                        unfocusedContainerColor = colors.surface,
                        focusedBorderColor = colors.hairlineStrong,
                        unfocusedBorderColor = Color.Transparent,
                        focusedTextColor = colors.ink,
                        unfocusedTextColor = colors.ink,
                        cursorColor = colors.primary,
                    ),
                )
            }
        }

        Button(
            onClick = { onSubmitAnswers(answersMap.toMap()) },
            enabled = clarify.questions.all { !answersMap[it.id].isNullOrBlank() || !it.lockedAnswer.isNullOrBlank() },
            modifier = Modifier
                .fillMaxWidth()
                .height(MintTouch.std)
                .testTag("clarify_submit_button"),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.primary,
                contentColor = colors.onPrimary,
            ),
        ) {
            Text("Send answers", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SudoSecretSheet(
    prompt: SensitivePromptRequest,
    onSubmit: (String) -> Unit,
    onCancel: () -> Unit,
) {
    val colors = Tinta.colors
    var secretInput by remember(prompt.requestId) { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = {
            secretInput = ""
            onCancel()
        },
        containerColor = colors.surface,
        contentColor = colors.ink,
        shape = RoundedCornerShape(topStart = MintShapes.xl, topEnd = MintShapes.xl),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("sensitive_prompt_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colors.amberSurface),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = colors.amber,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column {
                    Text(
                        text = prompt.title.ifBlank { "Sensitive input needed" },
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.ink,
                    )
                    Text(
                        text = "Never saved or stored on device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted,
                    )
                }
            }

            if (prompt.prompt.isNotBlank()) {
                Text(
                    text = prompt.prompt,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary,
                )
            }

            OutlinedTextField(
                value = secretInput,
                onValueChange = { secretInput = it },
                label = { Text(prompt.fieldLabel, color = colors.inkMuted) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Password,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { password() }
                    .testTag("sensitive_prompt_input"),
                shape = RoundedCornerShape(MintShapes.md),
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.ink),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.surfaceElevated,
                    unfocusedContainerColor = colors.surfaceElevated,
                    focusedBorderColor = colors.hairlineStrong,
                    unfocusedBorderColor = Color.Transparent,
                    focusedTextColor = colors.ink,
                    unfocusedTextColor = colors.ink,
                    cursorColor = colors.primary,
                ),
            )

            Button(
                onClick = {
                    val value = secretInput
                    secretInput = ""
                    onSubmit(value)
                },
                enabled = secretInput.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(MintTouch.std)
                    .testTag("sensitive_prompt_send"),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                ),
            ) {
                Text("Send", style = MaterialTheme.typography.labelLarge)
            }

            Button(
                onClick = {
                    secretInput = ""
                    onCancel()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(MintTouch.std),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.surfaceElevated,
                    contentColor = colors.ink,
                ),
            ) {
                Text("Cancel", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

private fun extractActiveMentionQuery(text: String): String? {
    val atIndex = text.lastIndexOf('@')
    if (atIndex < 0) return null
    if (atIndex > 0 && !text[atIndex - 1].isWhitespace()) return null
    val after = text.substring(atIndex + 1)
    if (after.any { it.isWhitespace() }) return null
    return after
}

internal fun resolveGroupMentions(
    draft: String,
    members: List<GroupMemberStatus>,
): List<String> {
    if (draft.isBlank() || members.isEmpty()) return emptyList()
    val matches = mutableListOf<Pair<Int, String>>()
    for (member in members) {
        val candidates = listOf(member.displayName, member.agentId)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
        var bestIdx = Int.MAX_VALUE
        for (token in candidates) {
            val pattern = Regex("(?i)(?:^|\\s)@${Regex.escape(token)}(?=$|[\\s.,!?:;\\)\\]\\\"'])")
            val match = pattern.find(draft)
            if (match != null && match.range.first < bestIdx) {
                bestIdx = match.range.first
            }
        }
        if (bestIdx != Int.MAX_VALUE) {
            matches += bestIdx to member.agentId
        }
    }
    return matches
        .sortedBy { it.first }
        .map { it.second }
        .distinct()
}

private fun readUriBytes(
    context: Context,
    uri: Uri,
    fallbackName: String,
    fallbackMime: String,
): Triple<String, String, ByteArray>? {
    val resolver = context.contentResolver
    val mime = resolver.getType(uri)?.takeIf { it.isNotBlank() } ?: fallbackMime
    var name = fallbackName
    val querySuccess = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    cursor.getString(idx)?.takeIf { it.isNotBlank() }?.let { name = it }
                }
            }
        }
    }.isSuccess
    if (!querySuccess) {
        // Fallback name already initialized
    }
    val bytes = runCatching {
        resolver.openInputStream(uri)?.use { it.readBytes() }
    }.getOrNull() ?: return null
    return Triple(name, mime, bytes)
}
