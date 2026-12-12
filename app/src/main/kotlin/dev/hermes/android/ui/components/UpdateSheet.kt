package dev.hermes.android.ui.components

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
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
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.updater.ApkInstaller
import dev.hermes.android.core.updater.ReleaseInfo
import dev.hermes.android.core.updater.UpdateDownloadState
import dev.hermes.android.ui.theme.AmberApproval
import dev.hermes.android.ui.theme.AmberBorder
import dev.hermes.android.ui.theme.AmberSurface
import dev.hermes.android.ui.theme.InkMuted
import dev.hermes.android.ui.theme.InkPrimary
import dev.hermes.android.ui.theme.InkSecondary
import dev.hermes.android.ui.theme.MidnightSurface
import dev.hermes.android.ui.theme.MidnightSurfaceElevated
import dev.hermes.android.ui.theme.MintHaptics
import dev.hermes.android.ui.theme.MintOnPrimary
import dev.hermes.android.ui.theme.MintPrimary
import dev.hermes.android.ui.theme.MintShapes
import dev.hermes.android.ui.theme.MintTouch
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
    var canInstallPackages by remember {
        mutableStateOf(ApkInstaller.canRequestPackageInstalls(context))
    }
    var isInstalling by remember(downloadState) { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        canInstallPackages = ApkInstaller.canRequestPackageInstalls(context)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MidnightSurface,
        contentColor = InkPrimary,
        shape = RoundedCornerShape(topStart = MintShapes.xl, topEnd = MintShapes.xl),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            MidnightMintBuddy(
                mood = BuddyMood.HAPPY,
                size = 96.dp,
                showDisc = true,
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Version ${release.versionTag} is ready",
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary,
                    textAlign = TextAlign.Center,
                )
                val sizePrefix = formatApkSize(release.apkSizeBytes)
                Text(
                    text = if (sizePrefix != null) {
                        "$sizePrefix · from GitHub Releases"
                    } else {
                        "From GitHub Releases"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
                    textAlign = TextAlign.Center,
                )
            }

            if (release.changelogNotes.isNotEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    release.changelogNotes.forEach { note ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MintPrimary,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(20.dp),
                            )
                            Text(
                                text = note,
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkPrimary,
                            )
                        }
                    }
                }
            }

            if (!canInstallPackages) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AmberSurface, RoundedCornerShape(MintShapes.md))
                        .border(1.dp, AmberBorder, RoundedCornerShape(MintShapes.md))
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = AmberApproval,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Android needs one permission",
                            style = MaterialTheme.typography.titleSmall,
                            color = InkPrimary,
                        )
                        Text(
                            text = "So the app can update itself. You only grant it once.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                        )
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = {
                            MintHaptics.tap(view)
                            context.startActivity(ApkInstaller.createUnknownSourcesIntent(context))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(MintTouch.key),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MintPrimary,
                            contentColor = MintOnPrimary,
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
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = {
                                    MintHaptics.tap(view)
                                    onDownload()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(MintTouch.key),
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MintPrimary,
                                    contentColor = MintOnPrimary,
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
                            style = MaterialTheme.typography.labelMedium,
                            color = InkMuted,
                            textAlign = TextAlign.Center,
                        )
                    }

                    is UpdateDownloadState.Downloading -> {
                        val clampedProgress = downloadState.progress.coerceIn(0f, 1f)
                        val percent = (clampedProgress * 100f).roundToInt()
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(MintTouch.key)
                                .clip(CircleShape)
                                .background(MintPrimary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .fillMaxWidth(clampedProgress)
                                    .fillMaxHeight()
                                    .background(Color.Black.copy(alpha = 0.22f)),
                            )
                            Text(
                                text = "Downloading · $percent%",
                                style = MaterialTheme.typography.labelLarge,
                                color = MintOnPrimary,
                            )
                        }
                        Text(
                            text = "Downloading from GitHub Releases",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkMuted,
                            textAlign = TextAlign.Center,
                        )
                    }

                    UpdateDownloadState.VerifyingChecksum -> {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(MintTouch.key),
                            shape = CircleShape,
                            color = MintPrimary,
                            contentColor = MintOnPrimary,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.2.dp,
                                    color = MintOnPrimary,
                                )
                                Text(
                                    text = "Checking the package",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MintOnPrimary,
                                )
                            }
                        }
                        Text(
                            text = "SHA-256 against the release's SHA256SUMS.txt",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkMuted,
                            textAlign = TextAlign.Center,
                        )
                    }

                    is UpdateDownloadState.ReadyToInstall -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MintPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Package verified · ${downloadState.verifiedSha256.take(12)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MintPrimary,
                            )
                        }
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = {
                                    isInstalling = true
                                    MintHaptics.confirm(view)
                                    ApkInstaller.installApk(context, File(downloadState.apkPath))
                                },
                                enabled = !isInstalling,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(MintTouch.key),
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MintPrimary,
                                    contentColor = MintOnPrimary,
                                    disabledContainerColor = MintPrimary,
                                    disabledContentColor = MintOnPrimary,
                                ),
                            ) {
                                if (isInstalling) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.2.dp,
                                            color = MintOnPrimary,
                                        )
                                        Text("Installing", style = MaterialTheme.typography.labelLarge)
                                    }
                                } else {
                                    Text("Install ${release.versionTag}", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                            if (!isInstalling) {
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

                    is UpdateDownloadState.Failed -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(AmberSurface, RoundedCornerShape(MintShapes.md))
                                .border(1.dp, AmberBorder, RoundedCornerShape(MintShapes.md))
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = AmberApproval,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = downloadState.reason,
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkPrimary,
                            )
                        }
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = {
                                    MintHaptics.tap(view)
                                    onDownload()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(MintTouch.key),
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MintPrimary,
                                    contentColor = MintOnPrimary,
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
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(MintTouch.key),
        shape = CircleShape,
        contentPadding = PaddingValues(horizontal = 22.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MidnightSurfaceElevated,
            contentColor = InkPrimary,
        ),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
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
