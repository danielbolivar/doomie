package dev.hermes.android.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.HomeFilter
import dev.hermes.android.core.model.HomeItemKind
import dev.hermes.android.core.model.HomeListItem
import dev.hermes.android.core.model.sortHomeItems
import dev.hermes.android.core.updater.ReleaseInfo
import dev.hermes.android.ui.components.GroupDuoBuddy
import dev.hermes.android.ui.components.MidnightMintBuddy
import dev.hermes.android.ui.components.ProjectBuddyBadge
import dev.hermes.android.ui.theme.AmberApproval
import dev.hermes.android.ui.theme.AmberSurface
import dev.hermes.android.ui.theme.InkMuted
import dev.hermes.android.ui.theme.InkPrimary
import dev.hermes.android.ui.theme.MidnightBg
import dev.hermes.android.ui.theme.MidnightHairline
import dev.hermes.android.ui.theme.MidnightSurface
import dev.hermes.android.ui.theme.MidnightSurfaceElevated
import dev.hermes.android.ui.theme.MintOnPrimary
import dev.hermes.android.ui.theme.MintPrimary
import dev.hermes.android.ui.theme.MintSubtle

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    items: List<HomeListItem>,
    agents: List<AgentProfile>,
    defaultTalkAgent: AgentProfile,
    availableUpdate: ReleaseInfo?,
    onOpenItem: (HomeListItem) -> Unit,
    onTogglePin: (String) -> Unit,
    onOpenVoice: (AgentProfile) -> Unit,
    onSelectDefaultTalkAgent: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenUpdateSheet: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var activeFilter by remember { mutableStateOf(HomeFilter.ALL) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var contextRowItem by remember { mutableStateOf<HomeListItem?>(null) }
    var showTalkPicker by remember { mutableStateOf(false) }

    val visibleItems = remember(items, activeFilter, searchQuery) {
        sortHomeItems(items = items, filter = activeFilter, query = searchQuery)
    }

    Scaffold(
        containerColor = MidnightBg,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MidnightBg)
                    .padding(top = 8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Hermes",
                        style = MaterialTheme.typography.headlineLarge,
                        color = InkPrimary,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = {
                                searchOpen = !searchOpen
                                if (!searchOpen) searchQuery = ""
                            },
                        ) {
                            Icon(
                                imageVector = if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                                contentDescription = "Search",
                                tint = InkPrimary,
                            )
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Settings",
                                tint = InkPrimary,
                            )
                        }
                    }
                }

                if (searchOpen) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search agents, groups, projects...", color = InkMuted) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MidnightSurface,
                            unfocusedContainerColor = MidnightSurface,
                            focusedBorderColor = MintPrimary,
                            unfocusedBorderColor = MidnightHairline,
                            focusedTextColor = InkPrimary,
                            unfocusedTextColor = InkPrimary,
                        ),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterPill("All", activeFilter == HomeFilter.ALL) { activeFilter = HomeFilter.ALL }
                    FilterPill("Agents", activeFilter == HomeFilter.AGENTS) { activeFilter = HomeFilter.AGENTS }
                    FilterPill("Groups", activeFilter == HomeFilter.GROUPS) { activeFilter = HomeFilter.GROUPS }
                    FilterPill("Projects", activeFilter == HomeFilter.PROJECTS) { activeFilter = HomeFilter.PROJECTS }
                }
            }
        },
        floatingActionButton = {
            // Chunky bottom-right Talk FAB: tap to talk, long-press to change default Talk agent
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MintPrimary,
                contentColor = MintOnPrimary,
                modifier = Modifier
                    .height(60.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .combinedClickable(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenVoice(defaultTalkAgent)
                        },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            showTalkPicker = true
                        },
                    ),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = "Talk",
                        tint = MintOnPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = "Talk · ${defaultTalkAgent.displayName}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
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
            if (availableUpdate != null) {
                item(key = "update-row") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MintSubtle)
                            .border(1.dp, MidnightHairline, RoundedCornerShape(14.dp))
                            .clickable(onClick = onOpenUpdateSheet)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            tint = MintPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "New version ${availableUpdate.versionTag} ready",
                            style = MaterialTheme.typography.labelLarge,
                            color = InkPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "Review",
                            style = MaterialTheme.typography.labelMedium,
                            color = MintPrimary,
                        )
                    }
                }
            }

            if (visibleItems.isEmpty()) {
                item(key = "empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 72.dp, horizontal = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MidnightMintBuddy(mood = BuddyMood.SLEEPING, size = 72.dp)
                        Text(
                            text = "Nothing matches that filter",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary,
                        )
                        Text(
                            text = "Try clearing your search or switching tabs.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkMuted,
                        )
                    }
                }
            }

            items(visibleItems, key = { it.key }) { item ->
                HomeChatRow(
                    item = item,
                    onClick = { onOpenItem(item) },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        contextRowItem = item
                    },
                )
                HorizontalDivider(
                    modifier = Modifier.padding(start = 82.dp, end = 16.dp),
                    thickness = 0.75.dp,
                    color = MidnightHairline.copy(alpha = 0.6f),
                )
            }
        }
    }

    // Long-press Pin/Unpin sheet
    contextRowItem?.let { selected ->
        ModalBottomSheet(
            onDismissRequest = { contextRowItem = null },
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
                    text = selected.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = InkPrimary,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MidnightSurfaceElevated)
                        .clickable {
                            onTogglePin(selected.key)
                            contextRowItem = null
                        }
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = null,
                        tint = MintPrimary,
                    )
                    Text(
                        text = if (selected.isPinned) "Unpin from top" else "Pin to top",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary,
                    )
                }

                if (selected.kind == HomeItemKind.AGENT) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MidnightSurfaceElevated)
                            .clickable {
                                onSelectDefaultTalkAgent(selected.targetId)
                                contextRowItem = null
                            }
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = MintPrimary,
                        )
                        Text(
                            text = "Set as default Talk agent",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary,
                        )
                    }
                }
            }
        }
    }

    // Long-press Talk FAB -> Default Talk Agent picker sheet
    if (showTalkPicker) {
        ModalBottomSheet(
            onDismissRequest = { showTalkPicker = false },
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
                    text = "Default Talk agent",
                    style = MaterialTheme.typography.titleLarge,
                    color = InkPrimary,
                )
                Text(
                    text = "Choose which agent answers when you tap Talk.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkMuted,
                )
                Spacer(modifier = Modifier.height(4.dp))
                agents.forEach { agent ->
                    val isDefault = agent.id == defaultTalkAgent.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isDefault) MintSubtle else MidnightSurfaceElevated)
                            .border(
                                width = 1.dp,
                                color = if (isDefault) MintPrimary else MidnightHairline,
                                shape = RoundedCornerShape(16.dp),
                            )
                            .clickable {
                                onSelectDefaultTalkAgent(agent.id)
                                showTalkPicker = false
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MidnightMintBuddy(
                            mood = agent.mood,
                            size = 42.dp,
                            accentColor = Color(agent.accentHex),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = agent.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = InkPrimary,
                            )
                            Text(
                                text = agent.description.ifBlank { agent.model },
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (isDefault) {
                            Text(
                                text = "Default",
                                style = MaterialTheme.typography.labelMedium,
                                color = MintPrimary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) MintSubtle else MidnightSurface,
        modifier = Modifier
            .height(38.dp)
            .clip(RoundedCornerShape(999.dp))
            .border(
                width = 1.dp,
                color = if (selected) MintPrimary else MidnightHairline,
                shape = RoundedCornerShape(999.dp),
            )
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MintPrimary else InkMuted,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeChatRow(
    item: HomeListItem,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (item.kind) {
            HomeItemKind.AGENT -> MidnightMintBuddy(
                mood = item.mood,
                size = 52.dp,
                accentColor = Color(item.accentHex),
            )

            HomeItemKind.GROUP -> GroupDuoBuddy(
                primaryAccent = Color(item.accentHex),
                secondaryAccent = Color(item.secondaryAccentHex),
                size = 52.dp,
            )

            HomeItemKind.PROJECT -> ProjectBuddyBadge(
                accentColor = Color(item.accentHex),
                size = 52.dp,
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!item.badgeText.isNullOrBlank()) {
                        Text(
                            text = item.badgeText!!,
                            style = MaterialTheme.typography.labelSmall,
                            color = InkMuted,
                            modifier = Modifier
                                .background(MidnightSurface, RoundedCornerShape(6.dp))
                                .border(1.dp, MidnightHairline, RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (item.isPinned) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = "Pinned",
                            tint = InkMuted,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Text(
                        text = item.timestampLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (item.hasPendingApproval) AmberApproval else InkMuted,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = item.preview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (item.hasPendingApproval) AmberApproval else InkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                when {
                    item.hasPendingApproval -> {
                        Text(
                            text = "Approval",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberApproval,
                            modifier = Modifier
                                .background(AmberSurface, RoundedCornerShape(999.dp))
                                .border(1.dp, AmberApproval.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }

                    item.unreadCount > 0 -> {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .background(MintPrimary, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = item.unreadCount.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MintOnPrimary,
                            )
                        }
                    }
                }
            }
        }
    }
}
