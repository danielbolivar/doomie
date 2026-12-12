package dev.hermes.android.ui.project

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.HermesProject
import dev.hermes.android.core.model.ProjectSessionSummary
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.ui.components.AgentAvatar
import dev.hermes.android.ui.components.MidnightMintBuddy
import dev.hermes.android.ui.components.ProjectBuddyBadge
import dev.hermes.android.ui.theme.InkMuted
import dev.hermes.android.ui.theme.InkPrimary
import dev.hermes.android.ui.theme.InkSecondary
import dev.hermes.android.ui.theme.MidnightBg
import dev.hermes.android.ui.theme.MidnightHairline
import dev.hermes.android.ui.theme.MidnightHairlineStrong
import dev.hermes.android.ui.theme.MidnightSurface
import dev.hermes.android.ui.theme.MidnightSurfaceElevated
import dev.hermes.android.ui.theme.MintHaptics
import dev.hermes.android.ui.theme.MintOnPrimary
import dev.hermes.android.ui.theme.MintPrimary
import dev.hermes.android.ui.theme.MintShapes
import dev.hermes.android.ui.theme.MintTouch

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ProjectScreen(
    project: HermesProject,
    sessions: List<ProjectSessionSummary>,
    agents: List<AgentProfile>,
    defaultTalkAgent: AgentProfile,
    onBack: () -> Unit,
    onOpenSession: (ProjectSessionSummary) -> Unit,
    onUpdateProject: (name: String?, description: String?) -> Unit,
    onOpenVoice: (AgentProfile) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val view = LocalView.current
    var showEditSheet by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MidnightBg,
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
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
                        contentDescription = "Back to chats",
                        tint = InkPrimary,
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                ) {
                    Text(
                        text = project.label,
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${sessions.size} chats · Hermes project",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                IconButton(
                    onClick = {
                        MintHaptics.tap(view)
                        showEditSheet = true
                    },
                    modifier = Modifier
                        .size(MintTouch.icon)
                        .testTag("project_edit_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit project",
                        tint = InkPrimary,
                    )
                }

                IconButton(
                    onClick = {
                        MintHaptics.tap(view)
                        onOpenSettings()
                    },
                    modifier = Modifier.size(MintTouch.icon),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = InkPrimary,
                    )
                }
            }
        },
        floatingActionButton = {
            Surface(
                shape = RoundedCornerShape(32.dp),
                color = MintPrimary,
                contentColor = MintOnPrimary,
                modifier = Modifier
                    .height(MintTouch.key)
                    .clip(RoundedCornerShape(32.dp))
                    .combinedClickable(
                        onClick = {
                            MintHaptics.tap(view)
                            onOpenVoice(defaultTalkAgent)
                        },
                    )
                    .semantics {
                        contentDescription = "Talk with ${defaultTalkAgent.displayName}"
                    }
                    .testTag("project_talk_fab"),
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MintOnPrimary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        MidnightMintBuddy(
                            mood = BuddyMood.IDLE,
                            size = 36.dp,
                            accentColor = Color(defaultTalkAgent.accentHex),
                            shape = defaultTalkAgent.buddyShape,
                            animationSeed = defaultTalkAgent.id,
                        )
                    }
                    Text(
                        text = "Talk",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = MintOnPrimary,
                    )
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 104.dp),
        ) {
            if (sessions.isEmpty()) {
                item(key = "empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 72.dp, horizontal = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val projAgentShape = agents.firstOrNull { it.id == project.agentProfileId }?.buddyShape
                            ?: BuddyShape.defaultFor(project.agentProfileId)
                        ProjectBuddyBadge(
                            accentColor = Color(project.accentHex),
                            size = 76.dp,
                            buddyShape = projAgentShape,
                            animationSeed = project.id,
                        )
                        Text(
                            text = "No chats in this project yet.",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary,
                        )
                        Text(
                            text = "Sessions started in ${project.label} will appear here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkMuted,
                        )
                    }
                }
            }

            itemsIndexed(sessions, key = { _, s -> s.id }) { index, summary ->
                if (index > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 92.dp),
                        thickness = 1.dp,
                        color = MidnightHairline,
                    )
                }
                val matchingAgent = agents.firstOrNull { it.id == summary.agentProfileId }
                val agentName = matchingAgent?.displayName
                    ?: summary.agentProfileId.replaceFirstChar { it.uppercase() }
                val agentAccent = Color(matchingAgent?.accentHex ?: project.accentHex)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = MintTouch.row)
                        .clickable {
                            MintHaptics.tap(view)
                            onOpenSession(summary)
                        }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AgentAvatar(
                        mood = matchingAgent?.mood ?: BuddyMood.IDLE,
                        size = 58.dp,
                        accentColor = agentAccent,
                        avatarDataUrl = matchingAgent?.avatarDataUrl,
                        buddyShape = matchingAgent?.buddyShape ?: BuddyShape.defaultFor(summary.agentProfileId),
                        animationSeed = "${summary.id}:${summary.agentProfileId}",
                        showDisc = true,
                    )

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = summary.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "$agentName: ${summary.preview.ifBlank { "Open session" }}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = summary.lastActiveLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = InkMuted,
                        )
                        if (summary.branch.isNotBlank()) {
                            Text(
                                text = summary.branch,
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MidnightSurfaceElevated)
                                    .border(1.dp, MidnightHairline, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditSheet) {
        var nameInput by remember(project.id) { mutableStateOf(project.label) }
        var descInput by remember(project.id) { mutableStateOf("") }

        ModalBottomSheet(
            onDismissRequest = { showEditSheet = false },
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
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "Edit project",
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary,
                )
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Project name", color = InkMuted) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_project_name_field"),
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
                OutlinedTextField(
                    value = descInput,
                    onValueChange = { descInput = it },
                    label = { Text("Description", color = InkMuted) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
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
                        MintHaptics.confirm(view)
                        onUpdateProject(
                            nameInput.trim().ifBlank { null },
                            descInput.trim().ifBlank { null },
                        )
                        showEditSheet = false
                    },
                    enabled = nameInput.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(MintTouch.key),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MintPrimary,
                        contentColor = MintOnPrimary,
                    ),
                ) {
                    Text("Save changes", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
