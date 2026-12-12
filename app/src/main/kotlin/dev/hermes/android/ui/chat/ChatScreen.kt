package dev.hermes.android.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.hermes.android.core.model.ApprovalChoice
import dev.hermes.android.core.model.ApprovalRequest
import dev.hermes.android.core.model.ChatMessage
import dev.hermes.android.core.model.ChatSession
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.MessageAuthor
import dev.hermes.android.core.model.RiskLevel
import dev.hermes.android.core.model.ToolStep
import dev.hermes.android.ui.components.GroupDuoBuddy
import dev.hermes.android.ui.components.MidnightMintBuddy
import dev.hermes.android.ui.components.ProjectBuddyBadge
import dev.hermes.android.ui.theme.AmberApproval
import dev.hermes.android.ui.theme.AmberSurface
import dev.hermes.android.ui.theme.CoralDanger
import dev.hermes.android.ui.theme.CoralSurface
import dev.hermes.android.ui.theme.HermesMonoFamily
import dev.hermes.android.ui.theme.InkMuted
import dev.hermes.android.ui.theme.InkPrimary
import dev.hermes.android.ui.theme.InkSecondary
import dev.hermes.android.ui.theme.MidnightBg
import dev.hermes.android.ui.theme.MidnightHairline
import dev.hermes.android.ui.theme.MidnightSurface
import dev.hermes.android.ui.theme.MidnightSurfaceElevated
import dev.hermes.android.ui.theme.MintOnPrimary
import dev.hermes.android.ui.theme.MintPrimary
import dev.hermes.android.ui.theme.MintSubtle

