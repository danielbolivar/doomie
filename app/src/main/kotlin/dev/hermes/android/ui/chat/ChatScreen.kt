package dev.hermes.android.ui.chat

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lightbulb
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
import androidx.compose.ui.graphics.Color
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
import dev.hermes.android.ui.theme.AmberApproval
import dev.hermes.android.ui.theme.AmberBorder
import dev.hermes.android.ui.theme.AmberSurface
import dev.hermes.android.ui.theme.HermesMonoFamily
import dev.hermes.android.ui.theme.HermesMonoStyle
import dev.hermes.android.ui.theme.InkMuted
import dev.hermes.android.ui.theme.InkPrimary
import dev.hermes.android.ui.theme.InkSecondary
import dev.hermes.android.ui.theme.LocalReducedMotion
import dev.hermes.android.ui.theme.MidnightBg
import dev.hermes.android.ui.theme.MidnightHairline
import dev.hermes.android.ui.theme.MidnightHairlineStrong
import dev.hermes.android.ui.theme.MidnightSurface
import dev.hermes.android.ui.theme.MidnightSurfaceElevated
import dev.hermes.android.ui.theme.MintHaptics
import dev.hermes.android.ui.theme.MintOnPrimary
import dev.hermes.android.ui.theme.MintPrimary
import dev.hermes.android.ui.theme.MintShapes
import dev.hermes.android.ui.theme.MintSoft
import dev.hermes.android.ui.theme.MintTouch
import dev.hermes.android.ui.theme.UserBubble
import kotlinx.coroutines.Dispatchers
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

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
    val statusText = when {
        session.pendingApproval != null || session.pendingClarify != null || session.pendingSensitivePrompt != null ->
            "Needs your OK"
        effectiveMood == BuddyMood.THINKING ||
            effectiveMood == BuddyMood.USING_TOOL ||
            !session.activeToolLabel.isNullOrBlank() -> "Thinking…"
        effectiveMood == BuddyMood.SPEAKING -> "Replying…"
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
        containerColor = MidnightBg,
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MidnightBg)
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
                        .defaultMinSize(minHeight = 64.dp)
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = {
                            MintHaptics.tap(view)
                            onBack()
                        },
                        modifier = Modifier.size(MintTouch.icon),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = InkPrimary,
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
                                size = 46.dp,
                                accentColor = agentAccent,
                                avatarDataUrl = activeAgent?.avatarDataUrl,
                                buddyShape = activeAgentShape,
                                animationSeed = activeAgent?.id ?: session.agentProfileId,
                                showDisc = true,
                            )
                            HomeItemKind.GROUP -> {
                                val firstMember = session.groupMembers.getOrNull(0)
                                val secondMember = session.groupMembers.getOrNull(1)
                                val firstAgent = allAgents.firstOrNull { it.id == firstMember?.agentId }
                                val secondAgent = allAgents.firstOrNull { it.id == secondMember?.agentId }
                                GroupDuoBuddy(
                                    primaryAccent = Color(firstAgent?.accentHex ?: firstMember?.accentHex ?: 0xFF46DCA8),
                                    secondaryAccent = Color(secondAgent?.accentHex ?: secondMember?.accentHex ?: 0xFF8EC3FF),
                                    size = 46.dp,
                                    primaryMood = firstMember?.mood ?: effectiveMood,
                                    secondaryMood = secondMember?.mood ?: BuddyMood.IDLE,
                                    primaryShape = firstAgent?.buddyShape ?: firstMember?.buddyShape ?: BuddyShape.CLASSIC,
                                    secondaryShape = secondAgent?.buddyShape ?: secondMember?.buddyShape ?: BuddyShape.CIRCLE,
                                    animationSeed = session.groupId ?: session.targetId,
                                )
                            }
                            HomeItemKind.PROJECT -> ProjectBuddyBadge(
                                accentColor = agentAccent,
                                size = 46.dp,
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
                                color = InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (effectiveMood == BuddyMood.WAITING_APPROVAL) AmberApproval else InkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.semantics {
                                    liveRegion = LiveRegionMode.Polite
                                },
                            )
                        }
                    }

                    if (session.kind == HomeItemKind.AGENT) {
                        IconButton(
                            onClick = {
                                MintHaptics.tap(view)
                                onLoadAgentSessions()
                                showSessionsSheet = true
                            },
                            modifier = Modifier
                                .size(MintTouch.icon)
                                .testTag("session_history_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = "Conversation history",
                                tint = InkPrimary,
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            MintHaptics.tap(view)
                            onNewSession()
                        },
                        modifier = Modifier
                            .size(MintTouch.icon)
                            .testTag("new_session_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = "New conversation",
                            tint = InkPrimary,
                        )
                    }

                    if (session.kind == HomeItemKind.GROUP) {
                        IconButton(
                            onClick = {
                                MintHaptics.tap(view)
                                showGroupManageSheet = true
                            },
                            modifier = Modifier
                                .size(MintTouch.icon)
                                .testTag("group_manage_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Group,
                                contentDescription = "Manage group",
                                tint = InkPrimary,
                            )
                        }
                    }
                }

                HorizontalDivider(color = MidnightHairline, thickness = 1.dp)

                // Group participant roster strip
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
                    HorizontalDivider(color = MidnightHairline, thickness = 1.dp)
                }
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MidnightBg)
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                // Inline @mention picker popup above composer
                if (session.kind == HomeItemKind.GROUP && matchingMentionMembers.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(MintShapes.lg))
                            .background(MidnightSurface)
                            .border(1.dp, MidnightHairlineStrong, RoundedCornerShape(MintShapes.lg))
                            .testTag("mention_picker"),
                    ) {
                        matchingMentionMembers.forEachIndexed { idx, member ->
                            if (idx > 0) {
                                HorizontalDivider(color = MidnightHairline, thickness = 1.dp)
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
                                    color = InkPrimary,
                                )
                                Text(
                                    text = "@${member.agentId}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = InkMuted,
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

                // Tonal Stop control while streaming (ZERO red/coral)
                if (session.isStreaming) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Row(
                            modifier = Modifier
                                .height(44.dp)
                                .clip(CircleShape)
                                .background(MidnightSurfaceElevated)
                                .border(1.dp, MidnightHairline, CircleShape)
                                .clickable {
                                    MintHaptics.reject(view)
                                    onStop()
                                }
                                .padding(horizontal = 18.dp)
                                .testTag("stop_streaming_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = "Stop",
                                tint = InkPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Stop",
                                style = MaterialTheme.typography.labelLarge,
                                color = InkPrimary,
                            )
                        }
                    }
                }

                HorizontalDivider(color = MidnightHairline, thickness = 1.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (isDictating) {
                        val isTranscribing = voiceState.phase == VoicePhase.TRANSCRIBING
                        Box(
                            modifier = Modifier
                                .size(MintTouch.std)
                                .clip(CircleShape)
                                .background(MidnightSurfaceElevated)
                                .clickable {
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
                                tint = InkPrimary,
                            )
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = MintTouch.std)
                                .clip(RoundedCornerShape(MintShapes.xl))
                                .background(MidnightSurface)
                                .border(1.dp, MintPrimary, RoundedCornerShape(MintShapes.xl))
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("dictation_status_bar"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            val mins = dictationSeconds / 60
                            val secs = dictationSeconds % 60
                            val timerLabel = String.format("%d:%02d", mins, secs)
                            if (isTranscribing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MintPrimary,
                                )
                                Text(
                                    text = "Transcribing…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = InkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            } else {
                                AudioWaveformBar(
                                    amplitudes = voiceState.amplitudeBars,
                                    barCount = 24,
                                    height = 26.dp,
                                    isActive = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("dictation_waveform"),
                                )
                                Text(
                                    text = timerLabel,
                                    style = HermesMonoStyle,
                                    color = InkSecondary,
                                    maxLines = 1,
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(MintTouch.std)
                                .clip(CircleShape)
                                .background(MintPrimary)
                                .clickable(enabled = !isTranscribing) {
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
                                tint = MintOnPrimary,
                            )
                        }
                    } else {
                        // Attach (+) button (56.dp)
                        Box(
                            modifier = Modifier
                                .size(MintTouch.std)
                                .clip(CircleShape)
                                .background(MidnightSurfaceElevated)
                                .clickable {
                                    MintHaptics.tap(view)
                                    showAttachSheet = true
                                }
                                .testTag("attach_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Attach a photo or file",
                                tint = InkPrimary,
                            )
                        }

                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            placeholder = {
                                Text(
                                    text = "Message ${session.title}",
                                    color = InkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            maxLines = 4,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = MintTouch.std)
                                .testTag("chat_composer_input"),
                            shape = RoundedCornerShape(MintShapes.xl),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MidnightSurface,
                                unfocusedContainerColor = MidnightSurface,
                                focusedBorderColor = MidnightHairlineStrong,
                                unfocusedBorderColor = MidnightHairline,
                                focusedTextColor = InkPrimary,
                                unfocusedTextColor = InkPrimary,
                            ),
                        )

                        val hasText = draft.isNotBlank()
                        val hasContent = hasText || session.stagedAttachments.isNotEmpty()
                        if (session.isStreaming && hasText) {
                            Button(
                                onClick = {
                                    MintHaptics.tick(view)
                                    onSteer(draft)
                                    draft = ""
                                    trackedMentions.clear()
                                },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MintPrimary,
                                    contentColor = MintOnPrimary,
                                ),
                                modifier = Modifier
                                    .height(MintTouch.std)
                                    .testTag("steer_button"),
                            ) {
                                Text("Steer", style = MaterialTheme.typography.labelLarge)
                            }
                        } else if (hasContent) {
                            Box(
                                modifier = Modifier
                                    .size(MintTouch.std)
                                    .clip(CircleShape)
                                    .background(MintPrimary)
                                    .clickable {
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
                                    tint = MintOnPrimary,
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(MintTouch.std)
                                    .clip(CircleShape)
                                    .background(MidnightSurfaceElevated)
                                    .clickable {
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
                                    tint = InkPrimary,
                                )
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
                                size = 128.dp,
                                accentColor = agentAccent,
                                avatarDataUrl = activeAgent?.avatarDataUrl,
                                buddyShape = activeAgentShape,
                                animationSeed = activeAgent?.id ?: session.agentProfileId,
                                showDisc = true,
                            )
                            HomeItemKind.GROUP -> {
                                val firstMember = session.groupMembers.getOrNull(0)
                                val secondMember = session.groupMembers.getOrNull(1)
                                val firstAgent = allAgents.firstOrNull { it.id == firstMember?.agentId }
                                val secondAgent = allAgents.firstOrNull { it.id == secondMember?.agentId }
                                GroupDuoBuddy(
                                    primaryAccent = Color(firstAgent?.accentHex ?: firstMember?.accentHex ?: 0xFF46DCA8),
                                    secondaryAccent = Color(secondAgent?.accentHex ?: secondMember?.accentHex ?: 0xFF8EC3FF),
                                    size = 112.dp,
                                    primaryShape = firstAgent?.buddyShape ?: firstMember?.buddyShape ?: BuddyShape.CLASSIC,
                                    secondaryShape = secondAgent?.buddyShape ?: secondMember?.buddyShape ?: BuddyShape.CIRCLE,
                                    animationSeed = session.groupId ?: session.targetId,
                                )
                            }
                            HomeItemKind.PROJECT -> ProjectBuddyBadge(
                                accentColor = agentAccent,
                                size = 104.dp,
                                buddyShape = activeAgentShape,
                                animationSeed = session.projectId ?: session.targetId,
                            )
                        }
                        Text(
                            text = session.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = InkPrimary,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "Write a message, or tap the mic to record a voice note.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = InkSecondary,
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
                                size = 28.dp,
                                accentColor = agentAccent,
                                avatarDataUrl = activeAgent?.avatarDataUrl,
                                buddyShape = activeAgentShape,
                                animationSeed = activeAgent?.id ?: session.agentProfileId,
                            )
                            Text(
                                text = session.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = InkSecondary,
                            )
                        }
                        CuteThinkingPill(
                            label = "Thinking",
                            accentColor = agentAccent,
                            isAnimating = true,
                            hasDetails = false,
                            expanded = false,
                            onClick = null,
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
            containerColor = MidnightSurface,
            contentColor = InkPrimary,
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
            containerColor = MidnightSurfaceElevated,
            contentColor = InkPrimary,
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
                    color = InkPrimary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Switch between the main Bot Chat and past threads from Telegram, routines, or Desktop.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkMuted,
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
                            modifier = Modifier.size(24.dp),
                            color = MintPrimary,
                            strokeWidth = 2.5.dp,
                        )
                    }
                } else if (agentSessions.isEmpty()) {
                    Text(
                        text = "No saved sessions yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkMuted,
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
                                color = if (isSelected) MintSoft else MidnightSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        width = 1.dp,
                                        color = if (isSelected) MintPrimary else MidnightHairline,
                                        shape = RoundedCornerShape(MintShapes.md),
                                    )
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
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = InkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (summary.lastActiveLabel.isNotBlank()) {
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = summary.lastActiveLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = InkMuted,
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = sourceBadge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (summary.isCanonical) MintPrimary else InkSecondary,
                                        )
                                        if (summary.messageCount > 0) {
                                            Text(
                                                text = "· ${summary.messageCount} msgs",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = InkMuted,
                                            )
                                        }
                                    }
                                    if (summary.preview.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = summary.preview,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = InkSecondary,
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
            containerColor = MidnightSurface,
            contentColor = InkPrimary,
            shape = RoundedCornerShape(topStart = MintShapes.xl, topEnd = MintShapes.xl),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "Manage group",
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = renameDraft,
                        onValueChange = { renameDraft = it },
                        label = { Text("Group name", color = InkMuted) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(MintShapes.md),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MidnightBg,
                            unfocusedContainerColor = MidnightBg,
                            focusedBorderColor = MintPrimary,
                            unfocusedBorderColor = MidnightHairlineStrong,
                            focusedTextColor = InkPrimary,
                            unfocusedTextColor = InkPrimary,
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
                            containerColor = MintPrimary,
                            contentColor = MintOnPrimary,
                        ),
                    ) {
                        Text("Save", style = MaterialTheme.typography.labelLarge)
                    }
                }

                if (allAgents.isNotEmpty()) {
                    Text(
                        text = "Members",
                        style = MaterialTheme.typography.labelLarge,
                        color = InkSecondary,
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
                                color = if (picked) MintSoft else MidnightSurfaceElevated,
                                modifier = Modifier
                                    .height(MintTouch.chip)
                                    .clip(CircleShape)
                                    .border(
                                        1.dp,
                                        if (picked) MintPrimary else MidnightHairline,
                                        CircleShape,
                                    )
                                    .clickable {
                                        MintHaptics.tap(view)
                                        if (picked) selectedMemberIds.remove(ag.id) else selectedMemberIds.add(ag.id)
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    AgentAvatar(
                                        mood = ag.mood,
                                        size = 24.dp,
                                        accentColor = Color(ag.accentHex),
                                        avatarDataUrl = ag.avatarDataUrl,
                                        buddyShape = ag.buddyShape,
                                        animationSeed = ag.id,
                                    )
                                    Text(
                                        text = ag.displayName,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (picked) MintPrimary else InkPrimary,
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
                            containerColor = MidnightSurfaceElevated,
                            contentColor = InkPrimary,
                        ),
                    ) {
                        Text("Update members", style = MaterialTheme.typography.labelLarge)
                    }
                }

                HorizontalDivider(color = MidnightHairline, thickness = 1.dp)

                Text(
                    text = "Turn controls",
                    style = MaterialTheme.typography.labelLarge,
                    color = InkSecondary,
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
                            .height(48.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MidnightSurfaceElevated,
                            contentColor = InkPrimary,
                        ),
                    ) {
                        Text("Stop", style = MaterialTheme.typography.labelLarge)
                    }
                    Button(
                        onClick = {
                            MintHaptics.tap(view)
                            onContinueGroup(groupId)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MidnightSurfaceElevated,
                            contentColor = InkPrimary,
                        ),
                    ) {
                        Text("Continue", style = MaterialTheme.typography.labelLarge)
                    }
                    Button(
                        onClick = {
                            MintHaptics.tap(view)
                            onRetryGroup(groupId)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MidnightSurfaceElevated,
                            contentColor = InkPrimary,
                        ),
                    ) {
                        Text("Retry", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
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
    val dotColor = when (member.mood) {
        BuddyMood.WAITING_APPROVAL -> AmberApproval
        BuddyMood.THINKING, BuddyMood.USING_TOOL, BuddyMood.SPEAKING, BuddyMood.LISTENING -> MintPrimary
        else -> InkMuted
    }
    Surface(
        shape = CircleShape,
        color = MidnightSurfaceElevated,
        modifier = Modifier
            .height(36.dp)
            .clip(CircleShape)
            .border(1.dp, MidnightHairline, CircleShape)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AgentAvatar(
                mood = member.mood,
                size = 24.dp,
                accentColor = Color(member.accentHex),
                avatarDataUrl = avatarDataUrl,
                buddyShape = buddyShape,
                animationSeed = member.agentId,
            )
            Text(
                text = member.displayName,
                style = MaterialTheme.typography.labelMedium,
                color = InkPrimary,
            )
            Box(
                modifier = Modifier
                    .size(7.dp)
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
    val shape = RoundedCornerShape(MintShapes.md)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(MidnightSurfaceElevated)
            .border(1.dp, MidnightHairline, shape)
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
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp)),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Description,
                contentDescription = null,
                tint = MintPrimary,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            text = attachment.name,
            style = MaterialTheme.typography.labelMedium,
            color = InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 140.dp),
        )
        IconButton(
            onClick = onRemove,
            modifier = Modifier.size(24.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Remove ${attachment.name}",
                tint = InkMuted,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun AttachIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(MintShapes.md))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(CircleShape)
                .background(MidnightSurfaceElevated)
                .border(1.dp, MidnightHairline, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MintPrimary,
                modifier = Modifier.size(26.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = InkSecondary,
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
) {
    if (message.author == MessageAuthor.USER) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 24.dp, bottomEnd = 8.dp))
                    .background(UserBubble)
                    .padding(horizontal = 18.dp, vertical = 13.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (message.isSteer) {
                    Text(
                        text = "Steer",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkSecondary,
                    )
                }
                if (message.attachments.isNotEmpty()) {
                    MessageAttachmentsView(attachments = message.attachments)
                }
                if (message.text.isNotBlank()) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = InkPrimary,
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
                        mood = BuddyMood.IDLE,
                        size = 28.dp,
                        accentColor = speakerColor,
                        avatarDataUrl = speakerAvatarDataUrl,
                        buddyShape = speakerShape,
                        animationSeed = speakerAnimationSeed,
                    )
                    Text(
                        text = speakerName,
                        style = MaterialTheme.typography.labelLarge,
                        color = InkSecondary,
                    )
                }
            }

            if (!message.resolvedApprovalSummary.isNullOrBlank()) {
                val isDenied = message.resolvedApprovalSummary!!.startsWith("Denied", ignoreCase = true) ||
                    message.resolvedApprovalSummary!!.contains("said no", ignoreCase = true)
                Row(
                    modifier = Modifier.defaultMinSize(minHeight = 44.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(if (isDenied) MidnightSurfaceElevated else MintSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isDenied) Icons.Rounded.Close else Icons.Rounded.Check,
                            contentDescription = null,
                            tint = if (isDenied) InkSecondary else MintPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Text(
                        text = message.resolvedApprovalSummary!!,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = InkSecondary,
                    )
                }
            }

            val hasThinking = !message.thinkingText.isNullOrBlank()
            val hasTools = message.toolSteps.isNotEmpty()
            val isActivelyWorking = message.isStreaming || message.toolSteps.any { it.isRunning }
            if (hasThinking || hasTools || (message.isStreaming && message.text.isBlank())) {
                AgentActivityDropdown(
                    messageId = message.id,
                    thinkingText = message.thinkingText,
                    toolSteps = message.toolSteps,
                    isActive = isActivelyWorking,
                    accentColor = speakerColor,
                )
            }

            if (message.attachments.isNotEmpty()) {
                MessageAttachmentsView(attachments = message.attachments)
            }

            if (message.text.isNotBlank()) {
                RichMarkdown(
                    markdown = message.text,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun MessageAttachmentsView(attachments: List<ChatAttachment>) {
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
                        .clip(RoundedCornerShape(MintShapes.md))
                        .border(1.dp, MidnightHairline, RoundedCornerShape(MintShapes.md)),
                )
            } else {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(MintShapes.sm))
                        .background(MidnightSurface)
                        .border(1.dp, MidnightHairline, RoundedCornerShape(MintShapes.sm))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = null,
                        tint = MintPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = att.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun AgentActivityDropdown(
    messageId: String,
    thinkingText: String?,
    toolSteps: List<ToolStep>,
    isActive: Boolean,
    accentColor: Color,
) {
    val hasThinking = !thinkingText.isNullOrBlank()
    val hasDetails = hasThinking || toolSteps.isNotEmpty()
    var expanded by rememberSaveable(messageId) { mutableStateOf(false) }

    val label = when {
        isActive -> "Thinking"
        toolSteps.isNotEmpty() -> {
            val count = toolSteps.size
            if (count == 1) "1 step" else "$count steps"
        }
        hasThinking -> "Thought"
        else -> "Thinking"
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        CuteThinkingPill(
            label = label,
            accentColor = accentColor,
            isAnimating = isActive,
            hasDetails = hasDetails,
            expanded = expanded,
            onClick = if (hasDetails) {
                { expanded = !expanded }
            } else {
                null
            },
        )

        if (hasDetails) {
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(MintShapes.md))
                        .background(MidnightSurface)
                        .border(1.dp, MidnightHairline, RoundedCornerShape(MintShapes.md))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("agent_activity_details"),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!thinkingText.isNullOrBlank()) {
                        CollapsibleStepRow(
                            title = "Thought",
                            subtitle = "Tap to inspect",
                            body = thinkingText,
                        )
                    }
                    toolSteps.forEach { step ->
                        ToolStepCollapsible(step = step)
                    }
                }
            }
        }
    }
}

