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
import androidx.compose.foundation.layout.imePadding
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
import dev.hermes.android.ui.theme.MintHaptics
import dev.hermes.android.ui.theme.MintShapes
import dev.hermes.android.ui.theme.MintTouch
import dev.hermes.android.ui.theme.Tinta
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
    isSaving: Boolean,
    showTechnicalTags: Boolean = false,
    onDismiss: () -> Unit,
    onLoadDetails: () -> Unit,
    onSaveProfile: (displayName: String, accentHex: Long, description: String, soul: String?, buddyShape: BuddyShape) -> Unit,
    onUploadAvatar: (dataUrl: String) -> Unit,
    onClearAvatar: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = Tinta.colors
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
        focusedContainerColor = colors.surfaceElevated,
        unfocusedContainerColor = colors.surfaceElevated,
        focusedBorderColor = colors.hairlineStrong,
        unfocusedBorderColor = Color.Transparent,
        focusedTextColor = colors.ink,
        unfocusedTextColor = colors.ink,
        cursorColor = colors.primary,
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.ink,
        shape = RoundedCornerShape(topStart = MintShapes.xl, topEnd = MintShapes.xl),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("agent_profile_sheet"),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(92.dp)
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
                            size = 88.dp,
                            accentColor = Color(selectedAccent),
                            avatarDataUrl = localPhotoDataUrl,
                            buddyShape = selectedShape,
                            animationSeed = "preview:${agent.id}",
                            showDisc = false,
                            contentDescription = agent.displayName,
                        )
                    } else if (avatarMode == AvatarPickerMode.PHOTO) {
                        Box(
                            modifier = Modifier
                                .size(88.dp)
                                .clip(CircleShape)
                                .background(colors.surfaceElevated),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoCamera,
                                contentDescription = "Choose photo",
                                tint = colors.inkSecondary,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                    } else {
                        MidnightMintBuddy(
                            mood = BuddyMood.IDLE,
                            size = 88.dp,
                            accentColor = Color(selectedAccent),
                            shape = selectedShape,
                            animationSeed = "preview:${agent.id}:${selectedShape.wireValue}",
                            showDisc = false,
                            contentDescription = "${agent.displayName} (${selectedShape.label})",
                        )
                    }

                    if (avatarMode == AvatarPickerMode.PHOTO) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(colors.primary)
                                .border(2.dp, colors.surface, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoCamera,
                                contentDescription = "Change photo",
                                tint = colors.onPrimary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }

                // Segmented toggle: Animated buddy vs Profile photo
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(colors.surfaceElevated)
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

                if (showTechnicalTags) {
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
            }

            if (avatarMode == AvatarPickerMode.BUDDY) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Buddy style",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkMuted,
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
                    color = colors.surfaceElevated,
                    modifier = Modifier.fillMaxWidth(),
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
                            color = colors.inkSecondary,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = colors.primary,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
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
                                        tint = colors.onPrimary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (localPhotoDataUrl.isNullOrBlank()) "Choose photo" else "Replace photo",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.onPrimary,
                                    )
                                }
                            }

                            if (hasExistingPhoto || !localPhotoDataUrl.isNullOrBlank()) {
                                Surface(
                                    shape = CircleShape,
                                    color = colors.surface3,
                                    modifier = Modifier
                                        .clip(CircleShape)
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
                                            tint = colors.inkSecondary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "Remove",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.inkSecondary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (avatarMode == AvatarPickerMode.BUDDY) "Buddy color" else "Accent color",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.inkMuted,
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
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(swatchHex))
                                .border(
                                    width = if (isSelected) 2.dp else 0.dp,
                                    color = if (isSelected) colors.ink else Color.Transparent,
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
                                    tint = Color(0xFF09090B),
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = nameInput,
                onValueChange = { nameInput = it },
                label = { Text("Display name", color = colors.inkMuted) },
                placeholder = { Text("e.g. Chief of Staff", color = colors.inkMuted) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_name_input"),
                shape = RoundedCornerShape(MintShapes.md),
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.ink),
                colors = fieldColors,
            )

            OutlinedTextField(
                value = descriptionInput,
                onValueChange = { descriptionInput = it },
                label = { Text("Role & description", color = colors.inkMuted) },
                placeholder = { Text("What this bot handles", color = colors.inkMuted) },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(MintShapes.md),
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.ink),
                colors = fieldColors,
            )

            Surface(
                shape = RoundedCornerShape(MintShapes.md),
                color = colors.surfaceElevated,
                modifier = Modifier.fillMaxWidth(),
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
                                color = colors.ink,
                            )
                            Text(
                                text = if (soulInput.isBlank()) "No custom instructions" else soulInput.lineSequence().firstOrNull().orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = if (showSoulEditor) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (showSoulEditor) "Collapse instructions" else "Expand instructions",
                            tint = colors.inkMuted,
                        )
                    }

                    if (showSoulEditor) {
                        OutlinedTextField(
                            value = soulInput,
                            onValueChange = {
                                soulInput = it
                                soulEdited = true
                            },
                            placeholder = { Text("Write system instructions for this bot…", color = colors.inkMuted) },
                            minLines = 4,
                            maxLines = 10,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .padding(bottom = 12.dp),
                            shape = RoundedCornerShape(MintShapes.sm),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.ink),
                            colors = fieldColors,
                        )
                    }
                }
            }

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
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                ),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = colors.onPrimary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Saving", style = MaterialTheme.typography.labelLarge)
                } else {
                    Text(
                        text = "Save profile",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
fun BuddyShapeGrid(
    selectedShape: BuddyShape,
    accentColor: Color,
    onSelectShape: (BuddyShape) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Tinta.colors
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
                            .background(if (isSelected) colors.surface3 else colors.surfaceElevated)
                            .border(
                                width = if (isSelected) 1.5.dp else 0.dp,
                                color = if (isSelected) colors.primary else Color.Transparent,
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
                            size = 42.dp,
                            accentColor = accentColor,
                            shape = shape,
                            animationSeed = "picker:${shape.wireValue}",
                            showDisc = false,
                        )
                        Text(
                            text = shape.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) colors.ink else colors.inkSecondary,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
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
    val colors = Tinta.colors
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(if (selected) colors.primary else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp)
            .testTag(tag),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) colors.onPrimary else colors.inkSecondary,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (selected) colors.onPrimary else colors.inkSecondary,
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
    val colors = Tinta.colors
    Surface(
        shape = CircleShape,
        color = colors.surfaceElevated,
    ) {
        Text(
            text = text,
            style = if (mono) HermesMonoStyle else MaterialTheme.typography.labelSmall,
            color = colors.inkSecondary,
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
