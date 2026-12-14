package dev.hermes.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.hermes.android.R
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.ui.theme.MintHaptics
import dev.hermes.android.ui.theme.MintShapes
import dev.hermes.android.ui.theme.MintTouch
import dev.hermes.android.ui.theme.Tinta
import dev.hermes.android.ui.theme.tactilePress

/**
 * Compact flat trigger row that replaces bulky horizontal agent chip rows across Settings & forms.
 */
@Composable
fun AgentPickerFieldRow(
    label: String,
    selectedAgent: AgentProfile?,
    fallbackLabel: String = "",
    subtitle: String? = null,
    enabled: Boolean = true,
    testTag: String = "agent_picker_trigger",
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Tinta.colors
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clip(RoundedCornerShape(MintShapes.md))
            .background(colors.surface)
            .tactilePress(interaction, 0.985f)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
            ) {
                MintHaptics.tap(view)
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = if (enabled) colors.ink else colors.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            if (selectedAgent != null) {
                AgentAvatar(
                    mood = BuddyMood.IDLE,
                    size = 24.dp,
                    accentColor = Color(selectedAgent.accentHex),
                    avatarDataUrl = selectedAgent.avatarDataUrl,
                    buddyShape = selectedAgent.buddyShape,
                    animationSeed = selectedAgent.id,
                    showDisc = false,
                )
            }
            Text(
                text = selectedAgent?.displayName ?: fallbackLabel,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = if (enabled) colors.ink else colors.inkMuted,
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
}

/**
 * Compact flat trigger row for multi-agent selections (Notification scope, Create/Manage Group).
 */
@Composable
fun MultiAgentPickerFieldRow(
    label: String,
    selectedAgents: List<AgentProfile>,
    summaryLabel: String,
    subtitle: String? = null,
    testTag: String = "multi_agent_picker_trigger",
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = Tinta.colors.surface,
    horizontalPadding: Dp = 14.dp,
) {
    val colors = Tinta.colors
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clip(RoundedCornerShape(MintShapes.md))
            .background(containerColor)
            .tactilePress(interaction, 0.985f)
            .clickable(interactionSource = interaction, indication = null) {
                MintHaptics.tap(view)
                onClick()
            }
            .padding(horizontal = horizontalPadding, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (selectedAgents.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    selectedAgents.take(3).forEach { agent ->
                        AgentAvatar(
                            mood = BuddyMood.IDLE,
                            size = 20.dp,
                            accentColor = Color(agent.accentHex),
                            avatarDataUrl = agent.avatarDataUrl,
                            buddyShape = agent.buddyShape,
                            animationSeed = agent.id,
                            showDisc = false,
                        )
                    }
                }
            }
            Text(
                text = summaryLabel,
                style = MaterialTheme.typography.labelMedium,
                color = colors.inkSecondary,
                maxLines = 1,
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.inkMuted,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/**
 * Option #2 Quick Sheet + Recents searchable single-agent picker (1-tap select & auto-close).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SingleAgentPickerSheet(
    title: String = stringResource(R.string.agent_picker_choose_agent),
    agents: List<AgentProfile>,
    selectedAgentId: String,
    onSelect: (AgentProfile) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = Tinta.colors
    val view = LocalView.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }

    val filtered = remember(agents, query) {
        filterAgentsByQuery(agents, query)
    }
    val recents = remember(agents, selectedAgentId) {
        buildRecentStrip(agents, selectedAgentId)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceElevated,
        contentColor = colors.ink,
        shape = RoundedCornerShape(topStart = MintShapes.xl, topEnd = MintShapes.xl),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp)
                .testTag("single_agent_picker_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink,
                )
                Text(
                    text = stringResource(R.string.agent_picker_count, agents.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkMuted,
                )
            }

            AgentPickerSearchField(
                query = query,
                onQueryChange = { query = it },
            )

            if (query.isBlank() && recents.size >= 2) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    recents.forEach { agent ->
                        val isSelected = agent.id == selectedAgentId
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(MintShapes.sm))
                                .clickable {
                                    MintHaptics.tap(view)
                                    onSelect(agent)
                                    onDismiss()
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                .testTag("agent_picker_recent_${agent.id}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(1.5.dp, colors.ink, CircleShape)
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .padding(3.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                AgentAvatar(
                                    mood = BuddyMood.IDLE,
                                    size = 32.dp,
                                    accentColor = Color(agent.accentHex),
                                    avatarDataUrl = agent.avatarDataUrl,
                                    buddyShape = agent.buddyShape,
                                    animationSeed = agent.id,
                                    showDisc = false,
                                )
                            }
                            Text(
                                text = agent.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) colors.ink else colors.inkMuted,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 0.75.dp, color = colors.hairline)
            }

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.agent_picker_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkMuted,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(filtered, key = { it.id }) { agent ->
                        val isSelected = agent.id == selectedAgentId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .clip(RoundedCornerShape(MintShapes.md))
                                .background(if (isSelected) colors.surface else Color.Transparent)
                                .clickable {
                                    MintHaptics.tap(view)
                                    onSelect(agent)
                                    onDismiss()
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("agent_picker_item_${agent.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            AgentAvatar(
                                mood = BuddyMood.IDLE,
                                size = 30.dp,
                                accentColor = Color(agent.accentHex),
                                avatarDataUrl = agent.avatarDataUrl,
                                buddyShape = agent.buddyShape,
                                animationSeed = agent.id,
                                showDisc = false,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.dp),
                            ) {
                                Text(
                                    text = agent.displayName,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                    color = colors.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val sub = agent.description.ifBlank { agent.model }
                                if (sub.isNotBlank()) {
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.inkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = colors.ink,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Option #2 Quick Sheet searchable multi-agent picker (for Notification scope & Group members).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultiAgentPickerSheet(
    title: String = stringResource(R.string.agent_picker_choose_agents),
    agents: List<AgentProfile>,
    selectedAgentIds: Set<String>,
    minSelection: Int = 0,
    maxSelection: Int = Int.MAX_VALUE,
    onToggleAgent: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = Tinta.colors
    val view = LocalView.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }

    val filtered = remember(agents, query) {
        filterAgentsByQuery(agents, query)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceElevated,
        contentColor = colors.ink,
        shape = RoundedCornerShape(topStart = MintShapes.xl, topEnd = MintShapes.xl),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp)
                .testTag("multi_agent_picker_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink,
                )
                Text(
                    text = stringResource(R.string.agent_picker_selected_count, selectedAgentIds.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkMuted,
                )
            }

            AgentPickerSearchField(
                query = query,
                onQueryChange = { query = it },
            )

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.agent_picker_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkMuted,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 340.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(filtered, key = { it.id }) { agent ->
                        val isSelected = agent.id in selectedAgentIds
                        val canUnselect = selectedAgentIds.size > minSelection
                        val canSelect = selectedAgentIds.size < maxSelection
                        val rowEnabled = (isSelected && canUnselect) || (!isSelected && canSelect)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .clip(RoundedCornerShape(MintShapes.md))
                                .background(if (isSelected) colors.surface else Color.Transparent)
                                .clickable(enabled = rowEnabled) {
                                    MintHaptics.toggle(view, !isSelected)
                                    onToggleAgent(agent.id)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("multi_agent_picker_item_${agent.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            AgentAvatar(
                                mood = BuddyMood.IDLE,
                                size = 30.dp,
                                accentColor = Color(agent.accentHex),
                                avatarDataUrl = agent.avatarDataUrl,
                                buddyShape = agent.buddyShape,
                                animationSeed = agent.id,
                                showDisc = false,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.dp),
                            ) {
                                Text(
                                    text = agent.displayName,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                    color = if (isSelected || rowEnabled) colors.ink else colors.inkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val sub = agent.description.ifBlank { agent.model }
                                if (sub.isNotBlank()) {
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.inkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) colors.primary else colors.surface)
                                    .border(
                                        width = 0.75.dp,
                                        color = if (isSelected) colors.primary else colors.hairlineStrong,
                                        shape = CircleShape,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = colors.onPrimary,
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    MintHaptics.confirm(view)
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(MintTouch.std)
                    .testTag("multi_agent_picker_done"),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                ),
            ) {
                Text(
                    text = stringResource(R.string.agent_picker_done_count, selectedAgentIds.size),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun AgentPickerSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    val colors = Tinta.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 44.dp)
            .clip(CircleShape)
            .background(colors.surface)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = colors.inkMuted,
            modifier = Modifier.size(18.dp),
        )
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (query.isEmpty()) {
                Text(
                    text = stringResource(R.string.agent_picker_search_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkMuted,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.ink),
                cursorBrush = SolidColor(colors.ink),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("agent_picker_search_input"),
            )
        }
        if (query.isNotEmpty()) {
            IconButton(
                onClick = { onQueryChange("") },
                modifier = Modifier.size(28.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_clear_search),
                    tint = colors.inkMuted,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

private fun filterAgentsByQuery(
    agents: List<AgentProfile>,
    query: String,
): List<AgentProfile> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return agents
    return agents.filter { agent ->
        agent.displayName.lowercase().contains(q) ||
            agent.id.lowercase().contains(q) ||
            agent.description.lowercase().contains(q) ||
            agent.model.lowercase().contains(q)
    }
}

private fun buildRecentStrip(
    agents: List<AgentProfile>,
    selectedAgentId: String,
): List<AgentProfile> {
    if (agents.size <= 3) return emptyList()
    val selected = agents.firstOrNull { it.id == selectedAgentId }
    val others = agents.filterNot { it.id == selectedAgentId }.take(if (selected != null) 2 else 3)
    return listOfNotNull(selected) + others
}
