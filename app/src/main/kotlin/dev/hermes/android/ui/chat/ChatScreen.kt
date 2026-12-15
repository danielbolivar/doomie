package dev.hermes.android.ui.chat

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.contextmenu.provider.LocalTextContextMenuDropdownProvider
import androidx.compose.foundation.text.contextmenu.provider.LocalTextContextMenuToolbarProvider
import androidx.compose.foundation.text.contextmenu.provider.TextContextMenuDataProvider
import androidx.compose.foundation.text.contextmenu.provider.TextContextMenuProvider
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.SubdirectoryArrowRight
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.ViewColumn
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.password
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import coil3.compose.AsyncImage
import dev.hermes.android.R
import dev.hermes.android.audio.VoiceEngineState
import dev.hermes.android.audio.VoiceNotePlaybackState
import dev.hermes.android.audio.VoicePhase
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.AgentProfileDetails
import dev.hermes.android.core.model.AgentSessionSummary
import dev.hermes.android.core.model.ApprovalChoice
import dev.hermes.android.core.model.ApprovalRequest
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.core.model.BusySendBehavior
import dev.hermes.android.core.model.DEFAULT_BUDDY_VISOR_HEX
import dev.hermes.android.core.model.ChatAttachment
import dev.hermes.android.core.model.ChatMessage
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.ClarifyQuestionKind
import dev.hermes.android.core.model.ClarifyRequest
import dev.hermes.android.core.model.GroupMemberStatus
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.InterAgentMessageParser
import dev.hermes.android.core.model.InterAgentRelayMessage
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.core.model.MessageUsage
import dev.hermes.android.core.model.OutboxStatus
import dev.hermes.android.core.model.PinnedEntry
import dev.hermes.android.core.model.PreviewTextFormatter
import dev.hermes.android.core.model.TimestampFormat
import dev.hermes.android.core.model.RiskLevel
import dev.hermes.android.core.model.SensitivePromptRequest
import dev.hermes.android.core.model.SyntheticEventKind
import dev.hermes.android.core.model.SyntheticInternalEvent
import dev.hermes.android.core.model.SyntheticInternalEventClassifier
import dev.hermes.android.core.model.SystemTagParser
import dev.hermes.android.core.model.ToolStep
import dev.hermes.android.core.model.VoiceNoteData
import dev.hermes.android.data.LiveStreamSnapshot
import dev.hermes.android.ui.components.AgentAvatar
import dev.hermes.android.ui.components.AudioWaveformBar
import dev.hermes.android.ui.components.GroupDuoBuddy
import dev.hermes.android.ui.components.LocalMentionAccents
import dev.hermes.android.ui.components.LocalMentionAgentIds
import dev.hermes.android.ui.components.LocalOnMentionAgentClick
import dev.hermes.android.ui.components.LocalSearchHighlightQuery
import dev.hermes.android.ui.components.LocalServerMediaBridge
import dev.hermes.android.ui.components.MentionHighlightTransformation
import dev.hermes.android.ui.components.MidnightMintBuddy
import dev.hermes.android.ui.components.MultiAgentPickerFieldRow
import dev.hermes.android.ui.components.MultiAgentPickerSheet
import dev.hermes.android.ui.components.ProjectBuddyBadge
import dev.hermes.android.ui.components.RichMarkdown
import dev.hermes.android.ui.components.RollingCounterText
import dev.hermes.android.ui.components.ServerMediaFileCard
import dev.hermes.android.ui.components.TintaElasticOverscrollContainer
import dev.hermes.android.ui.components.applySearchHighlight
import dev.hermes.android.ui.components.buildMentionAnnotatedString
import dev.hermes.android.ui.components.rememberCoilImageModel
import dev.hermes.android.ui.components.rememberTintaElasticOverscrollState
import dev.hermes.android.ui.components.tintaMinTouchTarget
import dev.hermes.android.ui.theme.DoomieBlue
import dev.hermes.android.ui.theme.HermesMonoStyle
import dev.hermes.android.ui.theme.LocalReducedMotion
import dev.hermes.android.ui.theme.LocalUse24HourClock
import dev.hermes.android.ui.theme.MintHaptics
import dev.hermes.android.ui.theme.MintShapes
import dev.hermes.android.ui.theme.MintTouch
import dev.hermes.android.ui.theme.Tinta
import dev.hermes.android.ui.theme.sharedBuddyElement
import dev.hermes.android.ui.theme.tactilePress
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private class CoordRef(
    var value: LayoutCoordinates? = null,
)

@Immutable
internal data class ImmutableChatTimeline(
    val items: List<ChatTimelineItem> = emptyList(),
)

@Immutable
internal data class ImmutableAgentList(
    val agents: List<AgentProfile> = emptyList(),
)

@Immutable
internal data class ImmutableGroupMemberList(
    val members: List<GroupMemberStatus> = emptyList(),
)

@Immutable
internal data class ImmutableAttachmentList(
    val attachments: List<ChatAttachment> = emptyList(),
)

@Immutable
internal data class ImmutableKanbanTaskList(
    val tasks: List<StagedKanbanTask> = emptyList(),
)

@Immutable
private data class ImmutableSilentAgentEntries(
    val entries: List<SilentAgentEntry> = emptyList(),
)

@Immutable
internal data class ChatMessagesDerivedState(
    val timeline: ImmutableChatTimeline,
    val dayLabels: List<String?>,
    val dayGroupStarts: IntArray,
    val showDayDividerAt: BooleanArray,
    val isFirstInAgentRunAt: BooleanArray,
    val hasStreamingAgentMessage: Boolean,
    val queuedSteers: List<ChatMessage>,
    val lastMessage: ChatMessage?,
    val messageIndexById: Map<String, Int>,
    val timelineIndexByMessageId: Map<String, Int>,
)

/**
 * Single-pass O(N) precomputation of all conversation-level derived data whenever `messages`
 * changes. Memoized strictly on message-list inputs so composer keystrokes, focus changes,
 * popovers, and 120Hz IME animations perform ZERO scans over 300–1000+ message threads.
 */
internal fun computeChatMessagesDerivedState(
    messages: List<ChatMessage>,
    includeSilentReceipts: Boolean,
    todayDateLabel: String,
    yesterdayDateLabel: String,
    sessionKind: HomeItemKind,
    agentProfileId: String,
): ChatMessagesDerivedState {
    val timelineList = buildChatTimelineItems(
        messages = messages,
        includeSilentReceipts = includeSilentReceipts,
    )
    val timelineSize = timelineList.size
    val dayLabels = ArrayList<String?>(timelineSize)
    val dayGroupStarts = IntArray(timelineSize)
    val showDayDividerAt = BooleanArray(timelineSize)
    val isFirstInAgentRunAt = BooleanArray(timelineSize)
    val timelineIndexByMessageId = HashMap<String, Int>(messages.size * 2)

    var lastLabel: String? = null
    var lastStart = 0
    for (tIdx in 0 until timelineSize) {
        val item = timelineList[tIdx]
        val lbl = extractDayDividerLabel(
            item.primaryTimestampLabel,
            todayDateLabel,
            yesterdayDateLabel,
        )
        dayLabels.add(lbl)
        if (tIdx == 0 || lbl != lastLabel) {
            lastLabel = lbl
            lastStart = tIdx
        }
        dayGroupStarts[tIdx] = lastStart

        when (item) {
            is ChatTimelineItem.SilentReceiptGroup -> {
                val prev = messages.getOrNull(item.firstMessageIndex - 1)
                val prevDay = prev?.let { extractDayDividerLabel(it.timestampLabel, todayDateLabel, yesterdayDateLabel) }
                showDayDividerAt[tIdx] = lbl != null && (prev == null || (prevDay != null && prevDay != lbl))
                item.messages.forEach { silentMsg ->
                    timelineIndexByMessageId[silentMsg.id] = tIdx
                }
            }
            is ChatTimelineItem.MessageItem -> {
                val msg = item.message
                timelineIndexByMessageId[msg.id] = tIdx
                val prev = messages.getOrNull(item.messageIndex - 1)
                val prevDay = prev?.let { extractDayDividerLabel(it.timestampLabel, todayDateLabel, yesterdayDateLabel) }
                val showDivider = lbl != null && (prev == null || (prevDay != null && prevDay != lbl))
                showDayDividerAt[tIdx] = showDivider
                val currentSpeakerKey = msg.senderId.ifBlank { msg.senderName.ifBlank { agentProfileId } }
                val prevSpeakerKey = prev?.let { it.senderId.ifBlank { it.senderName.ifBlank { agentProfileId } } }
                isFirstInAgentRunAt[tIdx] = msg.author == MessageAuthor.AGENT && (
                    prev == null ||
                        prev.author != MessageAuthor.AGENT ||
                        isSilentReply(prev) ||
                        showDivider ||
                        (sessionKind == HomeItemKind.GROUP && currentSpeakerKey != prevSpeakerKey)
                    )
            }
        }
    }

    var hasStreamingAgent = false
    val queuedSteers = ArrayList<ChatMessage>()
    val messageIndexById = HashMap<String, Int>(messages.size * 2)
    for (idx in messages.indices) {
        val msg = messages[idx]
        messageIndexById[msg.id] = idx
        if (!hasStreamingAgent && msg.author == MessageAuthor.AGENT && msg.isStreaming) {
            hasStreamingAgent = true
        }
        if (msg.isSteer && msg.isPendingSend) {
            queuedSteers.add(msg)
        }
    }

    return ChatMessagesDerivedState(
        timeline = ImmutableChatTimeline(timelineList),
        dayLabels = dayLabels,
        dayGroupStarts = dayGroupStarts,
        showDayDividerAt = showDayDividerAt,
        isFirstInAgentRunAt = isFirstInAgentRunAt,
        hasStreamingAgentMessage = hasStreamingAgent,
        queuedSteers = queuedSteers,
        lastMessage = messages.lastOrNull(),
        messageIndexById = messageIndexById,
        timelineIndexByMessageId = timelineIndexByMessageId,
    )
}

@Stable
private class ChatMessageRowActions(
    val onSendEntranceFinished: (messageId: String) -> Unit,
    val onSpeakerHeaderClick: ((msg: ChatMessage, speaker: ResolvedSpeaker) -> Unit)?,
    val onOpenOutboxMenu: (messageId: String) -> Unit,
    val onDismissOutboxMenu: (messageId: String) -> Unit,
    val onRetryOutbox: (messageId: String) -> Unit,
    val onEditOutbox: (messageId: String) -> Unit,
    val onCancelOutbox: (messageId: String) -> Unit,
    val onJumpToQuotedText: (msg: ChatMessage, messageIndex: Int, quotedSnippet: String) -> Unit,
    val onOpenActionMenu: (messageId: String) -> Unit,
    val onDismissActionMenu: (messageId: String) -> Unit,
    val onCopyLink: (url: String) -> Unit,
    val onCopyMessage: (copyableText: String) -> Unit,
    val onSelectMessage: (msg: ChatMessage, copyableText: String) -> Unit,
    val onQuoteMessage: (msg: ChatMessage, copyableText: String) -> Unit,
    val onShareMessage: (copyableText: String) -> Unit,
    val onImageClick: (model: String) -> Unit,
    val onToggleVoiceNotePlay: (messageId: String, audioPath: String) -> Unit,
    val onSeekVoiceNote: (messageId: String, audioPath: String, fraction: Float) -> Unit,
    val onCycleVoiceNoteSpeed: () -> Unit,
    val onOpenKanbanTask: ((projectId: String, taskId: String) -> Unit)?,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(
    session: ChatSession,
    allAgents: List<AgentProfile> = emptyList(),
    onBack: () -> Unit,
    onOpenAgentChat: ((String) -> Unit)? = null,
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
    profileSaveCounter: Int = 0,
    onLoadProfileDetails: (String) -> Unit = {},
    onUpdateAgentProfile: (profileId: String, displayName: String, accentHex: Long, description: String, soul: String?, buddyShape: BuddyShape?, visorHex: Long?) -> Unit = { _, _, _, _, _, _, _ -> },
    onUploadAgentAvatar: (profileId: String, dataUrl: String) -> Unit = { _, _ -> },
    onClearAgentAvatar: (profileId: String) -> Unit = {},
    onRefreshSessionIfStale: () -> Unit = {},
    onRetryOutbox: (messageId: String) -> Unit = {},
    onEditOutbox: (messageId: String) -> String = { "" },
    onCancelOutbox: (messageId: String) -> Unit = {},
    onEditQueuedSteer: (messageId: String) -> String = { "" },
    onCancelQueuedSteer: (messageId: String) -> Unit = {},
    onSendQueuedSteerNow: (messageId: String) -> Unit = {},
    busySendBehavior: BusySendBehavior = BusySendBehavior.STEER,
    onQueueFollowUp: (String, List<String>) -> Unit = { _, _ -> },
    onEditQueuedFollowUp: (followUpId: String) -> String = { "" },
    onRemoveQueuedFollowUp: (followUpId: String) -> Unit = {},
    onSendQueuedFollowUpNow: (followUpId: String) -> Unit = {},
    showUsageMetrics: Boolean = false,
    streamRepliesLive: Boolean = true,
    showSilentAcknowledgements: Boolean = true,
    initialFocusMessageId: String? = null,
    initialHighlightQuery: String = "",
    voiceState: VoiceEngineState = VoiceEngineState(),
    voiceMeterState: StateFlow<VoiceEngineState>? = null,
    liveStreams: StateFlow<Map<String, LiveStreamSnapshot>>? = null,
    onStartDictation: () -> Unit = {},
    onFinishDictation: ((String) -> Unit) -> Unit = {},
    onSendVoiceNote: (() -> Unit)? = null,
    onCancelDictation: () -> Unit = {},
    voicePlaybackState: VoiceNotePlaybackState = VoiceNotePlaybackState(),
    onToggleVoiceNotePlay: (messageId: String, audioPath: String) -> Unit = { _, _ -> },
    onSeekVoiceNote: (messageId: String, audioPath: String, fraction: Float) -> Unit = { _, _, _ -> },
    onCycleVoiceNoteSpeed: () -> Unit = {},
    initialDraft: String = "",
    onDraftChanged: (String) -> Unit = {},
    savedScrollPosition: Pair<Int, Int>? = null,
    onSaveScrollPosition: (index: Int, offset: Int) -> Unit = { _, _ -> },
    isReconnecting: Boolean = false,
    agentSessions: List<AgentSessionSummary> = emptyList(),
    isLoadingAgentSessions: Boolean = false,
    onLoadAgentSessions: () -> Unit = {},
    onSelectAgentSession: (AgentSessionSummary) -> Unit = {},
    showAgentTechnicalTags: Boolean = false,
    stagedKanbanTasks: List<StagedKanbanTask> = emptyList(),
    showKanbanInAttachMenu: Boolean = true,
    onOpenKanbanPicker: (() -> Unit)? = null,
    onRemoveStagedKanbanTask: (String) -> Unit = {},
    onOpenKanbanTask: ((projectId: String, taskId: String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val view = LocalView.current
    val colors = Tinta.colors
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val keyboardController = LocalSoftwareKeyboardController.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current

    val composerController = remember(session.id) { ChatComposerController(initialDraft) }
    val latestOnStageImage by rememberUpdatedState(onStageImage)
    val latestOnStageFile by rememberUpdatedState(onStageFile)
    // Accept direct rich-content clipboard/IME image pastes straight into the active chat composer
    DisposableEffect(view, session.id) {
        val mimeTypes = arrayOf("image/*", "video/*")
        ViewCompat.setOnReceiveContentListener(view, mimeTypes) { _, payload ->
            val split = payload.partition { item -> item.uri != null }
            val uriPayload = split.first
            val remaining = split.second
            if (uriPayload != null) {
                val clip = uriPayload.clip
                val uris = (0 until clip.itemCount).mapNotNull { clip.getItemAt(it)?.uri }
                if (uris.isNotEmpty()) {
                    MintHaptics.tick(view)
                    scope.launch {
                        uris.forEach { uri ->
                            val loaded = withContext(Dispatchers.IO) {
                                readUriBytes(context, uri, "pasted_image.png", "image/png")
                            }
                            if (loaded != null) {
                                if (loaded.second.startsWith("image/", ignoreCase = true)) {
                                    latestOnStageImage(loaded.first, loaded.second, loaded.third, uri.toString())
                                } else {
                                    latestOnStageFile(loaded.first, loaded.second, loaded.third, uri.toString())
                                }
                            }
                        }
                    }
                }
            }
            remaining
        }
        onDispose {
            ViewCompat.setOnReceiveContentListener(view, null, null)
        }
    }

    // Quiet screen-entry background refresh when stale (no manual Pull-to-Refresh)
    LaunchedEffect(session.id) {
        onRefreshSessionIfStale()
    }

    val todayDateLabel = stringResource(R.string.chat_date_today)
    val yesterdayDateLabel = stringResource(R.string.chat_date_yesterday)
    val derivedMessages = remember(
        session.messages,
        showSilentAcknowledgements,
        todayDateLabel,
        yesterdayDateLabel,
        session.kind,
        session.agentProfileId,
    ) {
        computeChatMessagesDerivedState(
            messages = session.messages,
            includeSilentReceipts = showSilentAcknowledgements,
            todayDateLabel = todayDateLabel,
            yesterdayDateLabel = yesterdayDateLabel,
            sessionKind = session.kind,
            agentProfileId = session.agentProfileId,
        )
    }
    val lastMessage = derivedMessages.lastMessage
    val timelineItems = derivedMessages.timeline.items
    val stableAllAgents = remember(allAgents) { ImmutableAgentList(allAgents) }
    val stableGroupMembers = remember(session.groupMembers) { ImmutableGroupMemberList(session.groupMembers) }
    val stableStagedAttachments = remember(session.stagedAttachments) { ImmutableAttachmentList(session.stagedAttachments) }
    val stableStagedKanbanTasks = remember(stagedKanbanTasks) { ImmutableKanbanTaskList(stagedKanbanTasks) }
    val activeGroupMembers = remember(session.kind, session.groupMembers) {
        if (session.kind == HomeItemKind.GROUP) {
            session.groupMembers.filter {
                it.mood == BuddyMood.THINKING || it.mood == BuddyMood.SPEAKING || it.mood == BuddyMood.USING_TOOL
            }
        } else {
            emptyList()
        }
    }
    val showGroupLiveChorus = session.kind == HomeItemKind.GROUP &&
        session.pendingApproval == null &&
        session.pendingClarify == null &&
        (activeGroupMembers.isNotEmpty() || session.isStreaming)
    val showStandaloneThinking = !showGroupLiveChorus &&
        session.isStreaming &&
        session.pendingApproval == null &&
        session.pendingClarify == null &&
        !derivedMessages.hasStreamingAgentMessage
    val totalListItems = timelineItems.size +
        (if (showGroupLiveChorus || showStandaloneThinking) 1 else 0) +
        (if (session.pendingApproval != null) 1 else 0) +
        (if (session.pendingClarify != null) 1 else 0)

    // Restore where the user left off if they scrolled up; otherwise start flush at the very bottom
    val initialScrollIdx = remember(session.id) {
        when {
            savedScrollPosition != null ->
                savedScrollPosition.first.coerceIn(0, (totalListItems - 1).coerceAtLeast(0))
            else -> (totalListItems - 1).coerceAtLeast(0)
        }
    }
    val initialScrollOffset = remember(session.id) {
        when {
            savedScrollPosition != null -> savedScrollPosition.second.coerceAtLeast(0)
            totalListItems > 0 && session.pendingClarify == null -> 100_000
            else -> 0
        }
    }
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = initialScrollIdx,
        initialFirstVisibleItemScrollOffset = initialScrollOffset,
    )

    var showAttachSheet by remember { mutableStateOf(false) }
    var showGroupManageSheet by remember { mutableStateOf(false) }
    var showSteerQueueSheet by rememberSaveable(session.id) { mutableStateOf(false) }
    val queuedFollowUps = session.queuedMessages
    val queuedSteers = derivedMessages.queuedSteers
    val totalQueuedCount = queuedFollowUps.size + queuedSteers.size
    LaunchedEffect(totalQueuedCount == 0) {
        if (totalQueuedCount == 0) {
            showSteerQueueSheet = false
        }
    }
    var showProfileSheet by remember { mutableStateOf(false) }
    var renderedProfileAgent by remember(session.id) { mutableStateOf<AgentProfile?>(null) }
    var showSessionsSheet by remember { mutableStateOf(false) }
    var isDictating by remember { mutableStateOf(false) }
    var isVoiceLocked by remember { mutableStateOf(true) }
    var voiceDragX by remember { mutableFloatStateOf(0f) }
    var voiceDragY by remember { mutableFloatStateOf(0f) }
    var activeActionMessageId by remember(session.id) { mutableStateOf<String?>(null) }
    var activeOutboxMenuMessageId by remember(session.id) { mutableStateOf<String?>(null) }
    var showSearchBar by remember(session.id) { mutableStateOf(false) }
    var searchQuery by remember(session.id) { mutableStateOf("") }
    var searchMatchCursor by remember(session.id) { mutableIntStateOf(0) }
    var showNewSessionConfirm by remember(session.id) { mutableStateOf(false) }
    var selectOverlayMessage by remember(session.id) { mutableStateOf<ChatMessage?>(null) }
    var renderedSelectOverlayMessage by remember(session.id) { mutableStateOf<ChatMessage?>(null) }
    if (selectOverlayMessage != null) {
        renderedSelectOverlayMessage = selectOverlayMessage
    }
    var quotedMessage by remember(session.id) { mutableStateOf<ChatMessage?>(null) }
    var renderedQuotedMessage by remember(session.id) { mutableStateOf<ChatMessage?>(null) }
    if (quotedMessage != null) {
        renderedQuotedMessage = quotedMessage
    }
    var copiedFeedbackTick by remember(session.id) { mutableIntStateOf(0) }
    var showCopiedFeedback by remember(session.id) { mutableStateOf(false) }
    LaunchedEffect(copiedFeedbackTick) {
        if (copiedFeedbackTick > 0) {
            showCopiedFeedback = true
            delay(1300L)
            showCopiedFeedback = false
        }
    }
    var fullscreenImageModel by remember { mutableStateOf<String?>(null) }
    var renderedFullscreenImageModel by remember { mutableStateOf<String?>(null) }
    if (fullscreenImageModel != null) {
        renderedFullscreenImageModel = fullscreenImageModel
    }
    var highlightedMessageId by remember(session.id) { mutableStateOf<String?>(null) }
    var highlightPulseTick by remember(session.id) { mutableIntStateOf(0) }
    LaunchedEffect(highlightedMessageId, highlightPulseTick) {
        if (highlightedMessageId != null) {
            delay(1900L)
            highlightedMessageId = null
        }
    }
    var quoteReturnAnchorMessageId by remember(session.id) { mutableStateOf<String?>(null) }
    var quoteFeedbackMessage by remember(session.id) { mutableStateOf<String?>(null) }
    var quoteFeedbackTick by remember(session.id) { mutableIntStateOf(0) }
    LaunchedEffect(quoteFeedbackTick) {
        if (quoteFeedbackTick > 0) {
            delay(1800L)
            quoteFeedbackMessage = null
        }
    }
    // Maps normalized quote snippet (and reply pair) -> exact original target message ID for instant jump
    val quoteTargetByKey = remember(session.id) { mutableStateMapOf<String, String>() }

    // Global Search → Clean Chat Focus state (no extra search bar chrome, only focused message + soft inline highlight)
    var activeHighlightQuery by remember(session.id, initialHighlightQuery) {
        mutableStateOf(initialHighlightQuery.trim())
    }
    var searchFocusedMessageId by remember(session.id, initialFocusMessageId, initialHighlightQuery) {
        mutableStateOf<String?>(null)
    }
    var initialSearchFocusHandled by remember(session.id, initialFocusMessageId, initialHighlightQuery) {
        mutableStateOf(initialFocusMessageId == null && initialHighlightQuery.isBlank())
    }
    LaunchedEffect(searchFocusedMessageId) {
        if (searchFocusedMessageId != null) {
            delay(4500L)
            searchFocusedMessageId = null
        }
    }
    var showFloatingDatePill by remember(session.id) { mutableStateOf(false) }
    val floatingDateState by remember(derivedMessages) {
        derivedStateOf {
            val labels = derivedMessages.dayLabels
            val groupStarts = derivedMessages.dayGroupStarts
            if (labels.size < 4 || !listState.canScrollBackward) {
                return@derivedStateOf Pair<String?, Boolean>(null, false)
            }
            val firstIdx = listState.firstVisibleItemIndex.coerceIn(0, (labels.size - 1).coerceAtLeast(0))
            val currentLabel = labels[firstIdx] ?: return@derivedStateOf Pair<String?, Boolean>(null, false)
            val groupStart = groupStarts[firstIdx]
            // Avoid scanning layoutInfo.visibleItemsInfo on every scroll pixel:
            // inline divider is visible iff we are still at the group's first item near its top edge.
            val inlineDividerVisible = firstIdx == groupStart && listState.firstVisibleItemScrollOffset <= 40
            Pair(currentLabel, !inlineDividerVisible)
        }
    }
    val floatingDateLabel = floatingDateState.first
    val canShowFloatingDate = floatingDateState.second
    LaunchedEffect(listState.isScrollInProgress, canShowFloatingDate) {
        if (listState.isScrollInProgress && canShowFloatingDate) {
            showFloatingDatePill = true
        } else if (!canShowFloatingDate) {
            showFloatingDatePill = false
        } else if (showFloatingDatePill) {
            delay(320L)
            showFloatingDatePill = false
        }
    }
    var unreadWhileScrolledUp by remember(session.id) { mutableIntStateOf(0) }
    var forceScrollNextUpdate by remember(session.id) { mutableStateOf(false) }
    var sendScrollNonce by remember(session.id) { mutableIntStateOf(0) }
    var smoothScrollNextSend by remember(session.id) { mutableStateOf(false) }
    var sendAnimArmed by remember(session.id) { mutableStateOf(false) }
    val seenUserMessageIds = remember(session.id) {
        session.messages.filter { it.author == MessageAuthor.USER }.mapTo(HashSet()) { it.id }
    }
    val animatingSentUserIds = remember(session.id) { mutableStateListOf<String>() }
    val lastTrackedMessagesRef = remember(session.id) {
        object {
            var ref: List<ChatMessage>? = session.messages
            var size: Int = session.messages.size
        }
    }
    SideEffect {
        val msgs = session.messages
        if (msgs !== lastTrackedMessagesRef.ref) {
            if (sendAnimArmed) {
                val newlySent = msgs.lastOrNull {
                    it.author == MessageAuthor.USER && it.id !in seenUserMessageIds
                }
                if (newlySent != null) {
                    if (newlySent.id !in animatingSentUserIds) {
                        animatingSentUserIds.add(newlySent.id)
                    }
                    sendAnimArmed = false
                }
            }
            val startIdx = if (msgs.size >= lastTrackedMessagesRef.size) {
                (lastTrackedMessagesRef.size - 4).coerceAtLeast(0)
            } else {
                0
            }
            for (idx in startIdx until msgs.size) {
                val msg = msgs[idx]
                if (msg.author == MessageAuthor.USER) {
                    seenUserMessageIds.add(msg.id)
                }
            }
            lastTrackedMessagesRef.ref = msgs
            lastTrackedMessagesRef.size = msgs.size
        }
    }
    val chatReducedMotion = LocalReducedMotion.current
    val hasPendingInitialFocus = !initialSearchFocusHandled
    var stickToBottom by remember(session.id) {
        mutableStateOf(savedScrollPosition == null && !hasPendingInitialFocus)
    }
    var userScrolledUp by remember(session.id) {
        mutableStateOf(savedScrollPosition != null)
    }
    var isProgrammaticAutoScroll by remember(session.id) { mutableStateOf(false) }
    var initialPositioned by remember(session.id) { mutableStateOf(savedScrollPosition != null) }

    val canScrollForward by remember {
        derivedStateOf { listState.canScrollForward }
    }
    val hasAnyListItems by remember {
        derivedStateOf { listState.layoutInfo.totalItemsCount > 0 }
    }
    val isAtBottom = !canScrollForward
    val nearBottomThresholdPx = remember(density) { with(density) { 96.dp.roundToPx() } }

    suspend fun scrollToChatBottom(smooth: Boolean, waitForFrame: Boolean = true) {
        isProgrammaticAutoScroll = true
        try {
            if (waitForFrame) {
                withFrameNanos { }
            }
            if (userScrolledUp || isDictating) return
            val targetIdx = maxOf(
                totalListItems - 1,
                listState.layoutInfo.totalItemsCount - 1,
            ).coerceAtLeast(0)
            val targetOffset = if (session.pendingClarify != null) 0 else 100_000
            if (session.pendingClarify != null) {
                if (smooth) {
                    listState.animateScrollToItem(targetIdx, 0)
                } else {
                    listState.scrollToItem(targetIdx, 0)
                }
            } else if (!smooth) {
                listState.scrollToItem(targetIdx, targetOffset)
            } else {
                val smoothSpec = tween<Float>(
                    durationMillis = 220,
                    easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
                )
                val tailVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull { it.index == targetIdx }
                if (tailVisible != null) {
                    val targetBottom = tailVisible.offset + tailVisible.size + listState.layoutInfo.afterContentPadding
                    val delta = (targetBottom - listState.layoutInfo.viewportEndOffset).toFloat()
                    if (delta > 1f) {
                        listState.animateScrollBy(delta, animationSpec = smoothSpec)
                    }
                } else {
                    listState.animateScrollToItem(targetIdx, 0)
                    val settledTail = listState.layoutInfo.visibleItemsInfo.lastOrNull { it.index == targetIdx }
                    if (settledTail != null) {
                        val targetBottom = settledTail.offset + settledTail.size + listState.layoutInfo.afterContentPadding
                        val remaining = (targetBottom - listState.layoutInfo.viewportEndOffset).toFloat()
                        if (remaining > 1f) {
                            listState.animateScrollBy(
                                remaining,
                                animationSpec = tween(
                                    durationMillis = 180,
                                    easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
                                ),
                            )
                        }
                    }
                }
            }
            // Second-frame settle: ensure newly measured Markdown, media, or GroupLiveChorusIndicator
            // stays flush at the bottom unless the user began scrolling up.
            withFrameNanos { }
            if (listState.canScrollForward && stickToBottom && !userScrolledUp && !isDictating) {
                val settledLastIdx = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                listState.scrollToItem(settledLastIdx, targetOffset)
            }
        } finally {
            isProgrammaticAutoScroll = false
        }
    }

    // Ensure first open without a saved position or search focus lands cleanly at the absolute bottom
    LaunchedEffect(session.id) {
        if (savedScrollPosition == null && !hasPendingInitialFocus && totalListItems > 0) {
            scrollToChatBottom(smooth = false, waitForFrame = false)
        }
        initialPositioned = true
    }

    val isLiveTurnActive = session.isStreaming || showGroupLiveChorus
    var wasTurnActive by remember(session.id) { mutableStateOf(isLiveTurnActive) }
    LaunchedEffect(isLiveTurnActive) {
        if (wasTurnActive && !isLiveTurnActive) {
            if (session.messages.lastOrNull()?.author == MessageAuthor.AGENT) {
                MintHaptics.tick(view)
            }
            val isUserScrolling = listState.isScrollInProgress && !isProgrammaticAutoScroll
            if (stickToBottom && !userScrolledUp && !isDictating && !isUserScrolling && totalListItems > 0) {
                scrollToChatBottom(smooth = true, waitForFrame = true)
            }
        }
        wasTurnActive = isLiveTurnActive
    }

    LaunchedEffect(isAtBottom) {
        if (isAtBottom) {
            unreadWhileScrolledUp = 0
            quoteReturnAnchorMessageId = null
        }
    }

    // Keep chat content (including side-by-side attached image grids) cleanly above the composer + keyboard
    val hasPendingClarify by rememberUpdatedState(session.pendingClarify != null)
    val latestStickToBottom by rememberUpdatedState(stickToBottom)
    val latestIsDictating by rememberUpdatedState(isDictating)
    val latestStreamRepliesLive by rememberUpdatedState(streamRepliesLive)
    LaunchedEffect(session.id, liveStreams) {
        val streamFlow = liveStreams ?: return@LaunchedEffect
        streamFlow
            .map { it[session.id]?.text?.length ?: 0 }
            .distinctUntilChanged()
            .collect { len ->
                if (len > 0 &&
                    latestStreamRepliesLive &&
                    latestStickToBottom &&
                    !listState.isScrollInProgress &&
                    !latestIsDictating
                ) {
                    val itemCount = listState.layoutInfo.totalItemsCount
                    if (itemCount > 0) {
                        val targetOffset = if (hasPendingClarify) 0 else 100_000
                        listState.scrollToItem((itemCount - 1).coerceAtLeast(0), targetOffset)
                    }
                }
            }
    }
    // Track viewport shrinks purely from LazyList layoutInfo (layout-phase IME/composer resize)
    // WITHOUT reading WindowInsets.ime.getBottom(density) in composition!
    LaunchedEffect(session.id) {
        var prevViewportHeight = 0
        snapshotFlow {
            Pair(
                listState.layoutInfo.viewportSize.height,
                listState.layoutInfo.totalItemsCount,
            )
        }.collect { (viewportHeight, itemCount) ->
            if (viewportHeight <= 0) return@collect
            if (prevViewportHeight > 0 && viewportHeight < prevViewportHeight && itemCount > 0) {
                val shrinkPx = prevViewportHeight - viewportHeight
                when (
                    shouldAutoScrollOnViewportShrink(
                        isScrollInProgress = listState.isScrollInProgress,
                        isDictating = latestIsDictating,
                        shrinkPx = shrinkPx,
                        stickToBottom = latestStickToBottom,
                    )
                ) {
                    ViewportShrinkScrollAction.SCROLL_TO_BOTTOM -> {
                        val lastIdx = (itemCount - 1).coerceAtLeast(0)
                        val layoutInfo = listState.layoutInfo
                        val tailVisible = layoutInfo.visibleItemsInfo.lastOrNull { it.index == lastIdx }
                        if (tailVisible != null) {
                            val tailBottom = tailVisible.offset + tailVisible.size + layoutInfo.afterContentPadding
                            val remaining = (tailBottom - layoutInfo.viewportEndOffset).toFloat()
                            if (remaining > 0.5f) {
                                listState.scrollBy(remaining)
                            }
                        } else {
                            listState.scrollToItem(lastIdx, 100_000)
                        }
                    }
                    ViewportShrinkScrollAction.COMPENSATE_BY_DELTA -> {
                        listState.scrollBy(shrinkPx.toFloat())
                    }
                    ViewportShrinkScrollAction.NONE -> Unit
                }
            }
            prevViewportHeight = viewportHeight
        }
    }
    LaunchedEffect(session.stagedAttachments.size) {
        if (session.stagedAttachments.isNotEmpty() &&
            latestStickToBottom &&
            !latestIsDictating &&
            !listState.isScrollInProgress
        ) {
            val itemCount = listState.layoutInfo.totalItemsCount
            if (itemCount > 0) {
                withFrameNanos { }
                if (!listState.isScrollInProgress && !latestIsDictating && latestStickToBottom) {
                    listState.scrollToItem((itemCount - 1).coerceAtLeast(0), 100_000)
                }
            }
        }
    }

    // Persist exact reading position when scrolled up, or clear (-1) when at the bottom
    LaunchedEffect(listState.isScrollInProgress, initialPositioned) {
        if (initialPositioned && !listState.isScrollInProgress && !isProgrammaticAutoScroll && listState.layoutInfo.totalItemsCount > 0) {
            if (!listState.canScrollForward) {
                stickToBottom = true
                userScrolledUp = false
                onSaveScrollPosition(-1, 0)
            } else if (!stickToBottom) {
                onSaveScrollPosition(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
            }
        }
    }
    DisposableEffect(session.id) {
        onDispose {
            val pendingDraft = composerController.latestText
            if (pendingDraft.isNotBlank()) {
                onDraftChanged(pendingDraft)
            }
            if (initialPositioned && listState.layoutInfo.totalItemsCount > 0) {
                if (!listState.canScrollForward || stickToBottom) {
                    onSaveScrollPosition(-1, 0)
                } else {
                    onSaveScrollPosition(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
                }
            }
        }
    }

    // Swipe-down to smoothly dismiss keyboard and yield auto-scroll when user scrolls up
    val dismissKeyboardConnection = remember(session.id, keyboardController) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) {
                    if (available.y > 22f) {
                        keyboardController?.hide()
                    }
                    if (available.y > 4f) {
                        stickToBottom = false
                        userScrolledUp = true
                    }
                }
                return Offset.Zero
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            isDictating = true
            isVoiceLocked = true
            MintHaptics.voiceStart(view)
            onStartDictation()
        }
    }

    fun finishOrSendVoice() {
        if (onSendVoiceNote != null) {
            MintHaptics.voiceSend(view)
            isDictating = false
            isVoiceLocked = true
            userScrolledUp = false
            stickToBottom = true
            forceScrollNextUpdate = true
            sendScrollNonce += 1
            smoothScrollNextSend = true
            sendAnimArmed = true
            onSendVoiceNote()
        } else {
            MintHaptics.confirm(view)
            onFinishDictation { transcript ->
                val cleanTranscript = transcript.trim()
                if (cleanTranscript.isNotEmpty()) {
                    val nextDraft = composerController.appendTranscript(cleanTranscript)
                    onDraftChanged(nextDraft)
                }
                isDictating = false
                isVoiceLocked = true
            }
        }
    }

    LaunchedEffect(isDictating, voiceState.phase) {
        if (isDictating && voiceState.phase == VoicePhase.ERROR) {
            isDictating = false
            isVoiceLocked = true
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (isDictating) {
                onCancelDictation()
            }
        }
    }

    BackHandler(
        enabled = fullscreenImageModel != null ||
            selectOverlayMessage != null ||
            showGroupManageSheet ||
            showProfileSheet ||
            showNewSessionConfirm ||
            isDictating ||
            showSearchBar ||
            activeOutboxMenuMessageId != null ||
            activeActionMessageId != null,
    ) {
        when {
            fullscreenImageModel != null -> fullscreenImageModel = null
            selectOverlayMessage != null -> selectOverlayMessage = null
            showGroupManageSheet -> showGroupManageSheet = false
            showProfileSheet -> showProfileSheet = false
            showNewSessionConfirm -> showNewSessionConfirm = false
            isDictating -> {
                MintHaptics.reject(view)
                isDictating = false
                isVoiceLocked = true
                voiceDragX = 0f
                voiceDragY = 0f
                onCancelDictation()
            }
            showSearchBar -> {
                showSearchBar = false
                searchQuery = ""
            }
            activeOutboxMenuMessageId != null -> activeOutboxMenuMessageId = null
            else -> activeActionMessageId = null
        }
    }

    BackHandler(enabled = showAttachSheet) {
        showAttachSheet = false
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = remember { SafePickMultipleVisualMedia(maxItems = 8) },
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            scope.launch {
                uris.forEach { uri ->
                    val loaded = withContext(Dispatchers.IO) {
                        runCatching { readUriBytes(context, uri, "image.jpg", "image/jpeg") }.getOrNull()
                    }
                    if (loaded != null) {
                        latestOnStageImage(loaded.first, loaded.second, loaded.third, uri.toString())
                    }
                }
            }
        }
    }

    var pendingCameraFilePath by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }
    val cameraCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success: Boolean ->
        val file = pendingCameraFilePath?.let(::File)
        val uri = pendingCameraUriString?.let(Uri::parse)
        pendingCameraFilePath = null
        pendingCameraUriString = null
        if (success && file != null) {
            scope.launch {
                val bytes = withContext(Dispatchers.IO) {
                    runCatching { file.takeIf { it.isFile }?.readBytes() }.getOrNull()
                        ?: uri?.let { readUriBytes(context, it, file.name, "image/jpeg")?.third }
                }
                if (bytes != null && bytes.isNotEmpty()) {
                    latestOnStageImage(file.name, "image/jpeg", bytes, uri?.toString())
                }
            }
        } else {
            runCatching { file?.delete() }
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
                    if (loaded.second.startsWith("image/", ignoreCase = true)) {
                        latestOnStageImage(loaded.first, loaded.second, loaded.third, uri.toString())
                    } else {
                        latestOnStageFile(loaded.first, loaded.second, loaded.third, uri.toString())
                    }
                }
            }
        }
    }

    var previousTotalItems by remember(session.id) { mutableIntStateOf(totalListItems) }
    var previousTailKey by remember(session.id) { mutableStateOf(timelineItems.lastOrNull()?.itemKey) }
    var previousLastMsgId by remember(session.id) { mutableStateOf(lastMessage?.id) }
    var previousLastMsgLen by remember(session.id) { mutableIntStateOf(lastMessage?.text?.length ?: 0) }
    val tailItemKey = timelineItems.lastOrNull()?.itemKey
    val lastMsgId = lastMessage?.id
    val lastMsgLen = lastMessage?.text?.length ?: 0
    val lastMsgThinkingLen = lastMessage?.thinkingText?.length ?: 0
    val lastMsgToolsCount = lastMessage?.toolSteps?.size ?: 0
    val lastMsgAttachmentsCount = lastMessage?.attachments?.size ?: 0
    val groupChorusSignature = remember(showGroupLiveChorus, activeGroupMembers, session.activeToolLabel) {
        buildGroupAutoScrollSignature(
            showGroupLiveChorus = showGroupLiveChorus,
            activeGroupMembers = activeGroupMembers,
            activeToolLabel = session.activeToolLabel,
        )
    }
    LaunchedEffect(
        totalListItems,
        tailItemKey,
        lastMsgId,
        lastMsgLen,
        lastMsgThinkingLen,
        lastMsgToolsCount,
        lastMsgAttachmentsCount,
        session.isStreaming,
        groupChorusSignature,
        session.pendingApproval?.requestId,
        session.pendingClarify?.requestId,
        sendScrollNonce,
    ) {
        val delta = totalListItems - previousTotalItems
        val wasEmpty = previousTotalItems == 0
        val tailChanged = tailItemKey != previousTailKey || lastMsgId != previousLastMsgId
        val isLiveStreamingGrowth = !tailChanged &&
            lastMsgId != null &&
            lastMsgId == previousLastMsgId &&
            (lastMsgLen > previousLastMsgLen || lastMessage?.isStreaming == true)
        previousTotalItems = totalListItems
        previousTailKey = tailItemKey
        previousLastMsgId = lastMsgId
        previousLastMsgLen = lastMsgLen

        val isUserScrolling = listState.isScrollInProgress && !isProgrammaticAutoScroll
        val decision = computeChatAutoScrollDecision(
            totalListItems = totalListItems,
            deltaItems = delta,
            wasEmpty = wasEmpty,
            hasSavedScrollPosition = savedScrollPosition != null,
            forceScroll = forceScrollNextUpdate,
            stickToBottom = stickToBottom,
            userScrolledUp = userScrolledUp,
            isNearBottom = isLazyListNearBottom(listState, nearBottomThresholdPx),
            isUserScrollInProgress = isUserScrolling,
            isDictating = isDictating,
            isGroupChat = session.kind == HomeItemKind.GROUP,
            tailChanged = tailChanged,
            isLiveStreamingGrowth = isLiveStreamingGrowth,
        )
        when (decision.mode) {
            ChatAutoScrollMode.INSTANT -> {
                val useSmoothSendScroll = smoothScrollNextSend && !chatReducedMotion
                forceScrollNextUpdate = false
                smoothScrollNextSend = false
                userScrolledUp = false
                stickToBottom = true
                scrollToChatBottom(
                    smooth = useSmoothSendScroll,
                    waitForFrame = useSmoothSendScroll || delta != 0 || tailChanged || wasEmpty || session.kind == HomeItemKind.GROUP,
                )
            }
            ChatAutoScrollMode.SMOOTH -> {
                forceScrollNextUpdate = false
                smoothScrollNextSend = false
                userScrolledUp = false
                stickToBottom = true
                scrollToChatBottom(smooth = !chatReducedMotion, waitForFrame = true)
            }
            ChatAutoScrollMode.NONE -> {
                if (decision.incrementUnreadBy > 0) {
                    unreadWhileScrolledUp += decision.incrementUnreadBy
                }
            }
        }
    }

    val activeAgent = allAgents.firstOrNull { it.id == session.agentProfileId }
    if (showProfileSheet && activeAgent != null) {
        renderedProfileAgent = activeAgent
    }
    val agentAccent = Color(activeAgent?.accentHex ?: 0xFF60A5FA)
    val activeAgentVisor = Color(activeAgent?.visorHex ?: dev.hermes.android.core.model.DEFAULT_BUDDY_VISOR_HEX)
    val activeAgentShape = activeAgent?.buddyShape ?: BuddyShape.defaultFor(session.agentProfileId)
    val effectiveMood = when {
        isDictating -> BuddyMood.LISTENING
        session.pendingApproval != null || session.pendingClarify != null || session.pendingSensitivePrompt != null ->
            BuddyMood.WAITING_APPROVAL
        else -> session.activeMood
    }
    val isHeaderWorking = isReconnecting ||
        isDictating ||
        effectiveMood == BuddyMood.THINKING ||
        effectiveMood == BuddyMood.USING_TOOL ||
        effectiveMood == BuddyMood.SPEAKING ||
        session.isStreaming ||
        !session.activeToolLabel.isNullOrBlank()

    val listeningStatus = stringResource(R.string.chat_status_listening)
    val reconnectingStatus = stringResource(R.string.chat_status_reconnecting)
    val needsOkStatus = stringResource(R.string.chat_status_needs_ok)
    val writingStatus = stringResource(R.string.chat_status_writing)
    val thinkingStatus = stringResource(R.string.chat_status_thinking)
    val usingToolLabel = session.activeToolLabel?.takeIf { it.isNotBlank() }?.let {
        stringResource(R.string.chat_status_using_tool, it)
    }
    val statusText: String? = when {
        isDictating -> listeningStatus
        isReconnecting -> reconnectingStatus
        session.pendingApproval != null || session.pendingClarify != null || session.pendingSensitivePrompt != null ->
            needsOkStatus
        usingToolLabel != null -> usingToolLabel
        effectiveMood == BuddyMood.SPEAKING -> writingStatus
        effectiveMood == BuddyMood.THINKING || effectiveMood == BuddyMood.USING_TOOL || session.isStreaming ->
            thinkingStatus
        session.kind == HomeItemKind.GROUP && session.groupMembers.isNotEmpty() ->
            session.groupMembers.joinToString(", ") { it.displayName }
        session.kind == HomeItemKind.GROUP ->
            session.subtitle.takeIf { it.isNotBlank() }
        showAgentTechnicalTags ->
            session.subtitle.takeIf { it.isNotBlank() }
        else -> null
    }
    var renderedStatusText by remember(session.id) { mutableStateOf(statusText.orEmpty()) }
    if (!statusText.isNullOrBlank()) {
        renderedStatusText = statusText
    }

    // Smooth scroll + gentle haptic when a new interactive selection (Clarify) or Approval arrives
    LaunchedEffect(session.pendingClarify?.requestId) {
        val reqId = session.pendingClarify?.requestId ?: return@LaunchedEffect
        if (reqId.isNotBlank() && initialPositioned) {
            MintHaptics.tick(view)
            withFrameNanos { }
            val lastIdx = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
            if ((stickToBottom || !listState.canScrollForward) && !listState.isScrollInProgress && !isDictating) {
                listState.animateScrollToItem(lastIdx)
            }
        }
    }

    // Build @mention accent + target agent ID maps strictly from existing agents
    // (@all / @everyone only exist inside group chats).
    val mentionAgentIds = remember(allAgents, session.groupMembers) {
        buildMap<String, String> {
            if (allAgents.isNotEmpty()) {
                allAgents.forEach { ag ->
                    put(ag.id.lowercase(), ag.id)
                    if (ag.displayName.isNotBlank()) put(ag.displayName.lowercase(), ag.id)
                }
            } else {
                session.groupMembers.forEach { m ->
                    put(m.agentId.lowercase(), m.agentId)
                    if (m.displayName.isNotBlank()) put(m.displayName.lowercase(), m.agentId)
                }
            }
        }
    }
    val mentionAccents = remember(session.kind, session.groupMembers, allAgents, colors.accent) {
        buildMap<String, Color> {
            if (allAgents.isNotEmpty()) {
                allAgents.forEach { ag ->
                    val c = Color(ag.accentHex)
                    put(ag.id.lowercase(), c)
                    if (ag.displayName.isNotBlank()) put(ag.displayName.lowercase(), c)
                }
            } else {
                session.groupMembers.forEach { m ->
                    val c = Color(m.accentHex)
                    put(m.agentId.lowercase(), c)
                    if (m.displayName.isNotBlank()) put(m.displayName.lowercase(), c)
                }
            }
            if (session.kind == HomeItemKind.GROUP) {
                put("all", colors.accent)
                put("everyone", colors.accent)
            }
            // Always highlight @user mentions so Daniel immediately spots when any bot addresses him
            put("user", colors.accent)
        }
    }
    val mentionVisualTransformation = remember(mentionAccents, colors.accent, colors.isDark) {
        MentionHighlightTransformation(
            mentionAccents = mentionAccents,
            defaultAccent = colors.accent,
            isDark = colors.isDark,
        )
    }

    val mentionCandidateMembers = remember(session.kind, session.groupMembers, allAgents, session.agentProfileId) {
        if (session.kind == HomeItemKind.GROUP && session.groupMembers.isNotEmpty()) {
            val groupIds = session.groupMembers.mapTo(HashSet()) { it.agentId.lowercase() }
            val extraAgents = allAgents
                .filter { it.id.lowercase() !in groupIds }
                .map { ag ->
                    GroupMemberStatus(
                        agentId = ag.id,
                        displayName = ag.displayName,
                        accentHex = ag.accentHex,
                        mood = ag.mood,
                        buddyShape = ag.buddyShape,
                    )
                }
            session.groupMembers + extraAgents
        } else {
            val currentId = session.agentProfileId.lowercase()
            allAgents
                .sortedBy { it.id.lowercase() == currentId }
                .map { ag ->
                    GroupMemberStatus(
                        agentId = ag.id,
                        displayName = ag.displayName,
                        accentHex = ag.accentHex,
                        mood = ag.mood,
                        buddyShape = ag.buddyShape,
                    )
                }
        }
    }

    fun insertMentionHandle(handle: String, trackAgentId: String? = null) {
        val nextText = composerController.insertMentionHandle(handle, trackAgentId)
        onDraftChanged(nextText)
    }

    fun insertMention(member: GroupMemberStatus) {
        // Hermes routes group mentions by canonical @handle (no spaces); use displayName when it matches handle
        val canonicalTag = if (member.displayName.equals(member.agentId, ignoreCase = true)) {
            member.displayName
        } else {
            member.agentId
        }
        insertMentionHandle(canonicalTag, trackAgentId = member.agentId)
    }

    // Single-motion smooth centered scroll helper used by Quote Jump, Composer Quote tap, and Global Search Focus
    suspend fun smoothCenterScrollToMessage(
        targetMessageId: String,
        pulseAfterArrival: Boolean = true,
    ): Boolean {
        val exactLazyIndex = resolveLazyColumnIndexForMessage(
            listState = listState,
            timelineItems = timelineItems,
            targetMessageId = targetMessageId,
            hasEmptyHeaderItem = session.messages.isEmpty() &&
                session.pendingApproval == null &&
                session.pendingClarify == null,
            timelineIndexByMessageId = derivedMessages.timelineIndexByMessageId,
        )
        if (exactLazyIndex < 0) return false
        stickToBottom = false
        userScrolledUp = true
        activeActionMessageId = null

        val viewportHeight = listState.layoutInfo.viewportSize.height
        val centerOffset = if (viewportHeight > 0) -(viewportHeight * 0.28f).roundToInt() else 0

        listState.animateScrollToItem(exactLazyIndex, centerOffset)
        if (pulseAfterArrival) {
            highlightedMessageId = targetMessageId
            highlightPulseTick++
        }
        return true
    }

    // Apply Global Search entry focus once messages are present — no extra search bar, only smooth focus + subtle highlight
    LaunchedEffect(session.id, initialFocusMessageId, initialHighlightQuery, session.messages.size) {
        if (initialSearchFocusHandled || session.messages.isEmpty()) return@LaunchedEffect
        val targetMsg = resolveInitialSearchFocusMessage(
            messages = session.messages,
            focusMessageId = initialFocusMessageId,
            highlightQuery = initialHighlightQuery,
        )
        initialSearchFocusHandled = true
        if (targetMsg != null) {
            withFrameNanos { }
            val scrolled = smoothCenterScrollToMessage(
                targetMessageId = targetMsg.id,
                pulseAfterArrival = false,
            )
            if (scrolled) {
                searchFocusedMessageId = targetMsg.id
            }
        } else {
            // Matched conversation title rather than message text: clear highlight and land normally at bottom
            activeHighlightQuery = ""
            stickToBottom = true
            userScrolledUp = false
            if (totalListItems > 0) {
                scrollToChatBottom(smooth = false, waitForFrame = false)
            }
        }
    }

    val matchedSearchMessageIds = remember(session.messages, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            emptyList()
        } else {
            session.messages
                .filter { msg ->
                    !isSilentReply(msg) && (
                        msg.text.contains(q, ignoreCase = true) ||
                            msg.voiceNote?.transcript?.contains(q, ignoreCase = true) == true ||
                            msg.senderName.contains(q, ignoreCase = true)
                        )
                }
                .map { it.id }
                .reversed() // newest match first
        }
    }
    LaunchedEffect(matchedSearchMessageIds) {
        searchMatchCursor = 0
        val firstMatchId = matchedSearchMessageIds.firstOrNull()
        if (showSearchBar && firstMatchId != null) {
            val idx = resolveLazyColumnIndexForMessage(
                listState = listState,
                timelineItems = timelineItems,
                targetMessageId = firstMatchId,
                hasEmptyHeaderItem = session.messages.isEmpty() &&
                    session.pendingApproval == null &&
                    session.pendingClarify == null,
                timelineIndexByMessageId = derivedMessages.timelineIndexByMessageId,
            )
            if (idx >= 0) {
                stickToBottom = false
                userScrolledUp = true
                highlightedMessageId = firstMatchId
                highlightPulseTick++
                listState.animateScrollToItem(idx)
            }
        }
    }

    fun jumpToSearchMatch(targetIdx: Int) {
        if (matchedSearchMessageIds.isEmpty()) return
        val wrapped = ((targetIdx % matchedSearchMessageIds.size) + matchedSearchMessageIds.size) % matchedSearchMessageIds.size
        searchMatchCursor = wrapped
        val targetId = matchedSearchMessageIds[wrapped]
        val lazyIdx = resolveLazyColumnIndexForMessage(
            listState = listState,
            timelineItems = timelineItems,
            targetMessageId = targetId,
            hasEmptyHeaderItem = session.messages.isEmpty() &&
                session.pendingApproval == null &&
                session.pendingClarify == null,
            timelineIndexByMessageId = derivedMessages.timelineIndexByMessageId,
        )
        if (lazyIdx >= 0) {
            MintHaptics.tick(view)
            stickToBottom = false
            userScrolledUp = true
            highlightedMessageId = targetId
            highlightPulseTick++
            scope.launch { listState.animateScrollToItem(lazyIdx) }
        }
    }

    fun submitAsSteer(currentDraft: String) {
        val hasAttachmentsOrKanban = session.stagedAttachments.isNotEmpty() || stagedKanbanTasks.isNotEmpty()
        if (currentDraft.isBlank() && !hasAttachmentsOrKanban) return
        MintHaptics.tick(view)
        userScrolledUp = false
        stickToBottom = true
        forceScrollNextUpdate = true
        sendScrollNonce += 1
        smoothScrollNextSend = true
        sendAnimArmed = true
        if (session.kind == HomeItemKind.GROUP) {
            val resolvedMentions = resolveGroupMentions(currentDraft, session.groupMembers)
            onSendMessage(currentDraft, resolvedMentions)
        } else {
            onSteer(currentDraft)
        }
        composerController.clearAfterSubmit(currentDraft)
        onDraftChanged("")
    }

    fun submitAsQueue(currentDraft: String) {
        val hasAttachmentsOrKanban = session.stagedAttachments.isNotEmpty() || stagedKanbanTasks.isNotEmpty()
        if (currentDraft.isBlank() && !hasAttachmentsOrKanban) return
        MintHaptics.tap(view)
        val resolvedMentions = resolveGroupMentions(currentDraft, session.groupMembers)
        onQueueFollowUp(currentDraft, resolvedMentions)
        composerController.clearAfterSubmit(currentDraft)
        onDraftChanged("")
    }

    fun submitComposerAction(currentDraft: String) {
        val hasAnyPayload = currentDraft.isNotBlank() ||
            session.stagedAttachments.isNotEmpty() ||
            stagedKanbanTasks.isNotEmpty()
        if (session.isStreaming && hasAnyPayload) {
            if (busySendBehavior == BusySendBehavior.QUEUE) {
                submitAsQueue(currentDraft)
            } else {
                submitAsSteer(currentDraft)
            }
        } else if (hasAnyPayload) {
            MintHaptics.tap(view)
            val resolvedMentions = resolveGroupMentions(currentDraft, session.groupMembers)
            val sourceQuoteMsg = quotedMessage
            val cleanQuoteText = sourceQuoteMsg?.let { qm ->
                val rawBody = qm.text.ifBlank { qm.voiceNote?.transcript.orEmpty() }
                val strippedReply = parseLeadingQuote(rawBody)?.second?.ifBlank { rawBody } ?: rawBody
                PreviewTextFormatter.stripMarkdown(strippedReply)
                    .replace(WHITESPACE_REGEX, " ")
                    .trim()
                    .take(160)
                    .trim()
            }.orEmpty()
            val quotePrefix = cleanQuoteText.takeIf { it.isNotEmpty() }?.let { "> $it\n\n" }.orEmpty()
            val trimmedReply = currentDraft.trim()
            if (sourceQuoteMsg != null && cleanQuoteText.isNotEmpty()) {
                val normQuote = normalizeForQuoteMatch(cleanQuoteText)
                val normReply = normalizeForQuoteMatch(trimmedReply)
                if (normQuote.isNotEmpty()) {
                    quoteTargetByKey[normQuote] = sourceQuoteMsg.id
                    if (normReply.isNotEmpty()) {
                        quoteTargetByKey["$normQuote|$normReply"] = sourceQuoteMsg.id
                    }
                }
            }
            val payload = if (quotePrefix.isNotEmpty() && trimmedReply.isNotEmpty()) {
                "$quotePrefix$trimmedReply"
            } else {
                currentDraft
            }
            composerController.clearAfterSubmit(currentDraft)
            onDraftChanged("")
            quotedMessage = null
            activeActionMessageId = null
            activeHighlightQuery = ""
            searchFocusedMessageId = null
            userScrolledUp = false
            stickToBottom = true
            forceScrollNextUpdate = true
            sendScrollNonce += 1
            smoothScrollNextSend = true
            sendAnimArmed = true
            onSendMessage(payload, resolvedMentions)
        }
    }

    val latestSessionForActions by rememberUpdatedState(session)
    val latestDerivedMessagesForActions by rememberUpdatedState(derivedMessages)
    val latestOnRetryOutbox by rememberUpdatedState(onRetryOutbox)
    val latestOnEditOutbox by rememberUpdatedState(onEditOutbox)
    val latestOnCancelOutbox by rememberUpdatedState(onCancelOutbox)
    val latestOnDraftChanged by rememberUpdatedState(onDraftChanged)
    val latestOnToggleVoiceNotePlay by rememberUpdatedState(onToggleVoiceNotePlay)
    val latestOnSeekVoiceNote by rememberUpdatedState(onSeekVoiceNote)
    val latestOnCycleVoiceNoteSpeed by rememberUpdatedState(onCycleVoiceNoteSpeed)
    val latestOnOpenKanbanTask by rememberUpdatedState(onOpenKanbanTask)
    val rowActions = remember(session.id, session.kind, view, context, resources, clipboardManager) {
        ChatMessageRowActions(
            onSendEntranceFinished = { msgId -> animatingSentUserIds.remove(msgId) },
            onSpeakerHeaderClick = if (session.kind == HomeItemKind.GROUP) {
                { msg, speaker ->
                    val matchedMember = latestSessionForActions.groupMembers.firstOrNull {
                        it.agentId.equals(msg.senderId, ignoreCase = true) ||
                            it.displayName.equals(speaker.name, ignoreCase = true)
                    }
                    if (matchedMember != null) {
                        MintHaptics.tap(view)
                        insertMention(matchedMember)
                    } else if (speaker.seed.isNotBlank()) {
                        MintHaptics.tap(view)
                        insertMentionHandle(speaker.seed)
                    }
                }
            } else {
                null
            },
            onOpenOutboxMenu = { msgId ->
                MintHaptics.tap(view)
                activeOutboxMenuMessageId = msgId
            },
            onDismissOutboxMenu = { msgId ->
                if (activeOutboxMenuMessageId == msgId) {
                    activeOutboxMenuMessageId = null
                }
            },
            onRetryOutbox = { msgId ->
                activeOutboxMenuMessageId = null
                latestOnRetryOutbox(msgId)
            },
            onEditOutbox = { msgId ->
                activeOutboxMenuMessageId = null
                val recovered = latestOnEditOutbox(msgId)
                if (recovered.isNotBlank()) {
                    composerController.setTextAtEnd(recovered, markReported = true)
                    latestOnDraftChanged(recovered)
                }
            },
            onCancelOutbox = { msgId ->
                activeOutboxMenuMessageId = null
                latestOnCancelOutbox(msgId)
            },
            onJumpToQuotedText = { msg, msgIndex, quotedSnippet ->
                val curSession = latestSessionForActions
                val curDerived = latestDerivedMessagesForActions
                val normQuote = normalizeForQuoteMatch(quotedSnippet)
                val normReply = normalizeForQuoteMatch(
                    parseLeadingQuote(msg.text)?.second.orEmpty(),
                )
                val directTargetId = quoteTargetByKey["$normQuote|$normReply"]
                    ?: quoteTargetByKey[normQuote]
                val directTargetMsg = directTargetId?.let { id ->
                    curDerived.messageIndexById[id]?.let { curSession.messages.getOrNull(it) }
                }
                val targetMsg = directTargetMsg ?: run {
                    val targetIdx = findQuotedMessageIndex(
                        messages = curSession.messages,
                        sourceIndex = msgIndex,
                        sourceMessageId = msg.id,
                        quotedSnippet = quotedSnippet,
                    )
                    if (targetIdx >= 0) curSession.messages[targetIdx] else null
                }
                if (targetMsg != null) {
                    MintHaptics.tick(view)
                    quoteReturnAnchorMessageId = msg.id
                    scope.launch {
                        val jumped = smoothCenterScrollToMessage(
                            targetMessageId = targetMsg.id,
                            pulseAfterArrival = true,
                        )
                        if (!jumped) {
                            quoteReturnAnchorMessageId = null
                            quoteFeedbackMessage = resources.getString(R.string.chat_quoted_not_loaded)
                            quoteFeedbackTick++
                        }
                    }
                } else {
                    MintHaptics.tap(view)
                    quoteFeedbackMessage = resources.getString(R.string.chat_quoted_not_loaded)
                    quoteFeedbackTick++
                }
            },
            onOpenActionMenu = { msgId ->
                MintHaptics.longPress(view)
                activeActionMessageId = msgId
            },
            onDismissActionMenu = { msgId ->
                if (activeActionMessageId == msgId) {
                    activeActionMessageId = null
                }
            },
            onCopyLink = { url ->
                MintHaptics.confirm(view)
                clipboardManager.setText(AnnotatedString(url))
                activeActionMessageId = null
                copiedFeedbackTick++
            },
            onCopyMessage = { copyableText ->
                MintHaptics.confirm(view)
                clipboardManager.setText(AnnotatedString(copyableText))
                activeActionMessageId = null
                copiedFeedbackTick++
            },
            onSelectMessage = { msg, copyableText ->
                MintHaptics.tap(view)
                activeActionMessageId = null
                selectOverlayMessage = msg.copy(text = copyableText)
            },
            onQuoteMessage = { msg, copyableText ->
                MintHaptics.tap(view)
                val quoteText = parseLeadingQuote(copyableText)?.second?.ifBlank { copyableText } ?: copyableText
                quotedMessage = msg.copy(text = quoteText)
                activeActionMessageId = null
            },
            onShareMessage = { copyableText ->
                MintHaptics.tap(view)
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, copyableText)
                }
                runCatching {
                    context.startActivity(Intent.createChooser(sendIntent, null))
                }
                activeActionMessageId = null
            },
            onImageClick = { model ->
                MintHaptics.tap(view)
                fullscreenImageModel = model
            },
            onToggleVoiceNotePlay = { id, path -> latestOnToggleVoiceNotePlay(id, path) },
            onSeekVoiceNote = { id, path, frac -> latestOnSeekVoiceNote(id, path, frac) },
            onCycleVoiceNoteSpeed = { latestOnCycleVoiceNoteSpeed() },
            onOpenKanbanTask = { pid, tid -> latestOnOpenKanbanTask?.invoke(pid, tid) },
        )
    }

    val stableMentionCandidates = remember(mentionCandidateMembers) {
        ImmutableGroupMemberList(mentionCandidateMembers)
    }
    val stableActiveGroupMembers = remember(activeGroupMembers) {
        ImmutableGroupMemberList(activeGroupMembers)
    }

    CompositionLocalProvider(
        LocalMentionAccents provides mentionAccents,
        LocalMentionAgentIds provides mentionAgentIds,
        LocalOnMentionAgentClick provides onOpenAgentChat,
        LocalSearchHighlightQuery provides activeHighlightQuery,
    ) {
    Box(modifier = Modifier.fillMaxSize()) {
    // Plain Column instead of Material3 Scaffold so 120Hz IME animations and composer line-wraps
    // resize the middle weight(1f) viewport purely in the layout phase with ZERO LazyColumn recomposition!
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
            // Option 3 header: subtle elevated surface over bg (zero border/hairline, clean in Dark & Light Tinta)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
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
                            contentDescription = stringResource(R.string.cd_back),
                            tint = colors.ink,
                            modifier = Modifier.size(21.dp),
                        )
                    }

                    val reducedMotion = LocalReducedMotion.current
                    val isUsingTool = effectiveMood == BuddyMood.USING_TOOL || !session.activeToolLabel.isNullOrBlank()
                    val headerPulseAlpha = if (isUsingTool && !reducedMotion) {
                        val headerPulseTransition = rememberInfiniteTransition(label = "header-tool-pulse")
                        val animatedAlpha by headerPulseTransition.animateFloat(
                            initialValue = 0.18f,
                            targetValue = 0.62f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(950, easing = LinearEasing),
                                repeatMode = RepeatMode.Reverse,
                            ),
                            label = "header-tool-pulse-alpha",
                        )
                        animatedAlpha
                    } else {
                        0.42f
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(MintShapes.md))
                            .then(
                                when {
                                    session.kind == HomeItemKind.AGENT && activeAgent != null -> Modifier
                                        .clickable {
                                            MintHaptics.tap(view)
                                            showProfileSheet = true
                                        }
                                        .testTag("chat_profile_header")
                                    session.kind == HomeItemKind.GROUP -> Modifier
                                        .clickable {
                                            MintHaptics.tap(view)
                                            showGroupManageSheet = true
                                        }
                                        .testTag("group_manage_button")
                                    else -> Modifier
                                },
                            )
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val heroBuddyKey = "buddy-${PinnedEntry.keyFor(session.kind, session.targetId)}"
                        Box(
                            modifier = Modifier
                                .sharedBuddyElement(heroBuddyKey)
                                .then(
                                    if (isUsingTool) {
                                        Modifier
                                            .clip(CircleShape)
                                            .border(
                                                width = 1.5.dp,
                                                color = colors.accent.copy(alpha = headerPulseAlpha),
                                                shape = CircleShape,
                                            )
                                            .padding(2.dp)
                                    } else {
                                        Modifier
                                    },
                                ),
                        ) {
                            when (session.kind) {
                                HomeItemKind.AGENT -> ChatHeaderMicAvatar(
                                    mood = effectiveMood,
                                    accentColor = agentAccent,
                                    visorColor = activeAgentVisor,
                                    avatarDataUrl = activeAgent?.avatarDataUrl,
                                    buddyShape = activeAgentShape,
                                    animationSeed = activeAgent?.id ?: session.agentProfileId,
                                    isDictating = isDictating,
                                    fallbackVoiceState = voiceState,
                                    voiceMeterState = voiceMeterState,
                                )
                                HomeItemKind.GROUP -> {
                                    val duo = remember(session.title, session.groupMembers, allAgents, effectiveMood, session.groupId, session.targetId) {
                                        dev.hermes.android.core.model.resolveGroupDuo(
                                            groupTitle = session.title,
                                            memberIds = session.groupMembers.map { it.agentId },
                                            memberStatuses = session.groupMembers,
                                            allAgents = allAgents,
                                            fallbackMood = effectiveMood,
                                            seedId = session.groupId ?: session.targetId,
                                        )
                                    }
                                    GroupDuoBuddy(
                                        primaryAccent = Color(duo.primaryAccentHex),
                                        secondaryAccent = Color(duo.secondaryAccentHex),
                                        size = 38.dp,
                                        primaryMood = duo.primaryMood,
                                        secondaryMood = duo.secondaryMood,
                                        primaryShape = duo.primaryShape,
                                        secondaryShape = duo.secondaryShape,
                                        primaryVisorColor = Color(duo.primaryVisorHex),
                                        secondaryVisorColor = Color(duo.secondaryVisorHex),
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
                            AnimatedVisibility(
                                visible = !statusText.isNullOrBlank(),
                                enter = expandVertically(tween(160)) + fadeIn(tween(150)),
                                exit = shrinkVertically(tween(140)) + fadeOut(tween(120)),
                            ) {
                                val displayedStatus = statusText ?: renderedStatusText
                                if (displayedStatus.isNotBlank()) {
                                    AnimatedHeaderStatusText(
                                        text = displayedStatus,
                                        isAnimating = isHeaderWorking && effectiveMood != BuddyMood.WAITING_APPROVAL,
                                        isAmber = effectiveMood == BuddyMood.WAITING_APPROVAL,
                                    )
                                }
                            }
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
                                .tintaMinTouchTarget(MintTouch.icon)
                                .tactilePress(historyInteraction, 0.90f)
                                .testTag("session_history_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = stringResource(R.string.chat_conversation_history),
                                tint = colors.ink,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }

                    val newChatInteraction = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = {
                            MintHaptics.tap(view)
                            if (session.isStreaming || composerController.latestText.isNotBlank() || session.stagedAttachments.isNotEmpty() || stagedKanbanTasks.isNotEmpty()) {
                                showNewSessionConfirm = true
                            } else {
                                onNewSession()
                            }
                        },
                        interactionSource = newChatInteraction,
                        modifier = Modifier
                            .tintaMinTouchTarget(MintTouch.icon)
                            .tactilePress(newChatInteraction, 0.90f)
                            .testTag("new_session_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = stringResource(R.string.chat_new_conversation),
                            tint = colors.ink,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }

                AnimatedVisibility(
                    visible = showSearchBar,
                    enter = expandVertically(tween(160)) + fadeIn(tween(140)),
                    exit = shrinkVertically(tween(140)) + fadeOut(tween(120)),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.surface)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("chat_search_bar"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = colors.inkMuted,
                                modifier = Modifier.size(18.dp),
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 36.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.chat_search_messages_hint),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.inkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.ink),
                                    cursorBrush = SolidColor(colors.primary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("chat_search_input"),
                                )
                            }
                            if (searchQuery.isNotBlank()) {
                                val countLabel = if (matchedSearchMessageIds.isEmpty()) {
                                    stringResource(R.string.chat_search_no_results)
                                } else {
                                    stringResource(
                                        R.string.chat_search_match_count,
                                        searchMatchCursor + 1,
                                        matchedSearchMessageIds.size,
                                    )
                                }
                                Text(
                                    text = countLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.inkMuted,
                                    maxLines = 1,
                                )
                                IconButton(
                                    onClick = { jumpToSearchMatch(searchMatchCursor + 1) },
                                    enabled = matchedSearchMessageIds.isNotEmpty(),
                                    modifier = Modifier
                                        .tintaMinTouchTarget(MintTouch.icon)
                                        .testTag("chat_search_prev"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowUp,
                                        contentDescription = null,
                                        tint = if (matchedSearchMessageIds.isNotEmpty()) colors.ink else colors.inkDim,
                                    )
                                }
                                IconButton(
                                    onClick = { jumpToSearchMatch(searchMatchCursor - 1) },
                                    enabled = matchedSearchMessageIds.isNotEmpty(),
                                    modifier = Modifier
                                        .tintaMinTouchTarget(MintTouch.icon)
                                        .testTag("chat_search_next"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = if (matchedSearchMessageIds.isNotEmpty()) colors.ink else colors.inkDim,
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    MintHaptics.tap(view)
                                    showSearchBar = false
                                    searchQuery = ""
                                },
                                modifier = Modifier
                                    .tintaMinTouchTarget(MintTouch.icon)
                                    .testTag("chat_search_close"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_clear_search),
                                    tint = colors.inkMuted,
                                )
                            }
                        }
                    }
                }

                // Only show GroupTurnStatusBar when paused or stalled/retryable (never redundant Thinking/Stop)
                if (session.kind == HomeItemKind.GROUP) {
                    val isGroupPaused = !session.pausedDiscussionEventId.isNullOrBlank()
                    val hasGroupRetries = session.pendingGroupRetries.isNotEmpty()
                    if (isGroupPaused || hasGroupRetries) {
                        val groupId = session.groupId ?: session.targetId
                        val firstRetry = session.pendingGroupRetries.firstOrNull()
                        val retryMemberLabel = firstRetry?.let { retry ->
                            session.groupMembers.firstOrNull { it.agentId == retry.memberId }?.displayName
                                ?: allAgents.firstOrNull { it.id == retry.memberId }?.displayName
                                ?: retry.memberId
                        }
                        GroupTurnStatusBar(
                            isWorking = false,
                            isPaused = isGroupPaused,
                            hasRetries = hasGroupRetries,
                            errorText = session.groupLastError,
                            retryMemberName = retryMemberLabel,
                            onStop = {
                                MintHaptics.reject(view)
                                onStopGroup(groupId)
                            },
                            onContinue = {
                                MintHaptics.tap(view)
                                onContinueGroup(groupId)
                            },
                            onRetry = {
                                MintHaptics.tap(view)
                                onRetryGroup(groupId)
                            },
                        )
                    }
                }
            }

        val chatElasticState = rememberTintaElasticOverscrollState(
            allowTop = true,
            allowBottom = true,
            maxTopDisp = 46.dp,
            maxBottomDisp = 46.dp,
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.systemBars
                        .union(WindowInsets.displayCutout)
                        .only(WindowInsetsSides.Horizontal),
                ),
        ) {
            TintaElasticOverscrollContainer(
                state = chatElasticState,
                modifier = Modifier.fillMaxSize(),
            ) {
                ChatMessageListPane(
                    listState = listState,
                    dismissKeyboardConnection = dismissKeyboardConnection,
                    session = session,
                    derivedMessages = derivedMessages,
                    allAgents = stableAllAgents,
                    activeAgent = activeAgent,
                    agentAccent = agentAccent,
                    activeAgentVisor = activeAgentVisor,
                    activeAgentShape = activeAgentShape,
                    activeGroupMembers = stableActiveGroupMembers,
                    showGroupLiveChorus = showGroupLiveChorus,
                    showStandaloneThinking = showStandaloneThinking,
                    showSilentAcknowledgements = showSilentAcknowledgements,
                    liveStreams = liveStreams,
                    voicePlaybackState = voicePlaybackState,
                    activeActionMessageId = activeActionMessageId,
                    activeOutboxMenuMessageId = activeOutboxMenuMessageId,
                    highlightedMessageId = highlightedMessageId,
                    searchFocusedMessageId = searchFocusedMessageId,
                    animatingSentUserIds = animatingSentUserIds,
                    sendAnimArmed = sendAnimArmed,
                    seenUserMessageIds = seenUserMessageIds,
                    showUsageMetrics = showUsageMetrics,
                    streamRepliesLive = streamRepliesLive,
                    rowActions = rowActions,
                    onRespondApproval = onRespondApproval,
                    onLockClarifyAnswer = onLockClarifyAnswer,
                    onRespondClarify = onRespondClarify,
                )
            }

            // Discreet sticky floating date pill while actively scrolling long conversations
            androidx.compose.animation.AnimatedVisibility(
                visible = showFloatingDatePill && canShowFloatingDate && !floatingDateLabel.isNullOrBlank() && !showCopiedFeedback,
                enter = fadeIn(tween(180, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))) +
                    slideInVertically(tween(200, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))) { -it / 2 },
                exit = fadeOut(tween(220)) + slideOutVertically(tween(200)) { -it / 2 },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp),
            ) {
                val pillHaloColor = colors.bg
                Surface(
                    shape = CircleShape,
                    color = colors.surfaceElevated.copy(alpha = 0.96f),
                    shadowElevation = 4.dp,
                    modifier = Modifier.drawBehind {
                        drawRoundRect(
                            color = pillHaloColor.copy(alpha = 0.72f),
                            topLeft = Offset(-4.dp.toPx(), -3.dp.toPx()),
                            size = Size(size.width + 8.dp.toPx(), size.height + 6.dp.toPx()),
                            cornerRadius = CornerRadius((size.height + 6.dp.toPx()) / 2f),
                        )
                    },
                ) {
                    Text(
                        text = floatingDateLabel.orEmpty(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = colors.inkSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
            }

            // Subtle top-center "Copied" confirmation pill
            androidx.compose.animation.AnimatedVisibility(
                visible = showCopiedFeedback,
                enter = fadeIn(tween(150)) + slideInVertically(tween(180)) { -it / 2 },
                exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 2 },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = colors.surfaceElevated,
                    shadowElevation = 6.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = stringResource(R.string.action_copied),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = colors.ink,
                        )
                    }
                }
            }

            // Subtle floating quote-jump feedback toast when original message is outside loaded history
            androidx.compose.animation.AnimatedVisibility(
                visible = quoteFeedbackMessage != null,
                enter = fadeIn(tween(140)) + slideInVertically(tween(160)) { it / 3 },
                exit = fadeOut(tween(180)) + slideOutVertically(tween(160)) { it / 3 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 18.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = colors.surfaceElevated,
                    shadowElevation = 6.dp,
                ) {
                    Text(
                        text = quoteFeedbackMessage.orEmpty(),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = colors.inkSecondary,
                        modifier = Modifier
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                            .testTag("chat_quote_feedback_pill"),
                    )
                }
            }

            val clarifyVisible by remember(session.pendingClarify?.requestId) {
                derivedStateOf {
                    val reqId = session.pendingClarify?.requestId ?: return@derivedStateOf false
                    listState.layoutInfo.visibleItemsInfo.any { it.key == "clarify-$reqId" }
                }
            }

            // Floating Return-to-Quote pill after jumping upward to read a quoted message
            val activeReturnAnchorId = quoteReturnAnchorMessageId
            androidx.compose.animation.AnimatedVisibility(
                visible = activeReturnAnchorId != null && !isAtBottom && !clarifyVisible,
                enter = fadeIn(tween(150)) + slideInVertically(tween(180)) { it / 2 },
                exit = fadeOut(tween(130)) + slideOutVertically(tween(140)) { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 66.dp, bottom = 14.dp),
            ) {
                val returnInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .defaultMinSize(minHeight = MintTouch.chip)
                        .tactilePress(returnInteraction, 0.94f)
                        .clip(CircleShape)
                        .background(colors.surfaceElevated)
                        .clickable(interactionSource = returnInteraction, indication = null) {
                            val targetBackId = activeReturnAnchorId ?: return@clickable
                            MintHaptics.tap(view)
                            quoteReturnAnchorMessageId = null
                            scope.launch {
                                smoothCenterScrollToMessage(targetBackId, pulseAfterArrival = true)
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("chat_return_to_quote_pill"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = stringResource(R.string.chat_return_to_quote),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = colors.ink,
                    )
                    Icon(
                        imageVector = Icons.Rounded.ArrowDownward,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }

            // Floating Jump-to-Bottom arrow button whenever user isn't at the absolute bottom (REM-04: sits cleanly in bottom scrim with soft radial halo)
            androidx.compose.animation.AnimatedVisibility(
                visible = !isAtBottom && !clarifyVisible && hasAnyListItems,
                enter = fadeIn(tween(190, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))) +
                    scaleIn(tween(210, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)), initialScale = 0.88f),
                exit = fadeOut(tween(150)) + scaleOut(tween(150), targetScale = 0.88f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 12.dp),
            ) {
                val jumpInteraction = remember { MutableInteractionSource() }
                val fabHaloColor = colors.bg
                Surface(
                    shape = CircleShape,
                    color = colors.surfaceElevated,
                    shadowElevation = 6.dp,
                    tonalElevation = 0.dp,
                    modifier = Modifier
                        .drawBehind {
                            val haloPad = 7.dp.toPx()
                            drawRoundRect(
                                brush = Brush.radialGradient(
                                    0.0f to fabHaloColor.copy(alpha = 0.92f),
                                    0.72f to fabHaloColor.copy(alpha = 0.68f),
                                    1.0f to Color.Transparent,
                                    center = center,
                                    radius = (maxOf(size.width, size.height) / 2f) + haloPad,
                                ),
                                topLeft = Offset(-haloPad, -haloPad),
                                size = Size(size.width + haloPad * 2f, size.height + haloPad * 2f),
                                cornerRadius = CornerRadius((size.height + haloPad * 2f) / 2f),
                            )
                        }
                        .tactilePress(jumpInteraction, 0.92f),
                ) {
                Row(
                    modifier = Modifier
                        .defaultMinSize(minWidth = MintTouch.chip, minHeight = MintTouch.chip)
                        .clip(CircleShape)
                        .clickable(interactionSource = jumpInteraction, indication = null) {
                            MintHaptics.tap(view)
                            unreadWhileScrolledUp = 0
                            userScrolledUp = false
                            stickToBottom = true
                            scope.launch {
                                val lastIdx = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                                val smoothSpec = tween<Float>(
                                    durationMillis = 300,
                                    easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
                                )
                                val tailVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull { it.index == lastIdx }
                                if (tailVisible != null) {
                                    val targetBottom = tailVisible.offset + tailVisible.size + listState.layoutInfo.afterContentPadding
                                    val delta = (targetBottom - listState.layoutInfo.viewportEndOffset).toFloat()
                                    if (delta > 1f) {
                                        listState.animateScrollBy(delta, animationSpec = smoothSpec)
                                    }
                                } else {
                                    val currentLastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                                    if (lastIdx - currentLastVisible > 14) {
                                        listState.scrollToItem((lastIdx - 5).coerceAtLeast(0))
                                    }
                                    listState.animateScrollToItem(lastIdx)
                                    val settledTail = listState.layoutInfo.visibleItemsInfo.lastOrNull { it.index == lastIdx }
                                    if (settledTail != null) {
                                        val targetBottom = settledTail.offset + settledTail.size + listState.layoutInfo.afterContentPadding
                                        val remaining = (targetBottom - listState.layoutInfo.viewportEndOffset).toFloat()
                                        if (remaining > 1f) {
                                            listState.animateScrollBy(
                                                remaining,
                                                animationSpec = tween(
                                                    durationMillis = 220,
                                                    easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
                                                ),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        .padding(horizontal = if (unreadWhileScrolledUp > 0) 12.dp else 11.dp)
                        .testTag("chat_jump_bottom_pill"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                ) {
                    if (unreadWhileScrolledUp > 0) {
                        RollingCounterText(
                            text = unreadWhileScrolledUp.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.ink,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ArrowDownward,
                        contentDescription = stringResource(R.string.chat_jump_to_latest),
                        tint = colors.ink,
                        modifier = Modifier.size(18.dp),
                    )
                }
                }
            }
        }

        // Bottom composer container: layout-phase-only IME & navigation bar padding so opening/closing
        // the keyboard or wrapping text lines NEVER recomposes ChatScreen or LazyColumn!
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.bg)
                .windowInsetsPadding(
                    WindowInsets.navigationBars
                        .union(WindowInsets.ime)
                        .only(WindowInsetsSides.Bottom),
                ),
        ) {
            // Minimal flat Queue button right above composer when queued follow-ups or unread steers exist
            AnimatedVisibility(
                visible = totalQueuedCount > 0,
                enter = expandVertically(tween(180)) + fadeIn(tween(150)),
                exit = shrinkVertically(tween(150)) + fadeOut(tween(120)),
            ) {
                val queueInteraction = remember { MutableInteractionSource() }
                val queueLabel = when {
                    queuedFollowUps.isNotEmpty() && queuedSteers.isEmpty() -> {
                        if (queuedFollowUps.size == 1) {
                            stringResource(R.string.chat_queue_one)
                        } else {
                            stringResource(R.string.chat_queue_many, queuedFollowUps.size)
                        }
                    }
                    queuedSteers.isNotEmpty() && queuedFollowUps.isEmpty() -> {
                        if (queuedSteers.size == 1) {
                            stringResource(R.string.chat_steer_queue_one)
                        } else {
                            stringResource(R.string.chat_steer_queue_many, queuedSteers.size)
                        }
                    }
                    else -> stringResource(R.string.chat_queue_many, totalQueuedCount)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 36.dp)
                            .tactilePress(queueInteraction, 0.96f)
                            .clip(CircleShape)
                            .background(colors.surface)
                            .clickable(interactionSource = queueInteraction, indication = null) {
                                MintHaptics.tap(view)
                                showSteerQueueSheet = true
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("steer_queue_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (queuedFollowUps.isNotEmpty()) {
                                Icons.Rounded.Schedule
                            } else {
                                Icons.Rounded.SubdirectoryArrowRight
                            },
                            contentDescription = null,
                            tint = colors.inkMuted,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = queueLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.ink,
                            maxLines = 1,
                        )
                    }
                }
            }

            // Quoted message reply bar above composer
            AnimatedVisibility(
                visible = quotedMessage != null,
                enter = expandVertically(tween(220)) + fadeIn(tween(200)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(150)),
            ) {
                val quoted = renderedQuotedMessage
                if (quoted != null) {
                    val quotedPreview = remember(quoted.text, quoted.voiceNote?.transcript) {
                        val raw = quoted.text.ifBlank { quoted.voiceNote?.transcript.orEmpty() }
                        val body = parseLeadingQuote(raw)?.second?.ifBlank { raw } ?: raw
                        PreviewTextFormatter.stripMarkdown(body)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(MintShapes.md))
                            .background(colors.surface)
                            .clickable(onClickLabel = stringResource(R.string.chat_jump_to_quoted)) {
                                MintHaptics.tick(view)
                                scope.launch {
                                    smoothCenterScrollToMessage(quoted.id, pulseAfterArrival = true)
                                }
                            }
                            .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
                            .testTag("quote_reply_bar"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(2.5.dp)
                                .height(26.dp)
                                .clip(CircleShape)
                                .background(colors.accent),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (quoted.author == MessageAuthor.USER) {
                                    stringResource(R.string.chat_replying_to_self)
                                } else {
                                    stringResource(R.string.chat_replying_to, quoted.senderName.ifBlank { session.title })
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = quotedPreview.ifBlank { stringResource(R.string.chat_voice_note) },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = {
                                MintHaptics.tap(view)
                                quotedMessage = null
                            },
                            modifier = Modifier.tintaMinTouchTarget(MintTouch.icon),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.chat_clear_quote),
                                tint = colors.inkMuted,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            val cancelDragPx = remember(density) { with(density) { 92.dp.toPx() } }
            val lockDragPx = remember(density) { with(density) { 58.dp.toPx() } }
            val isHoldingVoice = isDictating && !isVoiceLocked
            val cancelProgress = (-voiceDragX / cancelDragPx).coerceIn(0f, 1f)
            val lockProgress = (-voiceDragY / lockDragPx).coerceIn(0f, 1f)

            // Floating Lock pill right above the mic while holding (slides & fills as thumb moves up)
            AnimatedVisibility(
                visible = isHoldingVoice,
                enter = fadeIn(tween(120)) + slideInVertically(tween(150)) { it / 2 },
                exit = fadeOut(tween(100)) + slideOutVertically(tween(120)) { it / 2 },
            ) {
                val lockTint = if (lockProgress > 0.55f) colors.accent else colors.ink
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .offset { IntOffset(0, (voiceDragY * 0.35f).roundToInt()) }
                            .clip(CircleShape)
                            .background(colors.surfaceElevated)
                            .border(
                                0.75.dp,
                                if (lockProgress > 0.55f) colors.accent else colors.hairlineStrong,
                                CircleShape,
                            )
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .testTag("voice_lock_indicator"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = stringResource(R.string.chat_dictate_slide_lock),
                            tint = lockTint,
                            modifier = Modifier.size(16.dp),
                        )
                        Icon(
                            imageVector = Icons.Rounded.ArrowUpward,
                            contentDescription = null,
                            tint = lockTint.copy(alpha = 0.7f),
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }

            // Isolated Composer Capsule: owns keystroke draftField state so typing NEVER
            // recomposes ChatScreen, TopAppBar, LazyColumn, or historical message bubbles.
            ChatComposerSection(
                sessionId = session.id,
                sessionTitle = session.title,
                sessionKind = session.kind,
                isStreaming = session.isStreaming,
                stagedAttachments = stableStagedAttachments,
                groupMembers = stableGroupMembers,
                controller = composerController,
                initialDraft = initialDraft,
                allAgents = stableAllAgents,
                mentionCandidateMembers = stableMentionCandidates,
                mentionVisualTransformation = mentionVisualTransformation,
                stagedKanbanTasks = stableStagedKanbanTasks,
                showKanbanInAttachMenu = showKanbanInAttachMenu,
                busySendBehavior = busySendBehavior,
                isDictating = isDictating,
                isVoiceLocked = isVoiceLocked,
                voiceState = voiceState,
                voiceMeterState = voiceMeterState,
                voiceDragXProvider = { voiceDragX },
                cancelProgressProvider = { cancelProgress },
                showAttachSheet = showAttachSheet,
                onShowAttachSheetChange = { showAttachSheet = it },
                onDraftChanged = onDraftChanged,
                onRemoveStagedAttachment = onRemoveStagedAttachment,
                onRemoveStagedKanbanTask = onRemoveStagedKanbanTask,
                onOpenKanbanPicker = onOpenKanbanPicker,
                onLaunchCamera = {
                    runCatching {
                        val dir = File(context.cacheDir, "shared_media").apply { mkdirs() }
                        val photoFile = File(dir, "camera_${System.currentTimeMillis()}.jpg")
                        val photoUri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            photoFile,
                        )
                        pendingCameraFilePath = photoFile.absolutePath
                        pendingCameraUriString = photoUri.toString()
                        cameraCaptureLauncher.launch(photoUri)
                    }
                },
                onLaunchPhotos = {
                    imagePickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                },
                onLaunchFiles = {
                    filePickerLauncher.launch(arrayOf("*/*"))
                },
                onSubmitComposerAction = ::submitComposerAction,
                onSubmitAsSteer = ::submitAsSteer,
                onSubmitAsQueue = ::submitAsQueue,
                onStop = onStop,
                onSendVoiceNoteAvailable = onSendVoiceNote != null,
                onFinishOrSendVoice = ::finishOrSendVoice,
                onCancelDictation = {
                    MintHaptics.reject(view)
                    isDictating = false
                    isVoiceLocked = true
                    voiceDragX = 0f
                    voiceDragY = 0f
                    onCancelDictation()
                },
                onStartDictation = onStartDictation,
                onRequestMicPermission = {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                },
                onVoiceGestureStateChange = { dictating, locked, dx, dy ->
                    isDictating = dictating
                    isVoiceLocked = locked
                    voiceDragX = dx
                    voiceDragY = dy
                },
                cancelDragPx = cancelDragPx,
                lockDragPx = lockDragPx,
            )
        }
    }

    // Editorial Flat Text-Selection overlay with smooth enter/exit transition
    AnimatedVisibility(
        visible = selectOverlayMessage != null,
        enter = fadeIn(tween(210)) + scaleIn(tween(230), initialScale = 0.96f),
        exit = fadeOut(tween(210)) + scaleOut(tween(210), targetScale = 0.97f),
    ) {
        renderedSelectOverlayMessage?.let { targetMsg ->
            MessageSelectOverlay(
                message = targetMsg,
                onCopyText = { textToCopy ->
                    MintHaptics.confirm(view)
                    clipboardManager.setText(AnnotatedString(textToCopy))
                    selectOverlayMessage = null
                    copiedFeedbackTick++
                },
                onQuoteText = { textToQuote ->
                    MintHaptics.tap(view)
                    quotedMessage = targetMsg.copy(text = textToQuote)
                    selectOverlayMessage = null
                },
                onDismiss = { selectOverlayMessage = null },
            )
        }
    }

    // Full-screen WhatsApp-style horizontal chat image gallery: strictly lazy so long conversations
    // NEVER scan all 300-1000+ messages or parse Markdown unless the user actually opens an image!
    val galleryYouLabel = stringResource(R.string.chat_gallery_you)
    AnimatedVisibility(
        visible = fullscreenImageModel != null,
        enter = fadeIn(tween(200)) + scaleIn(tween(220), initialScale = 0.95f),
        exit = fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.96f),
    ) {
        renderedFullscreenImageModel?.let { imageModel ->
            val sessionGalleryItems = remember(session.messages, galleryYouLabel, session.title) {
                collectSessionGalleryItems(
                    messages = session.messages,
                    userSenderLabel = galleryYouLabel,
                    defaultAgentLabel = session.title,
                )
            }
            val viewerItems = remember(sessionGalleryItems, imageModel) {
                if (sessionGalleryItems.any { it.imageSource == imageModel }) {
                    sessionGalleryItems
                } else {
                    listOf(
                        ChatGalleryItem(
                            imageSource = imageModel,
                            senderLabel = "",
                            timestampLabel = "",
                            captionText = "",
                        ),
                    )
                }
            }
            val startIndex = remember(viewerItems, imageModel) {
                viewerItems.indexOfFirst { it.imageSource == imageModel }.coerceAtLeast(0)
            }
            key(imageModel) {
                FullscreenImageViewer(
                    items = viewerItems,
                    initialPage = startIndex,
                    onDismiss = { fullscreenImageModel = null },
                )
            }
        }
    }

    if (showSteerQueueSheet && totalQueuedCount > 0) {
        ModalBottomSheet(
            onDismissRequest = { showSteerQueueSheet = false },
            containerColor = colors.surface,
            contentColor = colors.ink,
            shape = RoundedCornerShape(topStart = MintShapes.xl, topEnd = MintShapes.xl),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp)
                    .testTag("steer_queue_sheet"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(
                            if (queuedFollowUps.isNotEmpty()) R.string.chat_queue_title else R.string.chat_steer_queue_title,
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.ink,
                    )
                    Text(
                        text = stringResource(R.string.chat_queue_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted,
                    )
                }

                // Flat borderless divider-free list directly on the sheet background
                val use24HourQueue = LocalUse24HourClock.current
                queuedFollowUps.forEach { followUp ->
                    FlatQueuedMessageRow(
                        text = followUp.text,
                        meta = buildString {
                            append(stringResource(R.string.chat_steer_queued))
                            val t = formatExactTimeHHmm(followUp.timestampLabel, use24HourQueue)
                            if (t.isNotBlank()) {
                                append(" · ")
                                append(t)
                            }
                        },
                        rowTestTag = "queue_item_${followUp.id}",
                        sendNowTestTag = "queue_send_now_${followUp.id}",
                        removeTestTag = "queue_remove_${followUp.id}",
                        onEdit = {
                            MintHaptics.tap(view)
                            val edited = onEditQueuedFollowUp(followUp.id)
                            val recovered = edited.ifBlank { followUp.text }
                            if (recovered.isNotBlank()) {
                                composerController.setTextAtEnd(recovered, markReported = true)
                                onDraftChanged(recovered)
                            }
                            showSteerQueueSheet = false
                        },
                        onSendNow = {
                            MintHaptics.confirm(view)
                            onSendQueuedFollowUpNow(followUp.id)
                            showSteerQueueSheet = false
                        },
                        onRemove = {
                            MintHaptics.tap(view)
                            onRemoveQueuedFollowUp(followUp.id)
                        },
                    )
                }

                queuedSteers.forEach { steerMsg ->
                    FlatQueuedMessageRow(
                        text = steerMsg.text,
                        meta = buildString {
                            append(stringResource(R.string.chat_steer_button))
                            append(" · ")
                            append(stringResource(R.string.chat_steer_queued))
                            val t = formatExactTimeHHmm(steerMsg.timestampLabel, use24HourQueue)
                            if (t.isNotBlank()) {
                                append(" · ")
                                append(t)
                            }
                        },
                        rowTestTag = "steer_queue_item_${steerMsg.id}",
                        sendNowTestTag = "steer_send_now_${steerMsg.id}",
                        removeTestTag = "steer_remove_${steerMsg.id}",
                        onEdit = {
                            MintHaptics.tap(view)
                            val edited = onEditQueuedSteer(steerMsg.id)
                            val recovered = edited.ifBlank { steerMsg.text }
                            if (recovered.isNotBlank()) {
                                composerController.setTextAtEnd(recovered, markReported = true)
                                onDraftChanged(recovered)
                            }
                            showSteerQueueSheet = false
                        },
                        onSendNow = {
                            MintHaptics.confirm(view)
                            onSendQueuedSteerNow(steerMsg.id)
                            showSteerQueueSheet = false
                        },
                        onRemove = {
                            MintHaptics.tap(view)
                            onCancelQueuedSteer(steerMsg.id)
                        },
                    )
                }
            }
        }
    }

    // Full-Screen Editorial Manage Group view (replaces ModalBottomSheet)
    AnimatedVisibility(
        visible = showGroupManageSheet && session.kind == HomeItemKind.GROUP,
        enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 14 },
        exit = fadeOut(tween(160)) + slideOutVertically(tween(180)) { it / 14 },
    ) {
        val groupId = session.groupId ?: session.targetId
        ManageGroupFullScreen(
            session = session,
            allAgents = allAgents,
            onBack = { showGroupManageSheet = false },
            onRenameGroup = { nextName -> onRenameGroup(groupId, nextName) },
            onUpdateGroupMembers = { memberIds -> onUpdateGroupMembers(groupId, memberIds) },
            onStopGroup = { onStopGroup(groupId) },
            onContinueGroup = { onContinueGroup(groupId) },
            onRetryGroup = { onRetryGroup(groupId) },
        )
    }

    // Full-Screen Editorial Agent Profile view (replaces ModalBottomSheet)
    AnimatedVisibility(
        visible = showProfileSheet && session.kind == HomeItemKind.AGENT && activeAgent != null,
        enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 14 },
        exit = fadeOut(tween(160)) + slideOutVertically(tween(180)) { it / 14 },
    ) {
        val targetAgent = activeAgent ?: renderedProfileAgent
        if (targetAgent != null) {
            AgentProfileSheet(
                agent = targetAgent,
                details = profileDetails,
                isSaving = isSavingProfile,
                showTechnicalTags = showAgentTechnicalTags,
                saveCounter = profileSaveCounter,
                onDismiss = { showProfileSheet = false },
                onLoadDetails = { onLoadProfileDetails(targetAgent.id) },
                onSaveProfile = { displayName, accentHex, description, soul, buddyShape, visorHex ->
                    onUpdateAgentProfile(targetAgent.id, displayName, accentHex, description, soul, buddyShape, visorHex)
                },
                onUploadAvatar = { dataUrl ->
                    onUploadAgentAvatar(targetAgent.id, dataUrl)
                },
                onClearAvatar = {
                    onClearAgentAvatar(targetAgent.id)
                },
            )
        }
    }
    } // end outer Box

    if (showNewSessionConfirm) {
        AlertDialog(
            onDismissRequest = { showNewSessionConfirm = false },
            containerColor = colors.surfaceElevated,
            titleContentColor = colors.ink,
            textContentColor = colors.inkSecondary,
            title = {
                Text(
                    text = stringResource(R.string.chat_discard_active_confirm_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.chat_discard_active_confirm_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        MintHaptics.tap(view)
                        showNewSessionConfirm = false
                        composerController.clearAll()
                        onDraftChanged("")
                        quotedMessage = null
                        onNewSession()
                    },
                    modifier = Modifier
                        .tintaMinTouchTarget(MintTouch.chip)
                        .testTag("new_chat_confirm_button"),
                ) {
                    Text(
                        text = stringResource(R.string.chat_discard_confirm_cta),
                        color = colors.danger,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        MintHaptics.tap(view)
                        showNewSessionConfirm = false
                    },
                    modifier = Modifier
                        .tintaMinTouchTarget(MintTouch.chip)
                        .testTag("new_chat_cancel_button"),
                ) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = colors.ink,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            },
            modifier = Modifier.testTag("new_chat_confirm_dialog"),
        )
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
                    .padding(bottom = 24.dp),
            ) {
                Text(
                    text = stringResource(R.string.chat_sessions_title, session.title),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.chat_sessions_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkMuted,
                    modifier = Modifier.padding(horizontal = 20.dp),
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
                        text = stringResource(R.string.chat_sessions_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkMuted,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp),
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                    ) {
                        agentSessions.forEachIndexed { _, summary ->
                            val isSelected = session.id == summary.resolvedId || session.id == summary.id
                            val sourceBadge = when {
                                summary.isCanonical -> stringResource(R.string.chat_sessions_main_label)
                                summary.source.isNotBlank() -> summary.source.replaceFirstChar { it.uppercase() }
                                else -> stringResource(R.string.chat_sessions_chat_badge)
                            }
                            val bandColor = if (isSelected) {
                                colors.accent.copy(alpha = if (colors.isDark) 0.13f else 0.10f)
                            } else {
                                Color.Transparent
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(bandColor)
                                    .clickable {
                                        MintHaptics.tap(view)
                                        showSessionsSheet = false
                                        onSelectAgentSession(summary)
                                    }
                                    .padding(horizontal = 20.dp, vertical = 13.dp),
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
                                            color = if (isSelected) colors.accent else colors.inkMuted,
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
                                        color = if (isSelected || summary.isCanonical) colors.ink else colors.inkMuted,
                                    )
                                    if (summary.messageCount > 0) {
                                        Text(
                                            text = stringResource(R.string.chat_sessions_msg_count, summary.messageCount),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.inkMuted,
                                        )
                                    }
                                }
                                if (summary.preview.isNotBlank()) {
                                    val cleanSessionPreview = remember(summary.preview) {
                                        PreviewTextFormatter.stripMarkdown(summary.preview)
                                    }
                                    if (cleanSessionPreview.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = cleanSessionPreview,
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

    // Group Management is rendered full-screen inside the outer Box above
    }
}

@Composable
private fun ManageGroupFullScreen(
    session: ChatSession,
    allAgents: List<AgentProfile>,
    onBack: () -> Unit,
    onRenameGroup: (String) -> Unit,
    onUpdateGroupMembers: (List<String>) -> Unit,
    onStopGroup: () -> Unit,
    onContinueGroup: () -> Unit,
    onRetryGroup: () -> Unit,
) {
    val colors = Tinta.colors
    val context = LocalContext.current
    val view = LocalView.current
    var renameDraft by remember(session.id, session.title) { mutableStateOf(session.title) }
    val selectedMemberIds = remember(session.id, session.groupMembers) {
        mutableStateListOf<String>().apply {
            addAll(session.groupMembers.map { it.agentId })
        }
    }
    val hasNameChange = renameDraft.isNotBlank() && renameDraft.trim() != session.title
    val originalIds = remember(session.groupMembers) { session.groupMembers.map { it.agentId }.toSet() }
    val hasMembersChange = selectedMemberIds.toSet() != originalIds && selectedMemberIds.isNotEmpty()

    Scaffold(
        containerColor = colors.bg,
        contentWindowInsets = WindowInsets.systemBars
            .union(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.bg)
                    .windowInsetsPadding(
                        WindowInsets.statusBars.union(
                            WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                        ),
                    ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = {
                            MintHaptics.tap(view)
                            onBack()
                        },
                        modifier = Modifier.tintaMinTouchTarget(MintTouch.icon),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = colors.ink,
                        )
                    }
                    Text(
                        text = stringResource(R.string.group_manage_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.ink,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp),
                    )
                    if (hasNameChange || hasMembersChange) {
                        Text(
                            text = stringResource(R.string.action_save),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.accent,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 44.dp)
                                .clip(CircleShape)
                                .clickable {
                                    MintHaptics.confirm(view)
                                    if (hasNameChange) onRenameGroup(renameDraft.trim())
                                    if (hasMembersChange) onUpdateGroupMembers(selectedMemberIds.toList())
                                    onBack()
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                                .testTag("manage_group_save_button"),
                        )
                    }
                }
                HorizontalDivider(color = colors.hairline, thickness = 0.75.dp)
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 20.dp)
                .testTag("manage_group_screen"),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Editorial Group Hero & editable title
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val duo = remember(session.title, session.groupMembers, allAgents, session.groupId, session.targetId) {
                    dev.hermes.android.core.model.resolveGroupDuo(
                        groupTitle = session.title,
                        memberIds = session.groupMembers.map { it.agentId },
                        memberStatuses = session.groupMembers,
                        allAgents = allAgents,
                        seedId = session.groupId ?: session.targetId,
                    )
                }
                GroupDuoBuddy(
                    primaryAccent = Color(duo.primaryAccentHex),
                    secondaryAccent = Color(duo.secondaryAccentHex),
                    primaryVisorColor = Color(duo.primaryVisorHex),
                    secondaryVisorColor = Color(duo.secondaryVisorHex),
                    size = 64.dp,
                    primaryShape = duo.primaryShape,
                    secondaryShape = duo.secondaryShape,
                    animationSeed = session.groupId ?: session.targetId,
                )

                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    label = { Text(stringResource(R.string.group_name_label), color = colors.inkMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(MintShapes.md),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.ink),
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

            if (allAgents.isNotEmpty()) {
                var showManageMembersPicker by rememberSaveable(session.id) { mutableStateOf(false) }
                val currentMembers = remember(allAgents, selectedMemberIds.toList()) {
                    selectedMemberIds.mapNotNull { id -> allAgents.firstOrNull { it.id == id } }
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MultiAgentPickerFieldRow(
                        label = stringResource(R.string.group_members_label),
                        selectedAgents = currentMembers,
                        summaryLabel = stringResource(R.string.settings_agents_fraction, currentMembers.size, allAgents.size),
                        subtitle = if (currentMembers.size <= 3) {
                            currentMembers.joinToString(", ") { it.displayName }
                        } else {
                            stringResource(
                                R.string.settings_agents_summary_overflow,
                                currentMembers.take(2).joinToString(", ") { it.displayName },
                                currentMembers.size - 2,
                            )
                        },
                        testTag = "manage_group_members_picker",
                        onClick = { showManageMembersPicker = true },
                    )

                    if (currentMembers.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(MintShapes.md))
                                .background(colors.surface),
                        ) {
                            currentMembers.forEach { ag ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    AgentAvatar(
                                        mood = ag.mood,
                                        size = 28.dp,
                                        accentColor = Color(ag.accentHex),
                                        avatarDataUrl = ag.avatarDataUrl,
                                        buddyShape = ag.buddyShape,
                                        animationSeed = ag.id,
                                        showDisc = false,
                                    )
                                    Text(
                                        text = ag.displayName,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = colors.ink,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (selectedMemberIds.size > 1) {
                                        IconButton(
                                            onClick = {
                                                MintHaptics.tap(view)
                                                selectedMemberIds.remove(ag.id)
                                            },
                                            modifier = Modifier.size(32.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = stringResource(R.string.action_remove),
                                                tint = colors.inkMuted,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (showManageMembersPicker) {
                        MultiAgentPickerSheet(
                            title = stringResource(R.string.group_members_label),
                            agents = allAgents,
                            selectedAgentIds = selectedMemberIds.toSet(),
                            minSelection = 1,
                            onToggleAgent = { agentId ->
                                if (agentId in selectedMemberIds) {
                                    if (selectedMemberIds.size > 1) selectedMemberIds.remove(agentId)
                                } else {
                                    selectedMemberIds.add(agentId)
                                }
                            },
                            onDismiss = { showManageMembersPicker = false },
                        )
                    }
                }
            }

            val isWorking = session.isStreaming || session.groupMembers.any {
                it.mood == BuddyMood.THINKING || it.mood == BuddyMood.SPEAKING || it.mood == BuddyMood.USING_TOOL
            }
            val canContinue = !session.pausedDiscussionEventId.isNullOrBlank()
            val canRetry = session.pendingGroupRetries.isNotEmpty()
            val firstRetry = session.pendingGroupRetries.firstOrNull()
            val retryMemberName = firstRetry?.let { retry ->
                session.groupMembers.firstOrNull { it.agentId == retry.memberId }?.displayName
                    ?: allAgents.firstOrNull { it.id == retry.memberId }?.displayName
                    ?: retry.memberId
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.group_turn_controls),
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
                            onStopGroup()
                            onBack()
                        },
                        enabled = isWorking,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("manage_group_stop_button"),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.surface,
                            contentColor = colors.ink,
                            disabledContainerColor = colors.surface.copy(alpha = 0.5f),
                            disabledContentColor = colors.inkDim,
                        ),
                    ) {
                        Text(stringResource(R.string.group_turn_stop), style = MaterialTheme.typography.labelMedium)
                    }
                    Button(
                        onClick = {
                            MintHaptics.tap(view)
                            onContinueGroup()
                            onBack()
                        },
                        enabled = canContinue,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("manage_group_continue_button"),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (canContinue) colors.primary else colors.surface,
                            contentColor = if (canContinue) colors.onPrimary else colors.ink,
                            disabledContainerColor = colors.surface.copy(alpha = 0.5f),
                            disabledContentColor = colors.inkDim,
                        ),
                    ) {
                        Text(stringResource(R.string.group_turn_continue), style = MaterialTheme.typography.labelMedium)
                    }
                    Button(
                        onClick = {
                            MintHaptics.tap(view)
                            onRetryGroup()
                            onBack()
                        },
                        enabled = canRetry,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("manage_group_retry_button"),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (canRetry) colors.amberSurface else colors.surface,
                            contentColor = if (canRetry) colors.amber else colors.ink,
                            disabledContainerColor = colors.surface.copy(alpha = 0.5f),
                            disabledContentColor = colors.inkDim,
                        ),
                    ) {
                        Text(stringResource(R.string.group_turn_retry), style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (canContinue) {
                    Text(
                        text = stringResource(R.string.group_discussion_round_limit),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.amber,
                    )
                }
                if (canRetry) {
                    val retryDetail = session.groupLastError?.takeIf { it.isNotBlank() }
                        ?: retryMemberName?.let { stringResource(R.string.group_task_stalled_member, it) }
                        ?: stringResource(R.string.group_task_stalled)
                    Text(
                        text = retryDetail,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.danger,
                    )
                }
            }
        }
    }
}

@Composable
private fun GroupTurnStatusBar(
    isWorking: Boolean,
    isPaused: Boolean,
    hasRetries: Boolean,
    errorText: String?,
    retryMemberName: String?,
    onStop: () -> Unit,
    onContinue: () -> Unit,
    onRetry: () -> Unit,
) {
    val colors = Tinta.colors
    val statusLabel = when {
        hasRetries -> errorText?.takeIf { it.isNotBlank() }
            ?: retryMemberName?.let { stringResource(R.string.group_task_stalled_member_parens, it) }
            ?: stringResource(R.string.group_task_stalled)
        isPaused -> stringResource(R.string.group_discussion_round_limit)
        else -> stringResource(R.string.chat_status_thinking)
    }
    val tint = when {
        hasRetries -> colors.danger
        isPaused -> colors.amber
        else -> colors.inkSecondary
    }
    val barBg = when {
        isPaused -> colors.amberSurface
        else -> colors.surface
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(barBg)
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag("group_turn_status_bar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = statusLabel,
            style = MaterialTheme.typography.labelMedium,
            color = tint,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (isPaused) {
            Surface(
                shape = CircleShape,
                color = colors.primary,
                modifier = Modifier
                    .defaultMinSize(minHeight = MintTouch.chip)
                    .clip(CircleShape)
                    .clickable(onClick = onContinue)
                    .testTag("group_status_continue_button"),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.group_turn_continue),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.onPrimary,
                    )
                }
            }
        }
        if (hasRetries) {
            Surface(
                shape = CircleShape,
                color = colors.danger.copy(alpha = 0.14f),
                modifier = Modifier
                    .defaultMinSize(minHeight = MintTouch.chip)
                    .clip(CircleShape)
                    .clickable(onClick = onRetry)
                    .testTag("group_status_retry_button"),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.group_turn_retry),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.danger,
                    )
                }
            }
        }
        if (isWorking) {
            Surface(
                shape = CircleShape,
                color = colors.surfaceElevated,
                modifier = Modifier
                    .defaultMinSize(minHeight = MintTouch.chip)
                    .clip(CircleShape)
                    .clickable(onClick = onStop)
                    .testTag("group_status_stop_button"),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.group_turn_stop),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = colors.ink,
                    )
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

    var measuredWidthPx by remember(text) { mutableFloatStateOf(0f) }
    val shimmerColors = remember(colors.inkMuted, colors.ink) {
        listOf(colors.inkMuted, colors.ink, colors.inkMuted)
    }
    val transition = rememberInfiniteTransition(label = "header-status-shimmer")
    val shimmerPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1850, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "header-shimmer-phase",
    )
    val effectiveWidth = measuredWidthPx.coerceAtLeast(240f)
    val bandHalf = (effectiveWidth * 0.28f).coerceIn(84f, 240f)
    val centerX = -bandHalf + (effectiveWidth + bandHalf * 2f) * shimmerPhase
    val brush = Brush.linearGradient(
        colors = shimmerColors,
        start = Offset(centerX - bandHalf, 0f),
        end = Offset(centerX + bandHalf, 0f),
    )

    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall.copy(
            fontSize = 12.5.sp,
            brush = brush,
        ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { layout ->
            val w = layout.size.width.toFloat()
            if (w > 0f) measuredWidthPx = w
        },
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/**
 * C1 Inline Thinking — directly on canvas (zero bordered pill box):
 * 3 subtle monochrome fading dots + shimmering "Thinking…" text.
 *
 * Dots animate strictly inside the Canvas draw phase (0 recompositions/sec), while
 * the shimmering label is isolated in its own leaf composable.
 */
@Composable
private fun C1ThinkingInline(
    label: String,
    modifier: Modifier = Modifier,
) {
    val colors = Tinta.colors
    val reducedMotion = LocalReducedMotion.current
    val transition = if (reducedMotion) null else rememberInfiniteTransition(label = "c1-thinking")
    val dotPhaseState: State<Float>? = transition?.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "c1-dot-phase",
    )
    val shimmerPhaseState: State<Float>? = transition?.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1850, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "c1-shimmer-phase",
    )

    val isUsingTool = label.startsWith("Using ", ignoreCase = true)
    val accentDot = colors.accent
    val dotColor = colors.inkSecondary
    Row(
        modifier = modifier.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (isUsingTool) {
            Canvas(modifier = Modifier.size(7.dp)) {
                val phase = dotPhaseState?.value ?: 1.5f
                val pulseAlpha = if (reducedMotion) {
                    0.9f
                } else {
                    (0.35f + 0.65f * (1f - abs(phase - 1.5f) / 1.5f)).coerceIn(0.25f, 1f)
                }
                drawCircle(color = accentDot.copy(alpha = pulseAlpha))
            }
        } else {
            Canvas(modifier = Modifier.size(width = 23.dp, height = 5.dp)) {
                val radius = size.height / 2f
                val stepPx = 9.dp.toPx()
                val phase = dotPhaseState?.value ?: 0f
                for (idx in 0 until 3) {
                    val dist = abs(phase - idx)
                    val alpha = if (reducedMotion) {
                        0.55f
                    } else {
                        (1f - (dist.coerceAtMost(1.25f) / 1.25f) * 0.72f)
                    }
                    drawCircle(
                        color = dotColor.copy(alpha = alpha),
                        radius = radius,
                        center = Offset(x = radius + idx * stepPx, y = radius),
                    )
                }
            }
        }
        if (reducedMotion || shimmerPhaseState == null) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkMuted,
            )
        } else {
            ShimmeringThinkingLabel(
                label = label,
                shimmerPhaseState = shimmerPhaseState,
                mutedColor = colors.inkMuted,
                peakColor = colors.ink,
            )
        }
    }
}

@Composable
private fun ShimmeringThinkingLabel(
    label: String,
    shimmerPhaseState: State<Float>,
    mutedColor: Color,
    peakColor: Color,
) {
    var labelWidthPx by remember(label) { mutableFloatStateOf(0f) }
    val shimmerColors = remember(mutedColor, peakColor) {
        listOf(mutedColor, peakColor, mutedColor)
    }
    val shimmerPhase = shimmerPhaseState.value
    val effectiveWidth = labelWidthPx.coerceAtLeast(240f)
    val bandHalf = (effectiveWidth * 0.28f).coerceIn(84f, 260f)
    val centerX = -bandHalf + (effectiveWidth + bandHalf * 2f) * shimmerPhase
    val brush = Brush.linearGradient(
        colors = shimmerColors,
        start = Offset(centerX - bandHalf, 0f),
        end = Offset(centerX + bandHalf, 0f),
    )
    Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium.copy(brush = brush),
        onTextLayout = { layout ->
            val w = layout.size.width.toFloat()
            if (w > 0f) labelWidthPx = w
        },
    )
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
            modifier = Modifier.tintaMinTouchTarget(MintTouch.icon),
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.cd_remove_attachment, attachment.name),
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
private fun ChatMessageListPane(
    listState: LazyListState,
    dismissKeyboardConnection: NestedScrollConnection,
    session: ChatSession,
    derivedMessages: ChatMessagesDerivedState,
    allAgents: ImmutableAgentList,
    activeAgent: AgentProfile?,
    agentAccent: Color,
    activeAgentVisor: Color,
    activeAgentShape: BuddyShape,
    activeGroupMembers: ImmutableGroupMemberList,
    showGroupLiveChorus: Boolean,
    showStandaloneThinking: Boolean,
    showSilentAcknowledgements: Boolean,
    liveStreams: StateFlow<Map<String, LiveStreamSnapshot>>?,
    voicePlaybackState: VoiceNotePlaybackState,
    activeActionMessageId: String?,
    activeOutboxMenuMessageId: String?,
    highlightedMessageId: String?,
    searchFocusedMessageId: String?,
    animatingSentUserIds: List<String>,
    sendAnimArmed: Boolean,
    seenUserMessageIds: Set<String>,
    showUsageMetrics: Boolean,
    streamRepliesLive: Boolean,
    rowActions: ChatMessageRowActions,
    onRespondApproval: (ApprovalChoice) -> Unit,
    onLockClarifyAnswer: (requestId: String, questionId: String, answer: String) -> Unit,
    onRespondClarify: (requestId: String, answers: Map<String, String>) -> Unit,
) {
    val colors = Tinta.colors
    val view = LocalView.current
    val timelineItems = derivedMessages.timeline.items
    val dayLabels = derivedMessages.dayLabels
    val showDayDividerAt = derivedMessages.showDayDividerAt
    val isFirstInAgentRunAt = derivedMessages.isFirstInAgentRunAt
    val agentsList = allAgents.agents

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(dismissKeyboardConnection)
            .testTag("chat_message_list"),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (session.messages.isEmpty() && session.pendingApproval == null && session.pendingClarify == null) {
            item(key = "empty-chat", contentType = "empty_chat") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 64.dp, horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier.testTag("empty_chat_buddy"),
                    ) {
                        when (session.kind) {
                            HomeItemKind.AGENT -> AgentAvatar(
                                mood = BuddyMood.IDLE,
                                size = 112.dp,
                                accentColor = agentAccent,
                                visorColor = activeAgentVisor,
                                avatarDataUrl = activeAgent?.avatarDataUrl,
                                buddyShape = activeAgentShape,
                                animationSeed = activeAgent?.id ?: session.agentProfileId,
                                showDisc = false,
                                interactiveBoop = true,
                            )
                            HomeItemKind.GROUP -> {
                                val duo = remember(session.title, session.groupMembers, agentsList, session.groupId, session.targetId) {
                                    dev.hermes.android.core.model.resolveGroupDuo(
                                        groupTitle = session.title,
                                        memberIds = session.groupMembers.map { it.agentId },
                                        memberStatuses = session.groupMembers,
                                        allAgents = agentsList,
                                        seedId = session.groupId ?: session.targetId,
                                    )
                                }
                                GroupDuoBuddy(
                                    primaryAccent = Color(duo.primaryAccentHex),
                                    secondaryAccent = Color(duo.secondaryAccentHex),
                                    primaryVisorColor = Color(duo.primaryVisorHex),
                                    secondaryVisorColor = Color(duo.secondaryVisorHex),
                                    size = 104.dp,
                                    primaryShape = duo.primaryShape,
                                    secondaryShape = duo.secondaryShape,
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
                    }
                    Text(
                        text = session.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.ink,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(R.string.chat_empty_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkMuted,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        itemsIndexed(
            items = timelineItems,
            key = { _, item -> item.itemKey },
            contentType = { _, item ->
                when (item) {
                    is ChatTimelineItem.SilentReceiptGroup -> "silent_group"
                    is ChatTimelineItem.MessageItem -> when (item.message.author) {
                        MessageAuthor.USER -> "user_msg"
                        MessageAuthor.AGENT -> "agent_msg"
                        MessageAuthor.SYSTEM -> "system_msg"
                    }
                }
            },
        ) { timelineIdx, timelineItem ->
            val currentDay = dayLabels.getOrNull(timelineIdx)
            val showDayDivider = showDayDividerAt.getOrNull(timelineIdx) == true
            when (timelineItem) {
                is ChatTimelineItem.SilentReceiptGroup -> {
                    val resolvedEntries = remember(
                        timelineItem.messages,
                        session.groupMembers,
                        agentsList,
                        activeAgent,
                        activeAgentShape,
                        session.title,
                        session.agentProfileId,
                        session.kind,
                    ) {
                        val grouped = LinkedHashMap<String, SilentAgentEntry>()
                        timelineItem.messages.forEach { silentMsg ->
                            val speaker = resolveMessageSpeaker(
                                msg = silentMsg,
                                session = session,
                                allAgents = agentsList,
                                activeAgent = activeAgent,
                                activeAgentShape = activeAgentShape,
                            )
                            val dedupeKey = speaker.seed.lowercase().ifBlank { speaker.name.lowercase() }
                            val existing = grouped[dedupeKey]
                            if (existing == null) {
                                grouped[dedupeKey] = SilentAgentEntry(
                                    displayName = speaker.name,
                                    accentColor = speaker.color,
                                    buddyShape = speaker.shape,
                                    avatarDataUrl = speaker.avatarDataUrl,
                                    animationSeed = speaker.seed,
                                    toolCount = silentMsg.toolSteps.size,
                                )
                            } else {
                                grouped[dedupeKey] = existing.copy(
                                    toolCount = existing.toolCount + silentMsg.toolSteps.size,
                                )
                            }
                        }
                        ImmutableSilentAgentEntries(grouped.values.toList())
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (showDayDivider && currentDay != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = currentDay,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Medium,
                                        letterSpacing = 0.3.sp,
                                    ),
                                    color = colors.inkMuted,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colors.surface)
                                        .padding(horizontal = 12.dp, vertical = 4.dp),
                                )
                            }
                        }

                        timelineItem.messages
                            .filter { it.toolSteps.isNotEmpty() || !it.thinkingText.isNullOrBlank() }
                            .forEach { activityMsg ->
                                C1QuietActivityRow(
                                    messageId = activityMsg.id,
                                    thinkingText = activityMsg.thinkingText,
                                    toolSteps = activityMsg.toolSteps,
                                    isActive = false,
                                )
                            }

                        if (showSilentAcknowledgements) {
                            SilentReceiptRow(
                                agents = resolvedEntries.entries,
                                isGroupChat = session.kind == HomeItemKind.GROUP,
                                isDimmed = activeActionMessageId != null,
                            )
                        }
                    }
                }

                is ChatTimelineItem.MessageItem -> {
                    val index = timelineItem.messageIndex
                    val msg = timelineItem.message
                    val isFirstInAgentRun = isFirstInAgentRunAt.getOrNull(timelineIdx) == true
                    val speaker = remember(
                        msg.senderId,
                        msg.senderName,
                        session.groupMembers,
                        agentsList,
                        activeAgent,
                        activeAgentShape,
                        session.title,
                        session.agentProfileId,
                        session.kind,
                    ) {
                        resolveMessageSpeaker(
                            msg = msg,
                            session = session,
                            allAgents = agentsList,
                            activeAgent = activeAgent,
                            activeAgentShape = activeAgentShape,
                        )
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (showDayDivider && currentDay != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = currentDay,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Medium,
                                        letterSpacing = 0.3.sp,
                                    ),
                                    color = colors.inkMuted,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colors.surface)
                                        .padding(horizontal = 12.dp, vertical = 4.dp),
                                )
                            }
                        }

                        val isMsgSpotlighted = activeActionMessageId == msg.id
                        val isMsgDimmed = activeActionMessageId != null && !isMsgSpotlighted
                        val shouldAnimateSendEntrance = msg.author == MessageAuthor.USER &&
                            (msg.id in animatingSentUserIds || (sendAnimArmed && msg.id !in seenUserMessageIds))
                        ChatMessageRow(
                            message = msg,
                            messageIndex = index,
                            sessionId = session.id,
                            liveStreams = if (msg.isStreaming) liveStreams else null,
                            animateSendEntrance = shouldAnimateSendEntrance,
                            showTurnHeader = isFirstInAgentRun,
                            isGroupChat = session.kind == HomeItemKind.GROUP,
                            speaker = speaker,
                            activeToolLabel = if (msg.isStreaming) session.activeToolLabel else null,
                            voicePlaybackState = voicePlaybackState,
                            isActionMenuOpen = isMsgSpotlighted,
                            isOutboxMenuOpen = activeOutboxMenuMessageId == msg.id,
                            isSpotlighted = isMsgSpotlighted,
                            isDimmed = isMsgDimmed,
                            isJumpHighlighted = highlightedMessageId == msg.id || searchFocusedMessageId == msg.id,
                            showUsageMetrics = showUsageMetrics,
                            streamRepliesLive = streamRepliesLive,
                            allAgents = allAgents,
                            actions = rowActions,
                        )
                    }
                }
            }
        }

        if (showGroupLiveChorus) {
            item(key = "group-live-chorus", contentType = "group_live_chorus") {
                GroupLiveChorusIndicator(
                    activeMembers = activeGroupMembers.members,
                    allAgents = agentsList,
                    fallbackToolLabel = session.activeToolLabel,
                )
            }
        } else if (showStandaloneThinking) {
            item(key = "streaming-thinking", contentType = "streaming_thinking") {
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
                            visorColor = activeAgentVisor,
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
                        label = session.activeToolLabel?.let {
                            stringResource(R.string.chat_status_using_tool, it)
                        } ?: stringResource(R.string.chat_status_thinking),
                    )
                }
            }
        }

        session.pendingApproval?.let { approval ->
            item(key = "approval-${approval.requestId}", contentType = "approval") {
                val approvalAgent = approval.memberId?.let { mid ->
                    agentsList.firstOrNull { it.id == mid }
                } ?: activeAgent
                val approvalAgentName = approval.memberId?.let { mid ->
                    session.groupMembers.firstOrNull { it.agentId == mid }?.displayName
                        ?: approvalAgent?.displayName
                } ?: session.title
                SmoothCardEntrance(key = approval.requestId) {
                    ApprovalCard(
                        approval = approval,
                        agentName = approvalAgentName,
                        agentAccent = Color(approvalAgent?.accentHex ?: activeAgent?.accentHex ?: 0xFF60A5FA),
                        agentShape = approvalAgent?.buddyShape ?: activeAgentShape,
                        agentAvatarDataUrl = approvalAgent?.avatarDataUrl,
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
        }

        session.pendingClarify?.let { clarify ->
            item(key = "clarify-${clarify.requestId}", contentType = "clarify") {
                SmoothCardEntrance(key = clarify.requestId) {
                    ClarifyCard(
                        clarify = clarify,
                        agentName = session.title,
                        agentAccent = agentAccent,
                        agentShape = activeAgentShape,
                        agentAvatarDataUrl = activeAgent?.avatarDataUrl,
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
}

@Composable
private fun ChatMessageRow(
    message: ChatMessage,
    messageIndex: Int,
    sessionId: String = "",
    liveStreams: StateFlow<Map<String, LiveStreamSnapshot>>? = null,
    animateSendEntrance: Boolean = false,
    showTurnHeader: Boolean,
    isGroupChat: Boolean,
    speaker: ResolvedSpeaker,
    activeToolLabel: String? = null,
    voicePlaybackState: VoiceNotePlaybackState = VoiceNotePlaybackState(),
    isActionMenuOpen: Boolean = false,
    isOutboxMenuOpen: Boolean = false,
    isSpotlighted: Boolean = false,
    isDimmed: Boolean = false,
    isJumpHighlighted: Boolean = false,
    showUsageMetrics: Boolean = false,
    streamRepliesLive: Boolean = true,
    allAgents: ImmutableAgentList,
    actions: ChatMessageRowActions,
) {
    val speakerName = speaker.name
    val speakerColor = speaker.color
    val speakerVisorColor = speaker.visorColor
    val speakerShape = speaker.shape
    val speakerAvatarDataUrl = speaker.avatarDataUrl
    val speakerAnimationSeed = speaker.seed
    val colors = Tinta.colors
    val view = LocalView.current
    val density = LocalDensity.current
    val swipeScope = rememberCoroutineScope()
    val copyableText = message.voiceNote?.transcript?.takeIf { it.isNotBlank() } ?: message.text
    val kanbanNotification = remember(message.author, message.text, message.voiceNote) {
        if ((message.author == MessageAuthor.USER || message.author == MessageAuthor.SYSTEM) && message.voiceNote == null) {
            KanbanNotificationParser.parse(message.text)
        } else {
            null
        }
    }
    val syntheticEvent = remember(message.author, message.text, message.voiceNote, kanbanNotification) {
        if (message.author == MessageAuthor.USER && message.voiceNote == null && kanbanNotification == null) {
            SyntheticInternalEventClassifier.classify(message.text)
        } else {
            null
        }
    }
    val interAgentRelay = remember(message.author, message.text, message.voiceNote, kanbanNotification, syntheticEvent) {
        if (message.author == MessageAuthor.USER && message.voiceNote == null && kanbanNotification == null && syntheticEvent == null) {
            InterAgentMessageParser.parse(message.text)
        } else {
            null
        }
    }
    val hasCopyableContent = message.author != MessageAuthor.SYSTEM &&
        kanbanNotification == null &&
        syntheticEvent == null &&
        interAgentRelay == null &&
        !message.isStreaming &&
        copyableText.isNotBlank()
    val latestActions by rememberUpdatedState(actions)
    val latestMessage by rememberUpdatedState(message)
    val latestCopyableText by rememberUpdatedState(copyableText)
    val onOpenActionMenuStable = remember(message.id) { { latestActions.onOpenActionMenu(message.id) } }
    val onDismissActionMenuStable = remember(message.id) { { latestActions.onDismissActionMenu(message.id) } }
    val onCopyLinkStable = remember(message.id) { { url: String -> latestActions.onCopyLink(url) } }
    val onCopyMessageStable = remember(message.id) { { latestActions.onCopyMessage(latestCopyableText) } }
    val onSelectMessageStable = remember(message.id) { { latestActions.onSelectMessage(latestMessage, latestCopyableText) } }
    val onQuoteMessageStable = remember(message.id) { { latestActions.onQuoteMessage(latestMessage, latestCopyableText) } }
    val onShareMessageStable = remember(message.id) { { latestActions.onShareMessage(latestCopyableText) } }
    val onImageClickStable = remember(actions) { actions.onImageClick }
    val onSpeakerHeaderClickStable = remember(actions.onSpeakerHeaderClick, message.id, speaker) {
        actions.onSpeakerHeaderClick?.let { cb -> { cb(latestMessage, speaker) } }
    }
    val detectedLink = remember(copyableText, hasCopyableContent) {
        if (hasCopyableContent) extractPrimaryLink(copyableText) else null
    }
    var pressPositionPx by remember(message.id) { mutableStateOf(Offset.Zero) }
    val use24HourClock = LocalUse24HourClock.current
    val exactTimeLabel = remember(message.timestampLabel, use24HourClock) {
        formatExactTimeHHmm(message.timestampLabel, use24HourClock)
    }
    val copyActionLabel = stringResource(R.string.action_copy)
    val quoteActionLabel = stringResource(R.string.action_quote)
    val selectActionLabel = stringResource(R.string.action_select)
    val shareActionLabel = stringResource(R.string.action_share)
    val userBubbleLinkColor = if (colors.userBubble.luminance() < 0.2f && colors.accent.luminance() < 0.25f) {
        DoomieBlue
    } else {
        colors.accent
    }
    val rowAlpha by animateFloatAsState(
        targetValue = if (isDimmed) 0.34f else 1f,
        animationSpec = tween(190, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)),
        label = "chat-row-dim",
    )
    val jumpHighlightAlpha by animateFloatAsState(
        targetValue = if (isJumpHighlighted) 1f else 0f,
        animationSpec = tween(240, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)),
        label = "chat-row-jump-highlight",
    )
    var actionPopoverEverOpened by remember(message.id) { mutableStateOf(false) }
    if (isActionMenuOpen) actionPopoverEverOpened = true
    var outboxPopoverEverOpened by remember(message.id) { mutableStateOf(false) }
    if (isOutboxMenuOpen) outboxPopoverEverOpened = true

    // Swipe-right-to-quote gesture (strictly right-only & direction-locked: yields immediately to
    // vertical chat scrolling, leftward drags, and child horizontalScroll containers like tables/code)
    val swipeOffsetX = remember(message.id) { Animatable(0f) }
    val swipeThresholdPx = with(density) { 46.dp.toPx() }
    val swipeMaxPx = with(density) { 64.dp.toPx() }
    val swipeProgress = (swipeOffsetX.value / swipeThresholdPx).coerceIn(0f, 1f)
    val swipeModifier = if (hasCopyableContent) {
        Modifier.pointerInput(message.id, hasCopyableContent) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var totalDx = 0f
                var totalDy = 0f
                var lockedRight = false
                var crossedThreshold = false
                var releasedCleanly = false
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (lockedRight) {
                                releasedCleanly = true
                                val triggerQuote = swipeOffsetX.value >= swipeThresholdPx
                                swipeScope.launch {
                                    swipeOffsetX.animateTo(
                                        0f,
                                        spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
                                    )
                                }
                                if (triggerQuote) {
                                    onQuoteMessageStable()
                                }
                            }
                            break
                        }
                        if (change.isConsumed) {
                            break
                        }
                        val delta = change.positionChange()
                        if (!lockedRight) {
                            totalDx += delta.x
                            totalDy += delta.y
                            val touchSlop = viewConfiguration.touchSlop
                            if (abs(totalDy) > touchSlop || totalDx < -touchSlop) {
                                break
                            }
                            if (totalDx > touchSlop && totalDx > abs(totalDy) * 1.25f) {
                                lockedRight = true
                                change.consume()
                                val initialPull = ((totalDx - touchSlop) * 0.58f).coerceIn(0f, swipeMaxPx)
                                if (initialPull >= swipeThresholdPx) {
                                    crossedThreshold = true
                                    MintHaptics.thresholdPop(view)
                                }
                                swipeScope.launch { swipeOffsetX.snapTo(initialPull) }
                            }
                        } else {
                            change.consume()
                            val next = (swipeOffsetX.value + delta.x * 0.58f).coerceIn(0f, swipeMaxPx)
                            if (!crossedThreshold && next >= swipeThresholdPx) {
                                crossedThreshold = true
                                MintHaptics.thresholdPop(view)
                            } else if (crossedThreshold && next < swipeThresholdPx * 0.7f) {
                                crossedThreshold = false
                            }
                            swipeScope.launch { swipeOffsetX.snapTo(next) }
                        }
                    }
                } finally {
                    if (!releasedCleanly && (lockedRight || swipeOffsetX.value > 0f)) {
                        swipeScope.launch {
                            swipeOffsetX.animateTo(
                                0f,
                                spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
                            )
                        }
                    }
                }
            }
        }
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (rowAlpha < 0.999f) {
                    Modifier.graphicsLayer { alpha = rowAlpha }
                } else {
                    Modifier
                },
            )
            .drawBehind {
                val bandColor = when {
                    isSpotlighted -> colors.surface
                    jumpHighlightAlpha > 0.01f -> colors.accent.copy(
                        alpha = (if (colors.isDark) 0.13f else 0.10f) * jumpHighlightAlpha,
                    )
                    else -> null
                }
                if (bandColor != null) {
                    val bleedX = 20.dp.toPx()
                    val bleedY = 10.dp.toPx()
                    drawRect(
                        color = bandColor,
                        topLeft = Offset(-bleedX, -bleedY),
                        size = Size(size.width + bleedX * 2f, size.height + bleedY * 2f),
                    )
                }
            }
            .then(swipeModifier)
            .semantics {
                if (hasCopyableContent) {
                    customActions = listOf(
                        CustomAccessibilityAction(copyActionLabel) {
                            onCopyMessageStable()
                            true
                        },
                        CustomAccessibilityAction(quoteActionLabel) {
                            onQuoteMessageStable()
                            true
                        },
                        CustomAccessibilityAction(selectActionLabel) {
                            onSelectMessageStable()
                            true
                        },
                        CustomAccessibilityAction(shareActionLabel) {
                            onShareMessageStable()
                            true
                        },
                    )
                }
            },
    ) {
        // Subtle reply arrow revealed on left rail while swiping right to quote
        if (swipeProgress > 0.04f) {
            val replyAccent = colors.accent
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 2.dp)
                    .size(30.dp)
                    .graphicsLayer {
                        alpha = swipeProgress
                        val s = 0.72f + 0.28f * swipeProgress
                        scaleX = s
                        scaleY = s
                    }
                    .clip(CircleShape)
                    .background(if (swipeProgress >= 0.99f) replyAccent.copy(alpha = 0.18f) else colors.surfaceElevated),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Reply,
                    contentDescription = stringResource(R.string.cd_quote),
                    tint = if (swipeProgress >= 0.99f) replyAccent else colors.inkSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(swipeOffsetX.value.roundToInt(), 0) },
        ) {
    if (kanbanNotification != null) {
        KanbanNotificationPill(
            messageId = message.id,
            notification = kanbanNotification,
            exactTimeLabel = exactTimeLabel,
        )
    } else if (message.author == MessageAuthor.SYSTEM) {
        val showSystemAvatar = message.senderId.isNotBlank() &&
            !message.senderId.equals("system", ignoreCase = true) &&
            !message.senderId.equals("user", ignoreCase = true)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp)
                .testTag("chat_message_${message.id}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(0.75.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, colors.hairline),
                        ),
                    ),
            )
            Row(
                modifier = Modifier
                    .widthIn(max = 264.dp)
                    .testTag("system_message_${message.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (showSystemAvatar) {
                    AgentAvatar(
                        mood = BuddyMood.IDLE,
                        size = 18.dp,
                        accentColor = speakerColor,
                        visorColor = speakerVisorColor,
                        avatarDataUrl = speakerAvatarDataUrl,
                        buddyShape = speakerShape,
                        animationSeed = speakerAnimationSeed,
                        showDisc = false,
                        animate = false,
                    )
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkMuted,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(0.75.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(colors.hairline, Color.Transparent),
                        ),
                    ),
            )
        }
    } else if (syntheticEvent != null) {
        SyntheticInternalEventRow(
            messageId = message.id,
            event = syntheticEvent,
        )
    } else if (interAgentRelay != null) {
        InterAgentRelayRow(
            messageId = message.id,
            relay = interAgentRelay,
            exactTimeLabel = exactTimeLabel,
            allAgents = allAgents.agents,
            onImageClick = onImageClickStable,
        )
    } else if (message.author == MessageAuthor.USER) {
        val effectiveOutboxStatus = message.outboxStatus ?: if (message.isPendingSend && !message.isSteer) OutboxStatus.PENDING else null
        val hasOutboxIndicator = effectiveOutboxStatus == OutboxStatus.PENDING || effectiveOutboxStatus == OutboxStatus.FAILED
        val isOutboxFailed = effectiveOutboxStatus == OutboxStatus.FAILED
        val reducedMotionUser = LocalReducedMotion.current
        // Organic 240ms ease-out send entrance strictly for newly sent user bubbles (0 overhead on history/scroll)
        val userEntranceProgress = if (animateSendEntrance && !reducedMotionUser) {
            val anim = remember(message.id) { Animatable(0f) }
            LaunchedEffect(message.id) {
                try {
                    anim.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = 240,
                            easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
                        ),
                    )
                } finally {
                    latestActions.onSendEntranceFinished(message.id)
                }
            }
            anim.value
        } else {
            if (animateSendEntrance) {
                SideEffect { latestActions.onSendEntranceFinished(message.id) }
            }
            1f
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (userEntranceProgress < 0.999f) {
                        Modifier.graphicsLayer {
                            val p = userEntranceProgress
                            alpha = (p / 0.72f).coerceIn(0f, 1f)
                            translationY = (1f - p) * 18.dp.toPx()
                            val s = 0.96f + 0.04f * p
                            scaleX = s
                            scaleY = s
                            transformOrigin = TransformOrigin(1f, 1f)
                        }
                    } else {
                        Modifier
                    },
                ),
            horizontalArrangement = Arrangement.End,
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
            if (hasOutboxIndicator) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(MintTouch.chip)
                            .clip(CircleShape)
                            .clickable(
                                onClickLabel = stringResource(
                                    if (isOutboxFailed) R.string.outbox_failed else R.string.outbox_queued,
                                ),
                                onClick = { latestActions.onOpenOutboxMenu(message.id) },
                            )
                            .testTag("outbox_status_${message.id}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isOutboxFailed) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(colors.danger),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PriorityHigh,
                                    contentDescription = stringResource(R.string.outbox_failed),
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = stringResource(R.string.outbox_queued),
                                tint = colors.inkDim,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                    if (isOutboxMenuOpen || outboxPopoverEverOpened) {
                        OutboxActionsPopover(
                            expanded = isOutboxMenuOpen,
                            isFailed = isOutboxFailed,
                            onDismiss = { latestActions.onDismissOutboxMenu(message.id) },
                            onRetry = { latestActions.onRetryOutbox(message.id) },
                            onEdit = { latestActions.onEditOutbox(message.id) },
                            onCancel = { latestActions.onCancelOutbox(message.id) },
                        )
                    }
                }
            }
            Box(
                modifier = if (effectiveOutboxStatus == OutboxStatus.PENDING) {
                    Modifier.graphicsLayer { alpha = 0.78f }
                } else {
                    Modifier
                },
            ) {
                val bubbleCoords = remember(message.id) { CoordRef() }
                val quotePillCoords = remember(message.id) { CoordRef() }
                fun openBubbleActionMenuFromChild(childCoords: LayoutCoordinates?, childOffset: Offset) {
                    val bCoords = bubbleCoords.value
                    pressPositionPx = if (
                        bCoords != null &&
                        childCoords != null &&
                        bCoords.isAttached &&
                        childCoords.isAttached
                    ) {
                        bCoords.localPositionOf(childCoords, childOffset)
                    } else {
                        childOffset
                    }
                    onOpenActionMenuStable()
                }
                Column(
                    modifier = Modifier
                        .widthIn(max = 310.dp)
                        .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp))
                        .background(colors.userBubble)
                        .onGloballyPositioned { bubbleCoords.value = it }
                        .pointerInput(message.id, hasCopyableContent) {
                            if (hasCopyableContent) {
                                detectTapGestures(
                                    onLongPress = { offset ->
                                        val bCoords = bubbleCoords.value
                                        val pCoords = quotePillCoords.value
                                        val insideQuotePill = bCoords != null &&
                                            pCoords != null &&
                                            bCoords.isAttached &&
                                            pCoords.isAttached &&
                                            bCoords.localBoundingBoxOf(pCoords, clipBounds = false).contains(offset)
                                        if (!insideQuotePill) {
                                            pressPositionPx = offset
                                            onOpenActionMenuStable()
                                        }
                                    },
                                )
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 11.dp)
                        .testTag("chat_message_${message.id}"),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val parsedKanban = remember(message.text) { KanbanMessageCodec.parse(message.text) }
                    val displayUserText = parsedKanban.bodyText
                    val hasInlineAttachmentRefs = remember(displayUserText, message.attachments) {
                        message.attachments.isNotEmpty() && InlineAttachmentMarkers.findTokens(displayUserText).isNotEmpty()
                    }
                    if (message.attachments.isNotEmpty()) {
                        MessageAttachmentsView(
                            attachments = message.attachments,
                            onImageClick = onImageClickStable,
                            onUserBubble = true,
                            showIndexBadges = hasInlineAttachmentRefs,
                        )
                    }
                    if (parsedKanban.cards.isNotEmpty()) {
                        SentKanbanCardsColumn(
                            cards = parsedKanban.cards,
                            onOpenKanbanTask = actions.onOpenKanbanTask,
                        )
                    }
                    val vn = message.voiceNote
                    if (vn != null) {
                        VoiceNoteBubbleContent(
                            messageId = message.id,
                            voiceNote = vn,
                            fallbackText = displayUserText,
                            playbackState = voicePlaybackState,
                            onTogglePlay = { latestActions.onToggleVoiceNotePlay(message.id, vn.localAudioPath) },
                            onSeek = { frac -> latestActions.onSeekVoiceNote(message.id, vn.localAudioPath, frac) },
                            onCycleSpeed = actions.onCycleVoiceNoteSpeed,
                            canLongPress = hasCopyableContent,
                            onLongPress = ::openBubbleActionMenuFromChild,
                        )
                    } else if (displayUserText.isNotBlank()) {
                        val parsedQuote = remember(displayUserText) { parseLeadingQuote(displayUserText) }
                        if (parsedQuote != null) {
                            val displayQuoteText = remember(parsedQuote.first) {
                                PreviewTextFormatter.stripMarkdown(parsedQuote.first)
                                    .ifBlank { parsedQuote.first }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = MintTouch.chip)
                                    .height(IntrinsicSize.Min)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.onUserBubble.copy(alpha = 0.08f))
                                    .onGloballyPositioned { quotePillCoords.value = it }
                                    .clickable(onClickLabel = stringResource(R.string.chat_jump_to_quoted)) {
                                        latestActions.onJumpToQuotedText(latestMessage, messageIndex, parsedQuote.first)
                                    }
                                    .padding(start = 8.dp, end = 8.dp, top = 7.dp, bottom = 7.dp)
                                    .testTag("quoted_message_pill"),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(2.5.dp)
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(colors.accent),
                                )
                                Text(
                                    text = displayQuoteText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onUserBubble.copy(alpha = 0.80f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    imageVector = Icons.Rounded.NorthEast,
                                    contentDescription = null,
                                    tint = colors.accent.copy(alpha = 0.85f),
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                            if (parsedQuote.second.isNotBlank()) {
                                UserBubbleTextWithInlineAttachments(
                                    text = parsedQuote.second,
                                    attachments = message.attachments,
                                    userBubbleLinkColor = userBubbleLinkColor,
                                    onImageClick = onImageClickStable,
                                    messageId = "${message.id}:quoted",
                                )
                            }
                        } else {
                            UserBubbleTextWithInlineAttachments(
                                text = displayUserText,
                                attachments = message.attachments,
                                userBubbleLinkColor = userBubbleLinkColor,
                                onImageClick = onImageClickStable,
                                messageId = message.id,
                            )
                        }
                    }
                }

                if ((isActionMenuOpen || actionPopoverEverOpened) && hasCopyableContent) {
                    EditorialMessagePopover(
                        expanded = isActionMenuOpen && hasCopyableContent,
                        pressPositionPx = pressPositionPx,
                        detectedLink = detectedLink,
                        onDismiss = onDismissActionMenuStable,
                        onCopyLink = onCopyLinkStable,
                        onCopy = onCopyMessageStable,
                        onSelect = onSelectMessageStable,
                        onQuote = onQuoteMessageStable,
                        onShare = onShareMessageStable,
                    )
                }
            }
            }

            if (!hasOutboxIndicator && (message.isSteer || exactTimeLabel.isNotBlank())) {
                Row(
                    modifier = Modifier.padding(end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (message.isSteer) {
                        Icon(
                            imageVector = Icons.Rounded.SubdirectoryArrowRight,
                            contentDescription = null,
                            tint = colors.inkDim,
                            modifier = Modifier.size(13.dp),
                        )
                        val steerStatusText = buildString {
                            append(stringResource(R.string.chat_steer_button))
                            if (message.isPendingSend) {
                                append(" · ")
                                append(stringResource(R.string.chat_steer_queued))
                            } else if (exactTimeLabel.isNotBlank()) {
                                append(" · ")
                                append(exactTimeLabel)
                            }
                        }
                        Text(
                            text = steerStatusText,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = colors.inkDim,
                            modifier = Modifier.testTag("steer_caption_${message.id}"),
                        )
                    } else if (exactTimeLabel.isNotBlank()) {
                        Text(
                            text = exactTimeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = colors.inkDim,
                        )
                    }
                }
            }
            }
        }
    } else {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(message.id, hasCopyableContent) {
                        if (hasCopyableContent) {
                            detectTapGestures(
                                onLongPress = { offset ->
                                    pressPositionPx = offset
                                    onOpenActionMenuStable()
                                },
                            )
                        }
                    }
                    .testTag("chat_message_${message.id}"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (message.isStreaming && liveStreams != null) {
                    LiveStreamingAgentTurnContent(
                        sessionId = sessionId,
                        message = message,
                        liveStreams = liveStreams,
                        showTurnHeader = showTurnHeader,
                        isGroupChat = isGroupChat,
                        speakerName = speakerName,
                        speakerColor = speakerColor,
                        speakerVisorColor = speakerVisorColor,
                        speakerShape = speakerShape,
                        speakerAvatarDataUrl = speakerAvatarDataUrl,
                        speakerAnimationSeed = speakerAnimationSeed,
                        fallbackToolLabel = activeToolLabel,
                        streamRepliesLive = streamRepliesLive,
                        showUsageMetrics = showUsageMetrics,
                        exactTimeLabel = exactTimeLabel,
                        onSpeakerHeaderClick = onSpeakerHeaderClickStable,
                        onImageClick = onImageClickStable,
                    )
                } else {
                    AgentTurnContent(
                        message = message,
                        effectiveText = message.text,
                        effectiveThinkingText = message.thinkingText,
                        effectiveToolLabel = activeToolLabel,
                        showTurnHeader = showTurnHeader,
                        isGroupChat = isGroupChat,
                        speakerName = speakerName,
                        speakerColor = speakerColor,
                        speakerVisorColor = speakerVisorColor,
                        speakerShape = speakerShape,
                        speakerAvatarDataUrl = speakerAvatarDataUrl,
                        speakerAnimationSeed = speakerAnimationSeed,
                        streamRepliesLive = streamRepliesLive,
                        showUsageMetrics = showUsageMetrics,
                        exactTimeLabel = exactTimeLabel,
                        onSpeakerHeaderClick = onSpeakerHeaderClickStable,
                        onImageClick = onImageClickStable,
                    )
                }
            }

            if ((isActionMenuOpen || actionPopoverEverOpened) && hasCopyableContent) {
                EditorialMessagePopover(
                    expanded = isActionMenuOpen && hasCopyableContent,
                    pressPositionPx = pressPositionPx,
                    detectedLink = detectedLink,
                    onDismiss = onDismissActionMenuStable,
                    onCopyLink = onCopyLinkStable,
                    onCopy = onCopyMessageStable,
                    onSelect = onSelectMessageStable,
                    onQuote = onQuoteMessageStable,
                    onShare = onShareMessageStable,
                )
            }
        }
    }
        }
    }
}

internal data class AgentStreamingUiState(
    val showInlineThinking: Boolean,
    val showActivityRow: Boolean,
    val isActivityRowActive: Boolean,
    val shouldRevealReply: Boolean,
    val hideStreamingDraft: Boolean,
    val effectiveAvatarMood: BuddyMood,
)

/**
 * Pure deterministic state resolver for an assistant turn's Thinking -> Speaking -> Settled handoff.
 * Guarantees that as soon as visible assistant text is revealed (or the turn completes), the 3-dot
 * Thinking indicator transitions cleanly out without ever lingering on 3 dots.
 */
internal fun resolveAgentStreamingUiState(
    isStreaming: Boolean,
    text: String,
    thinkingText: String?,
    toolSteps: List<ToolStep>,
    streamRepliesLive: Boolean,
): AgentStreamingUiState {
    val hasVisibleText = text.isNotBlank()
    val hasThinking = !thinkingText.isNullOrBlank()
    val hasTools = toolSteps.isNotEmpty()
    val hasRunningTool = toolSteps.any { it.isRunning }
    val hideStreamingDraft = !streamRepliesLive && isStreaming
    val shouldRevealReply = hasVisibleText && !hideStreamingDraft
    val showActivityRow = hasTools || hasThinking
    val isActivityRowActive = hasRunningTool || (isStreaming && !shouldRevealReply)
    val showInlineThinking = isStreaming && !shouldRevealReply && !showActivityRow
    val effectiveAvatarMood = when {
        !isStreaming -> BuddyMood.IDLE
        hasRunningTool -> BuddyMood.USING_TOOL
        shouldRevealReply -> BuddyMood.SPEAKING
        else -> BuddyMood.THINKING
    }
    return AgentStreamingUiState(
        showInlineThinking = showInlineThinking,
        showActivityRow = showActivityRow,
        isActivityRowActive = isActivityRowActive,
        shouldRevealReply = shouldRevealReply,
        hideStreamingDraft = hideStreamingDraft,
        effectiveAvatarMood = effectiveAvatarMood,
    )
}

@Composable
private fun LiveStreamingAgentTurnContent(
    sessionId: String,
    message: ChatMessage,
    liveStreams: StateFlow<Map<String, LiveStreamSnapshot>>,
    showTurnHeader: Boolean,
    isGroupChat: Boolean,
    speakerName: String,
    speakerColor: Color,
    speakerVisorColor: Color,
    speakerShape: BuddyShape,
    speakerAvatarDataUrl: String?,
    speakerAnimationSeed: String,
    fallbackToolLabel: String?,
    streamRepliesLive: Boolean,
    showUsageMetrics: Boolean,
    exactTimeLabel: String,
    onSpeakerHeaderClick: (() -> Unit)?,
    onImageClick: (String) -> Unit,
) {
    val initialOverlay = remember(liveStreams, sessionId, message.id) {
        liveStreams.value[sessionId]?.takeIf { it.messageId == message.id }
    }
    val liveOverlay by remember(liveStreams, sessionId, message.id) {
        liveStreams
            .map { map -> map[sessionId]?.takeIf { it.messageId == message.id } }
            .distinctUntilChanged()
    }.collectAsState(initial = initialOverlay)

    val effectiveText = if (liveOverlay != null && liveOverlay!!.text.length >= message.text.length) {
        liveOverlay!!.text
    } else {
        message.text
    }
    val effectiveThinkingText = message.thinkingText?.takeIf { it.isNotBlank() }
        ?: liveOverlay?.thinkingText?.takeIf { it.isNotBlank() }
    val effectiveToolLabel = liveOverlay?.activeToolLabel ?: fallbackToolLabel

    AgentTurnContent(
        message = message,
        effectiveText = effectiveText,
        effectiveThinkingText = effectiveThinkingText,
        effectiveToolLabel = effectiveToolLabel,
        showTurnHeader = showTurnHeader,
        isGroupChat = isGroupChat,
        speakerName = speakerName,
        speakerColor = speakerColor,
        speakerVisorColor = speakerVisorColor,
        speakerShape = speakerShape,
        speakerAvatarDataUrl = speakerAvatarDataUrl,
        speakerAnimationSeed = speakerAnimationSeed,
        streamRepliesLive = streamRepliesLive,
        showUsageMetrics = showUsageMetrics,
        exactTimeLabel = exactTimeLabel,
        onSpeakerHeaderClick = onSpeakerHeaderClick,
        onImageClick = onImageClick,
    )
}

@Composable
private fun AgentTurnContent(
    message: ChatMessage,
    effectiveText: String,
    effectiveThinkingText: String?,
    effectiveToolLabel: String?,
    showTurnHeader: Boolean,
    isGroupChat: Boolean,
    speakerName: String,
    speakerColor: Color,
    speakerVisorColor: Color,
    speakerShape: BuddyShape,
    speakerAvatarDataUrl: String?,
    speakerAnimationSeed: String,
    streamRepliesLive: Boolean,
    showUsageMetrics: Boolean,
    exactTimeLabel: String,
    onSpeakerHeaderClick: (() -> Unit)?,
    onImageClick: (String) -> Unit,
) {
    val colors = Tinta.colors
    val context = LocalContext.current
    val uiState = resolveAgentStreamingUiState(
        isStreaming = message.isStreaming,
        text = effectiveText,
        thinkingText = effectiveThinkingText,
        toolSteps = message.toolSteps,
        streamRepliesLive = streamRepliesLive,
    )

    if (showTurnHeader) {
        Row(
            modifier = Modifier
                .then(if (isGroupChat) Modifier.testTag("group_turn_header") else Modifier)
                .then(
                    if (onSpeakerHeaderClick != null) {
                        Modifier
                            .clip(RoundedCornerShape(MintShapes.sm))
                            .defaultMinSize(minHeight = MintTouch.chip)
                            .clickable(onClick = onSpeakerHeaderClick)
                            .padding(end = 8.dp, top = 2.dp, bottom = 2.dp)
                    } else {
                        Modifier
                    },
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AgentAvatar(
                mood = uiState.effectiveAvatarMood,
                size = 24.dp,
                accentColor = speakerColor,
                visorColor = speakerVisorColor,
                avatarDataUrl = speakerAvatarDataUrl,
                buddyShape = speakerShape,
                animationSeed = speakerAnimationSeed,
                showDisc = false,
                animate = message.isStreaming,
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

    val reducedMotion = LocalReducedMotion.current
    var wasHiddenStreaming by remember(message.id) { mutableStateOf(uiState.hideStreamingDraft) }
    SideEffect {
        if (uiState.hideStreamingDraft && !wasHiddenStreaming) {
            wasHiddenStreaming = true
        }
    }

    // Option 5 · Blur-to-Crisp Ink Settle when a completed reply transitions out of Thinking…
    // Skip Animatable + LaunchedEffect completely on settled historical messages for 120Hz scroll.
    val inkRevealValue = if (wasHiddenStreaming) {
        val inkReveal = remember(message.id) {
            Animatable(if (!reducedMotion) 0f else 1f)
        }
        LaunchedEffect(message.id, uiState.shouldRevealReply, wasHiddenStreaming, reducedMotion) {
            if (uiState.shouldRevealReply && wasHiddenStreaming) {
                try {
                    if (reducedMotion) {
                        inkReveal.snapTo(1f)
                    } else {
                        inkReveal.snapTo(0f)
                        inkReveal.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(
                                durationMillis = 360,
                                easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
                            ),
                        )
                    }
                } finally {
                    wasHiddenStreaming = false
                }
            }
        }
        inkReveal.value
    } else {
        1f
    }

    if (uiState.showInlineThinking) {
        // C1 Before first token (or while waiting for complete reply in non-streaming mode)
        val liveLabel = effectiveToolLabel?.let { stringResource(R.string.chat_status_using_tool, it) }
            ?: stringResource(R.string.chat_status_thinking)
        C1ThinkingInline(label = liveLabel)
    } else if (uiState.showActivityRow) {
        // C1 Quiet 1-line tool & reasoning summary expanding 1 single flat level (thin left rail)
        C1QuietActivityRow(
            messageId = message.id,
            thinkingText = effectiveThinkingText,
            toolSteps = message.toolSteps,
            isActive = uiState.isActivityRowActive,
            activeToolLabel = effectiveToolLabel,
            onImageClick = onImageClick,
        )
    }

    if (message.attachments.isNotEmpty()) {
        MessageAttachmentsView(
            attachments = message.attachments,
            onImageClick = onImageClick,
        )
    }

    if (uiState.shouldRevealReply) {
        val progress = inkRevealValue
        val settleModifier = if (progress < 0.999f) {
            val blurDp = ((1f - progress) * 7f).dp
            val fadeAlpha = (progress / 0.82f).coerceIn(0f, 1f)
            val scale = 0.985f + 0.015f * progress
            Modifier
                .fillMaxWidth()
                .then(
                    if (blurDp > 0.05.dp) {
                        Modifier.blur(blurDp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                    } else {
                        Modifier
                    },
                )
                .graphicsLayer {
                    alpha = fadeAlpha
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0f, 0f)
                    translationY = (1f - progress) * 4.dp.toPx()
                }
        } else {
            Modifier.fillMaxWidth()
        }
        val parsedAssistantTag = remember(effectiveText) {
            if (effectiveText.startsWith('[')) SystemTagParser.parse(effectiveText) else null
        }
        val renderedAssistantMarkdown = parsedAssistantTag?.bodyMarkdown ?: effectiveText
        Column(
            modifier = settleModifier,
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (parsedAssistantTag != null) {
                D2SystemTagEyebrow(
                    header = parsedAssistantTag,
                    onDarkBubble = false,
                )
            }
            RichMarkdown(
                markdown = renderedAssistantMarkdown,
                modifier = Modifier.fillMaxWidth(),
                textColor = colors.ink,
                onImageClick = onImageClick,
                isStreaming = message.isStreaming,
                cacheMessageId = message.id,
            )
        }
    }

    if (!message.isStreaming) {
        val usageText = remember(message.usage, showUsageMetrics, context) {
            if (showUsageMetrics) {
                message.usage?.let { formatMessageUsageCaption(context, it) }
            } else {
                null
            }
        }
        if (exactTimeLabel.isNotBlank() || !usageText.isNullOrBlank()) {
            val metaAlpha = if (inkRevealValue < 0.999f) {
                ((inkRevealValue - 0.32f) / 0.68f).coerceIn(0f, 1f)
            } else {
                1f
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (metaAlpha < 0.999f) Modifier.graphicsLayer { alpha = metaAlpha }
                        else Modifier,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (exactTimeLabel.isNotBlank()) {
                    Text(
                        text = exactTimeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = colors.inkDim,
                    )
                }
                if (!usageText.isNullOrBlank()) {
                    Text(
                        text = usageText,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = colors.inkMuted,
                        modifier = Modifier.testTag("message_usage_${message.id}"),
                    )
                }
            }
        }
    }
}

private val PRIMARY_URL_REGEX = Regex("""https?://[^\s<>()\[\]"'`]+""")

private fun extractPrimaryLink(text: String): String? {
    val raw = PRIMARY_URL_REGEX.find(text)?.value ?: return null
    return raw.trimEnd('.', ',', ';', ':', '!', '?', ')', ']', '}')
}

private fun shortenLinkLabel(url: String): String {
    val noScheme = url.removePrefix("https://").removePrefix("http://")
    return if (noScheme.length <= 26) noScheme else "${noScheme.take(25)}…"
}

/**
 * Option C (Refined): Ultra-flat Editorial Contextual Popover anchored at the press position.
 * No internal dividers, no "Detected link" header — detected URLs appear cleanly in accent blue.
 */
@Composable
private fun EditorialMessagePopover(
    expanded: Boolean,
    pressPositionPx: Offset,
    detectedLink: String?,
    onDismiss: () -> Unit,
    onCopyLink: (String) -> Unit,
    onCopy: () -> Unit,
    onSelect: () -> Unit,
    onQuote: () -> Unit,
    onShare: () -> Unit,
) {
    var mounted by remember { mutableStateOf(expanded) }
    val enterAnim = remember { Animatable(0f) }
    LaunchedEffect(expanded) {
        if (expanded) {
            mounted = true
            enterAnim.animateTo(
                1f,
                spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow),
            )
        } else if (mounted) {
            enterAnim.animateTo(0f, tween(durationMillis = 120))
            mounted = false
        }
    }
    if (!mounted) return
    val colors = Tinta.colors
    val density = LocalDensity.current
    val linkTint = colors.accent
    val marginPx = with(density) { 12.dp.roundToPx() }
    val gapPx = with(density) { 10.dp.roundToPx() }
    val fingerGapPx = with(density) { 14.dp.roundToPx() }
    val shortBubbleMaxPx = with(density) { 140.dp.roundToPx() }
    val topSafePx = with(density) { 64.dp.roundToPx() }
    val bottomSafePx = with(density) { 24.dp.roundToPx() }
    var opensUpward by remember(pressPositionPx) { mutableStateOf(true) }

    val positionProvider = remember(pressPositionPx, marginPx, gapPx, fingerGapPx, shortBubbleMaxPx, topSafePx, bottomSafePx) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                val fingerX = anchorBounds.left + pressPositionPx.x.roundToInt()
                val fingerY = anchorBounds.top + pressPositionPx.y.roundToInt()
                val maxX = (windowSize.width - popupContentSize.width - marginPx)
                    .coerceAtLeast(marginPx)
                val x = (fingerX - popupContentSize.width / 2).coerceIn(marginPx, maxX)
                val maxY = (windowSize.height - popupContentSize.height - bottomSafePx)
                    .coerceAtLeast(topSafePx)

                // Ergonomic hybrid placement:
                // - Short bubbles (<= 140 dp): clear the bubble right next to the user's thumb.
                // - Medium/tall bubbles: anchor directly at the user's finger so the menu blooms
                //   right under thumb reach instead of flying 350 dp away to the top of the screen.
                val y = if (anchorBounds.height <= shortBubbleMaxPx) {
                    val aboveBubbleY = anchorBounds.top - popupContentSize.height - gapPx
                    val belowBubbleY = anchorBounds.bottom + gapPx
                    when {
                        aboveBubbleY >= topSafePx -> {
                            opensUpward = true
                            aboveBubbleY
                        }
                        belowBubbleY + popupContentSize.height <= windowSize.height - bottomSafePx -> {
                            opensUpward = false
                            belowBubbleY
                        }
                        else -> {
                            opensUpward = true
                            (fingerY - popupContentSize.height - fingerGapPx).coerceIn(topSafePx, maxY)
                        }
                    }
                } else {
                    val aboveFingerY = fingerY - popupContentSize.height - fingerGapPx
                    val belowFingerY = fingerY + fingerGapPx
                    when {
                        aboveFingerY >= topSafePx -> {
                            opensUpward = true
                            aboveFingerY
                        }
                        belowFingerY + popupContentSize.height <= windowSize.height - bottomSafePx -> {
                            opensUpward = false
                            belowFingerY
                        }
                        else -> {
                            opensUpward = true
                            aboveFingerY.coerceIn(topSafePx, maxY)
                        }
                    }
                }
                return IntOffset(x, y)
            }
        }
    }

    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Surface(
            color = colors.surfaceElevated,
            shape = RoundedCornerShape(18.dp),
            shadowElevation = 10.dp,
            tonalElevation = 0.dp,
            modifier = Modifier
                .widthIn(min = 212.dp, max = 252.dp)
                .graphicsLayer {
                    val p = enterAnim.value
                    alpha = p.coerceIn(0f, 1f)
                    val s = 0.91f + 0.09f * p
                    scaleX = s
                    scaleY = s
                    translationY = if (opensUpward) (1f - p) * 10f else (1f - p) * -10f
                    transformOrigin = TransformOrigin(0.5f, if (opensUpward) 1f else 0f)
                }
                .testTag("message_context_popover"),
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                if (!detectedLink.isNullOrBlank()) {
                    EditorialPopoverRow(
                        label = shortenLinkLabel(detectedLink),
                        icon = Icons.Rounded.ContentCopy,
                        tint = linkTint,
                        isMonospace = true,
                        testTag = "popover_copy_link",
                        onClick = { onCopyLink(detectedLink) },
                    )
                }
                EditorialPopoverRow(
                    label = stringResource(R.string.action_copy),
                    icon = Icons.Rounded.ContentCopy,
                    tint = colors.ink,
                    testTag = "popover_copy",
                    onClick = onCopy,
                )
                EditorialPopoverRow(
                    label = stringResource(R.string.action_select),
                    icon = Icons.Rounded.TextFields,
                    tint = colors.ink,
                    testTag = "popover_select",
                    onClick = onSelect,
                )
                EditorialPopoverRow(
                    label = stringResource(R.string.action_quote),
                    icon = Icons.AutoMirrored.Rounded.Reply,
                    tint = colors.ink,
                    testTag = "popover_quote",
                    onClick = onQuote,
                )
                EditorialPopoverRow(
                    label = stringResource(R.string.action_share),
                    icon = Icons.Rounded.Share,
                    tint = colors.ink,
                    testTag = "popover_share",
                    onClick = onShare,
                )
            }
        }
    }
}

@Composable
private fun OutboxActionsPopover(
    expanded: Boolean,
    isFailed: Boolean,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onEdit: () -> Unit,
    onCancel: () -> Unit,
) {
    if (!expanded) return
    val colors = Tinta.colors
    Popup(
        alignment = Alignment.TopEnd,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Surface(
            color = colors.surfaceElevated,
            shape = RoundedCornerShape(14.dp),
            shadowElevation = 8.dp,
            tonalElevation = 0.dp,
            modifier = Modifier
                .widthIn(min = 188.dp, max = 232.dp)
                .testTag("outbox_actions_popover"),
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                EditorialPopoverRow(
                    label = stringResource(R.string.outbox_action_retry),
                    icon = Icons.Rounded.Refresh,
                    tint = colors.ink,
                    testTag = "outbox_retry_button",
                    onClick = onRetry,
                )
                EditorialPopoverRow(
                    label = stringResource(R.string.outbox_action_edit),
                    icon = Icons.Rounded.Edit,
                    tint = colors.ink,
                    testTag = "outbox_edit_button",
                    onClick = onEdit,
                )
                EditorialPopoverRow(
                    label = stringResource(
                        if (isFailed) R.string.outbox_action_delete else R.string.outbox_action_cancel,
                    ),
                    icon = Icons.Rounded.DeleteOutline,
                    tint = colors.danger,
                    testTag = "outbox_cancel_button",
                    onClick = onCancel,
                )
            }
        }
    }
}

@Composable
private fun EditorialPopoverRow(
    label: String,
    icon: ImageVector,
    tint: Color,
    isMonospace: Boolean = false,
    testTag: String,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = MintTouch.chip)
            .tactilePress(interaction, 0.97f)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = if (isMonospace) {
                HermesMonoStyle.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
            } else {
                MaterialTheme.typography.bodyMedium
            },
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
        )
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint.copy(alpha = 0.85f),
            modifier = Modifier.size(16.dp),
        )
    }
}

/**
 * Option C Stage 2: Distraction-free Editorial Select Overlay.
 * Users can natively drag-select any fragment and either Copy or Quote that exact snippet.
 */
@Composable
private fun MessageSelectOverlay(
    message: ChatMessage,
    onCopyText: (String) -> Unit,
    onQuoteText: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = Tinta.colors
    val density = LocalDensity.current
    val accentSky = colors.accent
    val fullText = message.text
    var textFieldValue by remember(message.id, fullText) {
        mutableStateOf(TextFieldValue(fullText))
    }

    // Belt-and-suspenders no-op legacy TextToolbar so Android's system ActionMode never appears
    val silentLegacyToolbar = remember {
        object : TextToolbar {
            override val status: TextToolbarStatus = TextToolbarStatus.Hidden
            override fun showMenu(
                rect: Rect,
                onCopyRequested: (() -> Unit)?,
                onPasteRequested: (() -> Unit)?,
                onCutRequested: (() -> Unit)?,
                onSelectAllRequested: (() -> Unit)?,
            ) = Unit
            override fun hide() = Unit
        }
    }

    val hasSelection = !textFieldValue.selection.collapsed
    val selectedFragment = if (hasSelection) {
        fullText.substring(
            textFieldValue.selection.min.coerceIn(0, fullText.length),
            textFieldValue.selection.max.coerceIn(0, fullText.length),
        ).trim()
    } else {
        ""
    }
    val effectiveText = selectedFragment.ifEmpty { fullText }
    val latestHasSelection by rememberUpdatedState(hasSelection)
    val latestEffectiveText by rememberUpdatedState(effectiveText)
    val latestOnCopyText by rememberUpdatedState(onCopyText)
    val latestOnQuoteText by rememberUpdatedState(onQuoteText)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .testTag("message_select_overlay"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    WindowInsets.statusBars.union(
                        WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                    ),
                )
                .navigationBarsPadding(),
        ) {
            // Flat minimalist header: Cancel on left, plain Copy & Quote on right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 54.dp)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkMuted,
                    modifier = Modifier
                        .defaultMinSize(minHeight = MintTouch.chip)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 6.dp, vertical = 10.dp)
                        .testTag("select_cancel_button"),
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .defaultMinSize(minHeight = MintTouch.chip)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onCopyText(effectiveText) }
                            .padding(horizontal = 6.dp, vertical = 10.dp)
                            .testTag("select_copy_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = stringResource(R.string.cd_copy),
                            tint = accentSky,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.action_copy),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = accentSky,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .defaultMinSize(minHeight = MintTouch.chip)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onQuoteText(effectiveText) }
                            .padding(horizontal = 6.dp, vertical = 10.dp)
                            .testTag("select_quote_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Reply,
                            contentDescription = stringResource(R.string.cd_quote),
                            tint = colors.ink,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.action_quote),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.ink,
                        )
                    }
                }
            }

            HorizontalDivider(color = colors.hairline, thickness = 0.75.dp)

            // Custom public Compose 1.13+ TextContextMenuProvider replacing Android's system ActionMode
            var activeMenuDataProvider by remember(message.id) { mutableStateOf<TextContextMenuDataProvider?>(null) }
            var activeMenuContinuation by remember(message.id) { mutableStateOf<CancellableContinuation<Unit>?>(null) }
            var textContainerCoords by remember(message.id) { mutableStateOf<LayoutCoordinates?>(null) }

            fun dismissSelectionMenu() {
                activeMenuDataProvider = null
                activeMenuContinuation?.takeIf { it.isActive }?.resumeWith(Result.success(Unit))
                activeMenuContinuation = null
            }

            val customContextMenuProvider = remember(message.id) {
                object : TextContextMenuProvider {
                    override suspend fun showTextContextMenu(dataProvider: TextContextMenuDataProvider) {
                        try {
                            suspendCancellableCoroutine<Unit> { cont ->
                                activeMenuContinuation?.takeIf { it.isActive }?.cancel()
                                activeMenuContinuation = cont
                                activeMenuDataProvider = dataProvider
                                cont.invokeOnCancellation {
                                    if (activeMenuDataProvider === dataProvider) {
                                        activeMenuDataProvider = null
                                        activeMenuContinuation = null
                                    }
                                }
                            }
                        } finally {
                            if (activeMenuDataProvider === dataProvider) {
                                activeMenuDataProvider = null
                                activeMenuContinuation = null
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onGloballyPositioned { textContainerCoords = it },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 22.dp, vertical = 22.dp),
                ) {
                    CompositionLocalProvider(
                        LocalTextContextMenuToolbarProvider provides customContextMenuProvider,
                        LocalTextContextMenuDropdownProvider provides customContextMenuProvider,
                        LocalTextToolbar provides silentLegacyToolbar,
                    ) {
                        BasicTextField(
                            value = textFieldValue,
                            onValueChange = { next ->
                                textFieldValue = textFieldValue.copy(selection = next.selection)
                                if (next.selection.collapsed) {
                                    dismissSelectionMenu()
                                }
                            },
                            readOnly = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = colors.ink,
                                fontSize = 16.sp,
                                lineHeight = 25.sp,
                            ),
                            cursorBrush = SolidColor(accentSky),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("message_select_field"),
                        )
                    }
                }

                val dataProvider = activeMenuDataProvider
                if (dataProvider != null && latestHasSelection) {
                    val marginPx = with(density) { 12.dp.roundToPx() }
                    val gapAbovePx = with(density) { 14.dp.roundToPx() }
                    val gapBelowHandlesPx = with(density) { 32.dp.roundToPx() }
                    val positionProvider = remember(dataProvider, marginPx, gapAbovePx, gapBelowHandlesPx) {
                        object : PopupPositionProvider {
                            override fun calculatePosition(
                                anchorBounds: IntRect,
                                windowSize: IntSize,
                                layoutDirection: LayoutDirection,
                                popupContentSize: IntSize,
                            ): IntOffset {
                                val coords = textContainerCoords
                                val selectionBounds = if (coords != null && coords.isAttached) {
                                    dataProvider.contentBounds(coords)
                                } else {
                                    Rect.Zero
                                }
                                val windowLeft = anchorBounds.left + selectionBounds.left.roundToInt()
                                val windowRight = anchorBounds.left + selectionBounds.right.roundToInt()
                                val windowTop = anchorBounds.top + selectionBounds.top.roundToInt()
                                val windowBottom = anchorBounds.top + selectionBounds.bottom.roundToInt()
                                val centerX = (windowLeft + windowRight) / 2
                                val maxX = (windowSize.width - popupContentSize.width - marginPx)
                                    .coerceAtLeast(marginPx)
                                val x = (centerX - popupContentSize.width / 2).coerceIn(marginPx, maxX)
                                val aboveY = windowTop - popupContentSize.height - gapAbovePx
                                val minY = anchorBounds.top + marginPx
                                val maxY = (windowSize.height - popupContentSize.height - marginPx)
                                    .coerceAtLeast(minY)
                                val y = if (aboveY >= minY) {
                                    aboveY
                                } else {
                                    (windowBottom + gapBelowHandlesPx).coerceIn(minY, maxY)
                                }
                                return IntOffset(x, y)
                            }
                        }
                    }

                    Popup(
                        popupPositionProvider = positionProvider,
                        onDismissRequest = { dismissSelectionMenu() },
                        properties = PopupProperties(focusable = false),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = colors.surfaceElevated,
                            shadowElevation = 8.dp,
                            modifier = Modifier.testTag("select_floating_popup"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            dismissSelectionMenu()
                                            latestOnCopyText(latestEffectiveText)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                        .testTag("select_popup_copy"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = stringResource(R.string.cd_copy),
                                        tint = accentSky,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.action_copy),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = accentSky,
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            dismissSelectionMenu()
                                            latestOnQuoteText(latestEffectiveText)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                        .testTag("select_popup_quote"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Reply,
                                        contentDescription = stringResource(R.string.cd_quote),
                                        tint = colors.ink,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.action_quote),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.ink,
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

@Composable
private fun VoiceNoteBubbleContent(
    messageId: String,
    voiceNote: VoiceNoteData,
    fallbackText: String = "",
    playbackState: VoiceNotePlaybackState,
    onTogglePlay: () -> Unit,
    onSeek: (Float) -> Unit,
    onCycleSpeed: () -> Unit,
    canLongPress: Boolean = false,
    onLongPress: (LayoutCoordinates?, Offset) -> Unit = { _, _ -> },
) {
    val colors = Tinta.colors
    val context = LocalContext.current
    val view = LocalView.current
    val latestOnSeek by rememberUpdatedState(onSeek)
    val latestOnLongPress by rememberUpdatedState(onLongPress)
    val isActive = playbackState.activeMessageId == messageId
    val isPlaying = isActive && playbackState.isPlaying
    val progress = if (isActive) playbackState.progress else 0f
    var showFullTranscript by remember(messageId) { mutableStateOf(false) }

    val bars = remember(voiceNote.waveformBars) {
        if (voiceNote.waveformBars.isEmpty()) List(32) { 0.35f } else voiceNote.waveformBars
    }
    val shownSeconds = if (isActive && playbackState.durationMs > 0) {
        (playbackState.currentPositionMs / 1000).coerceAtLeast(0)
    } else {
        voiceNote.durationSeconds
    }
    val durationLabel = String.format("%d:%02d", shownSeconds / 60, shownSeconds % 60)
    val speedLabel = when (playbackState.speed) {
        1.5f -> "1.5x"
        2.0f -> "2x"
        else -> "1x"
    }

    Column(
        modifier = Modifier
            .widthIn(min = 216.dp, max = 278.dp)
            .testTag("voice_note_bubble"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val playInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(MintTouch.icon)
                    .tactilePress(playInteraction, 0.90f)
                    .clip(CircleShape)
                    .background(colors.onUserBubble)
                    .clickable(interactionSource = playInteraction, indication = null) {
                        MintHaptics.tap(view)
                        onTogglePlay()
                    }
                    .testTag("voice_note_play_button"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(if (isPlaying) R.string.chat_voice_pause else R.string.chat_voice_play),
                    tint = colors.userBubble,
                    modifier = Modifier.size(20.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                var waveformWidthPx by remember { mutableIntStateOf(1) }
                val waveformCoords = remember(messageId) { CoordRef() }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .onSizeChanged { waveformWidthPx = it.width.coerceAtLeast(1) }
                        .onGloballyPositioned { waveformCoords.value = it }
                        .pointerInput(messageId, canLongPress) {
                            detectTapGestures(
                                onTap = { offset ->
                                    val frac = (offset.x / waveformWidthPx.toFloat()).coerceIn(0f, 1f)
                                    MintHaptics.tick(view)
                                    latestOnSeek(frac)
                                },
                                onLongPress = if (canLongPress) {
                                    { offset -> latestOnLongPress(waveformCoords.value, offset) }
                                } else {
                                    null
                                },
                            )
                        }
                        .pointerInput(messageId) {
                            detectHorizontalDragGestures { change, _ ->
                                change.consume()
                                val frac = (change.position.x / waveformWidthPx.toFloat()).coerceIn(0f, 1f)
                                latestOnSeek(frac)
                            }
                        }
                        .testTag("voice_note_waveform"),
                ) {
                    val count = bars.size
                    val spacing = size.width / count.toFloat()
                    val barW = (spacing * 0.42f).coerceIn(1.5.dp.toPx(), 2.2.dp.toPx())
                    val minH = 3.dp.toPx()
                    val maxH = size.height * 0.92f
                    val centerY = size.height / 2f
                    val activeBarIdx = (progress * count).toInt()
                    for (i in 0 until count) {
                        val amp = bars[i].coerceIn(0.10f, 1f)
                        val h = minH + (maxH - minH) * amp
                        val x = i * spacing + (spacing - barW) / 2f
                        val played = isActive && i <= activeBarIdx
                        drawRoundRect(
                            color = if (played) colors.onUserBubble else colors.onUserBubble.copy(alpha = 0.34f),
                            topLeft = Offset(x, centerY - h / 2f),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = durationLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = colors.onUserBubble.copy(alpha = 0.72f),
                    )
                    if (isActive || isPlaying) {
                        Text(
                            text = speedLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = colors.onUserBubble,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.onUserBubble.copy(alpha = 0.16f))
                                .clickable {
                                    MintHaptics.tick(view)
                                    onCycleSpeed()
                                }
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                                .testTag("voice_note_speed_chip"),
                        )
                    }
                }
            }
        }

        val resolvedTranscript = voiceNote.transcript?.takeIf { it.isNotBlank() }
            ?: fallbackText.takeIf { it.isNotBlank() }
        if (voiceNote.isTranscribing) {
            Text(
                text = stringResource(R.string.chat_voice_transcribing),
                style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
                color = colors.onUserBubble.copy(alpha = 0.68f),
                modifier = Modifier.padding(bottom = 2.dp),
            )
        } else if (!resolvedTranscript.isNullOrBlank()) {
            val activeSearchHighlight = LocalSearchHighlightQuery.current
            val styledTranscript = remember(resolvedTranscript, activeSearchHighlight, colors.accent, colors.isDark) {
                applySearchHighlight(
                    base = AnnotatedString(resolvedTranscript),
                    query = activeSearchHighlight,
                    accent = colors.accent,
                    isDark = colors.isDark,
                )
            }
            val transcriptCoords = remember(messageId) { CoordRef() }
            val toggleTranscriptLabel = stringResource(
                if (showFullTranscript) R.string.chat_voice_collapse_transcript else R.string.chat_voice_expand_transcript,
            )
            Text(
                text = styledTranscript,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontStyle = FontStyle.Italic,
                    lineHeight = 19.sp,
                ),
                color = colors.onUserBubble.copy(alpha = 0.86f),
                maxLines = if (showFullTranscript) Int.MAX_VALUE else 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .onGloballyPositioned { transcriptCoords.value = it }
                    .pointerInput(messageId, canLongPress) {
                        detectTapGestures(
                            onTap = { showFullTranscript = !showFullTranscript },
                            onLongPress = if (canLongPress) {
                                { offset -> latestOnLongPress(transcriptCoords.value, offset) }
                            } else {
                                null
                            },
                        )
                    }
                    .semantics {
                        onClick(label = toggleTranscriptLabel) {
                            showFullTranscript = !showFullTranscript
                            true
                        }
                    }
                    .padding(horizontal = 2.dp, vertical = 3.dp)
                    .testTag("voice_note_transcript"),
            )
        }
    }
}

@Composable
private fun MessageAttachmentsView(
    attachments: List<ChatAttachment>,
    onImageClick: (String) -> Unit = {},
    onUserBubble: Boolean = false,
    showIndexBadges: Boolean = false,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = Tinta.colors
    val bridge = LocalServerMediaBridge.current
    val scope = rememberCoroutineScope()
    val chipBg = if (onUserBubble) colors.onUserBubble.copy(alpha = 0.12f) else colors.surface
    val chipInk = if (onUserBubble) colors.onUserBubble else colors.ink
    val chipIconTint = if (onUserBubble) colors.onUserBubble.copy(alpha = 0.78f) else colors.inkSecondary

    val indexByAttId = remember(attachments) {
        attachments.mapIndexed { idx, att -> att.id to (idx + 1) }.toMap()
    }
    val imageAttachments = remember(attachments) {
        attachments.filter { it.isImage && !(it.previewUri ?: it.stagedServerPath).isNullOrBlank() }
    }
    val fileAttachments = remember(attachments) {
        attachments.filter { !it.isImage || (it.previewUri ?: it.stagedServerPath).isNullOrBlank() }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (imageAttachments.size == 1) {
            val att = imageAttachments[0]
            val modelSource = (att.previewUri ?: att.stagedServerPath)!!
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(RoundedCornerShape(MintShapes.md))
                    .clickable { onImageClick(modelSource) },
            ) {
                AsyncImage(
                    model = rememberCoilImageModel(modelSource),
                    contentDescription = att.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                if (showIndexBadges) {
                    val badgeNum = indexByAttId[att.id] ?: 1
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(Color(0xCC111111)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = badgeNum.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = Color.White,
                        )
                    }
                }
            }
        } else if (imageAttachments.size > 1) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(min = 216.dp)
                    .testTag("attachments_photo_grid"),
            ) {
                imageAttachments.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        rowItems.forEach { att ->
                            val modelSource = (att.previewUri ?: att.stagedServerPath)!!
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 108.dp, max = 128.dp)
                                    .height(126.dp)
                                    .clip(RoundedCornerShape(MintShapes.sm))
                                    .clickable { onImageClick(modelSource) },
                            ) {
                                AsyncImage(
                                    model = rememberCoilImageModel(modelSource),
                                    contentDescription = att.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                if (showIndexBadges) {
                                    val badgeNum = indexByAttId[att.id] ?: 1
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(6.dp)
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xCC111111)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = badgeNum.toString(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = Color.White,
                                        )
                                    }
                                }
                            }
                        }
                        if (rowItems.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        fileAttachments.forEach { att ->
            Row(
                modifier = Modifier
                    .defaultMinSize(minHeight = MintTouch.chip)
                    .clip(RoundedCornerShape(MintShapes.sm))
                    .background(chipBg)
                    .clickable {
                        MintHaptics.tap(view)
                        openAttachmentExternal(
                            context = context,
                            attachment = att,
                            bridge = bridge,
                            scope = scope,
                        )
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (showIndexBadges) {
                    val badgeNum = indexByAttId[att.id] ?: 1
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(chipInk.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = badgeNum.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = chipInk,
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.Description,
                    contentDescription = stringResource(R.string.media_open_file),
                    tint = chipIconTint,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = att.name,
                    style = MaterialTheme.typography.labelSmall,
                    color = chipInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun openAttachmentExternal(
    context: Context,
    attachment: ChatAttachment,
    bridge: dev.hermes.android.ui.components.ServerMediaBridge?,
    scope: kotlinx.coroutines.CoroutineScope,
) {
    val mime = attachment.mimeType.ifBlank { "*/*" }
    val localPath = attachment.localFilePath?.takeIf { it.isNotBlank() }
    val localFile = localPath?.let { File(it) }?.takeIf { it.isFile }
    if (localFile != null) {
        runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                localFile,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, attachment.name))
        }
        return
    }
    val preview = attachment.previewUri?.takeIf { it.isNotBlank() }
    if (preview != null) {
        runCatching {
            val parsed = Uri.parse(preview)
            val targetUri = if (parsed.scheme == "file" && parsed.path != null) {
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    File(parsed.path!!),
                )
            } else {
                parsed
            }
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(targetUri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, attachment.name))
        }
        return
    }
    val serverPath = attachment.stagedServerPath?.takeIf { it.isNotBlank() } ?: return
    if (bridge != null) {
        scope.launch {
            bridge.fetchBytes(serverPath, false).onSuccess { (bytes, fetchedMime) ->
                val sharedFile = withContext(Dispatchers.IO) {
                    val dir = File(context.cacheDir, "shared_media").apply { mkdirs() }
                    val safeName = attachment.name.ifBlank { "attachment.bin" }
                        .replace(Regex("[^A-Za-z0-9._-]"), "_")
                    File(dir, safeName).apply { writeBytes(bytes) }
                }
                runCatching {
                    val uri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        sharedFile,
                    )
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, fetchedMime.ifBlank { mime })
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(Intent.createChooser(intent, attachment.name))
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
private sealed interface DisplayToolEntry {
    data class Single(val step: ToolStep) : DisplayToolEntry
    data class CoalescedReadFile(val steps: List<ToolStep>) : DisplayToolEntry
}

private fun coalesceToolSteps(steps: List<ToolStep>): List<DisplayToolEntry> {
    if (steps.isEmpty()) return emptyList()
    val result = mutableListOf<DisplayToolEntry>()
    var i = 0
    while (i < steps.size) {
        val current = steps[i]
        if (current.name.equals("read_file", ignoreCase = true) &&
            current.inlineDiff.isNullOrBlank() &&
            current.imagePath.isNullOrBlank()
        ) {
            val run = mutableListOf(current)
            var j = i + 1
            while (j < steps.size &&
                steps[j].name.equals("read_file", ignoreCase = true) &&
                steps[j].inlineDiff.isNullOrBlank() &&
                steps[j].imagePath.isNullOrBlank()
            ) {
                run.add(steps[j])
                j++
            }
            if (run.size > 1) {
                result.add(DisplayToolEntry.CoalescedReadFile(run))
            } else {
                result.add(DisplayToolEntry.Single(current))
            }
            i = j
        } else {
            result.add(DisplayToolEntry.Single(current))
            i++
        }
    }
    return result
}

@Composable
private fun InterAgentRelayRow(
    messageId: String,
    relay: InterAgentRelayMessage,
    exactTimeLabel: String,
    allAgents: List<AgentProfile>,
    onImageClick: (String) -> Unit,
) {
    val colors = Tinta.colors
    val view = LocalView.current
    var expanded by rememberSaveable("relay_$messageId") { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = tween(180),
        label = "inter-agent-relay-chevron",
    )
    val matchedSender = remember(relay.senderHandle, relay.senderName, allAgents) {
        val handle = relay.senderHandle?.lowercase()
        val nameLower = relay.senderName.lowercase()
        allAgents.firstOrNull { ag ->
            (handle != null && (ag.id.equals(handle, ignoreCase = true) || ag.displayName.equals(handle, ignoreCase = true))) ||
                ag.displayName.equals(nameLower, ignoreCase = true) ||
                ag.id.equals(nameLower, ignoreCase = true)
        }
    }
    val senderAccent = Color(matchedSender?.accentHex ?: 0xFF818CF8L)
    val senderShape = matchedSender?.buddyShape ?: BuddyShape.defaultFor(relay.senderHandle ?: relay.senderName)
    val notePrefix = stringResource(R.string.chat_inter_agent_note_from, relay.senderName)
    val summaryText = remember(notePrefix, relay.previewLine) {
        if (relay.previewLine.isNotBlank()) "$notePrefix · ${relay.previewLine}" else notePrefix
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("inter_agent_relay_row_$messageId"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier
                .defaultMinSize(minHeight = MintTouch.chip)
                .clip(RoundedCornerShape(8.dp))
                .clickable {
                    MintHaptics.tick(view)
                    expanded = !expanded
                }
                .padding(vertical = 3.dp)
                .testTag("inter_agent_relay_toggle_$messageId"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AgentAvatar(
                mood = BuddyMood.IDLE,
                size = 18.dp,
                accentColor = senderAccent,
                avatarDataUrl = matchedSender?.avatarDataUrl,
                buddyShape = senderShape,
                animationSeed = "relay-${matchedSender?.id ?: relay.senderName}",
            )
            Text(
                text = summaryText,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = stringResource(
                    if (expanded) R.string.chat_hide_details else R.string.chat_show_details,
                ),
                tint = colors.inkMuted,
                modifier = Modifier
                    .size(16.dp)
                    .graphicsLayer { rotationZ = chevronRotation },
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(
                animationSpec = tween(220, easing = FastOutSlowInEasing),
                expandFrom = Alignment.Top,
            ) + fadeIn(tween(180)),
            exit = shrinkVertically(
                animationSpec = tween(180, easing = FastOutSlowInEasing),
                shrinkTowards = Alignment.Top,
            ) + fadeOut(tween(130)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .padding(start = 4.dp, top = 2.dp, bottom = 4.dp)
                    .testTag("inter_agent_relay_details_$messageId"),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(senderAccent.copy(alpha = 0.72f)),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    RichMarkdown(
                        markdown = relay.bodyMarkdown,
                        modifier = Modifier.fillMaxWidth(),
                        textColor = colors.inkSecondary,
                        onImageClick = onImageClick,
                        cacheMessageId = "$messageId:relay",
                    )
                    val footerMeta = buildList {
                        if (relay.noReplyNeeded) add(stringResource(R.string.chat_inter_agent_no_reply))
                        if (exactTimeLabel.isNotBlank()) add(exactTimeLabel)
                    }.joinToString(" · ")
                    if (footerMeta.isNotBlank()) {
                        Text(
                            text = footerMeta,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = colors.inkDim,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KanbanNotificationPill(
    messageId: String,
    notification: KanbanTaskNotification,
    exactTimeLabel: String,
) {
    val colors = Tinta.colors
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current
    var expanded by rememberSaveable("kanban_$messageId") { mutableStateOf(false) }

    val statusColor = when (notification.status) {
        KanbanNotificationStatus.COMPLETED -> colors.success
        KanbanNotificationStatus.BLOCKED,
        KanbanNotificationStatus.REVIEW,
        -> colors.amber
        KanbanNotificationStatus.FAILED -> colors.danger
        KanbanNotificationStatus.OTHER -> colors.inkMuted
    }
    val statusLabel = when (notification.status) {
        KanbanNotificationStatus.COMPLETED -> stringResource(R.string.chat_kanban_status_completed)
        KanbanNotificationStatus.BLOCKED -> stringResource(R.string.chat_kanban_status_blocked)
        KanbanNotificationStatus.FAILED -> stringResource(R.string.chat_kanban_status_failed)
        KanbanNotificationStatus.REVIEW -> stringResource(R.string.chat_kanban_status_review)
        KanbanNotificationStatus.OTHER -> notification.rawStatus
            .takeIf { it.isNotBlank() }
            ?.let { stringResource(R.string.chat_kanban_status_other, it) }
            ?: stringResource(R.string.chat_kanban_status_updated)
    }
    val displayTitle = notification.title.ifBlank { notification.taskId }
    val collapsedMeta = remember(notification.board, notification.displayAssignee, exactTimeLabel) {
        listOf(
            notification.board,
            notification.displayAssignee,
            exactTimeLabel,
        ).filter { it.isNotBlank() }.joinToString(" · ")
    }
    val expandedFooter = remember(notification.displayAssignee, notification.taskId, exactTimeLabel) {
        listOf(
            notification.displayAssignee,
            notification.taskId,
            exactTimeLabel,
        ).filter { it.isNotBlank() }.joinToString(" · ")
    }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = tween(if (reducedMotion) 0 else 180),
        label = "kanban-notification-chevron",
    )
    val collapsedLine1 = remember(statusLabel, displayTitle, statusColor, colors.inkDim, colors.ink) {
        buildAnnotatedString {
            withStyle(SpanStyle(color = statusColor, fontWeight = FontWeight.SemiBold)) {
                append(statusLabel)
            }
            withStyle(SpanStyle(color = colors.inkDim)) {
                append(" · ")
            }
            withStyle(SpanStyle(color = colors.ink, fontWeight = FontWeight.Medium)) {
                append(displayTitle)
            }
        }
    }

    // Option 1: full-width centered matte Tinta system event card — zero borders, zero shadows
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("kanban_notification_row_$messageId"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surface),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("kanban_notification_toggle_$messageId")
                    .clickable {
                        MintHaptics.tick(view)
                        expanded = !expanded
                    }
                    .padding(
                        start = 14.dp,
                        end = 14.dp,
                        top = 11.dp,
                        bottom = if (expanded) 6.dp else 11.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if (!expanded) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(statusColor),
                        )
                        Text(
                            text = collapsedLine1,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.chat_show_details),
                            tint = colors.inkMuted,
                            modifier = Modifier
                                .size(16.dp)
                                .graphicsLayer { rotationZ = chevronRotation },
                        )
                    }
                    if (collapsedMeta.isNotBlank()) {
                        Text(
                            text = collapsedMeta,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 15.dp),
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(statusColor.copy(alpha = if (colors.isDark) 0.16f else 0.12f))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(statusColor),
                            )
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = statusColor,
                                maxLines = 1,
                            )
                        }
                        if (notification.board.isNotBlank()) {
                            Text(
                                text = notification.board,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.chat_hide_details),
                            tint = colors.inkMuted,
                            modifier = Modifier
                                .size(16.dp)
                                .graphicsLayer { rotationZ = chevronRotation },
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = if (reducedMotion) {
                    EnterTransition.None
                } else {
                    expandVertically(
                        animationSpec = tween(220, easing = FastOutSlowInEasing),
                        expandFrom = Alignment.Top,
                    ) + fadeIn(tween(180))
                },
                exit = if (reducedMotion) {
                    ExitTransition.None
                } else {
                    shrinkVertically(
                        animationSpec = tween(180, easing = FastOutSlowInEasing),
                        shrinkTowards = Alignment.Top,
                    ) + fadeOut(tween(130))
                },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 12.dp)
                        .testTag("kanban_notification_details_$messageId"),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = colors.ink,
                    )
                    if (notification.result.isNotBlank()) {
                        Text(
                            text = notification.result,
                            style = MaterialTheme.typography.bodySmall.copy(
                                lineHeight = 19.sp,
                            ),
                            color = colors.inkSecondary,
                        )
                    }
                    if (expandedFooter.isNotBlank()) {
                        Text(
                            text = expandedFooter,
                            style = HermesMonoStyle.copy(fontSize = 11.sp),
                            color = colors.inkDim,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SyntheticInternalEventRow(
    messageId: String,
    event: SyntheticInternalEvent,
) {
    val colors = Tinta.colors
    val view = LocalView.current
    var expanded by rememberSaveable("synth_$messageId") { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = tween(180),
        label = "synthetic-event-chevron",
    )
    val baseLabel = when (event.kind) {
        SyntheticEventKind.ASYNC_DELEGATION -> stringResource(
            if (event.isFailure) R.string.chat_event_subagent_failed else R.string.chat_event_subagent_finished,
        )
        SyntheticEventKind.BACKGROUND_PROCESS -> stringResource(R.string.chat_event_background_process)
        SyntheticEventKind.CONTEXT_COMPACTION -> stringResource(R.string.chat_event_context_compacted)
        SyntheticEventKind.CRON_OR_OUT_OF_BAND -> stringResource(R.string.chat_event_routine_callback)
        SyntheticEventKind.SYSTEM_NOTICE -> stringResource(R.string.chat_event_system_note)
    }
    val completedCountLabel = event.countHint?.takeIf { it > 0 }?.let {
        stringResource(R.string.chat_event_completed_count, it)
    }
    val detailSuffix = remember(completedCountLabel, event.durationHint) {
        listOfNotNull(
            completedCountLabel,
            event.durationHint?.takeIf { it.isNotBlank() },
        ).joinToString(" · ")
    }
    val dotColor = when {
        event.isFailure -> colors.danger
        event.kind == SyntheticEventKind.ASYNC_DELEGATION -> Color(0xFFA78BFA)
        event.kind == SyntheticEventKind.CRON_OR_OUT_OF_BAND -> colors.accent
        else -> colors.inkDim
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("synthetic_event_row_$messageId"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // D2 Editorial Eyebrow & Dot: pure typographic 1-line toggle with 6dp semantic dot, zero box/border
        Row(
            modifier = Modifier
                .defaultMinSize(minHeight = MintTouch.chip)
                .clip(RoundedCornerShape(8.dp))
                .clickable {
                    MintHaptics.tick(view)
                    expanded = !expanded
                }
                .padding(vertical = 3.dp)
                .testTag("synthetic_event_toggle_$messageId"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Text(
                text = if (detailSuffix.isNotEmpty()) "$baseLabel · $detailSuffix" else baseLabel,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.Medium,
                ),
                color = if (event.isFailure) colors.danger else colors.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = stringResource(
                    if (expanded) R.string.chat_hide_details else R.string.chat_show_details,
                ),
                tint = colors.inkMuted,
                modifier = Modifier
                    .size(16.dp)
                    .graphicsLayer { rotationZ = chevronRotation },
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(
                animationSpec = tween(220, easing = FastOutSlowInEasing),
                expandFrom = Alignment.Top,
            ) + fadeIn(tween(180)),
            exit = shrinkVertically(
                animationSpec = tween(180, easing = FastOutSlowInEasing),
                shrinkTowards = Alignment.Top,
            ) + fadeOut(tween(130)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .padding(start = 4.dp, top = 2.dp, bottom = 4.dp)
                    .testTag("synthetic_event_details_$messageId"),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(1.5.dp)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(colors.hairlineStrong),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (event.headerTag.isNotBlank()) {
                        Text(
                            text = event.headerTag,
                            style = HermesMonoStyle.copy(fontSize = 11.5.sp),
                            color = colors.inkSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (event.detailBody.isNotBlank()) {
                        val clippedDetail = remember(event.detailBody) {
                            if (event.detailBody.length > 1200) {
                                "${event.detailBody.take(1200).trimEnd()}…"
                            } else {
                                event.detailBody
                            }
                        }
                        Text(
                            text = clippedDetail,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkMuted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun C1QuietActivityRow(
    messageId: String,
    thinkingText: String?,
    toolSteps: List<ToolStep>,
    isActive: Boolean,
    activeToolLabel: String? = null,
    onImageClick: (String) -> Unit = {},
) {
    val colors = Tinta.colors
    val resources = LocalResources.current
    val view = LocalView.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var expanded by rememberSaveable(messageId) { mutableStateOf(false) }

    val runningStep = toolSteps.lastOrNull { it.isRunning }
    val totalDuration = toolSteps.mapNotNull { it.durationSeconds }.sum()
    val coalescedEntries = remember(toolSteps) { coalesceToolSteps(toolSteps) }

    val usingToolText = runningStep?.let { stringResource(R.string.chat_status_using_tool, it.name) }
        ?: activeToolLabel?.takeIf { it.isNotBlank() }?.let { stringResource(R.string.chat_status_using_tool, it) }
    val thinkingTextLabel = stringResource(R.string.chat_status_thinking)
    val thoughtLabel = stringResource(R.string.chat_status_thought)
    val activityLabel = stringResource(R.string.chat_status_activity)

    val summaryLabel = remember(
        toolSteps,
        coalescedEntries,
        thinkingText,
        isActive,
        activeToolLabel,
        usingToolText,
        resources,
    ) {
        when {
            runningStep != null -> usingToolText ?: resources.getString(R.string.chat_status_using_tool, runningStep.name)
            isActive && usingToolText != null -> usingToolText
            isActive -> thinkingTextLabel
            toolSteps.isNotEmpty() -> {
                val displayNames = coalescedEntries.map { entry ->
                    when (entry) {
                        is DisplayToolEntry.CoalescedReadFile ->
                            resources.getString(R.string.chat_read_file_grouped, entry.steps.size)
                        is DisplayToolEntry.Single -> entry.step.name
                    }
                }.distinct()
                val shown = if (displayNames.size <= 2) {
                    displayNames.joinToString(", ")
                } else {
                    resources.getString(
                        R.string.chat_tools_more_suffix,
                        displayNames.take(2).joinToString(", "),
                        displayNames.size - 2,
                    )
                }
                val dur = if (totalDuration > 0.05) {
                    resources.getString(R.string.chat_duration_suffix, totalDuration)
                } else {
                    ""
                }
                resources.getString(R.string.chat_status_used_tools, "$shown$dur")
            }
            !thinkingText.isNullOrBlank() -> thoughtLabel
            else -> activityLabel
        }
    }

    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = tween(180),
        label = "activity-chevron-rot",
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (isActive && !expanded) {
            Row(
                modifier = Modifier
                    .defaultMinSize(minHeight = MintTouch.chip)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { expanded = !expanded }
                    .padding(vertical = 2.dp)
                    .testTag("agent_activity_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(modifier = Modifier.weight(1f, fill = false)) {
                    C1ThinkingInline(label = summaryLabel)
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.chat_show_details),
                    tint = colors.inkMuted,
                    modifier = Modifier
                        .size(16.dp)
                        .graphicsLayer { rotationZ = chevronRotation },
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .defaultMinSize(minHeight = MintTouch.chip)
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
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = stringResource(
                        if (expanded) R.string.chat_hide_details else R.string.chat_show_details,
                    ),
                    tint = colors.inkMuted,
                    modifier = Modifier
                        .size(16.dp)
                        .graphicsLayer { rotationZ = chevronRotation },
                )
            }
        }

        // Single flat level with thin left rail (never nested sub-dropdowns or empty name-repeating boxes!)
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(
                animationSpec = tween(220, easing = FastOutSlowInEasing),
                expandFrom = Alignment.Top,
            ) + fadeIn(tween(180)),
            exit = shrinkVertically(
                animationSpec = tween(180, easing = FastOutSlowInEasing),
                shrinkTowards = Alignment.Top,
            ) + fadeOut(tween(130)),
        ) {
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
                    coalescedEntries.forEachIndexed { entryIdx, entry ->
                        when (entry) {
                            is DisplayToolEntry.CoalescedReadFile -> {
                                var readFilesExpanded by rememberSaveable(messageId, entryIdx) {
                                    mutableStateOf(false)
                                }
                                val totalReadDur = entry.steps.mapNotNull { it.durationSeconds }.sum()
                                val durText = if (totalReadDur > 0.05) {
                                    stringResource(R.string.chat_duration_seconds, totalReadDur)
                                } else {
                                    ""
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { readFilesExpanded = !readFilesExpanded }
                                            .padding(vertical = 2.dp)
                                            .testTag("coalesced_read_file_$entryIdx"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.chat_read_file_grouped, entry.steps.size),
                                            style = HermesMonoStyle.copy(fontSize = 12.5.sp),
                                            color = colors.inkSecondary,
                                        )
                                        if (durText.isNotBlank()) {
                                            Text(
                                                text = durText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.inkMuted,
                                            )
                                        }
                                        Spacer(modifier = Modifier.weight(1f))
                                        Icon(
                                            imageVector = Icons.Rounded.ExpandMore,
                                            contentDescription = stringResource(
                                                if (readFilesExpanded) R.string.chat_hide_details else R.string.chat_show_details,
                                            ),
                                            tint = colors.inkMuted,
                                            modifier = Modifier
                                                .size(16.dp)
                                                .graphicsLayer { rotationZ = if (readFilesExpanded) 180f else 0f },
                                        )
                                    }
                                    if (readFilesExpanded) {
                                        entry.steps.forEach { readStep ->
                                            val fileLabel = readStep.summary.trim()
                                                .ifBlank { readStep.preview.trim() }
                                                .ifBlank { readStep.name }
                                            Text(
                                                text = fileLabel,
                                                style = HermesMonoStyle.copy(fontSize = 12.sp, lineHeight = 17.sp),
                                                color = colors.inkMuted,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }

                            is DisplayToolEntry.Single -> {
                                val step = entry.step
                                val detail = step.summary.trim()
                                    .ifBlank { step.preview.trim() }
                                    .takeIf { it.isNotBlank() && !it.equals(step.name.trim(), ignoreCase = true) }
                                val durationText = step.durationSeconds?.let {
                                    stringResource(R.string.chat_duration_seconds, it)
                                } ?: if (step.isRunning) stringResource(R.string.chat_step_running) else ""
                                var stepDetailExpanded by rememberSaveable(messageId, step.id) { mutableStateOf(false) }
                                var copiedStep by remember(step.id) { mutableStateOf(false) }
                                LaunchedEffect(copiedStep) {
                                    if (copiedStep) {
                                        delay(1200L)
                                        copiedStep = false
                                    }
                                }
                                val copyPayload = listOfNotNull(
                                    detail,
                                    step.inlineDiff?.takeIf { it.isNotBlank() },
                                ).joinToString("\n\n")

                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                                            modifier = Modifier.weight(1f, fill = false),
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
                                                text = stringResource(R.string.chat_step_check_output),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.amber,
                                            )
                                        }
                                        if (copyPayload.isNotBlank()) {
                                            Spacer(modifier = Modifier.weight(1f))
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .clickable {
                                                        MintHaptics.confirm(view)
                                                        clipboard.setText(AnnotatedString(copyPayload))
                                                        copiedStep = true
                                                    }
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                                    .testTag("tool_copy_${step.id}"),
                                            ) {
                                                Icon(
                                                    imageVector = if (copiedStep) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                                    contentDescription = stringResource(R.string.action_copy),
                                                    tint = if (copiedStep) colors.accent else colors.inkMuted,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                            }
                                        }
                                    }
                                    if (detail != null) {
                                        Text(
                                            text = detail,
                                            style = HermesMonoStyle.copy(fontSize = 12.sp, lineHeight = 17.sp),
                                            color = colors.inkMuted,
                                            maxLines = if (stepDetailExpanded) Int.MAX_VALUE else 4,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.clickable {
                                                stepDetailExpanded = !stepDetailExpanded
                                            },
                                        )
                                    }
                                    if (!step.inlineDiff.isNullOrBlank()) {
                                        InlineDiffBlock(
                                            diff = step.inlineDiff!!,
                                            modifier = Modifier.testTag("tool_inline_diff_${step.id}"),
                                        )
                                    }
                                    if (!step.imagePath.isNullOrBlank()) {
                                        val imgPath = step.imagePath!!
                                        if (imgPath.startsWith("/")) {
                                            ServerMediaFileCard(
                                                filePath = imgPath,
                                                onImageClick = onImageClick,
                                                modifier = Modifier.testTag("tool_image_${step.id}"),
                                            )
                                        } else {
                                            AsyncImage(
                                                model = rememberCoilImageModel(imgPath),
                                                contentDescription = step.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(140.dp)
                                                    .clip(RoundedCornerShape(MintShapes.sm))
                                                    .clickable { onImageClick(imgPath) }
                                                    .testTag("tool_image_${step.id}"),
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
    }
}

@Composable
private fun InlineDiffBlock(
    diff: String,
    modifier: Modifier = Modifier,
) {
    val colors = Tinta.colors
    val lines = remember(diff) { diff.replace("\r\n", "\n").lines() }
    val shape = RoundedCornerShape(MintShapes.sm)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 6.dp),
    ) {
        lines.forEach { line ->
            val isAdd = line.startsWith("+") && !line.startsWith("+++")
            val isDel = line.startsWith("-") && !line.startsWith("---")
            val isHunk = line.startsWith("@@")
            val lineBg = when {
                isAdd -> colors.success.copy(alpha = if (colors.isDark) 0.14f else 0.12f)
                isDel -> colors.danger.copy(alpha = if (colors.isDark) 0.14f else 0.12f)
                else -> Color.Transparent
            }
            val lineColor = when {
                isAdd -> colors.success
                isDel -> colors.danger
                isHunk -> colors.accent
                else -> colors.inkSecondary
            }
            Text(
                text = line.ifEmpty { " " },
                style = HermesMonoStyle.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                color = lineColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(lineBg)
                    .padding(horizontal = 10.dp, vertical = 1.dp),
            )
        }
    }
}

/**
 * Option 3 · Soft Chat Ask (Sin caja):
 * Integrates directly onto the chat canvas like a natural, calm question from the buddy —
 * zero beige box, zero heavy border, simple 1-tap Approve / No buttons.
 */
@Composable
fun ApprovalCard(
    approval: ApprovalRequest,
    agentName: String = "Doomie",
    onChoose: (ApprovalChoice) -> Unit,
    modifier: Modifier = Modifier,
    agentAccent: Color = DoomieBlue,
    agentShape: BuddyShape = BuddyShape.CLASSIC,
    animationSeed: String = "",
    agentAvatarDataUrl: String? = null,
) {
    val colors = Tinta.colors
    val context = LocalContext.current
    val view = LocalView.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var detailsExpanded by remember(approval.requestId) { mutableStateOf(false) }
    var commandCopied by remember(approval.requestId) { mutableStateOf(false) }
    LaunchedEffect(commandCopied) {
        if (commandCopied) {
            delay(1300L)
            commandCopied = false
        }
    }
    val isHighRisk = approval.risk == RiskLevel.HIGH
    val secondaryChoices = approval.effectiveSecondaryChoices()
    val fontScale = LocalDensity.current.fontScale

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("approval_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Conversational agent turn header with photo-capable AgentAvatar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AgentAvatar(
                mood = BuddyMood.WAITING_APPROVAL,
                size = 28.dp,
                accentColor = agentAccent,
                avatarDataUrl = agentAvatarDataUrl,
                buddyShape = agentShape,
                animationSeed = animationSeed,
                showDisc = false,
            )
            Text(
                text = agentName,
                style = MaterialTheme.typography.titleSmall,
                color = colors.inkSecondary,
            )
        }

        // Warm, plain-language ask directly on the canvas
        Text(
            text = approval.description.ifBlank {
                stringResource(R.string.hitl_approval_prompt, approval.toolName)
            },
            style = MaterialTheme.typography.bodyLarge,
            color = colors.ink,
        )

        // Quiet tonal command block with Copy button and expandable details
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surface)
                    .padding(start = 13.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { detailsExpanded = !detailsExpanded }
                        .padding(vertical = 6.dp)
                        .testTag("approval_details_toggle"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Terminal,
                        contentDescription = null,
                        tint = colors.inkMuted,
                        modifier = Modifier.size(15.dp),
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
                        text = stringResource(
                            if (detailsExpanded) R.string.hitl_approval_hide else R.string.hitl_approval_details,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkMuted,
                    )
                }
                IconButton(
                    onClick = {
                        MintHaptics.confirm(view)
                        clipboard.setText(AnnotatedString(approval.command))
                        commandCopied = true
                    },
                    modifier = Modifier
                        .tintaMinTouchTarget(MintTouch.icon)
                        .testTag("approval_copy_command_button"),
                ) {
                    Icon(
                        imageVector = if (commandCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = stringResource(R.string.hitl_approval_copy_command),
                        tint = if (commandCopied) colors.accent else colors.inkMuted,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            AnimatedVisibility(
                visible = detailsExpanded,
                enter = expandVertically(
                    animationSpec = tween(220, easing = FastOutSlowInEasing),
                    expandFrom = Alignment.Top,
                ) + fadeIn(tween(180)),
                exit = shrinkVertically(
                    animationSpec = tween(180, easing = FastOutSlowInEasing),
                    shrinkTowards = Alignment.Top,
                ) + fadeOut(tween(130)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surface)
                        .padding(horizontal = 13.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!approval.path.isNullOrBlank()) {
                        DetailRow(label = stringResource(R.string.hitl_approval_folder), value = approval.path!!)
                    }
                    if (!approval.host.isNullOrBlank()) {
                        DetailRow(label = stringResource(R.string.hitl_approval_host), value = approval.host!!)
                    }
                    DetailRow(label = stringResource(R.string.hitl_approval_tool), value = approval.toolName)
                    val riskText = buildString {
                        append(approval.risk.name.lowercase().replaceFirstChar { it.uppercase() })
                        if (!approval.riskReason.isNullOrBlank()) {
                            append(": ").append(approval.riskReason)
                        }
                    }
                    DetailRow(label = stringResource(R.string.hitl_approval_risk), value = riskText)
                }
            }
        }

        if (isHighRisk) {
            Text(
                text = if (!approval.riskReason.isNullOrBlank()) {
                    stringResource(R.string.hitl_approval_high_risk_reason, approval.riskReason!!)
                } else {
                    stringResource(R.string.hitl_approval_high_risk)
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.amber,
            )
        }

        // Clean 1-tap Approve / Deny pills (stacked vertically for large font scales)
        if (fontScale >= 1.4f) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { onChoose(ApprovalChoice.ONCE) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.hitl_approval_once), style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = { onChoose(ApprovalChoice.DENY) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.surface,
                        contentColor = colors.inkSecondary,
                    ),
                ) {
                    Text(stringResource(R.string.hitl_approval_deny), style = MaterialTheme.typography.labelLarge)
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
                        .weight(1.3f)
                        .height(44.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.hitl_approval_once), style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = { onChoose(ApprovalChoice.DENY) },
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.surface,
                        contentColor = colors.inkSecondary,
                    ),
                ) {
                    Text(stringResource(R.string.hitl_approval_deny), style = MaterialTheme.typography.labelLarge)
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
                        ApprovalChoice.SESSION -> stringResource(R.string.hitl_approval_session)
                        ApprovalChoice.ALWAYS -> stringResource(R.string.hitl_approval_always)
                        else -> choice.wireValue
                    }
                    Button(
                        onClick = { onChoose(choice) },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.surface,
                            contentColor = colors.inkSecondary,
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
private fun SmoothCardEntrance(
    key: Any,
    content: @Composable () -> Unit,
) {
    val reducedMotion = LocalReducedMotion.current
    val density = LocalDensity.current
    val slideStartPx = with(density) { 22.dp.toPx() }
    val progress = remember(key, reducedMotion) {
        Animatable(if (reducedMotion) 1f else 0f)
    }
    LaunchedEffect(key, reducedMotion) {
        if (!reducedMotion && progress.value < 1f) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                val p = progress.value
                alpha = p.coerceIn(0f, 1f)
                translationY = (1f - p) * slideStartPx
                val s = 0.96f + 0.04f * p
                scaleX = s
                scaleY = s
            },
    ) {
        content()
    }
}

/**
 * Opción 1 · Editorial Radio (Pure Monochrome Contrast — Zero Boxes, Zero Amber Chrome).
 * Integrates directly onto the chat canvas with 0.75dp hairlines and high-contrast monochrome indicators.
 */
@Composable
private fun ClarifyCard(
    clarify: ClarifyRequest,
    agentName: String,
    onLockAnswer: (questionId: String, answer: String) -> Unit,
    onSubmitAnswers: (Map<String, String>) -> Unit,
    agentAccent: Color = DoomieBlue,
    agentShape: BuddyShape = BuddyShape.CLASSIC,
    animationSeed: String = "",
    agentAvatarDataUrl: String? = null,
) {
    val colors = Tinta.colors
    val context = LocalContext.current
    val view = LocalView.current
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
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
            .padding(vertical = 4.dp)
            .testTag("clarify_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Conversational agent header matching ApprovalCard (photo-capable AgentAvatar)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AgentAvatar(
                mood = BuddyMood.WAITING_APPROVAL,
                size = 28.dp,
                accentColor = agentAccent,
                avatarDataUrl = agentAvatarDataUrl,
                buddyShape = agentShape,
                animationSeed = animationSeed,
                showDisc = false,
            )
            Text(
                text = agentName,
                style = MaterialTheme.typography.titleSmall,
                color = colors.inkSecondary,
            )
        }

        clarify.questions.forEach { question ->
            val isLocked = !question.lockedAnswer.isNullOrBlank()
            val lockedIsCustom = isLocked && question.options.none {
                it.label.equals(question.lockedAnswer?.trim(), ignoreCase = true)
            }
            var customAnswer by remember(clarify.requestId, question.id) {
                mutableStateOf(if (lockedIsCustom) question.lockedAnswer.orEmpty() else "")
            }
            val selectedMulti = remember(clarify.requestId, question.id) {
                mutableStateListOf<String>().apply {
                    if (question.kind == ClarifyQuestionKind.MULTI_CHOICE && !question.lockedAnswer.isNullOrBlank()) {
                        addAll(
                            question.lockedAnswer!!
                                .split(",")
                                .map { it.trim() }
                                .filter { it.isNotEmpty() },
                        )
                    }
                }
            }
            val currentAnswer = answersMap[question.id] ?: question.lockedAnswer

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = question.prompt,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = colors.ink,
                        modifier = Modifier.weight(1f),
                    )
                    if (isLocked) {
                        Surface(
                            shape = CircleShape,
                            color = colors.surfaceElevated,
                            modifier = Modifier.testTag("clarify_locked_badge_${question.id}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = stringResource(R.string.hitl_clarify_locked),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.ink,
                                )
                            }
                        }
                    }
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    question.options.forEachIndexed { optIdx, option ->
                        val isMulti = question.kind == ClarifyQuestionKind.MULTI_CHOICE
                        val selected = if (isMulti) {
                            option.label in selectedMulti
                        } else {
                            currentAnswer == option.label
                        }
                        val rowInteraction = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 46.dp)
                                .then(
                                    if (!isLocked) {
                                        Modifier.tactilePress(rowInteraction, 0.985f)
                                    } else {
                                        Modifier
                                    },
                                )
                                .clickable(
                                    enabled = !isLocked,
                                    interactionSource = rowInteraction,
                                    indication = null,
                                ) {
                                    if (isMulti) {
                                        val nextSelected = option.label !in selectedMulti
                                        MintHaptics.toggle(view, nextSelected)
                                        if (nextSelected) {
                                            selectedMulti.add(option.label)
                                        } else {
                                            selectedMulti.remove(option.label)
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
                                        MintHaptics.segmentTick(view)
                                        answersMap[question.id] = option.label
                                        customAnswer = ""
                                        onLockAnswer(question.id, option.label)
                                    }
                                }
                                .padding(horizontal = 2.dp, vertical = 11.dp)
                                .testTag("clarify_option_${question.id}_${option.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (isMulti) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (selected) colors.primary else Color.Transparent)
                                        .border(
                                            width = 1.5.dp,
                                            color = if (selected) colors.primary else colors.hairlineStrong,
                                            shape = RoundedCornerShape(6.dp),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = colors.onPrimary,
                                            modifier = Modifier.size(12.dp),
                                        )
                                    }
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .border(
                                            width = 1.5.dp,
                                            color = if (selected) colors.primary else colors.hairlineStrong,
                                            shape = CircleShape,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (selected) {
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(colors.primary),
                                        )
                                    }
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    ),
                                    color = when {
                                        selected -> colors.ink
                                        isLocked -> colors.inkDim
                                        else -> colors.inkSecondary
                                    },
                                )
                                if (option.description.isNotBlank()) {
                                    Text(
                                        text = option.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isLocked && !selected) colors.inkDim else colors.inkMuted,
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = colors.hairline, thickness = 0.75.dp)

                    // Minimalist inline "Other…" line on canvas
                    BasicTextField(
                        value = customAnswer,
                        onValueChange = { text ->
                            if (isLocked) return@BasicTextField
                            customAnswer = text
                            if (text.isBlank()) {
                                answersMap.remove(question.id)
                            } else {
                                selectedMulti.clear()
                                answersMap[question.id] = text
                            }
                        },
                        enabled = !isLocked,
                        readOnly = isLocked,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = if (isLocked) colors.inkMuted else colors.ink,
                        ),
                        cursorBrush = SolidColor(colors.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 44.dp)
                            .testTag("clarify_custom_input_${question.id}"),
                        decorationBox = { innerTextField ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 2.dp, vertical = 10.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (customAnswer.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.hitl_clarify_other_hint),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isLocked) colors.inkDim else colors.inkMuted,
                                    )
                                }
                                innerTextField()
                            }
                        },
                    )
                    HorizontalDivider(
                        color = if (customAnswer.isNotBlank()) colors.primary else colors.hairline,
                        thickness = if (customAnswer.isNotBlank()) 1.25.dp else 0.75.dp,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            val allAnswered = clarify.questions.all {
                !answersMap[it.id].isNullOrBlank() || !it.lockedAnswer.isNullOrBlank()
            }
            Button(
                onClick = { onSubmitAnswers(answersMap.toMap()) },
                enabled = allAnswered,
                modifier = Modifier
                    .height(44.dp)
                    .testTag("clarify_submit_button"),
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 22.dp, vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                ),
            ) {
                Text(
                    text = stringResource(
                        if (clarify.questions.size > 1) R.string.hitl_clarify_send_answers else R.string.action_send,
                    ),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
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
    var secretVisible by remember(prompt.requestId) { mutableStateOf(false) }
    val focusRequester = remember(prompt.requestId) { FocusRequester() }

    LaunchedEffect(prompt.requestId) {
        runCatching { focusRequester.requestFocus() }
    }

    fun submitSecret() {
        if (secretInput.isNotEmpty()) {
            val value = secretInput
            secretInput = ""
            onSubmit(value)
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            secretInput = ""
            onCancel()
        },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        contentColor = colors.ink,
        shape = RoundedCornerShape(topStart = MintShapes.xl, topEnd = MintShapes.xl),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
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
                        text = prompt.title.ifBlank { stringResource(R.string.hitl_secret_title) },
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.ink,
                    )
                    Text(
                        text = stringResource(R.string.hitl_secret_disclaimer),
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

            key(secretVisible) {
                OutlinedTextField(
                    value = secretInput,
                    onValueChange = { secretInput = it },
                    label = { Text(prompt.fieldLabel, color = colors.inkMuted) },
                    singleLine = true,
                    visualTransformation = if (secretVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(
                            onClick = { secretVisible = !secretVisible },
                            modifier = Modifier
                                .tintaMinTouchTarget(MintTouch.icon)
                                .testTag("sensitive_prompt_visibility_toggle"),
                        ) {
                            Icon(
                                imageVector = if (secretVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = stringResource(
                                    if (secretVisible) R.string.hitl_secret_hide else R.string.hitl_secret_show,
                                ),
                                tint = colors.inkMuted,
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        autoCorrectEnabled = false,
                        keyboardType = if (secretVisible) KeyboardType.Text else KeyboardType.Password,
                        imeAction = ImeAction.Send,
                    ),
                    keyboardActions = KeyboardActions(
                        onSend = { submitSecret() },
                        onDone = { submitSecret() },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .then(if (!secretVisible) Modifier.semantics { password() } else Modifier)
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
            }

            Button(
                onClick = { submitSecret() },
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
                Text(stringResource(R.string.action_send), style = MaterialTheme.typography.labelLarge)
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
                Text(stringResource(R.string.action_cancel), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

internal fun extractActiveMentionQuery(text: String, cursorEnd: Int = text.length): String? {
    val safeCursor = cursorEnd.coerceIn(0, text.length)
    if (safeCursor == 0 || '@' !in text) return null
    val atIndex = text.lastIndexOf('@', startIndex = safeCursor - 1)
    if (atIndex < 0) return null
    if (atIndex > 0 && !text[atIndex - 1].isWhitespace()) return null
    for (i in atIndex + 1 until safeCursor) {
        if (text[i].isWhitespace()) return null
    }
    return text.substring(atIndex + 1, safeCursor)
}

internal class ChatComposerController(initialText: String) {
    var draftField by mutableStateOf(TextFieldValue(initialText, TextRange(initialText.length)))
        internal set

    @Volatile
    var latestText: String = initialText
        internal set

    internal var lastSubmittedDraft: String? = null
    internal var lastReportedDraft: String = initialText
    internal val trackedMentions = mutableListOf<String>()

    fun updateFromUserInput(value: TextFieldValue) {
        draftField = value
        latestText = value.text
        if (value.text.isNotBlank()) {
            lastSubmittedDraft = null
        }
    }

    fun setTextAtEnd(text: String, markReported: Boolean = false) {
        draftField = TextFieldValue(text, TextRange(text.length))
        latestText = text
        if (markReported) {
            lastReportedDraft = text
        }
        if (text.isNotBlank()) {
            lastSubmittedDraft = null
        }
    }

    fun setField(value: TextFieldValue, markReported: Boolean = false) {
        draftField = value
        latestText = value.text
        if (markReported) {
            lastReportedDraft = value.text
        }
    }

    fun clearAfterSubmit(submittedText: String) {
        lastSubmittedDraft = submittedText
        lastReportedDraft = ""
        draftField = TextFieldValue("")
        latestText = ""
        trackedMentions.clear()
    }

    fun clearAll() {
        lastSubmittedDraft = null
        lastReportedDraft = ""
        draftField = TextFieldValue("")
        latestText = ""
        trackedMentions.clear()
    }

    fun appendTranscript(cleanTranscript: String): String {
        val current = latestText
        val nextDraft = if (current.isBlank()) cleanTranscript else "${current.trimEnd()} $cleanTranscript"
        setTextAtEnd(nextDraft, markReported = true)
        return nextDraft
    }

    fun insertMentionHandle(handle: String, trackAgentId: String? = null): String {
        val current = draftField
        val full = current.text
        val cursorEnd = current.selection.end.coerceIn(0, full.length)
        val activeMentionQuery = extractActiveMentionQuery(full, cursorEnd)
        val atIdx = if (activeMentionQuery != null) {
            full.lastIndexOf('@', startIndex = (cursorEnd - 1).coerceAtLeast(0))
        } else {
            -1
        }
        val prefix = if (atIdx >= 0 && activeMentionQuery != null) {
            full.substring(0, atIdx)
        } else {
            val beforeCursor = full.substring(0, cursorEnd)
            if (beforeCursor.isEmpty() || beforeCursor.endsWith(" ")) beforeCursor else "$beforeCursor "
        }
        val afterCursor = full.substring(cursorEnd)
        val inserted = "@$handle "
        val suffix = if (afterCursor.startsWith(" ")) afterCursor.drop(1) else afterCursor
        val nextText = "$prefix$inserted$suffix"
        val nextCursor = prefix.length + inserted.length
        setField(TextFieldValue(nextText, TextRange(nextCursor)), markReported = true)
        if (!trackAgentId.isNullOrBlank() && trackAgentId !in trackedMentions) {
            trackedMentions.add(trackAgentId)
        }
        return nextText
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatComposerSection(
    sessionId: String,
    sessionTitle: String,
    sessionKind: HomeItemKind,
    isStreaming: Boolean,
    stagedAttachments: ImmutableAttachmentList,
    groupMembers: ImmutableGroupMemberList,
    controller: ChatComposerController,
    initialDraft: String,
    allAgents: ImmutableAgentList,
    mentionCandidateMembers: ImmutableGroupMemberList,
    mentionVisualTransformation: MentionHighlightTransformation,
    stagedKanbanTasks: ImmutableKanbanTaskList,
    showKanbanInAttachMenu: Boolean,
    busySendBehavior: BusySendBehavior,
    isDictating: Boolean,
    isVoiceLocked: Boolean,
    voiceState: VoiceEngineState,
    voiceMeterState: StateFlow<VoiceEngineState>?,
    voiceDragXProvider: () -> Float,
    cancelProgressProvider: () -> Float,
    showAttachSheet: Boolean,
    onShowAttachSheetChange: (Boolean) -> Unit,
    onDraftChanged: (String) -> Unit,
    onRemoveStagedAttachment: (String) -> Unit,
    onRemoveStagedKanbanTask: (String) -> Unit,
    onOpenKanbanPicker: (() -> Unit)?,
    onLaunchCamera: () -> Unit,
    onLaunchPhotos: () -> Unit,
    onLaunchFiles: () -> Unit,
    onSubmitComposerAction: (String) -> Unit,
    onSubmitAsSteer: (String) -> Unit,
    onSubmitAsQueue: (String) -> Unit,
    onStop: () -> Unit,
    onSendVoiceNoteAvailable: Boolean,
    onFinishOrSendVoice: () -> Unit,
    onCancelDictation: () -> Unit,
    onStartDictation: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onVoiceGestureStateChange: (dictating: Boolean, locked: Boolean, dragX: Float, dragY: Float) -> Unit,
    cancelDragPx: Float,
    lockDragPx: Float,
) {
    val colors = Tinta.colors
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current

    val attachmentsList = stagedAttachments.attachments
    val groupMembersList = groupMembers.members
    val agentsList = allAgents.agents
    val mentionCandidatesList = mentionCandidateMembers.members
    val kanbanTasksList = stagedKanbanTasks.tasks

    val draftField = controller.draftField
    val draft = draftField.text
    val latestStagedAttachments by rememberUpdatedState(attachmentsList)
    val latestOnDraftChanged by rememberUpdatedState(onDraftChanged)
    var composerTextLayout by remember(sessionId) { mutableStateOf<androidx.compose.ui.text.TextLayoutResult?>(null) }
    var showSendOptionsMenu by remember(sessionId) { mutableStateOf(false) }

    // Sync incoming external initialDraft changes (while blocking stale DataStore echoes right after Send)
    LaunchedEffect(sessionId, initialDraft) {
        val currentText = controller.draftField.text
        val draftHasLiveAttachmentTokens = latestStagedAttachments.isNotEmpty() &&
            InlineAttachmentMarkers.findTokens(currentText).isNotEmpty() &&
            InlineAttachmentMarkers.findTokens(initialDraft).size < InlineAttachmentMarkers.findTokens(currentText).size
        if (
            initialDraft.isNotBlank() &&
            initialDraft != currentText &&
            initialDraft != controller.lastSubmittedDraft &&
            initialDraft != controller.lastReportedDraft &&
            !draftHasLiveAttachmentTokens
        ) {
            controller.setTextAtEnd(initialDraft, markReported = true)
        }
    }

    // Single long-lived debounced draft observer (no LaunchedEffect slot churn per keystroke)
    LaunchedEffect(sessionId, controller) {
        snapshotFlow { controller.draftField.text }
            .distinctUntilChanged()
            .drop(1)
            .collectLatest { text ->
                delay(400L)
                if (controller.lastReportedDraft != text) {
                    controller.lastReportedDraft = text
                    latestOnDraftChanged(text)
                }
            }
    }

    // Auto-insert A3 inline micro-thumbnail token ⟦N⟧ at the cursor whenever a new attachment is staged
    var knownStagedAttachmentIds by remember(sessionId) {
        mutableStateOf(attachmentsList.map { it.id })
    }
    LaunchedEffect(sessionId, attachmentsList) {
        val currentIds = attachmentsList.map { it.id }
        val newlyAdded = currentIds.filter { it !in knownStagedAttachmentIds }
        knownStagedAttachmentIds = currentIds
        if (newlyAdded.isNotEmpty()) {
            var nextText = controller.draftField.text
            var nextCursor = controller.draftField.selection.end.coerceIn(0, nextText.length)
            newlyAdded.forEach { newId ->
                val oneBased = currentIds.indexOf(newId) + 1
                if (oneBased > 0 && !nextText.contains(InlineAttachmentMarkers.tokenFor(oneBased))) {
                    val (updatedText, updatedCursor) = InlineAttachmentMarkers.insertTokenAt(
                        text = nextText,
                        cursor = nextCursor,
                        oneBasedIndex = oneBased,
                    )
                    nextText = updatedText
                    nextCursor = updatedCursor
                }
            }
            if (nextText != controller.draftField.text) {
                controller.setField(TextFieldValue(nextText, TextRange(nextCursor)), markReported = true)
                onDraftChanged(nextText)
            }
        }
    }

    val activeKanbanSlashStart = remember(draftField, onOpenKanbanPicker) {
        if (onOpenKanbanPicker == null) {
            null
        } else {
            findActiveKanbanSlashTriggerStart(draftField.text, draftField.selection.end)
        }
    }

    fun triggerOpenKanbanPickerFromSlash() {
        val start = activeKanbanSlashStart
        if (start != null) {
            val full = controller.draftField.text
            val cursorEnd = controller.draftField.selection.end.coerceIn(start, full.length)
            val prefix = full.substring(0, start)
            val suffix = full.substring(cursorEnd).trimStart()
            val nextText = if (prefix.isNotEmpty() && suffix.isNotEmpty() && !prefix.endsWith(" ")) {
                "$prefix $suffix"
            } else {
                "$prefix$suffix"
            }
            val nextCursor = prefix.length.coerceIn(0, nextText.length)
            controller.setField(TextFieldValue(nextText, TextRange(nextCursor)), markReported = true)
            onDraftChanged(nextText)
        }
        onOpenKanbanPicker?.invoke()
    }

    val mentionQuery = remember(draftField) {
        extractActiveMentionQuery(draftField.text, draftField.selection.end)
    }
    val matchingMentionMembers = remember(mentionQuery, mentionCandidatesList) {
        if (mentionQuery == null) {
            emptyList()
        } else {
            mentionCandidatesList.filter {
                mentionQuery.isEmpty() ||
                    it.displayName.contains(mentionQuery, ignoreCase = true) ||
                    it.agentId.contains(mentionQuery, ignoreCase = true)
            }
        }
    }
    val showMentionAll = remember(mentionQuery, sessionKind, groupMembersList) {
        sessionKind == HomeItemKind.GROUP &&
            mentionQuery != null &&
            groupMembersList.isNotEmpty() &&
            (mentionQuery.isEmpty() ||
                "all".startsWith(mentionQuery, ignoreCase = true) ||
                "everyone".startsWith(mentionQuery, ignoreCase = true))
    }

    fun insertMentionHandleLocal(handle: String, trackAgentId: String? = null) {
        val nextText = controller.insertMentionHandle(handle, trackAgentId)
        onDraftChanged(nextText)
    }

    fun insertMentionLocal(member: GroupMemberStatus) {
        val canonicalTag = if (member.displayName.equals(member.agentId, ignoreCase = true)) {
            member.displayName
        } else {
            member.agentId
        }
        insertMentionHandleLocal(canonicalTag, trackAgentId = member.agentId)
    }

    val isHoldingVoice = isDictating && !isVoiceLocked
    val isLockedDictating = isDictating && isVoiceLocked
    val isTranscribing = voiceState.phase == VoicePhase.TRANSCRIBING
    val hasText = draft.isNotBlank()
    val hasContent = hasText || attachmentsList.isNotEmpty() || kanbanTasksList.isNotEmpty()
    val showMentionExtension = !isDictating &&
        (matchingMentionMembers.isNotEmpty() || showMentionAll)
    val showKanbanSlashExtension = !isDictating &&
        !showMentionExtension &&
        activeKanbanSlashStart != null &&
        onOpenKanbanPicker != null
    val hasShelfItems = !isDictating &&
        (attachmentsList.isNotEmpty() || kanbanTasksList.isNotEmpty())

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(colors.surface)
                .then(if (isDictating) Modifier.testTag("dictation_status_bar") else Modifier),
        ) {
            // P1b Seamless Composer Extension: @mention (zero borders, zero internal dividers)
            AnimatedVisibility(
                visible = showMentionExtension,
                enter = expandVertically(tween(180)) + fadeIn(tween(150)),
                exit = shrinkVertically(tween(140)) + fadeOut(tween(120)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 216.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 2.dp)
                        .testTag("mention_picker"),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (showMentionAll) {
                        val allTag = if (mentionQuery?.startsWith("e", ignoreCase = true) == true) "everyone" else "all"
                        val allRowInteraction = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = MintTouch.chip)
                                .tactilePress(allRowInteraction, 0.985f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(interactionSource = allRowInteraction, indication = null) {
                                    MintHaptics.tap(view)
                                    insertMentionHandleLocal(allTag)
                                }
                                .padding(horizontal = 10.dp, vertical = 9.dp)
                                .testTag("mention_all_chip"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(colors.surfaceElevated),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Group,
                                    contentDescription = null,
                                    tint = colors.ink,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                            Text(
                                text = stringResource(R.string.group_mention_all),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                color = colors.ink,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "@$allTag",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkMuted,
                            )
                        }
                    }
                    matchingMentionMembers.forEach { member ->
                        val mentionAgent = agentsList.firstOrNull { it.id == member.agentId }
                        val memberAccent = Color(mentionAgent?.accentHex ?: member.accentHex)
                        val rowInteraction = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = MintTouch.chip)
                                .tactilePress(rowInteraction, 0.985f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(interactionSource = rowInteraction, indication = null) {
                                    MintHaptics.tap(view)
                                    insertMentionLocal(member)
                                }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AgentAvatar(
                                mood = member.mood,
                                size = 22.dp,
                                accentColor = memberAccent,
                                visorColor = Color(mentionAgent?.visorHex ?: member.visorHex),
                                avatarDataUrl = mentionAgent?.avatarDataUrl,
                                buddyShape = mentionAgent?.buddyShape ?: member.buddyShape,
                                animationSeed = member.agentId,
                            )
                            Text(
                                text = member.displayName,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                color = colors.ink,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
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

            // K1 Monochrome Single-Line /kanban trigger inside unified composer
            AnimatedVisibility(
                visible = showKanbanSlashExtension,
                enter = expandVertically(tween(180)) + fadeIn(tween(150)),
                exit = shrinkVertically(tween(140)) + fadeOut(tween(120)),
            ) {
                val kanbanRowInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 2.dp)
                        .defaultMinSize(minHeight = MintTouch.chip)
                        .tactilePress(kanbanRowInteraction, 0.985f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(interactionSource = kanbanRowInteraction, indication = null) {
                            MintHaptics.tap(view)
                            triggerOpenKanbanPickerFromSlash()
                        }
                        .padding(horizontal = 10.dp, vertical = 10.dp)
                        .testTag("kanban_slash_row"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = colors.inkSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.chat_kanban_search_action),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                        color = colors.ink,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.inkMuted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // Option 1 Unified Attachment & Kanban Shelf INSIDE the flat composer
            AnimatedVisibility(
                visible = hasShelfItems,
                enter = expandVertically(tween(180)) + fadeIn(tween(150)),
                exit = shrinkVertically(tween(140)) + fadeOut(tween(120)),
            ) {
                ComposerAttachmentShelf(
                    attachments = attachmentsList,
                    stagedKanbanTasks = kanbanTasksList,
                    onTapAttachmentIndex = { oneBasedIdx ->
                        val tok = InlineAttachmentMarkers.tokenFor(oneBasedIdx)
                        if (!controller.draftField.text.contains(tok)) {
                            val (nextText, nextCursor) = InlineAttachmentMarkers.insertTokenAt(
                                text = controller.draftField.text,
                                cursor = controller.draftField.selection.end,
                                oneBasedIndex = oneBasedIdx,
                            )
                            controller.setField(TextFieldValue(nextText, TextRange(nextCursor)), markReported = true)
                            onDraftChanged(nextText)
                        }
                    },
                    onRemoveAttachment = { attId, oneBasedIdx ->
                        val cleanedText = InlineAttachmentMarkers.removeTokenAndRenumber(
                            text = controller.draftField.text,
                            removedOneBasedIndex = oneBasedIdx,
                        )
                        if (cleanedText != controller.draftField.text) {
                            val nextCursor = controller.draftField.selection.end.coerceIn(0, cleanedText.length)
                            controller.setField(TextFieldValue(cleanedText, TextRange(nextCursor)), markReported = true)
                            onDraftChanged(cleanedText)
                        }
                        onRemoveStagedAttachment(attId)
                    },
                    onRemoveKanbanTask = onRemoveStagedKanbanTask,
                )
            }

            // A1 Unified P1b Attach Menu extending smoothly inside the flat composer capsule
            AnimatedVisibility(
                visible = showAttachSheet && !isDictating,
                enter = expandVertically(
                    animationSpec = tween(220, easing = FastOutSlowInEasing),
                    expandFrom = Alignment.Bottom,
                ) + fadeIn(tween(180)),
                exit = shrinkVertically(
                    animationSpec = tween(170, easing = FastOutSlowInEasing),
                    shrinkTowards = Alignment.Bottom,
                ) + fadeOut(tween(120)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 2.dp)
                        .testTag("attach_context_popover"),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    ComposerAttachOptionRow(
                        label = stringResource(R.string.chat_attach_camera),
                        icon = Icons.Rounded.PhotoCamera,
                        testTag = "attach_camera_row",
                        onClick = {
                            MintHaptics.tap(view)
                            onShowAttachSheetChange(false)
                            controller.lastReportedDraft = controller.latestText
                            onDraftChanged(controller.latestText)
                            onLaunchCamera()
                        },
                    )
                    ComposerAttachOptionRow(
                        label = stringResource(R.string.chat_attach_photos),
                        icon = Icons.Rounded.PhotoLibrary,
                        testTag = "attach_photos_row",
                        onClick = {
                            MintHaptics.tap(view)
                            onShowAttachSheetChange(false)
                            controller.lastReportedDraft = controller.latestText
                            onDraftChanged(controller.latestText)
                            onLaunchPhotos()
                        },
                    )
                    ComposerAttachOptionRow(
                        label = stringResource(R.string.chat_attach_files),
                        icon = Icons.Rounded.Description,
                        testTag = "attach_files_row",
                        onClick = {
                            MintHaptics.tap(view)
                            onShowAttachSheetChange(false)
                            controller.lastReportedDraft = controller.latestText
                            onDraftChanged(controller.latestText)
                            onLaunchFiles()
                        },
                    )
                    if (onOpenKanbanPicker != null && showKanbanInAttachMenu) {
                        ComposerAttachOptionRow(
                            label = stringResource(R.string.chat_attach_kanban),
                            icon = Icons.Rounded.ViewColumn,
                            trailingHint = "/kanban",
                            testTag = "attach_kanban_row",
                            onClick = {
                                MintHaptics.tap(view)
                                onShowAttachSheetChange(false)
                                onOpenKanbanPicker()
                            },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (isDictating) {
                            Modifier.height(56.dp)
                        } else {
                            Modifier.defaultMinSize(minHeight = 52.dp)
                        },
                    )
                    .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = if (isDictating) Alignment.CenterVertically else Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(if (isDictating) 10.dp else 6.dp),
            ) {
                // Keep BasicTextField mounted (alpha=0, readOnly=false) while dictating so tapping/holding
                // Mic with the soft keyboard open NEVER tears down the IME TextInputSession or auto-hides
                // the keyboard (onValueChange ignores edits while isDictating == true).
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.BottomStart,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { alpha = if (isDictating) 0f else 1f },
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val attachInteraction = remember { MutableInteractionSource() }
                        val attachRotation by animateFloatAsState(
                            targetValue = if (showAttachSheet) 45f else 0f,
                            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
                            label = "attach-plus-rotation",
                        )
                        val attachBgColor by animateColorAsState(
                            targetValue = if (showAttachSheet) colors.surfaceElevated else Color.Transparent,
                            animationSpec = tween(180),
                            label = "attach-plus-bg",
                        )
                        Box(
                            modifier = Modifier
                                .size(MintTouch.icon)
                                .tactilePress(attachInteraction, 0.90f)
                                .clip(CircleShape)
                                .background(attachBgColor)
                                .clickable(
                                    enabled = !isDictating,
                                    interactionSource = attachInteraction,
                                    indication = null,
                                ) {
                                    MintHaptics.tap(view)
                                    onShowAttachSheetChange(!showAttachSheet)
                                }
                                .testTag("attach_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.chat_attach_photo_or_file),
                                tint = if (showAttachSheet) colors.ink else colors.inkSecondary,
                                modifier = Modifier
                                    .size(22.dp)
                                    .graphicsLayer { rotationZ = attachRotation },
                            )
                        }

                        val composerScrollState = rememberScrollState()
                        val hasStagedAttachments = attachmentsList.isNotEmpty()
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = MintTouch.icon, max = if (isDictating) 44.dp else 92.dp)
                                .clipToBounds()
                                .verticalScroll(composerScrollState),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = MintTouch.icon)
                                    .padding(vertical = 8.dp, horizontal = 0.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (draft.isEmpty()) {
                                    Text(
                                        text = if (isStreaming) {
                                            stringResource(R.string.chat_composer_steer_hint)
                                        } else {
                                            stringResource(R.string.chat_composer_hint, sessionTitle)
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.inkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    BasicTextField(
                                        value = draftField,
                                        onValueChange = { next ->
                                            if (isDictating) return@BasicTextField
                                            if (showAttachSheet && next.text != controller.draftField.text) {
                                                onShowAttachSheetChange(false)
                                            }
                                            controller.updateFromUserInput(next)
                                        },
                                        readOnly = false,
                                        onTextLayout = { layout ->
                                            if (hasStagedAttachments) {
                                                composerTextLayout = layout
                                            }
                                        },
                                        maxLines = Int.MAX_VALUE,
                                        keyboardOptions = KeyboardOptions(
                                            capitalization = KeyboardCapitalization.Sentences,
                                        ),
                                        visualTransformation = mentionVisualTransformation,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                                            color = colors.ink,
                                            fontSize = 15.sp,
                                            lineHeight = 21.sp,
                                        ),
                                        cursorBrush = SolidColor(if (isDictating) Color.Transparent else colors.primary),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onPreviewKeyEvent { event ->
                                                if (event.type == KeyEventType.KeyDown &&
                                                    (event.key == Key.Enter || event.key == Key.NumPadEnter) &&
                                                    event.isCtrlPressed &&
                                                    !isDictating &&
                                                    hasContent
                                                ) {
                                                    showSendOptionsMenu = false
                                                    onSubmitComposerAction(controller.latestText)
                                                    true
                                                } else {
                                                    false
                                                }
                                            }
                                            .testTag("chat_composer_input"),
                                    )
                                    if (!isDictating && hasStagedAttachments && '⟦' in draft) {
                                        DraggableInlineAttachmentOverlay(
                                            text = draft,
                                            attachments = attachmentsList,
                                            textLayoutResult = composerTextLayout,
                                            onMoveToken = { oneBasedIdx, targetOffset ->
                                                val moved = InlineAttachmentMarkers.moveTokenToOffset(
                                                    text = controller.draftField.text,
                                                    oneBasedIndex = oneBasedIdx,
                                                    targetCharOffset = targetOffset,
                                                )
                                                if (moved != controller.draftField.text) {
                                                    val nextCursor = controller.draftField.selection.end.coerceIn(0, moved.length)
                                                    controller.setField(TextFieldValue(moved, TextRange(nextCursor)), markReported = true)
                                                    onDraftChanged(moved)
                                                }
                                            },
                                            modifier = Modifier.matchParentSize(),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (isDictating) {
                        ChatDictationStatusBar(
                            isLockedDictating = isLockedDictating,
                            isHoldingVoice = isHoldingVoice,
                            isTranscribing = isTranscribing,
                            voiceDragXProvider = voiceDragXProvider,
                            cancelProgressProvider = cancelProgressProvider,
                            fallbackVoiceState = voiceState,
                            voiceMeterState = voiceMeterState,
                            onCancel = onCancelDictation,
                        )
                    }
                }

                // V1 Companion Stop (Monochrome Tinta) sits cleanly to the left of Mic/Steer while streaming
                AnimatedVisibility(
                    visible = isStreaming && !isHoldingVoice && !isLockedDictating,
                    enter = fadeIn(tween(150)) + scaleIn(tween(160), initialScale = 0.85f),
                    exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.85f),
                ) {
                    val stopInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(MintTouch.icon)
                            .tactilePress(stopInteraction, 0.90f)
                            .clip(CircleShape)
                            .background(colors.surfaceElevated)
                            .clickable(interactionSource = stopInteraction, indication = null) {
                                MintHaptics.reject(view)
                                onStop()
                            }
                            .testTag("stop_streaming_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = stringResource(R.string.chat_stop_button),
                            tint = colors.ink,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }

                // Right action button slot: Mic stays mounted throughout hold gesture so Voice Steer works mid-stream!
                when {
                    isLockedDictating -> {
                        val doneInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(MintTouch.icon)
                                .tactilePress(doneInteraction, 0.90f)
                                .clip(CircleShape)
                                .background(colors.primary)
                                .clickable(
                                    enabled = !isTranscribing,
                                    interactionSource = doneInteraction,
                                    indication = null,
                                ) {
                                    onVoiceGestureStateChange(true, true, 0f, 0f)
                                    onFinishOrSendVoice()
                                }
                                .testTag("dictation_done_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (onSendVoiceNoteAvailable) Icons.Rounded.ArrowUpward else Icons.Rounded.Check,
                                contentDescription = stringResource(
                                    if (onSendVoiceNoteAvailable) R.string.chat_dictate_send_voice_note else R.string.chat_dictate_finish,
                                ),
                                tint = colors.onPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    !isHoldingVoice && hasContent -> {
                        val isBusyNow = isStreaming
                        val sendInteraction = remember { MutableInteractionSource() }
                        Box(contentAlignment = Alignment.Center) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .tactilePress(sendInteraction, 0.90f)
                                    .clip(CircleShape)
                                    .background(colors.primary)
                                    .combinedClickable(
                                        interactionSource = sendInteraction,
                                        indication = null,
                                        onClick = {
                                            showSendOptionsMenu = false
                                            onSubmitComposerAction(controller.latestText)
                                        },
                                        onLongClick = {
                                            if (isBusyNow && hasText) {
                                                MintHaptics.longPress(view)
                                                showSendOptionsMenu = true
                                            }
                                        },
                                    )
                                    .testTag("send_button"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = stringResource(R.string.action_send),
                                    tint = colors.onPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            if (showSendOptionsMenu && isBusyNow && hasText) {
                                val popupGapPx = with(density) { 10.dp.roundToPx() }
                                val popupEdgePx = with(density) { 14.dp.roundToPx() }
                                val sendPopupPos = remember(popupGapPx, popupEdgePx) {
                                    object : PopupPositionProvider {
                                        override fun calculatePosition(
                                            anchorBounds: IntRect,
                                            windowSize: IntSize,
                                            layoutDirection: LayoutDirection,
                                            popupContentSize: IntSize,
                                        ): IntOffset {
                                            val x = (anchorBounds.right - popupContentSize.width)
                                                .coerceIn(popupEdgePx, (windowSize.width - popupContentSize.width - popupEdgePx).coerceAtLeast(popupEdgePx))
                                            val y = (anchorBounds.top - popupContentSize.height - popupGapPx)
                                                .coerceAtLeast(popupEdgePx)
                                            return IntOffset(x, y)
                                        }
                                    }
                                }
                                Popup(
                                    popupPositionProvider = sendPopupPos,
                                    onDismissRequest = { showSendOptionsMenu = false },
                                    properties = PopupProperties(
                                        focusable = false,
                                        dismissOnClickOutside = true,
                                    ),
                                ) {
                                    Surface(
                                        color = colors.surfaceElevated,
                                        shape = RoundedCornerShape(18.dp),
                                        shadowElevation = 10.dp,
                                        tonalElevation = 0.dp,
                                        modifier = Modifier
                                            .widthIn(min = 220.dp, max = 264.dp)
                                            .testTag("send_options_popover"),
                                    ) {
                                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                            SendBusyOptionRow(
                                                icon = Icons.Rounded.SubdirectoryArrowRight,
                                                title = stringResource(R.string.chat_steer_button),
                                                subtitle = stringResource(R.string.chat_send_option_steer_desc),
                                                isDefault = busySendBehavior == BusySendBehavior.STEER,
                                                testTag = "send_option_steer",
                                                onClick = {
                                                    showSendOptionsMenu = false
                                                    onSubmitAsSteer(controller.latestText)
                                                },
                                            )
                                            SendBusyOptionRow(
                                                icon = Icons.Rounded.Schedule,
                                                title = stringResource(R.string.chat_queue_button),
                                                subtitle = stringResource(R.string.chat_send_option_queue_desc),
                                                isDefault = busySendBehavior == BusySendBehavior.QUEUE,
                                                testTag = "send_option_queue",
                                                onClick = {
                                                    showSendOptionsMenu = false
                                                    onSubmitAsQueue(controller.latestText)
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        val micScale by animateFloatAsState(
                            targetValue = if (isHoldingVoice) 1.18f else 1f,
                            animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
                            label = "mic-hold-scale",
                        )
                        val dictateMessageLabel = stringResource(R.string.chat_dictate_message)
                        val latestStartDictation by rememberUpdatedState(onStartDictation)
                        val latestCancelDictation by rememberUpdatedState(onCancelDictation)
                        val latestFinishOrSendVoice by rememberUpdatedState(onFinishOrSendVoice)
                        val latestVoiceGestureChange by rememberUpdatedState(onVoiceGestureStateChange)
                        val latestRequestMicPermission by rememberUpdatedState(onRequestMicPermission)
                        Box(
                            modifier = Modifier
                                .size(MintTouch.icon)
                                .graphicsLayer {
                                    scaleX = micScale
                                    scaleY = micScale
                                }
                                .clip(CircleShape)
                                .background(if (isHoldingVoice) colors.primary else Color.Transparent)
                                .pointerInput(Unit) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        val hasMic = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO,
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (!hasMic) {
                                            while (true) {
                                                val event = awaitPointerEvent()
                                                if (event.changes.all { !it.pressed }) break
                                            }
                                            MintHaptics.tap(view)
                                            latestRequestMicPermission()
                                            return@awaitEachGesture
                                        }

                                        val downUptimeMs = down.uptimeMillis
                                        latestVoiceGestureChange(true, false, 0f, 0f)
                                        MintHaptics.voiceStart(view)
                                        latestStartDictation()

                                        var cancelled = false
                                        var locked = false
                                        var totalDx = 0f
                                        var totalDy = 0f
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id }
                                                ?: event.changes.firstOrNull()
                                                ?: break
                                            val stepDelta = change.positionChange()
                                            if (kotlin.math.abs(stepDelta.x) < 120f) totalDx += stepDelta.x
                                            if (kotlin.math.abs(stepDelta.y) < 120f) totalDy += stepDelta.y
                                            if (change.pressed) {
                                                val clampedDx = totalDx.coerceAtMost(0f)
                                                val clampedDy = totalDy.coerceAtMost(0f)
                                                latestVoiceGestureChange(true, false, clampedDx, clampedDy)
                                                if (totalDx < -cancelDragPx) {
                                                    cancelled = true
                                                    latestVoiceGestureChange(false, true, 0f, 0f)
                                                    MintHaptics.reject(view)
                                                    latestCancelDictation()
                                                    break
                                                }
                                                if (totalDy < -lockDragPx) {
                                                    locked = true
                                                    latestVoiceGestureChange(true, true, 0f, 0f)
                                                    MintHaptics.thresholdPop(view)
                                                    break
                                                }
                                            } else {
                                                val heldMs = change.uptimeMillis - downUptimeMs
                                                val isShortTap = heldMs <= 350L && kotlin.math.abs(totalDx) < 36f
                                                val wasSystemCancel = event.type != PointerEventType.Release
                                                if (isShortTap || (wasSystemCancel && heldMs <= 500L)) {
                                                    locked = true
                                                    latestVoiceGestureChange(true, true, 0f, 0f)
                                                } else if (!cancelled && !locked) {
                                                    latestVoiceGestureChange(true, false, 0f, 0f)
                                                    latestFinishOrSendVoice()
                                                }
                                                break
                                            }
                                        }
                                    }
                                }
                                .semantics {
                                    onClick(label = dictateMessageLabel) {
                                        val hasMic = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO,
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasMic) {
                                            latestVoiceGestureChange(true, true, 0f, 0f)
                                            MintHaptics.voiceStart(view)
                                            latestStartDictation()
                                        } else {
                                            latestRequestMicPermission()
                                        }
                                        true
                                    }
                                }
                                .testTag("composer_mic_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = dictateMessageLabel,
                                tint = if (isHoldingVoice) colors.onPrimary else colors.ink,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

internal fun resolveGroupMentions(
    draft: String,
    members: List<GroupMemberStatus>,
): List<String> {
    if (draft.isBlank() || members.isEmpty()) return emptyList()
    val allPattern = Regex("""(?i)(?:^|\s)@(?:all|everyone)(?=$|[\s.,!?:;\)\]"'])""")
    if (allPattern.containsMatchIn(draft)) {
        return members.map { it.agentId }.distinct()
    }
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

@Composable
private fun MessagePillAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val colors = Tinta.colors
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .tactilePress(interaction, 0.92f)
            .clip(CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = colors.ink,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.ink,
        )
    }
}

@Composable
private fun FullscreenImageViewer(
    items: List<ChatGalleryItem>,
    initialPage: Int = 0,
    onDismiss: () -> Unit,
) {
    val safeItems = if (items.isEmpty()) {
        listOf(ChatGalleryItem(imageSource = "", senderLabel = "", timestampLabel = "", captionText = ""))
    } else {
        items
    }
    val pagerState = rememberPagerState(
        initialPage = initialPage.coerceIn(0, safeItems.lastIndex),
        pageCount = { safeItems.size },
    )
    val context = LocalContext.current
    val view = LocalView.current
    val mediaBridge = LocalServerMediaBridge.current
    val scope = rememberCoroutineScope()
    val scaleAnim = remember { Animatable(1f) }
    val offsetXAnim = remember { Animatable(0f) }
    val offsetYAnim = remember { Animatable(0f) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 120.dp.toPx() }
    val dismissProgress = (offsetYAnim.value / dismissThresholdPx).coerceIn(0f, 1f)
    var saveFeedbackText by remember { mutableStateOf<String?>(null) }

    val savedToGalleryMsg = stringResource(R.string.media_saved_to_gallery)
    val saveFailedMsg = stringResource(R.string.media_save_failed)

    LaunchedEffect(saveFeedbackText) {
        if (saveFeedbackText != null) {
            delay(1600L)
            saveFeedbackText = null
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        scaleAnim.snapTo(1f)
        offsetXAnim.snapTo(0f)
        offsetYAnim.snapTo(0f)
    }

    val isZoomed by remember {
        derivedStateOf { scaleAnim.value > 1.04f }
    }
    val currentItem = safeItems.getOrElse(pagerState.currentPage) { safeItems.first() }
    val currentModel = currentItem.imageSource
    var isCaptionExpanded by remember(pagerState.currentPage) { mutableStateOf(false) }
    var captionOverflows by remember(pagerState.currentPage, currentItem.captionText) { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
            .background(Color.Black.copy(alpha = (0.96f - 0.35f * dismissProgress).coerceIn(0.55f, 0.96f)))
            .testTag("fullscreen_image_viewer"),
    ) {
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = !isZoomed && safeItems.size > 1,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val pageModel = safeItems[page].imageSource
            val isCurrentPage = page == pagerState.currentPage
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(page) {
                        // Selective gesture handling: NEVER consume unzoomed horizontal swipes so
                        // HorizontalPager glides smoothly across all images in the chat.
                        // Only consume 2-finger pinch zoom, zoomed panning, or downward vertical dismiss.
                        val touchSlop = viewConfiguration.touchSlop
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            var lockedVerticalDismiss = false
                            var lockedHorizontalPager = false
                            var accumDx = 0f
                            var accumDy = 0f
                            do {
                                val event = awaitPointerEvent()
                                val pressedChanges = event.changes.filter { it.pressed }
                                if (pressedChanges.isEmpty()) break
                                val isMultiTouch = pressedChanges.size >= 2
                                val zoomChange = if (isMultiTouch) event.calculateZoom() else 1f
                                val panChange = event.calculatePan()

                                if (isMultiTouch || scaleAnim.value > 1.04f) {
                                    lockedVerticalDismiss = false
                                    lockedHorizontalPager = false
                                    val nextScale = (scaleAnim.value * zoomChange).coerceIn(1f, 4f)
                                    scope.launch {
                                        scaleAnim.snapTo(nextScale)
                                        if (nextScale > 1.02f) {
                                            val maxX = ((containerSize.width * (nextScale - 1f)) / 2f).coerceAtLeast(0f)
                                            val maxY = ((containerSize.height * (nextScale - 1f)) / 2f).coerceAtLeast(0f)
                                            offsetXAnim.snapTo((offsetXAnim.value + panChange.x).coerceIn(-maxX, maxX))
                                            offsetYAnim.snapTo((offsetYAnim.value + panChange.y).coerceIn(-maxY, maxY))
                                        } else {
                                            offsetXAnim.snapTo(0f)
                                            offsetYAnim.snapTo(0f)
                                        }
                                    }
                                    pressedChanges.forEach { it.consume() }
                                } else {
                                    accumDx += panChange.x
                                    accumDy += panChange.y
                                    if (!lockedVerticalDismiss && !lockedHorizontalPager) {
                                        if (abs(accumDx) > touchSlop && abs(accumDx) >= abs(accumDy)) {
                                            // Yield cleanly to HorizontalPager for horizontal gallery swipe
                                            lockedHorizontalPager = true
                                        } else if (accumDy > touchSlop && abs(accumDy) > abs(accumDx) * 1.15f) {
                                            lockedVerticalDismiss = true
                                        }
                                    }
                                    if (lockedVerticalDismiss) {
                                        val nextY = (offsetYAnim.value + panChange.y).coerceAtLeast(0f)
                                        scope.launch {
                                            offsetXAnim.snapTo(0f)
                                            if (nextY > dismissThresholdPx) {
                                                onDismiss()
                                            } else {
                                                offsetYAnim.snapTo(nextY)
                                            }
                                        }
                                        pressedChanges.forEach { it.consume() }
                                    }
                                }
                            } while (event.changes.any { it.pressed })

                            if (scaleAnim.value <= 1.02f && offsetYAnim.value > 0f && offsetYAnim.value <= dismissThresholdPx) {
                                scope.launch {
                                    offsetYAnim.animateTo(
                                        0f,
                                        spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
                                    )
                                }
                            }
                        }
                    }
                    .pointerInput(page) {
                        detectTapGestures(
                            onDoubleTap = {
                                scope.launch {
                                    if (scaleAnim.value > 1.2f) {
                                        launch { scaleAnim.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium)) }
                                        launch { offsetXAnim.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium)) }
                                        launch { offsetYAnim.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium)) }
                                    } else {
                                        scaleAnim.animateTo(2.4f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium))
                                    }
                                }
                            },
                        )
                    },
            ) {
                GalleryPageImage(
                    source = pageModel,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            if (isCurrentPage) {
                                scaleX = scaleAnim.value
                                scaleY = scaleAnim.value
                                translationX = offsetXAnim.value
                                translationY = offsetYAnim.value
                            }
                        },
                )
            }
        }

        // Top overlay controls (pure swipe gallery, zero Prev/Next buttons)
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xB8070709), Color.Transparent),
                    ),
                )
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (safeItems.size > 1) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xAA18181B),
                ) {
                    Text(
                        text = stringResource(R.string.media_page_indicator, pagerState.currentPage + 1, safeItems.size),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("fullscreen_gallery_counter"),
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(1.dp))
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = {
                        MintHaptics.tap(view)
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                saveImageToGallery(context, currentModel, mediaBridge)
                            }
                            saveFeedbackText = if (ok) savedToGalleryMsg else saveFailedMsg
                        }
                    },
                    modifier = Modifier
                        .tintaMinTouchTarget(MintTouch.icon)
                        .clip(CircleShape)
                        .background(Color(0xAA18181B))
                        .testTag("fullscreen_save_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = stringResource(R.string.media_save_to_gallery),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = {
                        MintHaptics.tap(view)
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                shareImageModel(context, currentModel, mediaBridge)
                            }
                        }
                    },
                    modifier = Modifier
                        .tintaMinTouchTarget(MintTouch.icon)
                        .clip(CircleShape)
                        .background(Color(0xAA18181B))
                        .testTag("fullscreen_share_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = stringResource(R.string.media_share),
                        tint = Color.White,
                        modifier = Modifier.size(19.dp),
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .tintaMinTouchTarget(MintTouch.icon)
                        .clip(CircleShape)
                        .background(Color(0xAA18181B))
                        .testTag("fullscreen_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.media_close_viewer),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        // Borderless flat-Tinta bottom caption overlay with sender/timestamp + tap-to-expand
        val hasBottomCaption = currentItem.captionText.isNotBlank() || currentItem.senderLabel.isNotBlank()
        AnimatedVisibility(
            visible = hasBottomCaption && !isZoomed,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(140)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
        ) {
            val captionScrollState = rememberScrollState()
            val canToggleExpand = captionOverflows || isCaptionExpanded
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.36f to Color(0xCC070709),
                            1.0f to Color(0xF5070709),
                        ),
                    )
                    .navigationBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, top = 42.dp, bottom = 18.dp)
                    .animateContentSize(tween(200))
                    .then(
                        if (canToggleExpand) {
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                MintHaptics.tick(view)
                                isCaptionExpanded = !isCaptionExpanded
                            }
                        } else {
                            Modifier
                        },
                    )
                    .testTag("fullscreen_caption_overlay"),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (currentItem.senderLabel.isNotBlank() || currentItem.timestampLabel.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        if (currentItem.senderLabel.isNotBlank()) {
                            Text(
                                text = currentItem.senderLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White.copy(alpha = 0.94f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .testTag("fullscreen_caption_sender"),
                            )
                        }
                        if (currentItem.timestampLabel.isNotBlank()) {
                            Text(
                                text = currentItem.timestampLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.58f),
                                maxLines = 1,
                                modifier = Modifier.testTag("fullscreen_caption_time"),
                            )
                        }
                    }
                }
                if (currentItem.captionText.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isCaptionExpanded) {
                                    Modifier
                                        .heightIn(max = 220.dp)
                                        .verticalScroll(captionScrollState)
                                } else {
                                    Modifier
                                },
                            ),
                    ) {
                        Text(
                            text = currentItem.captionText,
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                            color = Color.White.copy(alpha = 0.88f),
                            maxLines = if (isCaptionExpanded) Int.MAX_VALUE else 2,
                            overflow = TextOverflow.Ellipsis,
                            onTextLayout = { result ->
                                if (!isCaptionExpanded) {
                                    captionOverflows = result.hasVisualOverflow
                                }
                            },
                            modifier = Modifier.testTag("fullscreen_caption_text"),
                        )
                    }
                    if (canToggleExpand) {
                        Text(
                            text = stringResource(
                                if (isCaptionExpanded) R.string.chat_gallery_show_less else R.string.chat_gallery_read_more,
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xFF93C5FD),
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .testTag("fullscreen_caption_toggle"),
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = !saveFeedbackText.isNullOrBlank(),
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = if (hasBottomCaption && !isZoomed) 112.dp else 28.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xCC18181B),
            ) {
                Text(
                    text = saveFeedbackText.orEmpty(),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun GalleryPageImage(
    source: String,
    modifier: Modifier = Modifier,
) {
    val bridge = LocalServerMediaBridge.current
    val isRemoteServerPath = remember(source) {
        source.startsWith("/") && !runCatching { File(source).isFile }.getOrDefault(false)
    }
    if (isRemoteServerPath) {
        var bytes by remember(source) { mutableStateOf<ByteArray?>(null) }
        LaunchedEffect(source, bridge) {
            if (bridge == null) return@LaunchedEffect
            bridge.fetchBytes(source, false).onSuccess { (fetched, _) ->
                bytes = fetched
            }
        }
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            if (bytes != null) {
                AsyncImage(
                    model = bytes,
                    contentDescription = stringResource(R.string.media_fullscreen_image),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    strokeWidth = 2.dp,
                    color = Color.White.copy(alpha = 0.72f),
                )
            }
        }
    } else {
        AsyncImage(
            model = rememberCoilImageModel(source),
            contentDescription = stringResource(R.string.media_fullscreen_image),
            contentScale = ContentScale.Fit,
            modifier = modifier,
        )
    }
}

private suspend fun loadImageBytesAndMime(
    context: Context,
    source: String,
    mediaBridge: dev.hermes.android.ui.components.ServerMediaBridge? = null,
): Pair<ByteArray, String>? {
    if (source.isBlank()) return null
    if (source.startsWith("/") && !runCatching { File(source).isFile }.getOrDefault(false) && mediaBridge != null) {
        val fetched = runCatching { mediaBridge.fetchBytes(source, false).getOrNull() }.getOrNull()
        if (fetched != null) return fetched
    }
    return runCatching {
        when {
            source.startsWith("data:image/", ignoreCase = true) && source.contains(";base64,") -> {
                val mime = source.substringAfter("data:").substringBefore(";").ifBlank { "image/png" }
                val b64 = source.substringAfter(";base64,")
                Base64.decode(b64, Base64.DEFAULT) to mime
            }
            source.startsWith("content://") -> {
                val uri = Uri.parse(source)
                val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
                bytes to mime
            }
            source.startsWith("file://") -> {
                val file = Uri.parse(source).path?.let { File(it) } ?: return null
                if (!file.isFile) return null
                val mime = if (file.extension.equals("png", ignoreCase = true)) "image/png" else "image/jpeg"
                file.readBytes() to mime
            }
            source.startsWith("http://") || source.startsWith("https://") -> {
                val conn = URL(source).openConnection()
                conn.connectTimeout = 8000
                conn.readTimeout = 8000
                val mime = conn.contentType?.substringBefore(';')?.takeIf { it.startsWith("image/") } ?: "image/jpeg"
                val bytes = conn.getInputStream().use { it.readBytes() }
                bytes to mime
            }
            else -> {
                val file = File(source)
                if (!file.isFile) return null
                val mime = if (file.extension.equals("png", ignoreCase = true)) "image/png" else "image/jpeg"
                file.readBytes() to mime
            }
        }
    }.getOrNull()
}

private suspend fun saveImageToGallery(
    context: Context,
    source: String,
    mediaBridge: dev.hermes.android.ui.components.ServerMediaBridge? = null,
): Boolean {
    val (bytes, mime) = loadImageBytesAndMime(context, source, mediaBridge) ?: return false
    val ext = when {
        mime.contains("png", ignoreCase = true) -> "png"
        mime.contains("webp", ignoreCase = true) -> "webp"
        else -> "jpg"
    }
    val fileName = "Doomie_${System.currentTimeMillis()}.$ext"
    val resolver = context.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
        put(MediaStore.Images.Media.MIME_TYPE, mime)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Doomie")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
    }
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
    return runCatching {
        resolver.openOutputStream(uri)?.use { out ->
            out.write(bytes)
        } ?: error("Cannot open output stream")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        true
    }.getOrElse {
        runCatching { resolver.delete(uri, null, null) }
        false
    }
}

private suspend fun shareImageModel(
    context: Context,
    source: String,
    mediaBridge: dev.hermes.android.ui.components.ServerMediaBridge? = null,
) {
    val (bytes, mime) = loadImageBytesAndMime(context, source, mediaBridge) ?: return
    val ext = when {
        mime.contains("png", ignoreCase = true) -> "png"
        mime.contains("webp", ignoreCase = true) -> "webp"
        else -> "jpg"
    }
    val dir = File(context.cacheDir, "shared_media").apply { mkdirs() }
    val outFile = File(dir, "share_${System.currentTimeMillis()}.$ext").apply { writeBytes(bytes) }
    val shareUri = runCatching {
        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile,
        )
    }.getOrNull() ?: return
    withContext(Dispatchers.Main) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

@Immutable
internal data class ChatGalleryItem(
    val imageSource: String,
    val senderLabel: String,
    val timestampLabel: String,
    val captionText: String,
)

private val MD_IMAGE_EXTRACT_REGEX = Regex("""!\[[^\]]*\]\(([^)]+)\)""")
private val MEDIA_LINE_STRIP_REGEX = Regex("""(?m)^\s*MEDIA:\s*\S+.*$""")
private val INLINE_TOKEN_STRIP_REGEX = Regex("""⟦\d+⟧""")
private val GALLERY_IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp", "heic")

internal fun buildCleanGalleryCaption(rawText: String): String {
    if (rawText.isBlank()) return ""
    val withoutKanban = KanbanMessageCodec.parse(rawText).bodyText
    val withoutTagHeader = SystemTagParser.parse(withoutKanban)?.bodyMarkdown ?: withoutKanban
    val withoutMediaLines = MEDIA_LINE_STRIP_REGEX.replace(withoutTagHeader, "")
    val withoutMdImages = MD_IMAGE_EXTRACT_REGEX.replace(withoutMediaLines, "")
    val withoutTokens = INLINE_TOKEN_STRIP_REGEX.replace(withoutMdImages, "")
    val plain = PreviewTextFormatter.stripMarkdown(withoutTokens)
        .replace(Regex("""[ \t]{2,}"""), " ")
        .trim()
    return plain
}

internal fun collectSessionGalleryItems(
    messages: List<ChatMessage>,
    userSenderLabel: String,
    defaultAgentLabel: String,
): List<ChatGalleryItem> {
    val seenSources = HashSet<String>()
    return buildList {
        messages.forEach { msg ->
            val hasImageAttachment = msg.attachments.any { it.isImage }
            val hasToolImage = msg.toolSteps.any { !it.imagePath.isNullOrBlank() }
            val mayHaveTextImage = msg.text.isNotBlank() &&
                (msg.text.contains("![") || msg.text.contains("MEDIA:"))
            if (!hasImageAttachment && !hasToolImage && !mayHaveTextImage) return@forEach

            val sender = when (msg.author) {
                MessageAuthor.USER -> userSenderLabel
                MessageAuthor.AGENT, MessageAuthor.SYSTEM -> msg.senderName.takeIf { it.isNotBlank() } ?: defaultAgentLabel
            }
            val time = formatExactTimeHHmm(msg.timestampLabel).ifBlank { msg.timestampLabel.trim() }
            val caption by lazy(LazyThreadSafetyMode.NONE) { buildCleanGalleryCaption(msg.text) }

            fun addIfNew(source: String?) {
                val clean = source?.trim().orEmpty()
                if (clean.isNotEmpty() && seenSources.add(clean)) {
                    add(
                        ChatGalleryItem(
                            imageSource = clean,
                            senderLabel = sender,
                            timestampLabel = time,
                            captionText = caption,
                        ),
                    )
                }
            }

            if (hasImageAttachment) {
                msg.attachments.forEach { att ->
                    if (att.isImage) {
                        addIfNew(att.previewUri ?: att.stagedServerPath)
                    }
                }
            }
            if (hasToolImage) {
                msg.toolSteps.forEach { step ->
                    addIfNew(step.imagePath)
                }
            }
            if (mayHaveTextImage) {
                val parsedBlocks = dev.hermes.android.data.MarkdownParser.parse(msg.text, msg.id)
                parsedBlocks.forEach { block ->
                    when (block) {
                        is dev.hermes.android.data.MarkdownBlock.ImageBlock -> addIfNew(block.url)
                        is dev.hermes.android.data.MarkdownBlock.MediaFile -> {
                            val ext = block.filePath.substringAfterLast('.', "").lowercase()
                            if (ext in GALLERY_IMAGE_EXTENSIONS) {
                                addIfNew(block.filePath)
                            }
                        }
                        else -> Unit
                    }
                }
                if (msg.text.contains("![")) {
                    MD_IMAGE_EXTRACT_REGEX.findAll(msg.text).forEach { m ->
                        val url = m.groupValues.getOrNull(1)?.trim().orEmpty()
                        if (url.isNotBlank()) {
                            addIfNew(url)
                        }
                    }
                }
            }
        }
    }
}

private fun formatExactTimeHHmm(
    timestampLabel: String,
    use24Hour: Boolean = TimestampFormat.use24HourClock,
): String = TimestampFormat.extractDisplayClockTime(timestampLabel, use24Hour)

private fun formatMessageUsageCaption(context: Context, usage: MessageUsage): String? {
    val parts = buildList {
        val totalTokens = usage.inputTokens + usage.outputTokens
        when {
            usage.inputTokens > 0 && usage.outputTokens > 0 ->
                add(
                    context.getString(
                        R.string.chat_usage_in_out,
                        formatTokenCount(context, usage.inputTokens),
                        formatTokenCount(context, usage.outputTokens),
                    ),
                )
            totalTokens > 0 ->
                add(context.getString(R.string.chat_usage_tokens, formatTokenCount(context, totalTokens)))
        }
        usage.costUsd?.takeIf { it > 0.0 }?.let { cost ->
            val fmt = if (cost < 0.01) String.format(Locale.US, "$%.4f", cost) else String.format(Locale.US, "$%.2f", cost)
            add(fmt)
        }
        usage.durationSeconds?.takeIf { it > 0.05 }?.let { dur ->
            add(context.getString(R.string.chat_duration_seconds, dur))
        }
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

private fun formatTokenCount(context: Context, tokens: Int): String =
    if (tokens >= 1000) context.getString(R.string.chat_usage_thousands, tokens / 1000.0) else tokens.toString()

private val MARKDOWN_LINK_REGEX = Regex("""\[([^\]]+)\]\([^)]+\)""")
private val TRUNCATED_MARKDOWN_LINK_REGEX = Regex("""\[([^\]]+)\]\([^)]*$""")
private val MARKDOWN_INLINE_REGEX = Regex("""(\*\*|__|~~|`|[*_])""")
private val MARKDOWN_BLOCK_MARKER_REGEX = Regex("""(?:^|\s)[#>]+(?=\s)""")
private val WHITESPACE_REGEX = Regex("""\s+""")
private val SPEAKER_PREFIX_REGEX = Regex("""^[A-Za-z0-9 _.-]{1,32}:\s+""")

internal fun parseLeadingQuote(text: String): Pair<String, String>? {
    val normalized = text.replace("\r\n", "\n")
    if (!normalized.startsWith(">")) return null
    val lines = normalized.lines()
    var quoteLineCount = 0
    while (quoteLineCount < lines.size && lines[quoteLineCount].trimStart().startsWith(">")) {
        quoteLineCount++
    }
    if (quoteLineCount > 0 && quoteLineCount < lines.size) {
        val separatedByBlank = lines[quoteLineCount].isBlank()
        if (separatedByBlank || quoteLineCount > 1) {
            val quoteBody = lines.take(quoteLineCount)
                .joinToString("\n") { it.trimStart().removePrefix(">").trimStart() }
                .trim()
            val rest = lines.drop(quoteLineCount).joinToString("\n").trim()
            if (quoteBody.isNotEmpty() && rest.isNotEmpty()) {
                return quoteBody to rest
            }
        }
    }
    val sepIdx = normalized.indexOf("\n\n")
    if (sepIdx > 1) {
        val quote = normalized.substring(1, sepIdx).trim()
        val body = normalized.substring(sepIdx + 2).trim()
        if (quote.isNotEmpty() && body.isNotEmpty()) return quote to body
    }
    return null
}

internal fun normalizeForQuoteMatch(text: String): String {
    if (text.isBlank()) return ""
    return text
        .replace("\r\n", "\n")
        .replace(MARKDOWN_LINK_REGEX, "$1")
        .replace(TRUNCATED_MARKDOWN_LINK_REGEX, "$1")
        .replace(MARKDOWN_BLOCK_MARKER_REGEX, " ")
        .replace(MARKDOWN_INLINE_REGEX, "")
        .replace(WHITESPACE_REGEX, " ")
        .trim()
        .trimEnd('…')
        .removeSuffix("...")
        .trim()
}

internal fun findQuotedMessageIndex(
    messages: List<ChatMessage>,
    sourceIndex: Int,
    sourceMessageId: String,
    quotedSnippet: String,
): Int {
    val fullNorm = normalizeForQuoteMatch(quotedSnippet)
    if (fullNorm.isEmpty()) return -1

    val withoutSpeaker = quotedSnippet.trim().let { trimmed ->
        if (SPEAKER_PREFIX_REGEX.containsMatchIn(trimmed)) {
            normalizeForQuoteMatch(trimmed.replaceFirst(SPEAKER_PREFIX_REGEX, ""))
        } else {
            ""
        }
    }
    val primaryQueries = buildList {
        add(fullNorm)
        if (withoutSpeaker.isNotEmpty() && withoutSpeaker != fullNorm) add(withoutSpeaker)
    }
    val fallbackQueries = buildList {
        quotedSnippet.lines()
            .map { normalizeForQuoteMatch(it) }
            .filter { it.length >= 6 && it != fullNorm }
            .distinct()
            .forEach { add(it) }
        if (fullNorm.length > 48) {
            add(fullNorm.take(64).trim())
            add(fullNorm.take(36).trim())
        }
    }.filter { it.isNotEmpty() }.distinct()

    // Search earlier messages first (replies quote earlier messages), then fallback to any other message
    val earlierIndices = if (sourceIndex in messages.indices) {
        ((sourceIndex - 1) downTo 0).filter { messages[it].id != sourceMessageId }
    } else {
        emptyList()
    }
    val remainingIndices = messages.indices.reversed().filter { idx ->
        messages[idx].id != sourceMessageId && (sourceIndex !in messages.indices || idx > sourceIndex)
    }
    val searchOrder = earlierIndices + remainingIndices

    fun candidatePrimaryTexts(candidate: ChatMessage): List<String> = buildList {
        val bodyOnly = parseLeadingQuote(candidate.text)?.second?.ifBlank { candidate.text } ?: candidate.text
        val normBody = normalizeForQuoteMatch(bodyOnly)
        if (normBody.isNotEmpty()) add(normBody)
        candidate.voiceNote?.transcript?.let { transcript ->
            val normTranscript = normalizeForQuoteMatch(transcript)
            if (normTranscript.isNotEmpty()) add(normTranscript)
        }
    }

    // Pass 1: exact normalized match against candidate body or voice transcript
    for (idx in searchOrder) {
        val texts = candidatePrimaryTexts(messages[idx])
        if (primaryQueries.any { query -> texts.any { it.contains(query, ignoreCase = true) } }) {
            return idx
        }
    }

    // Pass 2: substantial line or truncated prefix match against candidate body or voice transcript
    if (fallbackQueries.isNotEmpty()) {
        for (idx in searchOrder) {
            val texts = candidatePrimaryTexts(messages[idx])
            if (fallbackQueries.any { query -> texts.any { it.contains(query, ignoreCase = true) } }) {
                return idx
            }
        }
    }

    // Pass 3: fallback against full raw candidate text (including any leading quote)
    for (idx in searchOrder) {
        val normRaw = normalizeForQuoteMatch(messages[idx].text)
        if (normRaw.isNotEmpty() && primaryQueries.any { normRaw.contains(it, ignoreCase = true) }) {
            return idx
        }
    }

    // Pass 4: resilient word-overlap match (handles quotes truncated mid-Markdown link/code or stripped differently)
    val queryWords = fullNorm
        .lowercase()
        .split(Regex("""[^a-z0-9áéíóúüñ]+"""))
        .filter { it.length >= 3 }
        .distinct()
    if (queryWords.size >= 2) {
        val minRequired = if (queryWords.size == 2) 2 else kotlin.math.ceil(queryWords.size * 0.72).toInt().coerceAtLeast(3)
        var bestIdx = -1
        var bestScore = 0
        for (idx in searchOrder) {
            val haystack = buildString {
                append(normalizeForQuoteMatch(messages[idx].text))
                messages[idx].voiceNote?.transcript?.let {
                    append(' ')
                    append(normalizeForQuoteMatch(it))
                }
            }.lowercase()
            if (haystack.isEmpty()) continue
            val matchedCount = queryWords.count { word -> haystack.contains(word) }
            if (matchedCount >= minRequired && matchedCount > bestScore) {
                bestScore = matchedCount
                bestIdx = idx
                if (matchedCount == queryWords.size) break
            }
        }
        if (bestIdx >= 0) return bestIdx
    }

    return -1
}

internal fun resolveInitialSearchFocusMessage(
    messages: List<ChatMessage>,
    focusMessageId: String?,
    highlightQuery: String,
): ChatMessage? {
    if (messages.isEmpty()) return null
    if (!focusMessageId.isNullOrBlank()) {
        messages.firstOrNull { it.id == focusMessageId }?.let { return it }
    }
    val q = highlightQuery.trim()
    if (q.isEmpty()) return null
    return messages.lastOrNull { msg ->
        !isSilentReply(msg) &&
            !(msg.author == MessageAuthor.USER && SyntheticInternalEventClassifier.isSynthetic(msg.text)) &&
            (
                msg.text.contains(q, ignoreCase = true) ||
                    msg.voiceNote?.transcript?.contains(q, ignoreCase = true) == true
                )
    }
}

private fun resolveLazyColumnIndexForMessage(
    listState: LazyListState,
    timelineItems: List<ChatTimelineItem>,
    targetMessageId: String,
    hasEmptyHeaderItem: Boolean,
    timelineIndexByMessageId: Map<String, Int>? = null,
): Int {
    val timelineIndex = timelineIndexByMessageId?.get(targetMessageId) ?: timelineItems.indexOfFirst { item ->
        when (item) {
            is ChatTimelineItem.MessageItem -> item.message.id == targetMessageId
            is ChatTimelineItem.SilentReceiptGroup -> item.messages.any { it.id == targetMessageId }
        }
    }
    if (timelineIndex < 0) return -1
    val targetKey = timelineItems[timelineIndex].itemKey
    val visibleItems = listState.layoutInfo.visibleItemsInfo
    visibleItems.firstOrNull { it.key == targetKey }?.let { return it.index }
    for (item in visibleItems) {
        val key = item.key as? String ?: continue
        val knownTimelineIdx = timelineIndexByMessageId?.get(key)
            ?: timelineItems.indexOfFirst { it.itemKey == key }
        if (knownTimelineIdx >= 0) {
            val baseOffset = item.index - knownTimelineIdx
            val total = listState.layoutInfo.totalItemsCount
            return if (total > 0) {
                (baseOffset + timelineIndex).coerceIn(0, total - 1)
            } else {
                (baseOffset + timelineIndex).coerceAtLeast(0)
            }
        }
    }
    val fallbackOffset = if (hasEmptyHeaderItem) 1 else 0
    val total = listState.layoutInfo.totalItemsCount
    return if (total > 0) {
        (fallbackOffset + timelineIndex).coerceIn(0, total - 1)
    } else {
        (fallbackOffset + timelineIndex).coerceAtLeast(0)
    }
}

@Immutable
internal data class ResolvedSpeaker(
    val name: String,
    val color: Color,
    val visorColor: Color,
    val shape: BuddyShape,
    val avatarDataUrl: String?,
    val seed: String,
)

internal fun resolveMessageSpeaker(
    msg: ChatMessage,
    session: ChatSession,
    allAgents: List<AgentProfile>,
    activeAgent: AgentProfile?,
    activeAgentShape: BuddyShape,
): ResolvedSpeaker {
    val currentSpeakerKey = msg.senderId.ifBlank { msg.senderName.ifBlank { session.agentProfileId } }
    val matchedMember = session.groupMembers.firstOrNull {
        it.agentId.equals(msg.senderId, ignoreCase = true) ||
            it.displayName.equals(msg.senderName, ignoreCase = true)
    }
    val matchedAgent = allAgents.firstOrNull {
        it.id.equals(msg.senderId, ignoreCase = true) ||
            it.displayName.equals(msg.senderName, ignoreCase = true)
    }
    val resolvedAgent = matchedAgent ?: if (session.kind != HomeItemKind.GROUP) activeAgent else null
    val speakerColor = Color(
        matchedMember?.accentHex
            ?: resolvedAgent?.accentHex
            ?: msg.senderAccentHex,
    )
    val speakerVisorColor = Color(
        resolvedAgent?.visorHex
            ?: matchedMember?.visorHex
            ?: activeAgent?.visorHex
            ?: dev.hermes.android.core.model.DEFAULT_BUDDY_VISOR_HEX,
    )
    val speakerName = msg.senderName.ifBlank {
        matchedMember?.displayName
            ?: resolvedAgent?.displayName
            ?: session.title
    }
    val speakerShape = resolvedAgent?.buddyShape
        ?: matchedMember?.buddyShape
        ?: activeAgentShape
    val speakerAvatarDataUrl = resolvedAgent?.avatarDataUrl
        ?: if (session.kind != HomeItemKind.GROUP) activeAgent?.avatarDataUrl else null
    val speakerSeed = resolvedAgent?.id
        ?: matchedMember?.agentId
        ?: currentSpeakerKey
    return ResolvedSpeaker(
        name = speakerName,
        color = speakerColor,
        visorColor = speakerVisorColor,
        shape = speakerShape,
        avatarDataUrl = speakerAvatarDataUrl,
        seed = speakerSeed,
    )
}

@Immutable
internal sealed interface ChatTimelineItem {
    val itemKey: String
    val primaryTimestampLabel: String

    @Immutable
    data class MessageItem(
        val message: ChatMessage,
        val messageIndex: Int,
    ) : ChatTimelineItem {
        override val itemKey: String get() = message.id
        override val primaryTimestampLabel: String get() = message.timestampLabel
    }

    @Immutable
    data class SilentReceiptGroup(
        val messages: List<ChatMessage>,
        val firstMessageIndex: Int,
    ) : ChatTimelineItem {
        override val itemKey: String get() = "silent-group-${messages.first().id}"
        override val primaryTimestampLabel: String get() = messages.first().timestampLabel
    }
}

internal fun isSilentReply(msg: ChatMessage): Boolean {
    return msg.author != MessageAuthor.USER &&
        !msg.isStreaming &&
        msg.attachments.isEmpty() &&
        msg.voiceNote == null &&
        dev.hermes.android.data.isIntentionalSilenceText(msg.text)
}

internal fun buildChatTimelineItems(
    messages: List<ChatMessage>,
    includeSilentReceipts: Boolean = true,
): List<ChatTimelineItem> {
    if (messages.isEmpty()) return emptyList()
    val result = mutableListOf<ChatTimelineItem>()
    var idx = 0
    while (idx < messages.size) {
        val current = messages[idx]
        if (isSilentReply(current)) {
            val groupStart = idx
            val startDay = extractDayDividerLabel(current.timestampLabel)
            val group = mutableListOf(current)
            idx++
            while (idx < messages.size && isSilentReply(messages[idx])) {
                val nextDay = extractDayDividerLabel(messages[idx].timestampLabel)
                if (startDay != null && nextDay != null && nextDay != startDay) break
                group.add(messages[idx])
                idx++
            }
            val hasActivityToKeep = group.any { it.toolSteps.isNotEmpty() || !it.thinkingText.isNullOrBlank() }
            if (includeSilentReceipts || hasActivityToKeep) {
                result.add(ChatTimelineItem.SilentReceiptGroup(messages = group, firstMessageIndex = groupStart))
            }
        } else {
            result.add(ChatTimelineItem.MessageItem(message = current, messageIndex = idx))
            idx++
        }
    }
    return result
}

internal fun formatSilentReceiptLabel(
    isGroupChat: Boolean,
    speakerNames: List<String>,
    context: Context? = null,
): String {
    val uniqueNames = speakerNames.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    if (!isGroupChat) {
        return context?.getString(R.string.chat_silent_ack) ?: "Acknowledged silently"
    }
    return when (uniqueNames.size) {
        0 -> context?.getString(R.string.chat_silent_ack) ?: "Acknowledged silently"
        1 -> context?.getString(R.string.chat_silent_one, uniqueNames[0]) ?: "${uniqueNames[0]} · silent"
        2 -> context?.getString(R.string.chat_silent_two, uniqueNames[0], uniqueNames[1])
            ?: "${uniqueNames[0]} & ${uniqueNames[1]} · silent"
        else -> context?.getString(R.string.chat_silent_many, uniqueNames[0], uniqueNames[1], uniqueNames.size - 2)
            ?: "${uniqueNames[0]}, ${uniqueNames[1]} +${uniqueNames.size - 2} · silent"
    }
}

@Immutable
private data class SilentAgentEntry(
    val displayName: String,
    val accentColor: Color,
    val buddyShape: BuddyShape,
    val avatarDataUrl: String?,
    val animationSeed: String,
    val toolCount: Int,
)

/**
 * Option 2A · Quiet Receipt:
 * Collapses one or more consecutive `[SILENT]` assistant replies into a single centered
 * fading hairline stamp with stacked sleeping buddy avatars and an optional minimal anchored Popup.
 */
@Composable
private fun SilentReceiptRow(
    agents: List<SilentAgentEntry>,
    isGroupChat: Boolean,
    isDimmed: Boolean,
) {
    val colors = Tinta.colors
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    var showPopover by remember(agents) { mutableStateOf(false) }
    val rowAlpha by animateFloatAsState(
        targetValue = if (isDimmed) 0.34f else 1f,
        animationSpec = tween(170),
        label = "silent-receipt-dim",
    )
    val receiptLabel = remember(isGroupChat, agents, context) {
        formatSilentReceiptLabel(
            isGroupChat = isGroupChat,
            speakerNames = agents.map { it.displayName },
            context = context,
        )
    }
    val showSilentAgentsLabel = stringResource(R.string.chat_show_silent_agents)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = rowAlpha },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = MintTouch.chip)
                .clip(RoundedCornerShape(MintShapes.sm))
                .clickable(
                    enabled = agents.isNotEmpty(),
                    onClickLabel = showSilentAgentsLabel,
                ) {
                    MintHaptics.tap(view)
                    showPopover = !showPopover
                }
                .padding(vertical = 6.dp)
                .testTag("silent_receipt_row"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(0.75.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, colors.hairline),
                        ),
                    ),
            )

            Row(
                modifier = Modifier.widthIn(max = 264.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val visibleAvatars = agents.take(4)
                if (visibleAvatars.isNotEmpty()) {
                    val avatarSize = 18.dp
                    val ringPadding = 2.dp
                    val outerSize = avatarSize + ringPadding * 2
                    val overlapStep = 14.dp
                    val stackWidth = outerSize + overlapStep * (visibleAvatars.size - 1)
                    Box(
                        modifier = Modifier
                            .width(stackWidth)
                            .height(outerSize),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        visibleAvatars.forEachIndexed { avatarIdx, entry ->
                            Box(
                                modifier = Modifier
                                    .offset(x = overlapStep * avatarIdx)
                                    .size(outerSize)
                                    .clip(CircleShape)
                                    .background(colors.bg),
                                contentAlignment = Alignment.Center,
                            ) {
                                AgentAvatar(
                                    mood = BuddyMood.SLEEPING,
                                    size = avatarSize,
                                    accentColor = entry.accentColor,
                                    avatarDataUrl = entry.avatarDataUrl,
                                    buddyShape = entry.buddyShape,
                                    animationSeed = entry.animationSeed,
                                    showDisc = false,
                                    animate = false,
                                )
                            }
                        }
                    }
                }

                Text(
                    text = receiptLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(0.75.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(colors.hairline, Color.Transparent),
                        ),
                    ),
            )
        }

        if (showPopover && agents.isNotEmpty()) {
            val marginPx = with(density) { 16.dp.roundToPx() }
            val gapPx = with(density) { 8.dp.roundToPx() }
            val topSafePx = with(density) { 56.dp.roundToPx() }
            val positionProvider = remember(marginPx, gapPx, topSafePx) {
                object : PopupPositionProvider {
                    override fun calculatePosition(
                        anchorBounds: IntRect,
                        windowSize: IntSize,
                        layoutDirection: LayoutDirection,
                        popupContentSize: IntSize,
                    ): IntOffset {
                        val centerX = (anchorBounds.left + anchorBounds.right) / 2
                        val maxX = (windowSize.width - popupContentSize.width - marginPx)
                            .coerceAtLeast(marginPx)
                        val x = (centerX - popupContentSize.width / 2).coerceIn(marginPx, maxX)
                        val aboveY = anchorBounds.top - popupContentSize.height - gapPx
                        val maxY = (windowSize.height - popupContentSize.height - marginPx)
                            .coerceAtLeast(topSafePx)
                        val y = if (aboveY >= topSafePx) {
                            aboveY
                        } else {
                            (anchorBounds.bottom + gapPx).coerceIn(topSafePx, maxY)
                        }
                        return IntOffset(x, y)
                    }
                }
            }

            Popup(
                popupPositionProvider = positionProvider,
                onDismissRequest = { showPopover = false },
                properties = PopupProperties(focusable = true),
            ) {
                val enterAnim = remember { Animatable(0f) }
                LaunchedEffect(Unit) {
                    enterAnim.animateTo(
                        1f,
                        spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
                    )
                }
                Surface(
                    color = colors.surfaceElevated,
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = 10.dp,
                    tonalElevation = 0.dp,
                    modifier = Modifier
                        .widthIn(min = 200.dp, max = 260.dp)
                        .graphicsLayer {
                            val p = enterAnim.value
                            alpha = p.coerceIn(0f, 1f)
                            val s = 0.92f + 0.08f * p
                            scaleX = s
                            scaleY = s
                        }
                        .testTag("silent_agents_popover"),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (agents.size > 1) {
                                stringResource(R.string.chat_stayed_quiet_many, agents.size)
                            } else {
                                stringResource(R.string.chat_stayed_quiet_one)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkMuted,
                        )
                        agents.forEach { entry ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                AgentAvatar(
                                    mood = BuddyMood.SLEEPING,
                                    size = 22.dp,
                                    accentColor = entry.accentColor,
                                    avatarDataUrl = entry.avatarDataUrl,
                                    buddyShape = entry.buddyShape,
                                    animationSeed = entry.animationSeed,
                                    showDisc = false,
                                    animate = false,
                                )
                                Text(
                                    text = entry.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (entry.toolCount > 0) {
                                    Text(
                                        text = if (entry.toolCount == 1) {
                                            stringResource(R.string.chat_tool_count_one)
                                        } else {
                                            stringResource(R.string.chat_tool_count_many, entry.toolCount)
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.inkMuted,
                                        maxLines = 1,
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

@Composable
private fun GroupLiveChorusIndicator(
    activeMembers: List<GroupMemberStatus>,
    allAgents: List<AgentProfile>,
    fallbackToolLabel: String?,
) {
    val colors = Tinta.colors
    val resources = LocalResources.current
    val reducedMotion = LocalReducedMotion.current
    val wavePhase = if (reducedMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "groupLiveChorus")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * kotlin.math.PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "groupChorusPhase",
        ).value
    }

    val (namesPrefix, actionSuffix) = remember(activeMembers, fallbackToolLabel, resources) {
        when (activeMembers.size) {
            0 -> "" to (
                fallbackToolLabel?.let { resources.getString(R.string.chat_status_using_tool, it) }
                    ?: resources.getString(R.string.chat_status_thinking).trimEnd('…', '.')
                )
            1 -> {
                val m = activeMembers[0]
                val action = when (m.mood) {
                    BuddyMood.USING_TOOL -> fallbackToolLabel?.let {
                        resources.getString(R.string.chat_member_using_tool_suffix, it)
                    } ?: resources.getString(R.string.chat_member_working_suffix)
                    BuddyMood.SPEAKING -> resources.getString(R.string.chat_member_writing_suffix)
                    else -> resources.getString(R.string.chat_member_thinking_suffix)
                }
                m.displayName to action
            }
            2 -> {
                val pairNames = resources.getString(
                    R.string.chat_members_pair_names,
                    activeMembers[0].displayName,
                    activeMembers[1].displayName,
                )
                pairNames to resources.getString(R.string.chat_members_writing_suffix)
            }
            else -> "" to resources.getString(R.string.chat_members_writing_count, activeMembers.size)
        }
    }

    val visibleMembers = activeMembers.take(4)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 4.dp)
            .testTag("streaming_thinking_indicator"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (visibleMembers.isNotEmpty()) {
            val avatarSize = 26.dp
            val stepDp = 18.dp
            val totalWidth = avatarSize + stepDp * (visibleMembers.size - 1)
            Box(
                modifier = Modifier
                    .width(totalWidth)
                    .height(34.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                visibleMembers.forEachIndexed { idx, member ->
                    val agent = allAgents.firstOrNull { it.id == member.agentId }
                    val bobPx = if (reducedMotion) {
                        0f
                    } else {
                        kotlin.math.sin((wavePhase - idx * 0.85f).toDouble()).toFloat() * 6f
                    }
                    val scalePulse = if (reducedMotion) {
                        1f
                    } else {
                        1f + 0.045f * kotlin.math.sin((wavePhase - idx * 0.85f).toDouble()).toFloat()
                    }
                    Box(
                        modifier = Modifier
                            .offset(x = stepDp * idx)
                            .graphicsLayer {
                                translationY = -bobPx
                                scaleX = scalePulse
                                scaleY = scalePulse
                            }
                            .size(avatarSize + 3.dp)
                            .clip(CircleShape)
                            .background(colors.bg),
                        contentAlignment = Alignment.Center,
                    ) {
                        AgentAvatar(
                            mood = member.mood,
                            size = avatarSize,
                            accentColor = Color(agent?.accentHex ?: member.accentHex),
                            avatarDataUrl = agent?.avatarDataUrl,
                            buddyShape = agent?.buddyShape ?: member.buddyShape,
                            animationSeed = member.agentId,
                            showDisc = false,
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (namesPrefix.isNotBlank()) {
                    Text(
                        text = namesPrefix,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = colors.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                Text(
                    text = actionSuffix,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = colors.inkSecondary,
                    maxLines = 1,
                    softWrap = false,
                )
                Spacer(modifier = Modifier.width(2.dp))
                // Rhythmic 3-dot Tinta wave in Electric Sky Blue
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    for (dotIdx in 0 until 3) {
                        val pulse = if (reducedMotion) {
                            0.6f
                        } else {
                            ((kotlin.math.sin((wavePhase - dotIdx * 0.9f).toDouble()) + 1.0) / 2.0).toFloat()
                        }
                        Box(
                            modifier = Modifier
                                .size(4.5.dp)
                                .graphicsLayer {
                                    alpha = 0.30f + 0.70f * pulse
                                    val s = 0.78f + 0.34f * pulse
                                    scaleX = s
                                    scaleY = s
                                }
                                .clip(CircleShape)
                                .background(colors.accent),
                        )
                    }
                }
            }
        }
    }
}

private fun extractDayDividerLabel(
    timestampLabel: String,
    todayLabel: String = "Today",
    yesterdayLabel: String = "Yesterday",
): String? {
    val trimmed = timestampLabel.trim()
    if (trimmed.isEmpty()) return null
    val lower = trimmed.lowercase()
    return when {
        lower.startsWith("yesterday") -> yesterdayLabel
        lower.startsWith("today") -> todayLabel
        Regex("^[A-Za-z]{3}\\s+\\d{1,2}\\b").containsMatchIn(trimmed) -> {
            Regex("^([A-Za-z]{3}\\s+\\d{1,2})").find(trimmed)?.groupValues?.getOrNull(1)
        }
        Regex("^\\d{1,2}:\\d{2}(?:\\s*[AP]M)?$", RegexOption.IGNORE_CASE).matches(trimmed) -> todayLabel
        else -> null
    }
}

@Composable
private fun SendBusyOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isDefault: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    val colors = Tinta.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 50.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.ink,
            modifier = Modifier.size(18.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = colors.ink,
                )
                if (isDefault) {
                    Text(
                        text = stringResource(R.string.chat_send_option_default),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = colors.inkMuted,
                    )
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = colors.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FlatQueuedMessageRow(
    text: String,
    meta: String,
    rowTestTag: String,
    sendNowTestTag: String,
    removeTestTag: String,
    onEdit: () -> Unit,
    onSendNow: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = Tinta.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .padding(horizontal = 24.dp, vertical = 14.dp)
            .testTag(rowTestTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.ink,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (meta.isNotBlank()) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkMuted,
                )
            }
        }
        Text(
            text = stringResource(R.string.chat_steer_send_now),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = colors.accent,
            modifier = Modifier
                .defaultMinSize(minHeight = 36.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onSendNow)
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .testTag(sendNowTestTag),
        )
        IconButton(
            onClick = onRemove,
            modifier = Modifier
                .size(34.dp)
                .testTag(removeTestTag),
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.action_delete),
                tint = colors.inkMuted,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

internal class SafePickMultipleVisualMedia(
    maxItems: Int = 8,
) : ActivityResultContract<PickVisualMediaRequest, List<Uri>>() {
    private val delegate = ActivityResultContracts.PickMultipleVisualMedia(maxItems = maxItems.coerceAtLeast(2))

    override fun createIntent(context: Context, input: PickVisualMediaRequest): Intent {
        val intent = delegate.createIntent(context, input)
        if (runCatching { intent.extras == null }.getOrDefault(false)) {
            runCatching { intent.replaceExtras(android.os.Bundle()) }
        }
        return intent
    }

    override fun parseResult(resultCode: Int, intent: Intent?): List<Uri> {
        if (resultCode != android.app.Activity.RESULT_OK || intent == null) return emptyList()
        return runCatching { delegate.parseResult(resultCode, intent) }
            .getOrElse {
                val collected = LinkedHashSet<Uri>()
                runCatching { intent.data }?.getOrNull()?.let { collected.add(it) }
                runCatching { intent.clipData }?.getOrNull()?.let { clip ->
                    for (i in 0 until clip.itemCount) {
                        clip.getItemAt(i)?.uri?.let { collected.add(it) }
                    }
                }
                collected.toList()
            }
    }
}

internal enum class ViewportShrinkScrollAction {
    NONE,
    SCROLL_TO_BOTTOM,
    COMPENSATE_BY_DELTA,
}

/**
 * Decides whether a viewport shrink should adjust Chat's LazyColumn scroll position.
 * Never interrupts active user scrolling, active voice recording, or sub-24px chrome jitter.
 */
internal fun shouldAutoScrollOnViewportShrink(
    isScrollInProgress: Boolean,
    isDictating: Boolean,
    shrinkPx: Int,
    stickToBottom: Boolean,
): ViewportShrinkScrollAction {
    if (isScrollInProgress || isDictating || shrinkPx < 24) {
        return ViewportShrinkScrollAction.NONE
    }
    return if (stickToBottom) {
        ViewportShrinkScrollAction.SCROLL_TO_BOTTOM
    } else {
        ViewportShrinkScrollAction.COMPENSATE_BY_DELTA
    }
}

internal enum class ChatAutoScrollMode {
    NONE,
    INSTANT,
    SMOOTH,
}

internal data class ChatAutoScrollDecision(
    val mode: ChatAutoScrollMode,
    val incrementUnreadBy: Int = 0,
)

/**
 * Stable signature for group live-chorus / member streaming activity so the Chat auto-scroll
 * effect also triggers when group agents begin thinking, writing, or running tools.
 */
internal fun buildGroupAutoScrollSignature(
    showGroupLiveChorus: Boolean,
    activeGroupMembers: List<GroupMemberStatus>,
    activeToolLabel: String?,
): String {
    if (!showGroupLiveChorus) return "idle"
    val membersPart = activeGroupMembers.joinToString(",") { "${it.agentId}:${it.mood.name}" }
    return "live|$membersPart|${activeToolLabel.orEmpty()}"
}

/**
 * Returns true when the LazyColumn is at or within [thresholdPx] of its bottom edge.
 */
internal fun isLazyListNearBottom(
    listState: LazyListState,
    thresholdPx: Int,
): Boolean {
    if (!listState.canScrollForward) return true
    val layoutInfo = listState.layoutInfo
    val totalCount = layoutInfo.totalItemsCount
    if (totalCount <= 0) return true
    val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull() ?: return false
    if (lastVisible.index < totalCount - 1) return false
    val tailBottom = lastVisible.offset + lastVisible.size + layoutInfo.afterContentPadding
    val remainingPx = tailBottom - layoutInfo.viewportEndOffset
    return remainingPx <= thresholdPx
}

/**
 * Pure auto-scroll decision for both 1:1 and Group chats:
 * - User send (`forceScroll`) always scrolls immediately to the bottom.
 * - Active user scrolling or voice dictation is never interrupted.
 * - When following the bottom (or near bottom without having scrolled up), 1:1 token streaming
 *   tracks at 120Hz via INSTANT scroll while Group turns / new replies follow via SMOOTH scroll.
 */
internal fun computeChatAutoScrollDecision(
    totalListItems: Int,
    deltaItems: Int,
    wasEmpty: Boolean,
    hasSavedScrollPosition: Boolean,
    forceScroll: Boolean,
    stickToBottom: Boolean,
    userScrolledUp: Boolean,
    isNearBottom: Boolean,
    isUserScrollInProgress: Boolean,
    isDictating: Boolean,
    isGroupChat: Boolean,
    tailChanged: Boolean,
    isLiveStreamingGrowth: Boolean,
): ChatAutoScrollDecision {
    if (totalListItems <= 0) {
        return ChatAutoScrollDecision(ChatAutoScrollMode.NONE)
    }
    if (forceScroll) {
        return ChatAutoScrollDecision(ChatAutoScrollMode.INSTANT)
    }
    if (isUserScrollInProgress || isDictating) {
        return ChatAutoScrollDecision(
            mode = ChatAutoScrollMode.NONE,
            incrementUnreadBy = deltaItems.coerceAtLeast(0),
        )
    }
    val shouldFollowBottom = stickToBottom ||
        (!userScrolledUp && isNearBottom) ||
        (wasEmpty && !hasSavedScrollPosition)
    if (!shouldFollowBottom) {
        return ChatAutoScrollDecision(
            mode = ChatAutoScrollMode.NONE,
            incrementUnreadBy = deltaItems.coerceAtLeast(0),
        )
    }
    if (wasEmpty) {
        return ChatAutoScrollDecision(ChatAutoScrollMode.INSTANT)
    }
    if (isLiveStreamingGrowth && deltaItems == 0 && !tailChanged) {
        return ChatAutoScrollDecision(ChatAutoScrollMode.INSTANT)
    }
    if (isGroupChat || deltaItems > 0 || tailChanged) {
        return ChatAutoScrollDecision(ChatAutoScrollMode.SMOOTH)
    }
    return ChatAutoScrollDecision(ChatAutoScrollMode.INSTANT)
}

/**
 * Isolated leaf composable for the Chat header Buddy so live `micRms` updates during
 * voice recording ONLY recompose this 38dp avatar, never the Chat screen or LazyColumn.
 */
@Composable
private fun ChatHeaderMicAvatar(
    mood: BuddyMood,
    accentColor: Color,
    visorColor: Color,
    avatarDataUrl: String?,
    buddyShape: BuddyShape,
    animationSeed: String,
    isDictating: Boolean,
    fallbackVoiceState: VoiceEngineState,
    voiceMeterState: StateFlow<VoiceEngineState>?,
) {
    val liveAmp = if (isDictating) {
        if (voiceMeterState != null) {
            voiceMeterState.collectAsState().value.micRms
        } else {
            fallbackVoiceState.micRms
        }
    } else {
        0f
    }
    AgentAvatar(
        mood = mood,
        size = 38.dp,
        accentColor = accentColor,
        visorColor = visorColor,
        avatarDataUrl = avatarDataUrl,
        buddyShape = buddyShape,
        animationSeed = animationSeed,
        showDisc = false,
        micAmplitude = liveAmp,
        interactiveBoop = true,
        modifier = Modifier.testTag("chat_header_buddy"),
    )
}

/**
 * Strictly isolated recording bar leaf composable: owns the 1s timer, pulsing record dot,
 * and live waveform StateFlow collection at a fixed 44dp height so recording ticks and
 * 60Hz mic amplitude updates NEVER recompose or resize Chat's LazyColumn.
 */
@Composable
private fun ChatDictationStatusBar(
    isLockedDictating: Boolean,
    isHoldingVoice: Boolean,
    isTranscribing: Boolean,
    voiceDragXProvider: () -> Float,
    cancelProgressProvider: () -> Float,
    fallbackVoiceState: VoiceEngineState,
    voiceMeterState: StateFlow<VoiceEngineState>?,
    onCancel: () -> Unit,
) {
    val colors = Tinta.colors
    val reducedMotion = LocalReducedMotion.current
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    LaunchedEffect(isTranscribing) {
        if (!isTranscribing) {
            while (true) {
                delay(1_000L)
                elapsedSeconds += 1
            }
        }
    }
    val recDotAlphaState = if (!isTranscribing && !reducedMotion) {
        val pulseTransition = rememberInfiniteTransition(label = "rec-dot-pulse")
        pulseTransition.animateFloat(
            initialValue = 1f,
            targetValue = 0.25f,
            animationSpec = infiniteRepeatable(
                animation = tween(650, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "rec-dot-alpha",
        )
    } else {
        null
    }
    val liveVoiceState = if (voiceMeterState != null) {
        voiceMeterState.collectAsState().value
    } else {
        fallbackVoiceState
    }
    val mins = elapsedSeconds / 60
    val secs = elapsedSeconds % 60
    val timerLabel = String.format(Locale.US, "%d:%02d", mins, secs)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(MintTouch.icon)
            .background(colors.surface)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                }
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (isLockedDictating) {
            val cancelInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(MintTouch.icon)
                    .tactilePress(cancelInteraction, 0.90f)
                    .clip(CircleShape)
                    .background(colors.surfaceElevated)
                    .clickable(interactionSource = cancelInteraction, indication = null, onClick = onCancel)
                    .testTag("dictation_cancel_button"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.chat_dictate_cancel),
                    tint = colors.ink,
                    modifier = Modifier.size(19.dp),
                )
            }
        } else {
            Spacer(modifier = Modifier.width(6.dp))
        }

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
                    text = stringResource(R.string.chat_voice_transcribing),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .graphicsLayer { alpha = recDotAlphaState?.value ?: 1f }
                    .clip(CircleShape)
                    .background(colors.danger),
            )
            Text(
                text = timerLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum",
                ),
                color = colors.ink,
                maxLines = 1,
            )
            if (isHoldingVoice) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clipToBounds(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset { IntOffset((voiceDragXProvider() * 0.45f).roundToInt(), 0) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AudioWaveformBar(
                            amplitudes = liveVoiceState.amplitudeBars,
                            barCount = 24,
                            barColor = colors.ink,
                            inactiveColor = colors.inkMuted.copy(alpha = 0.28f),
                            height = 28.dp,
                            isActive = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dictation_waveform"),
                        )
                        Text(
                            text = stringResource(R.string.chat_dictate_slide_cancel),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (cancelProgressProvider() > 0.5f) colors.danger else colors.inkMuted,
                            maxLines = 1,
                        )
                    }
                }
            } else {
                AudioWaveformBar(
                    amplitudes = liveVoiceState.amplitudeBars,
                    barCount = 42,
                    barColor = colors.ink,
                    inactiveColor = colors.inkMuted.copy(alpha = 0.28f),
                    height = 28.dp,
                    isActive = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dictation_waveform"),
                )
            }
        }
    }
}
