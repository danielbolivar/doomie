package dev.hermes.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.updater.ApkInstaller
import dev.hermes.android.core.updater.ReleaseInfo
import dev.hermes.android.core.updater.UpdateDownloadState
import dev.hermes.android.ui.theme.CoralDanger
import dev.hermes.android.ui.theme.InkMuted
import dev.hermes.android.ui.theme.InkPrimary
import dev.hermes.android.ui.theme.MidnightHairline
import dev.hermes.android.ui.theme.MidnightSurface
import dev.hermes.android.ui.theme.MidnightSurfaceElevated
import dev.hermes.android.ui.theme.MintOnPrimary
import dev.hermes.android.ui.theme.MintPrimary
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateBottomSheet(
    release: ReleaseInfo,
    downloadState: UpdateDownloadState,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
) {
    val context = LocalContext.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MidnightSurface,
        contentColor = InkPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                MidnightMintBuddy(mood = BuddyMood.HAPPY, size = 48.dp)
                Column {
                    Text(
                        text = "New version ready",
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary,
                    )
                    Text(
                        text = "${release.versionTag} · GitHub Releases",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkMuted,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MidnightSurfaceElevated, RoundedCornerShape(16.dp))
                    .border(1.dp, MidnightHairline, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                release.changelogNotes.forEach { line ->
                    Text(
                        text = "• $line",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkPrimary,
                    )
                }
            }

            when (downloadState) {
                UpdateDownloadState.Idle -> {
                    Button(
                        onClick = onDownload,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MintPrimary,
                            contentColor = MintOnPrimary,
                        ),
                    ) {
                        Text("Update now", style = MaterialTheme.typography.labelLarge)
                    }
                }

                is UpdateDownloadState.Downloading -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LinearProgressIndicator(
                            progress = { downloadState.progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp),
                            color = MintPrimary,
                            trackColor = MidnightSurfaceElevated,
                        )
                        Text(
                            text = "Downloading APK (${(downloadState.progress * 100).toInt()}%)...",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkMuted,
                        )
                    }
                }

                UpdateDownloadState.VerifyingChecksum -> {
                    Text(
                        text = "Verifying SHA-256 checksum...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MintPrimary,
                    )
                }

                is UpdateDownloadState.ReadyToInstall -> {
                    Text(
                        text = "SHA-256 verified (${downloadState.verifiedSha256.take(12)}...)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MintPrimary,
                    )
                    Button(
                        onClick = {
                            if (!ApkInstaller.canRequestPackageInstalls(context)) {
                                context.startActivity(ApkInstaller.createUnknownSourcesIntent(context))
                            } else {
                                ApkInstaller.installApk(context, File(downloadState.apkPath))
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MintPrimary,
                            contentColor = MintOnPrimary,
                        ),
                    ) {
                        val buttonText = if (ApkInstaller.canRequestPackageInstalls(context)) {
                            "Install ${release.versionTag}"
                        } else {
                            "Allow installs & continue"
                        }
                        Text(buttonText, style = MaterialTheme.typography.labelLarge)
                    }
                }

                is UpdateDownloadState.Failed -> {
                    Text(
                        text = downloadState.reason,
                        style = MaterialTheme.typography.bodyMedium,
                        color = CoralDanger,
                    )
                    OutlinedButton(
                        onClick = onDownload,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text("Try again", color = InkPrimary)
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}
