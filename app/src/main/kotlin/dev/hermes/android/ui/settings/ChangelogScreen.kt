package dev.hermes.android.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.hermes.android.BuildConfig
import dev.hermes.android.R
import dev.hermes.android.core.model.TimestampFormat
import dev.hermes.android.core.updater.ReleaseChangelogEntry
import dev.hermes.android.core.updater.ReleaseInfo
import dev.hermes.android.core.updater.SemVer
import dev.hermes.android.ui.components.EdgeFadeOverlay
import dev.hermes.android.ui.components.RichMarkdown
import dev.hermes.android.ui.components.tintaMinTouchTarget
import dev.hermes.android.ui.theme.LocalUse24HourClock
import dev.hermes.android.ui.theme.MintHaptics
import dev.hermes.android.ui.theme.Tinta
import dev.hermes.android.ui.theme.tactilePress

/**
 * Full-screen flat Tinta Changelog screen opened when tapping the Doomie version footer in Settings.
 * Fetches real GitHub release history and renders each release cleanly with RichMarkdown.
 */
@Composable
fun ChangelogScreen(
    entries: List<ReleaseChangelogEntry>,
    isLoading: Boolean,
    errorMessage: String?,
    availableUpdate: ReleaseInfo?,
    updateStatusMessage: String? = null,
    isPreviewBuild: Boolean = BuildConfig.IS_PREVIEW_BUILD,
    isCheckingPreviewRelease: Boolean = false,
    previewInstallError: String? = null,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onCheckUpdates: () -> Unit,
    onOpenUpdateSheet: () -> Unit,
    onInstallPreview: () -> Unit = {},
) {
    val colors = Tinta.colors
    val view = LocalView.current
    val context = LocalContext.current
    val installedVer = remember { SemVer.parse(BuildConfig.VERSION_NAME) }
    var versionTapCount by rememberSaveable { mutableIntStateOf(0) }
    var earlyAccessUnlocked by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (entries.isEmpty() && !isLoading) {
            onRefresh()
        }
    }

    Scaffold(
        containerColor = colors.bg,
        contentWindowInsets = WindowInsets.systemBars
            .union(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Horizontal),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.bg)
                    .windowInsetsPadding(
                        WindowInsets.statusBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top),
                    ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(
                        onClick = {
                            MintHaptics.tap(view)
                            onBack()
                        },
                        modifier = Modifier.testTag("changelog_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = colors.ink,
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.changelog_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val versionLine = stringResource(R.string.settings_version_format, BuildConfig.VERSION_NAME)
                        val headerSubtitle = updateStatusMessage?.takeIf { it.isNotBlank() } ?: versionLine
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .then(
                                    if (!isPreviewBuild) {
                                        Modifier.clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                        ) {
                                            if (!earlyAccessUnlocked) {
                                                versionTapCount += 1
                                                if (versionTapCount >= 5) {
                                                    earlyAccessUnlocked = true
                                                    MintHaptics.confirm(view)
                                                } else {
                                                    MintHaptics.tick(view)
                                                }
                                            }
                                        }
                                    } else {
                                        Modifier
                                    },
                                )
                                .testTag("changelog_version_subtitle"),
                        ) {
                            AnimatedContent(
                                targetState = headerSubtitle,
                                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                                label = "changelog-header-subtitle",
                                modifier = Modifier.weight(1f, fill = false),
                            ) { subtitleText ->
                                Text(
                                    text = subtitleText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (subtitleText == versionLine) colors.inkMuted else colors.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (isPreviewBuild) {
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colors.surface)
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                        .testTag("changelog_preview_badge"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(colors.accent),
                                    )
                                    Text(
                                        text = stringResource(R.string.changelog_preview_pill),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Medium,
                                        ),
                                        color = colors.inkMuted,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    if (availableUpdate != null) {
                        val installInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .tintaMinTouchTarget()
                                .tactilePress(installInteraction, 0.94f)
                                .clip(CircleShape)
                                .background(colors.primary)
                                .clickable(interactionSource = installInteraction, indication = null) {
                                    MintHaptics.tap(view)
                                    onOpenUpdateSheet()
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.action_install),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.onPrimary,
                            )
                        }
                    } else {
                        val checkInteraction = remember { MutableInteractionSource() }
                        val isCheckingNow = isLoading ||
                            updateStatusMessage?.contains("check", ignoreCase = true) == true ||
                            updateStatusMessage?.contains("buscando", ignoreCase = true) == true
                        Box(
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .tintaMinTouchTarget()
                                .tactilePress(checkInteraction, 0.94f)
                                .clip(CircleShape)
                                .background(colors.surface)
                                .clickable(
                                    enabled = !isCheckingNow,
                                    interactionSource = checkInteraction,
                                    indication = null,
                                ) {
                                    MintHaptics.tap(view)
                                    onCheckUpdates()
                                    onRefresh()
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                                .testTag("changelog_check_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isCheckingNow) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 1.8.dp,
                                    color = colors.ink,
                                )
                            } else {
                                Text(
                                    text = stringResource(R.string.action_check),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = colors.ink,
                                )
                            }
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        when {
            isLoading && entries.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .testTag("changelog_loading"),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp,
                            color = colors.accent,
                        )
                        Text(
                            text = stringResource(R.string.changelog_loading),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkMuted,
                        )
                    }
                }
            }

            errorMessage != null && entries.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = 28.dp)
                        .testTag("changelog_error"),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkSecondary,
                        )
                        val retryInteraction = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .tintaMinTouchTarget()
                                .tactilePress(retryInteraction, 0.95f)
                                .clip(CircleShape)
                                .background(colors.surface)
                                .clickable(interactionSource = retryInteraction, indication = null) {
                                    MintHaptics.tap(view)
                                    onRefresh()
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = colors.ink,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = stringResource(R.string.action_try_again),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.ink,
                            )
                        }
                    }
                }
            }

            entries.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = 28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.changelog_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkMuted,
                    )
                }
            }

            else -> {
                val use24HourClock = LocalUse24HourClock.current
                val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("changelog_list"),
                        contentPadding = PaddingValues(bottom = navBottom + 52.dp),
                    ) {
                        itemsIndexed(
                            items = entries,
                            key = { _, item -> item.tagName },
                            contentType = { _, _ -> "changelog_entry" },
                        ) { _, entry ->
                            val entryVer = remember(entry.tagName) { SemVer.parse(entry.tagName) }
                            val isInstalled = installedVer != null && entryVer != null && entryVer == installedVer
                            val isNewer = installedVer != null && entryVer != null && entryVer > installedVer
                            val dateLabel = remember(entry.publishedAtIso, use24HourClock) {
                                TimestampFormat.formatDateAndTime(entry.publishedAtIso, use24Hour = use24HourClock)
                            }
                            val fallbackChangelogNotes = stringResource(R.string.changelog_fallback_notes)
                            val renderedBody = remember(entry.bodyMarkdown, entry.tagName, fallbackChangelogNotes) {
                                val cleaned = stripRedundantChangelogLead(entry.bodyMarkdown, entry.tagName)
                                protectSlashTokensForWrap(cleaned.ifBlank { fallbackChangelogNotes })
                            }
                            val statusText = when {
                                isInstalled -> stringResource(R.string.changelog_installed_badge)
                                isNewer -> stringResource(R.string.changelog_new_badge)
                                !isPreviewBuild && entry.isPreview -> stringResource(R.string.changelog_preview_pill)
                                else -> null
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 22.dp)
                                    .testTag("changelog_entry_${entry.tagName}"),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    if (entry.htmlUrl.isNotBlank()) {
                                        val linkInteraction = remember { MutableInteractionSource() }
                                        Row(
                                            modifier = Modifier
                                                .weight(1f, fill = false)
                                                .tactilePress(linkInteraction, 0.96f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable(
                                                    interactionSource = linkInteraction,
                                                    indication = null,
                                                    onClickLabel = stringResource(R.string.changelog_view_on_github),
                                                ) {
                                                    MintHaptics.tap(view)
                                                    runCatching {
                                                        context.startActivity(
                                                            Intent(Intent.ACTION_VIEW, Uri.parse(entry.htmlUrl)),
                                                        )
                                                    }
                                                }
                                                .padding(top = 2.dp, bottom = 2.dp, end = 4.dp)
                                                .testTag("changelog_open_github_${entry.tagName}"),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Text(
                                                text = entry.tagName,
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = colors.ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.NorthEast,
                                                contentDescription = stringResource(R.string.changelog_view_on_github),
                                                tint = colors.inkMuted,
                                                modifier = Modifier.size(15.dp),
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = entry.tagName,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = colors.ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                    }
                                    if (!statusText.isNullOrBlank() || dateLabel.isNotBlank()) {
                                        Row(
                                            modifier = Modifier.padding(start = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            if (!statusText.isNullOrBlank()) {
                                                Text(
                                                    text = statusText,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontWeight = FontWeight.Medium,
                                                    ),
                                                    color = if (isInstalled || isNewer) colors.accent else colors.inkMuted,
                                                    maxLines = 1,
                                                )
                                            }
                                            if (!statusText.isNullOrBlank() && dateLabel.isNotBlank()) {
                                                Text(
                                                    text = "·",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.inkDim,
                                                )
                                            }
                                            if (dateLabel.isNotBlank()) {
                                                Text(
                                                    text = dateLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.inkDim,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }

                                RichMarkdown(
                                    markdown = renderedBody,
                                    modifier = Modifier.fillMaxWidth(),
                                    textColor = colors.inkSecondary,
                                )
                            }
                        }

                        item(key = "changelog-channel-footer") {
                            ChangelogChannelFooter(
                                isPreviewBuild = isPreviewBuild,
                                earlyAccessUnlocked = earlyAccessUnlocked,
                                isCheckingPreviewRelease = isCheckingPreviewRelease,
                                previewInstallError = previewInstallError,
                                onUnlockEarlyAccess = {
                                    MintHaptics.confirm(view)
                                    earlyAccessUnlocked = true
                                },
                                onInstallPreview = {
                                    MintHaptics.tap(view)
                                    onInstallPreview()
                                },
                            )
                        }
                    }
                    EdgeFadeOverlay(
                        color = colors.bg,
                        fromBottom = true,
                        height = 36.dp,
                        includeNavigationBar = true,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
        }
    }
}

private val SLASH_COMMAND_WRAP_REGEX = Regex("(?<=\\s|^|\\(|`|\\*)/([A-Za-z0-9_-]+)")

/**
 * Inserts a Unicode Word Joiner (`\u2060`) right after `/` in slash commands (e.g. `/kanban`)
 * so Android line wrapping never orphans a lone `/` at the end of a line.
 */
internal fun protectSlashTokensForWrap(markdown: String): String =
    SLASH_COMMAND_WRAP_REGEX.replace(markdown) { m -> "/\u2060${m.groupValues[1]}" }

private val REDUNDANT_WHATS_NEW_HEADING_REGEX = Regex(
    pattern = """^\s*#{1,3}\s+What'?s\s+new\s+in\s+v?[^\n]+\n+""",
    option = RegexOption.IGNORE_CASE,
)

private val FULL_CHANGELOG_LINK_LINE_REGEX = Regex(
    pattern = """(?im)^\s*\*\*Full\s+Changelog\*\*\s*:.*$""",
)

/**
 * Strips redundant leading release heading/lead lines (e.g. `## What's new in v1.0.0-preview.1`
 * or `Doomie v1.0.0`) and trailing `**Full Changelog**` compare links when the entry row header
 * already displays the version tag + GitHub link. Returns blank if no substantive notes remain so
 * the caller can render a clean localized fallback.
 */
internal fun stripRedundantChangelogLead(markdown: String, tagName: String): String {
    var cleaned = REDUNDANT_WHATS_NEW_HEADING_REGEX.replaceFirst(markdown.trimStart(), "").trimStart()
    cleaned = FULL_CHANGELOG_LINK_LINE_REGEX.replace(cleaned, "").trim()
    val normalizedTag = tagName.trim().removePrefix("v")
    if (normalizedTag.isNotEmpty() && cleaned.isNotEmpty()) {
        val firstLineEnd = cleaned.indexOf('\n')
        val firstLine = if (firstLineEnd >= 0) cleaned.substring(0, firstLineEnd) else cleaned
        val strippedFirst = firstLine.trim()
        val mentionsTag = strippedFirst.contains(normalizedTag, ignoreCase = true)
        val looksLikeBanner = !strippedFirst.startsWith("-") &&
            !strippedFirst.startsWith("*") &&
            !strippedFirst.startsWith("•") &&
            (
                strippedFirst.startsWith("Doomie", ignoreCase = true) ||
                    strippedFirst.equals(tagName.trim(), ignoreCase = true) ||
                    strippedFirst.equals(normalizedTag, ignoreCase = true)
                )
        if (mentionsTag && looksLikeBanner) {
            cleaned = if (firstLineEnd >= 0) {
                cleaned.substring(firstLineEnd + 1).trimStart()
            } else {
                ""
            }
        }
    }
    return cleaned.trim()
}

/**
 * `C4` Side-by-Side Preview footer:
 * - Inside Stable: zero-noise by default with only a tiny muted "Early access" link (or 5× version
 *   tap in the header) that smoothly reveals the borderless "Try Doomie Preview" install card.
 * - Inside Preview: calm muted uninstall note reminding the user Doomie Stable stays untouched.
 */
@Composable
private fun ChangelogChannelFooter(
    isPreviewBuild: Boolean,
    earlyAccessUnlocked: Boolean,
    isCheckingPreviewRelease: Boolean,
    previewInstallError: String?,
    onUnlockEarlyAccess: () -> Unit,
    onInstallPreview: () -> Unit,
) {
    val colors = Tinta.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (isPreviewBuild) {
            Text(
                text = stringResource(R.string.changelog_preview_footer_note),
                style = MaterialTheme.typography.labelSmall,
                color = colors.inkDim,
                modifier = Modifier.testTag("changelog_preview_footer_note"),
            )
        } else {
            AnimatedVisibility(
                visible = earlyAccessUnlocked,
                enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(160)) + fadeOut(tween(120)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(colors.surface)
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                        .testTag("changelog_preview_card"),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.changelog_preview_card_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.ink,
                    )
                    Text(
                        text = stringResource(R.string.changelog_preview_card_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary,
                    )
                    if (!previewInstallError.isNullOrBlank()) {
                        Text(
                            text = previewInstallError,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.danger,
                            modifier = Modifier.testTag("changelog_preview_error"),
                        )
                    }
                    val installInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .tintaMinTouchTarget()
                            .tactilePress(installInteraction, 0.95f)
                            .clip(CircleShape)
                            .background(colors.primary)
                            .clickable(
                                enabled = !isCheckingPreviewRelease,
                                interactionSource = installInteraction,
                                indication = null,
                                onClick = onInstallPreview,
                            )
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                            .testTag("changelog_install_preview_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isCheckingPreviewRelease) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                strokeWidth = 1.8.dp,
                                color = colors.onPrimary,
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.changelog_install_preview),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.onPrimary,
                            )
                        }
                    }
                }
            }

            if (!earlyAccessUnlocked) {
                val earlyInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = earlyInteraction,
                            indication = null,
                            onClick = onUnlockEarlyAccess,
                        )
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("changelog_early_access_link"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.changelog_early_access),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkDim,
                    )
                }
            }
        }
    }
}
