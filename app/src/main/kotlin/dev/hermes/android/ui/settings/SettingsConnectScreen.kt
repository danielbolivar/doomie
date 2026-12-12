package dev.hermes.android.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import dev.hermes.android.BuildConfig
import dev.hermes.android.core.model.AgentProfile
import dev.hermes.android.core.model.ConnectionState
import dev.hermes.android.core.updater.ReleaseInfo
import dev.hermes.android.data.StoredSettings
import dev.hermes.android.ui.components.MidnightMintBuddy
import dev.hermes.android.ui.theme.CoralDanger
import dev.hermes.android.ui.theme.InkMuted
import dev.hermes.android.ui.theme.InkPrimary
import dev.hermes.android.ui.theme.MidnightBg
import dev.hermes.android.ui.theme.MidnightHairline
import dev.hermes.android.ui.theme.MidnightSurface
import dev.hermes.android.ui.theme.MidnightSurfaceElevated
import dev.hermes.android.ui.theme.MintOnPrimary
import dev.hermes.android.ui.theme.MintPrimary
import dev.hermes.android.ui.theme.MintSubtle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsConnectScreen(
    settings: StoredSettings,
    connectionState: ConnectionState,
    connectionTestStatus: String?,
    agents: List<AgentProfile>,
    defaultTalkAgent: AgentProfile,
    availableUpdate: ReleaseInfo?,
    updateStatusMessage: String?,
    onBack: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onTestConnection: (String, String) -> Unit,
    onConnectLive: (String, String) -> Unit,
    onSelectDefaultTalkAgent: (String) -> Unit,
    onToggleDemoMode: (Boolean) -> Unit,
    onCheckUpdates: () -> Unit,
    onOpenUpdateSheet: () -> Unit,
) {
    var serverUrl by remember(settings.serverUrl) { mutableStateOf(settings.serverUrl) }
    var bearerToken by remember(settings.bearerToken) { mutableStateOf(settings.bearerToken) }
    var showTalkPicker by remember { mutableStateOf(false) }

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
                    Text(
                        text = "Settings & Connect",
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary,
                    )
                }
                HorizontalDivider(color = MidnightHairline, thickness = 1.dp)
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Section 1: Hermes Gateway Connection
            SettingsCard(title = "Hermes Gateway (:9120)") {
                val statusLabel = when (connectionState) {
                    is ConnectionState.Connected -> "Connected · Hermes ${connectionState.serverVersion}"
                    ConnectionState.Connecting -> "Connecting..."
                    ConnectionState.Disconnected -> if (settings.demoMode) "Demo Mode (offline sample data)" else "Disconnected"
                    is ConnectionState.Error -> "Error: ${connectionState.message}"
                }
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = when (connectionState) {
                        is ConnectionState.Connected -> MintPrimary
                        is ConnectionState.Error -> CoralDanger
                        else -> InkMuted
                    },
                )

                // Big 1-tap FOSS QR Code pairing button
                Button(
                    onClick = onOpenQrScanner,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MintPrimary,
                        contentColor = MintOnPrimary,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCodeScanner,
                        contentDescription = null,
                        tint = MintOnPrimary,
                    )
                    Spacer(modifier = Modifier.padding(horizontal = 5.dp))
                    Text("Scan QR code", style = MaterialTheme.typography.labelLarge)
                }

                OutlinedTextField(
                    value = serverUrl,
                    onValueChange = { serverUrl = it },
                    label = { Text("Server URL", color = InkMuted) },
                    placeholder = { Text("https://your-hermes-host:9120", color = InkMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MidnightBg,
                        unfocusedContainerColor = MidnightBg,
                        focusedBorderColor = MintPrimary,
                        unfocusedBorderColor = MidnightHairline,
                        focusedTextColor = InkPrimary,
                        unfocusedTextColor = InkPrimary,
                    ),
                )

                OutlinedTextField(
                    value = bearerToken,
                    onValueChange = { bearerToken = it },
                    label = { Text("Session Token (Bearer)", color = InkMuted) },
                    placeholder = { Text("Paste your gateway session token", color = InkMuted) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MidnightBg,
                        unfocusedContainerColor = MidnightBg,
                        focusedBorderColor = MintPrimary,
                        unfocusedBorderColor = MidnightHairline,
                        focusedTextColor = InkPrimary,
                        unfocusedTextColor = InkPrimary,
                    ),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { onTestConnection(serverUrl, bearerToken) },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text("Test /api/health", color = InkPrimary)
                    }
                    Button(
                        onClick = { onConnectLive(serverUrl, bearerToken) },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MintPrimary,
                            contentColor = MintOnPrimary,
                        ),
                    ) {
                        Text("Connect Live", style = MaterialTheme.typography.labelLarge)
                    }
                }

                if (!connectionTestStatus.isNullOrBlank()) {
                    Text(
                        text = connectionTestStatus,
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkMuted,
                    )
                }
            }

            // Section 2: Voice & Default Talk Agent
            SettingsCard(title = "Voice") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MidnightSurfaceElevated)
                        .clickable { showTalkPicker = true }
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = MintPrimary,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Default Talk agent", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                        Text(
                            text = "${defaultTalkAgent.displayName} · Also long-press Talk FAB on Home",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkMuted,
                        )
                    }
                    Text("Change", style = MaterialTheme.typography.labelLarge, color = MintPrimary)
                }
            }

            // Section 3: Demo Mode
            SettingsCard(title = "Mode") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Demo Mode", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                        Text(
                            text = "Explore agents, groups, projects, and approvals offline before connecting.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkMuted,
                        )
                    }
                    Switch(
                        checked = settings.demoMode,
                        onCheckedChange = onToggleDemoMode,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MintOnPrimary,
                            checkedTrackColor = MintPrimary,
                            uncheckedThumbColor = InkMuted,
                            uncheckedTrackColor = MidnightSurfaceElevated,
                        ),
                    )
                }
            }

            // Section 4: GitHub Releases Self-Updater
            SettingsCard(title = "Updates (GitHub Releases)") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hermes Android v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary,
                        )
                        Text(
                            text = updateStatusMessage ?: "Direct signed APKs with SHA-256 verification",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkMuted,
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onCheckUpdates,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            tint = MintPrimary,
                        )
                        Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                        Text("Check for updates", color = InkPrimary)
                    }
                    if (availableUpdate != null) {
                        Button(
                            onClick = onOpenUpdateSheet,
                            modifier = Modifier.height(50.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MintPrimary,
                                contentColor = MintOnPrimary,
                            ),
                        ) {
                            Text("Install ${availableUpdate.versionTag}")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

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
                Text("Default Talk agent", style = MaterialTheme.typography.titleLarge, color = InkPrimary)
                agents.forEach { agent ->
                    val selected = agent.id == defaultTalkAgent.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) MintSubtle else MidnightSurfaceElevated)
                            .border(
                                1.dp,
                                if (selected) MintPrimary else MidnightHairline,
                                RoundedCornerShape(14.dp),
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
                            size = 38.dp,
                            accentColor = Color(agent.accentHex),
                        )
                        Text(
                            text = agent.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        if (selected) {
                            Text("Default", style = MaterialTheme.typography.labelMedium, color = MintPrimary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MidnightSurface)
            .border(1.dp, MidnightHairline, RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MintPrimary,
        )
        content()
    }
}
