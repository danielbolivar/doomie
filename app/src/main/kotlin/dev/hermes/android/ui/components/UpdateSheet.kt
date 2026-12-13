package dev.hermes.android.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.updater.ApkInstallStatus
import dev.hermes.android.core.updater.ApkInstaller
import dev.hermes.android.core.updater.ReleaseInfo
import dev.hermes.android.core.updater.UpdateDownloadState
import dev.hermes.android.ui.theme.HermesMonoStyle
import dev.hermes.android.ui.theme.MintHaptics
import dev.hermes.android.ui.theme.MintShapes
import dev.hermes.android.ui.theme.MintTouch
import dev.hermes.android.ui.theme.Tinta
import androidx.compose.ui.unit.sp
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateBottomSheet(
    release: ReleaseInfo,
    downloadState: UpdateDownloadState,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = Tinta.colors
    var canInstallPackages by remember {
        mutableStateOf(ApkInstaller.canRequestPackageInstalls(context))
    }
    val installStatus by ApkInstaller.installStatus.collectAsState()

    DisposableEffect(Unit) {
        onDispose { ApkInstaller.resetInstallStatus() }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        canInstallPackages = ApkInstaller.canRequestPackageInstalls(context)
        if (installStatus is ApkInstallStatus.AwaitingUserConfirmation ||
            installStatus is ApkInstallStatus.Cancelled
        ) {
            ApkInstaller.resetInstallStatus()
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val buddyMood = when {
        !canInstallPackages -> BuddyMood.WAITING_APPROVAL
        downloadState is UpdateDownloadState.Downloading ||
            downloadState is UpdateDownloadState.VerifyingChecksum -> BuddyMood.THINKING
        downloadState is UpdateDownloadState.Failed ||
            installStatus is ApkInstallStatus.Failed -> BuddyMood.WAITING_APPROVAL
        else -> BuddyMood.HAPPY
    }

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
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            MidnightMintBuddy(
                mood = buddyMood,
                size = 88.dp,
                showDisc = false,
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Version ${release.versionTag} is ready",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.ink,
                    textAlign = TextAlign.Center,
                )
                val sizePrefix = formatApkSize(release.apkSizeBytes)
                Text(
                    text = if (sizePrefix != null) {
                        "$sizePrefix · from GitHub Releases"
                    } else {
                        "From GitHub Releases"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkMuted,
                    textAlign = TextAlign.Center,
                )
            }

            if (release.changelogNotes.isNotEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    release.changelogNotes.forEach { note ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = colors.inkSecondary,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(18.dp),
                            )
                            Text(
                                text = note,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.ink,
                            )
                        }
                    }
                }
            }

            if (!canInstallPackages) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.amberSurface, RoundedCornerShape(MintShapes.md))
                        .border(1.dp, colors.amberBorder, RoundedCornerShape(MintShapes.md))
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = colors.amber,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Android needs one permission",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.ink,
                        )
                        Text(
                            text = "So the app can update itself. You only grant it once.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary,
                        )
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            MintHaptics.tap(view)
                            runCatching {
                                context.startActivity(ApkInstaller.createUnknownSourcesIntent(context))
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(MintTouch.std),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                        ),
                    ) {
                        Text("Open permission", style = MaterialTheme.typography.labelLarge)
                    }

                    SecondarySheetButton(
                        label = "Not now",
                        onClick = {
                            MintHaptics.tap(view)
                            onDismiss()
                        },
                    )
                }
            } else {
                when (downloadState) {
                    UpdateDownloadState.Idle -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = {
                                    MintHaptics.tap(view)
                                    onDownload()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(MintTouch.std),
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.primary,
                                    contentColor = colors.onPrimary,
                                ),
                            ) {
                                Text("Update now", style = MaterialTheme.typography.labelLarge)
                            }
                            SecondarySheetButton(
                                label = "Not now",
                                onClick = {
                                    MintHaptics.tap(view)
                                    onDismiss()
                                },
                            )
                        }
                        Text(
                            text = "We check the package signature before installing.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkMuted,
                            textAlign = TextAlign.Center,
                        )
                    }

                    is UpdateDownloadState.Downloading -> {
                        val clampedProgress = downloadState.progress.coerceIn(0f, 1f)
                        val animatedProgress by animateFloatAsState(
                            targetValue = clampedProgress,
                            animationSpec = tween(140),
                            label = "updateDownloadProgress",
                        )
                        val percent = (clampedProgress * 100f).roundToInt()
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(MintTouch.std)
                                .clip(CircleShape)
                                .background(colors.surfaceElevated),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .fillMaxWidth(animatedProgress)
                                    .fillMaxHeight()
                                    .background(colors.accent),
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "Downloading ·",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (animatedProgress > 0.55f) colors.onAccent else colors.ink,
                                )
                                RollingCounterText(
                                    text = "$percent%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (animatedProgress > 0.55f) colors.onAccent else colors.ink,
                                )
                            }
                        }
                        Text(
                            text = "Downloading from GitHub Releases",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkMuted,
                            textAlign = TextAlign.Center,
                        )
                    }

                    UpdateDownloadState.VerifyingChecksum -> {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(MintTouch.std),
                            shape = CircleShape,
                            color = colors.primary,
                            contentColor = colors.onPrimary,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = colors.onPrimary,
                                )
                                Text(
                                    text = "Checking the package",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.onPrimary,
                                )
                            }
                        }
                        Text(
                            text = "SHA-256 against the release's SHA256SUMS.txt",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkMuted,
                            textAlign = TextAlign.Center,
                        )
                    }

                    is UpdateDownloadState.ReadyToInstall -> {
                        val isBusyInstalling = installStatus is ApkInstallStatus.Installing ||
                            installStatus is ApkInstallStatus.AwaitingUserConfirmation
                        val installFailure = (installStatus as? ApkInstallStatus.Failed)?.reason

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Package verified ·",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkSecondary,
                            )
                            Text(
                                text = downloadState.verifiedSha256.take(12),
                                style = HermesMonoStyle.copy(fontSize = 11.5.sp),
                                color = colors.inkSecondary,
                            )
                        }
                        if (installFailure != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colors.amberSurface, RoundedCornerShape(MintShapes.md))
                                    .border(1.dp, colors.amberBorder, RoundedCornerShape(MintShapes.md))
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = colors.amber,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = installFailure,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.ink,
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = {
                                    MintHaptics.confirm(view)
                                    val apkFile = File(downloadState.apkPath)
                                    if (installFailure != null) {
                                        runCatching { ApkInstaller.installWithFileProviderFallback(context, apkFile) }
                                            .onSuccess { ApkInstaller.onInstallStatus(ApkInstallStatus.AwaitingUserConfirmation) }
                                            .onFailure { err ->
                                                ApkInstaller.onInstallStatus(
                                                    ApkInstallStatus.Failed(err.message ?: "Unable to open package installer"),
                                                )
                                            }
                                    } else {
                                        ApkInstaller.installApk(context, apkFile)
                                    }
                                },
                                enabled = !isBusyInstalling,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(MintTouch.std),
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.primary,
                                    contentColor = colors.onPrimary,
                                    disabledContainerColor = colors.primary,
                                    disabledContentColor = colors.onPrimary,
                                ),
                            ) {
                                if (isBusyInstalling) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = colors.onPrimary,
                                        )
                                        Text(
                                            text = if (installStatus is ApkInstallStatus.AwaitingUserConfirmation) {
                                                "Opening installer"
                                            } else {
                                                "Installing"
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    }
                                } else {
                                    Text(
                                        text = if (installFailure != null) {
                                            "Retry install ${release.versionTag}"
                                        } else {
                                            "Install ${release.versionTag}"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                            if (installFailure != null) {
                                SecondarySheetButton(
                                    label = "Download again",
                                    onClick = {
                                        MintHaptics.tap(view)
                                        ApkInstaller.resetInstallStatus()
                                        onDownload()
                                    },
                                )
                            }
                            SecondarySheetButton(
                                label = "Not now",
                                onClick = {
                                    MintHaptics.tap(view)
                                    ApkInstaller.resetInstallStatus()
                                    onDismiss()
                                },
                            )
                        }
                    }

                    is UpdateDownloadState.Failed -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.amberSurface, RoundedCornerShape(MintShapes.md))
                                .border(1.dp, colors.amberBorder, RoundedCornerShape(MintShapes.md))
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = colors.amber,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = downloadState.reason,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.ink,
                            )
                        }
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = {
                                    MintHaptics.tap(view)
                                    onDownload()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(MintTouch.std),
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.primary,
                                    contentColor = colors.onPrimary,
                                ),
                            ) {
                                Text("Try again", style = MaterialTheme.typography.labelLarge)
                            }
                            SecondarySheetButton(
                                label = "Not now",
                                onClick = {
                                    MintHaptics.tap(view)
                                    onDismiss()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SecondarySheetButton(
    label: String,
    onClick: () -> Unit,
) {
    val colors = Tinta.colors
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(MintTouch.std),
        shape = CircleShape,
        contentPadding = PaddingValues(horizontal = 22.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.surfaceElevated,
            contentColor = colors.ink,
        ),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

private fun formatApkSize(bytes: Long): String? {
    if (bytes <= 0L) return null
    val mb = bytes.toDouble() / (1024.0 * 1024.0)
    return if (mb >= 10.0) {
        "${mb.roundToInt()}\u00A0MB"
    } else {
        "${((mb * 10.0).roundToInt() / 10.0)}\u00A0MB"
    }
}