@Composable
private fun CuteThinkingPill(
    label: String,
    accentColor: Color,
    isAnimating: Boolean,
    hasDetails: Boolean,
    expanded: Boolean,
    onClick: (() -> Unit)?,
) {
    val pillModifier = Modifier
        .clip(CircleShape)
        .background(MidnightSurface)
        .border(1.dp, MidnightHairline, CircleShape)
        .let { base ->
            if (onClick != null) {
                base
                    .clickable(onClick = onClick)
                    .testTag("agent_activity_toggle")
            } else {
                base
            }
        }
        .padding(horizontal = 12.dp, vertical = 7.dp)

    Row(
        modifier = pillModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (isAnimating) {
            BouncingThinkingDots(dotColor = accentColor)
        } else {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.7f)),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = InkSecondary,
        )
        if (hasDetails) {
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Hide details" else "Show details",
                tint = InkMuted,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun BouncingThinkingDots(
    dotColor: Color,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalReducedMotion.current
    val phase = if (reducedMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "thinking-dots")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1050, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "thinking-dots-phase",
        )
        value
    }

    Row(
        modifier = modifier.height(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        repeat(3) { index ->
            val wave = if (reducedMotion) {
                0.5f
            } else {
                ((sin(phase - index * 0.85f) + 1f) * 0.5f)
            }
            val liftDp = (-3.2f * wave).dp
            val alpha = 0.45f + 0.55f * wave
            Box(
                modifier = Modifier
                    .offset(y = liftDp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor.copy(alpha = alpha)),
            )
        }
    }
}

