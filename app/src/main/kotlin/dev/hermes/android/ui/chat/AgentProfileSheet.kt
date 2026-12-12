package dev.hermes.android.ui.chat

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.AgentProfileDetails
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.ui.components.AgentAccentSwatches
import dev.hermes.android.ui.components.AgentAvatar
import dev.hermes.android.ui.components.MidnightMintBuddy
import dev.hermes.android.ui.theme.HermesMonoStyle
import dev.hermes.android.ui.theme.InkMuted
import dev.hermes.android.ui.theme.InkPrimary
import dev.hermes.android.ui.theme.InkSecondary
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

private enum class AvatarPickerMode {
    BUDDY,
    PHOTO,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentProfileSheet(
    agent: AgentProfile,
    details: AgentProfileDetails?,
    isDefaultTalkAgent: Boolean,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onLoadDetails: () -> Unit,
    onSaveProfile: (displayName: String, accentHex: Long, description: String, soul: String?, buddyShape: BuddyShape) -> Unit,
    onUploadAvatar: (dataUrl: String) -> Unit,
    onClearAvatar: () -> Unit,
    onSetDefaultTalkAgent: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val hasExistingPhoto = agent.hasAvatar || !agent.avatarDataUrl.isNullOrBlank()
    var nameInput by remember(agent.id) { mutableStateOf(agent.displayName) }
    var descriptionInput by remember(agent.id) { mutableStateOf(agent.description) }
    var selectedAccent by remember(agent.id) { mutableLongStateOf(agent.accentHex) }
    var selectedShape by remember(agent.id) { mutableStateOf(agent.buddyShape) }
    var avatarMode by remember(agent.id) {
        mutableStateOf(if (hasExistingPhoto) AvatarPickerMode.PHOTO else AvatarPickerMode.BUDDY)
    }
    var localPhotoDataUrl by remember(agent.id) { mutableStateOf(agent.avatarDataUrl) }
    var soulInput by remember(agent.id) { mutableStateOf(details?.soul.orEmpty()) }
    var soulEdited by remember(agent.id) { mutableStateOf(false) }
    var showSoulEditor by remember(agent.id) { mutableStateOf(false) }

    LaunchedEffect(agent.id) {
        onLoadDetails()
    }

    LaunchedEffect(agent.avatarDataUrl) {
        if (!agent.avatarDataUrl.isNullOrBlank()) {
            localPhotoDataUrl = agent.avatarDataUrl
        }
    }

    LaunchedEffect(details) {
        if (details != null) {
            if (descriptionInput.isBlank() && details.description.isNotBlank()) {
                descriptionInput = details.description
            }
            if (!soulEdited && details.soul.isNotBlank()) {
                soulInput = details.soul
            }
        }
    }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val dataUrl = withContext(Dispatchers.IO) { encodeAvatarUriToDataUrl(context, uri) }
                if (!dataUrl.isNullOrBlank()) {
                    localPhotoDataUrl = dataUrl
                    avatarMode = AvatarPickerMode.PHOTO
                    onUploadAvatar(dataUrl)
                }
            }
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = MidnightSurfaceElevated,
        unfocusedContainerColor = MidnightSurfaceElevated,
        focusedBorderColor = MintPrimary,
        unfocusedBorderColor = MidnightHairlineStrong,
        focusedTextColor = InkPrimary,
        unfocusedTextColor = InkPrimary,
        cursorColor = MintPrimary,
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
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
                .padding(bottom = 28.dp)
                .testTag("agent_profile_sheet"),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Live Avatar preview + Animated buddy vs Profile photo switcher
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .clickable {
                            MintHaptics.tap(view)
                            if (avatarMode == AvatarPickerMode.PHOTO) {
                                avatarPicker.launch("image/*")
                            } else {
                                val entries = BuddyShape.entries
                                val nextIdx = (entries.indexOf(selectedShape) + 1) % entries.size
                                selectedShape = entries[nextIdx]
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (avatarMode == AvatarPickerMode.PHOTO && !localPhotoDataUrl.isNullOrBlank()) {
                        AgentAvatar(
                            mood = BuddyMood.IDLE,
                            size = 92.dp,
                            accentColor = Color(selectedAccent),
                            avatarDataUrl = localPhotoDataUrl,
                            buddyShape = selectedShape,
                            animationSeed = "preview:${agent.id}",
                            showDisc = true,
                            contentDescription = agent.displayName,
                        )
                    } else if (avatarMode == AvatarPickerMode.PHOTO) {
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .clip(CircleShape)
                                .background(MidnightSurfaceElevated)
                                .border(1.5.dp, Color(selectedAccent).copy(alpha = 0.72f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoCamera,
                                contentDescription = "Choose photo",
                                tint = InkSecondary,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                    } else {
                        MidnightMintBuddy(
                            mood = BuddyMood.IDLE,
                            size = 92.dp,
                            accentColor = Color(selectedAccent),
                            shape = selectedShape,
                            animationSeed = "preview:${agent.id}:${selectedShape.wireValue}",
                            showDisc = true,
                            contentDescription = "${agent.displayName} (${selectedShape.label})",
                        )
                    }

                    if (avatarMode == AvatarPickerMode.PHOTO) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(MintPrimary)
                                .border(2.dp, MidnightSurface, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoCamera,
                                contentDescription = "Change photo",
                                tint = MintOnPrimary,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }

                // Segmented toggle: Animated buddy vs Profile photo
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(MidnightSurfaceElevated)
                        .border(1.dp, MidnightHairline, CircleShape)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AvatarModeSegment(
                        label = "Animated buddy",
                        icon = Icons.Rounded.AutoAwesome,
                        selected = avatarMode == AvatarPickerMode.BUDDY,
                        tag = "avatar_mode_buddy",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            MintHaptics.tap(view)
                            avatarMode = AvatarPickerMode.BUDDY
                        },
                    )
                    AvatarModeSegment(
                        label = "Profile photo",
                        icon = Icons.Rounded.PhotoLibrary,
                        selected = avatarMode == AvatarPickerMode.PHOTO,
                        tag = "avatar_mode_photo",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            MintHaptics.tap(view)
                            avatarMode = AvatarPickerMode.PHOTO
                        },
                    )
                }

                // Metadata badges (profile id, model, skills)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ProfileMetaPill(text = "@${agent.id}", mono = true)
                    val modelLabel = details?.model?.ifBlank { agent.model } ?: agent.model
                    if (modelLabel.isNotBlank()) {
                        ProfileMetaPill(text = modelLabel.substringAfterLast('/'))
                    }
                    val skills = details?.enabledSkillCount ?: agent.skillCount
                    if (skills > 0) {
                        ProfileMetaPill(text = "$skills skills")
                    }
                }
            }

            // Mode-specific avatar controls
            if (avatarMode == AvatarPickerMode.BUDDY) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Buddy style",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkMuted,
                    )
                    BuddyShapeGrid(
                        selectedShape = selectedShape,
                        accentColor = Color(selectedAccent),
                        onSelectShape = { shape ->
                            MintHaptics.tap(view)
                            selectedShape = shape
                        },
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(MintShapes.md),
                    color = MidnightSurfaceElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MidnightHairline, RoundedCornerShape(MintShapes.md)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = if (localPhotoDataUrl.isNullOrBlank()) {
                                "Upload a custom image for this agent, or switch to Animated buddy anytime."
                            } else {
                                "Using a custom profile photo. You can replace it or switch back to an animated buddy."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MintSoft,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .border(1.dp, MintPrimary.copy(alpha = 0.5f), CircleShape)
                                    .clickable {
                                        MintHaptics.tap(view)
                                        avatarPicker.launch("image/*")
                                    }
                                    .testTag("profile_change_icon_button"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PhotoCamera,
                                        contentDescription = null,
                                        tint = MintPrimary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (localPhotoDataUrl.isNullOrBlank()) "Choose photo" else "Replace photo",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MintPrimary,
                                    )
                                }
                            }

                            if (hasExistingPhoto || !localPhotoDataUrl.isNullOrBlank()) {
                                Surface(
                                    shape = CircleShape,
                                    color = MidnightSurface,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .border(1.dp, MidnightHairline, CircleShape)
                                        .clickable {
                                            MintHaptics.tap(view)
                                            localPhotoDataUrl = null
                                            avatarMode = AvatarPickerMode.BUDDY
                                            onClearAvatar()
                                        }
                                        .testTag("profile_remove_photo_button"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = null,
                                            tint = InkSecondary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "Remove",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = InkSecondary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Accent color picker
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (avatarMode == AvatarPickerMode.BUDDY) "Buddy color" else "Accent color",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkMuted,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AgentAccentSwatches.forEach { swatchHex ->
                        val isSelected = (swatchHex and 0xFFFFFFL) == (selectedAccent and 0xFFFFFFL)
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(swatchHex))
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) InkPrimary else Color.Transparent,
                                    shape = CircleShape,
                                )
                                .clickable {
                                    MintHaptics.tap(view)
                                    selectedAccent = swatchHex
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected color",
                                    tint = MintOnPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Display name
            OutlinedTextField(
                value = nameInput,
                onValueChange = { nameInput = it },
                label = { Text("Display name") },
                placeholder = { Text("e.g. Chief of Staff", color = InkMuted) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_name_input"),
                shape = RoundedCornerShape(MintShapes.md),
                colors = fieldColors,
            )

            // Role / description
            OutlinedTextField(
                value = descriptionInput,
                onValueChange = { descriptionInput = it },
                label = { Text("Role & description") },
                placeholder = { Text("What this bot handles", color = InkMuted) },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(MintShapes.md),
                colors = fieldColors,
            )

            // Expandable SOUL.md editor
            Surface(
                shape = RoundedCornerShape(MintShapes.md),
                color = MidnightSurfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MidnightHairline, RoundedCornerShape(MintShapes.md)),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                MintHaptics.tap(view)
                                showSoulEditor = !showSoulEditor
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Instructions (SOUL.md)",
                                style = MaterialTheme.typography.titleSmall,
                                color = InkPrimary,
                            )
                            Text(
                                text = if (soulInput.isBlank()) "No custom instructions" else soulInput.lineSequence().firstOrNull().orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = InkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = if (showSoulEditor) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (showSoulEditor) "Collapse instructions" else "Expand instructions",
                            tint = InkMuted,
                        )
                    }

                    if (showSoulEditor) {
                        OutlinedTextField(
                            value = soulInput,
                            onValueChange = {
                                soulInput = it
                                soulEdited = true
                            },
                            placeholder = { Text("Write system instructions for this bot…", color = InkMuted) },
                            minLines = 4,
                            maxLines = 10,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .padding(bottom = 12.dp),
                            shape = RoundedCornerShape(MintShapes.sm),
                            colors = fieldColors,
                        )
                    }
                }
            }

            // Default Talk agent toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(MintShapes.md))
                    .background(MidnightSurfaceElevated)
                    .border(1.dp, MidnightHairline, RoundedCornerShape(MintShapes.md))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = MintPrimary,
                    modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Default voice agent",
                        style = MaterialTheme.typography.titleSmall,
                        color = InkPrimary,
                    )
                    Text(
                        text = "Answers when you start Talk.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted,
                    )
                }
                Switch(
                    checked = isDefaultTalkAgent,
                    onCheckedChange = { checked ->
                        if (checked && !isDefaultTalkAgent) {
                            MintHaptics.tap(view)
                            onSetDefaultTalkAgent()
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MintOnPrimary,
                        checkedTrackColor = MintPrimary,
                        uncheckedThumbColor = InkPrimary,
                        uncheckedTrackColor = MidnightSurface,
                        uncheckedBorderColor = MidnightHairlineStrong,
                    ),
                )
            }

            // Save button
            Button(
                onClick = {
                    MintHaptics.confirm(view)
                    if (avatarMode == AvatarPickerMode.BUDDY && hasExistingPhoto) {
                        onClearAvatar()
                    }
                    onSaveProfile(
                        nameInput.trim(),
                        selectedAccent,
                        descriptionInput.trim(),
                        if (soulEdited) soulInput else null,
                        selectedShape,
                    )
                    onDismiss()
                },
                enabled = !isSaving && nameInput.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(MintTouch.std)
                    .testTag("profile_save_button"),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MintPrimary,
                    contentColor = MintOnPrimary,
                ),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MintOnPrimary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Saving", style = MaterialTheme.typography.labelLarge)
                } else {
                    Text(
                        text = "Save profile",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}

/**
 * 2-row visual grid of all 8 animated [BuddyShape] silhouettes, each blinking and glancing
 * independently so users can pick their favorite personality right in the sheet.
 */
@Composable
fun BuddyShapeGrid(
    selectedShape: BuddyShape,
    accentColor: Color,
    onSelectShape: (BuddyShape) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rows = remember { BuddyShape.entries.chunked(4) }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        rows.forEach { rowShapes ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowShapes.forEach { shape ->
                    val isSelected = shape == selectedShape
                    val tileShape = RoundedCornerShape(MintShapes.md)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(tileShape)
                            .background(if (isSelected) MintSoft else MidnightSurfaceElevated)
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) MintPrimary else MidnightHairline,
                                shape = tileShape,
                            )
                            .clickable { onSelectShape(shape) }
                            .padding(vertical = 8.dp, horizontal = 4.dp)
                            .testTag("buddy_shape_${shape.wireValue}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        MidnightMintBuddy(
                            mood = BuddyMood.IDLE,
                            size = 44.dp,
                            accentColor = accentColor,
                            shape = shape,
                            animationSeed = "picker:${shape.wireValue}",
                            showDisc = true,
                        )
                        Text(
                            text = shape.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) MintPrimary else InkSecondary,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AvatarModeSegment(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(if (selected) MintPrimary else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp)
            .testTag(tag),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) MintOnPrimary else InkSecondary,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (selected) MintOnPrimary else InkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ProfileMetaPill(
    text: String,
    mono: Boolean = false,
) {
    Surface(
        shape = CircleShape,
        color = MintSoft,
    ) {
        Text(
            text = text,
            style = if (mono) HermesMonoStyle else MaterialTheme.typography.labelSmall,
            color = MintPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

private fun encodeAvatarUriToDataUrl(context: Context, uri: Uri): String? {
    return runCatching {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return null
        val maxDim = 256
        val longest = max(decoded.width, decoded.height)
        val scaled = if (longest > maxDim) {
            val scale = maxDim.toFloat() / longest.toFloat()
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).toInt().coerceAtLeast(1),
                (decoded.height * scale).toInt().coerceAtLeast(1),
                true,
            )
        } else {
            decoded
        }
        val jpegBytes = ByteArrayOutputStream().use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 86, out)
            out.toByteArray()
        }
        if (scaled !== decoded) scaled.recycle()
        decoded.recycle()
        "data:image/jpeg;base64,${Base64.encodeToString(jpegBytes, Base64.NO_WRAP)}"
    }.getOrNull()
}