@Composable
fun ChatScreen(
    session: ChatSession,
    onBack: () -> Unit,
    onOpenVoice: () -> Unit,
    onSendMessage: (String) -> Unit,
    onSteer: (String) -> Unit,
    onStop: () -> Unit,
    onRespondApproval: (ApprovalChoice) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(session.messages.size, session.pendingApproval?.requestId) {
        val total = session.messages.size + if (session.pendingApproval != null) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem((total - 1).coerceAtLeast(0))
        }
    }

    Scaffold(
        containerColor = MidnightBg,
        topBar = {
            Column(modifier = Modifier.background(MidnightBg)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = InkPrimary,
                        )
                    }
                    when (session.kind) {
                        HomeItemKind.AGENT -> MidnightMintBuddy(mood = session.activeMood, size = 40.dp)
                        HomeItemKind.GROUP -> GroupDuoBuddy(
                            primaryAccent = MintPrimary,
                            secondaryAccent = Color(0xFF60A5FA),
                            size = 40.dp,
                        )

                        HomeItemKind.PROJECT -> ProjectBuddyBadge(accentColor = MintPrimary, size = 40.dp)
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
                            text = session.activeToolLabel ?: session.subtitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (session.pendingApproval != null) AmberApproval else InkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = onOpenVoice) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = "Voice mode",
                            tint = MintPrimary,
                        )
                    }
                }
                HorizontalDivider(color = MidnightHairline, thickness = 1.dp)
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
                HorizontalDivider(color = MidnightHairline, thickness = 1.dp)
                if (session.isStreaming) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = session.activeToolLabel ?: "Streaming reply...",
                            style = MaterialTheme.typography.labelMedium,
                            color = MintPrimary,
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(CoralSurface)
                                .border(1.dp, CoralDanger.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onStop()
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = "Stop",
                                tint = CoralDanger,
                                modifier = Modifier.size(16.dp),
                            )
                            Text("Stop", style = MaterialTheme.typography.labelMedium, color = CoralDanger)
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        placeholder = {
                            Text(
                                text = if (session.isStreaming) "Steer the active turn..." else "Message ${session.title}...",
                                color = InkMuted,
                            )
                        },
                        maxLines = 4,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(22.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MidnightSurface,
                            unfocusedContainerColor = MidnightSurface,
                            focusedBorderColor = MintPrimary,
                            unfocusedBorderColor = MidnightHairline,
                            focusedTextColor = InkPrimary,
                            unfocusedTextColor = InkPrimary,
                        ),
                    )
                    val canSubmit = draft.isNotBlank()
                    if (session.isStreaming && canSubmit) {
                        Button(
                            onClick = {
                                onSteer(draft)
                                draft = ""
                            },
                            shape = RoundedCornerShape(22.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MintPrimary,
                                contentColor = MintOnPrimary,
                            ),
                            modifier = Modifier.height(52.dp),
                        ) {
                            Text("Steer", style = MaterialTheme.typography.labelLarge)
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(if (canSubmit) MintPrimary else MidnightSurfaceElevated)
                                .clickable(enabled = canSubmit) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSendMessage(draft)
                                    draft = ""
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send",
                                tint = if (canSubmit) MintOnPrimary else InkMuted,
                            )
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
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(session.messages, key = { it.id }) { msg ->
                ChatMessageRow(
                    message = msg,
                    showSenderHeader = session.kind == HomeItemKind.GROUP,
                )
            }

            session.pendingApproval?.let { approval ->
                item(key = "approval-${approval.requestId}") {
                    ApprovalCard(
                        approval = approval,
                        onChoose = { choice ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onRespondApproval(choice)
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
    showSenderHeader: Boolean,
) {
    if (message.author == MessageAuthor.USER) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp))
                    .background(MidnightSurfaceElevated)
                    .border(
                        1.dp,
                        MidnightHairline,
                        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp),
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = InkPrimary,
                )
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (showSenderHeader && message.senderName.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(Color(message.senderAccentHex), CircleShape),
                    )
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(message.senderAccentHex),
                    )
                }
            }

            if (!message.resolvedApprovalSummary.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(MintSubtle)
                        .border(1.dp, MidnightHairline, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MintPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = message.resolvedApprovalSummary!!,
                        style = MaterialTheme.typography.labelMedium,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (!message.thinkingText.isNullOrBlank()) {
                CollapsibleStepRow(
                    title = "Thinking",
                    subtitle = "Tap to inspect",
                    body = message.thinkingText!!,
                )
            }

            message.toolSteps.forEach { step ->
                ToolStepCollapsible(step = step)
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
}

@Composable
private fun CollapsibleStepRow(
    title: String,
    subtitle: String,
    body: String,
) {
    var expanded by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MidnightSurface)
            .border(1.dp, MidnightHairline, RoundedCornerShape(14.dp))
            .clickable { expanded = !expanded }
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = InkSecondary)
                Text(subtitle, style = MaterialTheme.typography.labelMedium, color = InkMuted)
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = InkMuted,
                modifier = Modifier.size(18.dp),
            )
        }
        AnimatedVisibility(visible = expanded) {
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = InkMuted,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun ToolStepCollapsible(step: ToolStep) {
    var expanded by remember { mutableStateOf(false) }
    val duration = step.durationSeconds?.let { String.format("%.1fs", it) } ?: if (step.isRunning) "running" else ""
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MidnightSurface)
            .border(1.dp, MidnightHairline, RoundedCornerShape(14.dp))
            .clickable { expanded = !expanded }
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Build,
                    contentDescription = null,
                    tint = MintPrimary,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = step.name,
                    style = MaterialTheme.typography.labelSmall,
                    color = InkPrimary,
                )
                if (step.summary.isNotBlank()) {
                    Text(
                        text = step.summary,
                        style = MaterialTheme.typography.labelMedium,
                        color = InkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (duration.isNotBlank()) {
                Text(duration, style = MaterialTheme.typography.labelSmall, color = InkMuted)
            }
        }
        AnimatedVisibility(visible = expanded) {
            Text(
                text = step.preview.ifBlank { step.summary },
                style = MaterialTheme.typography.labelSmall,
                fontFamily = HermesMonoFamily,
                color = InkSecondary,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun ApprovalCard(
    approval: ApprovalRequest,
    onChoose: (ApprovalChoice) -> Unit,
) {
    val isHighRisk = approval.risk == RiskLevel.HIGH
    val secondaryChoices = approval.effectiveSecondaryChoices()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(AmberSurface)
            .border(1.dp, AmberApproval.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Approval needed · ${approval.toolName}",
                style = MaterialTheme.typography.titleMedium,
                color = InkPrimary,
            )
            if (isHighRisk) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(CoralSurface)
                        .border(1.dp, CoralDanger, RoundedCornerShape(999.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = CoralDanger,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "High risk",
                        style = MaterialTheme.typography.labelSmall,
                        color = CoralDanger,
                    )
                }
            }
        }

        if (approval.description.isNotBlank()) {
            Text(
                text = approval.description,
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary,
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MidnightBg)
                .border(1.dp, MidnightHairline, RoundedCornerShape(12.dp))
                .padding(12.dp),
        ) {
            Text(
                text = approval.command,
                fontFamily = HermesMonoFamily,
                style = MaterialTheme.typography.bodyMedium,
                color = InkPrimary,
            )
        }

        // Primary 1-tap big actions (>= 56dp height)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = { onChoose(ApprovalChoice.ONCE) },
                modifier = Modifier
                    .weight(1.3f)
                    .height(58.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MintPrimary,
                    contentColor = MintOnPrimary,
                ),
            ) {
                Text(
                    text = "Yes, this once",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            OutlinedButton(
                onClick = { onChoose(ApprovalChoice.DENY) },
                modifier = Modifier
                    .weight(0.9f)
                    .height(58.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text(
                    text = "No",
                    style = MaterialTheme.typography.labelLarge,
                    color = InkPrimary,
                )
            }
        }

        if (secondaryChoices.isNotEmpty()) {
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
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = InkSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(MidnightSurface)
                            .border(1.dp, MidnightHairline, RoundedCornerShape(10.dp))
                            .clickable { onChoose(choice) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }

        if (isHighRisk) {
            Text(
                text = "High-risk commands cannot be set to Always.",
                style = MaterialTheme.typography.labelMedium,
                color = CoralDanger,
            )
        }
    }
}