@Composable
private fun CollapsibleStepRow(
    title: String,
    subtitle: String,
    body: String,
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 44.dp)
                .clip(RoundedCornerShape(MintShapes.sm))
                .clickable { expanded = !expanded }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(MidnightSurfaceElevated),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lightbulb,
                    contentDescription = null,
                    tint = InkSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = InkSecondary,
            )
            Text(
                text = "· $subtitle",
                style = MaterialTheme.typography.bodyMedium,
                color = InkMuted,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = InkMuted,
                modifier = Modifier.size(18.dp),
            )
        }
        AnimatedVisibility(visible = expanded) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 42.dp, top = 4.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MidnightSurface)
                    .border(1.dp, MidnightHairline, RoundedCornerShape(18.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
                )
            }
        }
    }
}

@Composable
private fun ToolStepCollapsible(step: ToolStep) {
    var expanded by remember { mutableStateOf(false) }
    val durationText = step.durationSeconds?.let { String.format("%.1f\u00A0s", it) }
        ?: if (step.isRunning) "running" else ""
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 44.dp)
                .clip(RoundedCornerShape(MintShapes.sm))
                .clickable { expanded = !expanded }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(MidnightSurfaceElevated),
                contentAlignment = Alignment.Center,
            ) {
                if (step.isRunning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = MintPrimary,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Build,
                        contentDescription = null,
                        tint = if (step.riskFlagged) AmberApproval else InkSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Text(
                text = step.name,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (durationText.isNotBlank()) {
                Text(
                    text = "· $durationText",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkMuted,
                )
            }
            if (step.riskFlagged) {
                Text(
                    text = "Check the output",
                    style = MaterialTheme.typography.labelMedium,
                    color = AmberApproval,
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = InkMuted,
                modifier = Modifier.size(18.dp),
            )
        }
        AnimatedVisibility(visible = expanded) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 42.dp, top = 4.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MidnightSurface)
                    .border(1.dp, MidnightHairline, RoundedCornerShape(18.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Text(
                    text = step.summary.ifBlank { step.preview.ifBlank { step.name } },
                    style = HermesMonoStyle,
                    color = InkPrimary,
                )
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
    var detailsExpanded by remember(approval.requestId) { mutableStateOf(false) }
    val isHighRisk = approval.risk == RiskLevel.HIGH
    val secondaryChoices = approval.effectiveSecondaryChoices()
    val fontScale = LocalDensity.current.fontScale

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MintShapes.xl))
            .background(AmberSurface)
            .border(1.dp, AmberBorder, RoundedCornerShape(MintShapes.xl))
            .padding(20.dp)
            .testTag("approval_card"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MidnightMintBuddy(
                mood = BuddyMood.WAITING_APPROVAL,
                size = 50.dp,
                accentColor = agentAccent,
                shape = agentShape,
                animationSeed = animationSeed,
                showDisc = true,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$agentName wants to ${approval.toolName}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = InkPrimary,
                )
                if (approval.description.isNotBlank()) {
                    Text(
                        text = approval.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }

        // Collapsible mono command bar
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .clip(RoundedCornerShape(MintShapes.md))
                    .background(Color.Black.copy(alpha = 0.25f))
                    .border(1.dp, MidnightHairline, RoundedCornerShape(MintShapes.md))
                    .clickable { detailsExpanded = !detailsExpanded }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("approval_details_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Terminal,
                    contentDescription = null,
                    tint = InkSecondary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = approval.command,
                    style = HermesMonoStyle,
                    color = InkPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = if (detailsExpanded) Int.MAX_VALUE else 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (detailsExpanded) "Hide" else "Details",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkMuted,
                )
            }

            AnimatedVisibility(visible = detailsExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(MintShapes.md))
                        .background(Color.Black.copy(alpha = 0.25f))
                        .border(1.dp, MidnightHairline, RoundedCornerShape(MintShapes.md))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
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
                    tint = AmberApproval,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "High risk${approval.riskReason?.let { ": $it" } ?: ""}. Can only be approved this once.",
                    style = MaterialTheme.typography.titleSmall,
                    color = AmberApproval,
                )
            }
        }

        // Primary actions: 64.dp Mint ("Yes, this once") + 64.dp tonal Surface2 ("No")
        if (fontScale >= 1.4f) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = { onChoose(ApprovalChoice.ONCE) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(MintTouch.key),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MintPrimary,
                        contentColor = MintOnPrimary,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Yes, this once", style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = { onChoose(ApprovalChoice.DENY) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(MintTouch.key),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MidnightSurfaceElevated,
                        contentColor = InkPrimary,
                    ),
                ) {
                    Text("No", style = MaterialTheme.typography.labelLarge)
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = { onChoose(ApprovalChoice.ONCE) },
                    modifier = Modifier
                        .weight(1.35f)
                        .height(MintTouch.key),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MintPrimary,
                        contentColor = MintOnPrimary,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Yes, this once", style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = { onChoose(ApprovalChoice.DENY) },
                    modifier = Modifier
                        .weight(1f)
                        .height(MintTouch.key),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MidnightSurfaceElevated,
                        contentColor = InkPrimary,
                    ),
                ) {
                    Text("No", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Secondary scope choices ONLY when risk != HIGH
        if (!isHighRisk && secondaryChoices.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                            .height(48.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MidnightSurfaceElevated,
                            contentColor = InkPrimary,
                        ),
                    ) {
                        Text(label, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = InkMuted,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = InkSecondary,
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
            .clip(RoundedCornerShape(MintShapes.xl))
            .background(AmberSurface)
            .border(1.dp, AmberBorder, RoundedCornerShape(MintShapes.xl))
            .padding(20.dp)
            .testTag("clarify_card"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MidnightMintBuddy(
                mood = BuddyMood.WAITING_APPROVAL,
                size = 50.dp,
                accentColor = agentAccent,
                shape = agentShape,
                animationSeed = animationSeed,
                showDisc = true,
            )
            Column {
                Text(
                    text = "$agentName has a question",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = InkPrimary,
                )
                Text(
                    text = "Pick an option or write your own answer.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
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
                    color = InkPrimary,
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
                            .defaultMinSize(minHeight = MintTouch.std),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selected) MintPrimary else MidnightSurfaceElevated,
                            contentColor = if (selected) MintOnPrimary else InkPrimary,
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
                    placeholder = { Text("Write another answer", color = InkMuted) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("clarify_custom_input_${question.id}"),
                    shape = RoundedCornerShape(MintShapes.md),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MidnightBg,
                        unfocusedContainerColor = MidnightBg,
                        focusedBorderColor = MintPrimary,
                        unfocusedBorderColor = MidnightHairlineStrong,
                        focusedTextColor = InkPrimary,
                        unfocusedTextColor = InkPrimary,
                    ),
                )
            }
        }

        Button(
            onClick = { onSubmitAnswers(answersMap.toMap()) },
            enabled = clarify.questions.all { !answersMap[it.id].isNullOrBlank() || !it.lockedAnswer.isNullOrBlank() },
            modifier = Modifier
                .fillMaxWidth()
                .height(MintTouch.key)
                .testTag("clarify_submit_button"),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = MintPrimary,
                contentColor = MintOnPrimary,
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
    var secretInput by remember(prompt.requestId) { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = {
            secretInput = ""
            onCancel()
        },
        containerColor = MidnightSurface,
        contentColor = InkPrimary,
        shape = RoundedCornerShape(topStart = MintShapes.xl, topEnd = MintShapes.xl),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("sensitive_prompt_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(AmberSurface)
                        .border(1.dp, AmberBorder, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = AmberApproval,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column {
                    Text(
                        text = prompt.title.ifBlank { "Sensitive input needed" },
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary,
                    )
                    Text(
                        text = "Never saved or stored on device.",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkMuted,
                    )
                }
            }

            if (prompt.prompt.isNotBlank()) {
                Text(
                    text = prompt.prompt,
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
                )
            }

            OutlinedTextField(
                value = secretInput,
                onValueChange = { secretInput = it },
                label = { Text(prompt.fieldLabel, color = InkMuted) },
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
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MidnightBg,
                    unfocusedContainerColor = MidnightBg,
                    focusedBorderColor = MintPrimary,
                    unfocusedBorderColor = MidnightHairlineStrong,
                    focusedTextColor = InkPrimary,
                    unfocusedTextColor = InkPrimary,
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
                    .height(MintTouch.key)
                    .testTag("sensitive_prompt_send"),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MintPrimary,
                    contentColor = MintOnPrimary,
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
                    .height(MintTouch.key),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MidnightSurfaceElevated,
                    contentColor = InkPrimary,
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
