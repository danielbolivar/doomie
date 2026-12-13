package dev.hermes.android.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.media.MediaPlayer
import android.net.Uri
import android.util.Base64
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import coil3.compose.AsyncImage
import dev.hermes.android.ui.theme.HermesMonoStyle
import dev.hermes.android.ui.theme.MintHaptics
import dev.hermes.android.ui.theme.MintShapes
import dev.hermes.android.ui.theme.Tinta
import dev.hermes.android.ui.theme.TintaColors
import dev.hermes.android.ui.theme.tactilePress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Bridge provided by HermesApp around ChatScreen so Markdown renderers can
 * load server-hosted `::preview{file="..."}` widgets and `MEDIA:/path/to/file` attachments
 * using the active authenticated session, and forward widget intents back to the chat.
 */
data class ServerMediaBridge(
    val fetchText: suspend (path: String, forceRefresh: Boolean) -> Result<String>,
    val fetchBytes: suspend (path: String, forceRefresh: Boolean) -> Result<Pair<ByteArray, String>>,
    val onWidgetPrompt: ((String) -> Unit)? = null,
)

val LocalServerMediaBridge = compositionLocalOf<ServerMediaBridge?> { null }

private val IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp")
private val AUDIO_EXTENSIONS = setOf("mp3", "wav", "ogg", "m4a", "aac", "opus", "flac")
private val HTML_EXTENSIONS = setOf("html", "htm")

internal fun isHtmlSnippetPreviewable(code: String): Boolean {
    val trimmed = code.trim()
    if (trimmed.length < 40) return false
    val lower = trimmed.lowercase()
    return lower.contains("<!doctype") ||
        lower.contains("<html") ||
        lower.contains("<svg") ||
        lower.contains("<canvas") ||
        lower.contains("<style") ||
        (lower.contains("<div") && (lower.contains("<script") || lower.contains("style=")))
}

internal fun injectHermesWidgetPrelude(
    rawHtml: String,
    colors: TintaColors,
): String {
    val fg = colors.ink.toCssHex()
    val muted = colors.inkMuted.toCssHex()
    val accent = colors.accent.toCssHex()
    val border = colors.hairlineStrong.toCssHex()
    val card = colors.surfaceElevated.toCssHex()
    val bg = colors.surface.toCssHex()
    val scheme = if (colors.isDark) "dark" else "light"

    val prelude = """
        <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=3.0" />
        <style id="doomie-tinta-theme">
          :root {
            color-scheme: $scheme;
            --foreground: $fg;
            --muted-foreground: $muted;
            --accent: $accent;
            --border: $border;
            --card: $card;
            --background: transparent;
            --surface: $bg;
          }
          html, body {
            margin: 0;
            padding: 0;
            background: transparent;
            color: var(--foreground);
            font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
            overflow-x: auto;
            -webkit-font-smoothing: antialiased;
          }
          img, svg, canvas { max-width: 100%; height: auto; }
        </style>
        <script id="doomie-widget-bridge">
        (function(){
          var lastH = 0;
          function measure(){
            try {
              var b = document.body;
              var d = document.documentElement;
              if (!b || !d) return;
              var h = Math.max(b.scrollHeight || 0, b.offsetHeight || 0, d.scrollHeight || 0);
              if (h > 40 && Math.abs(h - lastH) > 3) {
                lastH = h;
                if (window.DoomiePreview && window.DoomiePreview.reportHeight) {
                  window.DoomiePreview.reportHeight(Math.ceil(h));
                }
              }
            } catch(e){}
          }
          window.hermes = {
            maxLength: 500,
            send: function(prompt) {
              var clean = (typeof prompt === "string") ? prompt.trim() : "";
              if (!clean) return Promise.resolve({ok: false, error: "invalid"});
              if (clean.length > 500) return Promise.resolve({ok: false, error: "too_long"});
              try {
                if (window.DoomiePreview && window.DoomiePreview.sendPrompt) {
                  window.DoomiePreview.sendPrompt(clean);
                  return Promise.resolve({ok: true});
                }
              } catch(e){}
              return Promise.resolve({ok: false, error: "undelivered"});
            }
          };
          document.addEventListener("click", function(e){
            var el = e.target && e.target.closest ? e.target.closest("[data-hermes-send]") : null;
            if (el) {
              e.preventDefault();
              window.hermes.send(el.getAttribute("data-hermes-send") || "");
            }
          }, true);
          window.addEventListener("DOMContentLoaded", function(){
            measure();
            setTimeout(measure, 120);
            setTimeout(measure, 420);
            if (typeof ResizeObserver !== "undefined" && document.body) {
              new ResizeObserver(measure).observe(document.body);
            }
          });
          window.addEventListener("load", measure);
        })();
        </script>
    """.trimIndent()

    val headOpen = Regex("<head[^>]*>", RegexOption.IGNORE_CASE).find(rawHtml)
    return if (headOpen != null) {
        val idx = headOpen.range.last + 1
        rawHtml.substring(0, idx) + "\n" + prelude + "\n" + rawHtml.substring(idx)
    } else if (rawHtml.contains("<html", ignoreCase = true)) {
        val htmlOpen = Regex("<html[^>]*>", RegexOption.IGNORE_CASE).find(rawHtml)!!
        val idx = htmlOpen.range.last + 1
        rawHtml.substring(0, idx) + "<head>$prelude</head>" + rawHtml.substring(idx)
    } else {
        "<!DOCTYPE html><html><head><meta charset=\"utf-8\"/>$prelude</head><body>$rawHtml</body></html>"
    }
}

private fun Color.toCssHex(): String {
    val argb = this.toArgb()
    val r = (argb shr 16) and 0xFF
    val g = (argb shr 8) and 0xFF
    val b = argb and 0xFF
    return String.format("#%02X%02X%02X", r, g, b)
}

@Composable
internal fun InlineHtmlPreviewWidget(
    filePath: String,
    title: String = "",
    initialHeightDp: Int? = null,
    inlineHtmlOverride: String? = null,
    modifier: Modifier = Modifier,
) {
    val colors = Tinta.colors
    val view = LocalView.current
    val bridge = LocalServerMediaBridge.current
    var reloadTick by remember(filePath) { mutableIntStateOf(0) }
    var htmlContent by remember(filePath, inlineHtmlOverride) { mutableStateOf(inlineHtmlOverride) }
    var isLoading by remember(filePath, inlineHtmlOverride) { mutableStateOf(inlineHtmlOverride == null && bridge != null) }
    var errorMessage by remember(filePath, inlineHtmlOverride) { mutableStateOf<String?>(null) }
    var expandedFullscreen by remember(filePath) { mutableStateOf(false) }

    LaunchedEffect(filePath, inlineHtmlOverride, bridge, reloadTick) {
        if (inlineHtmlOverride != null) {
            htmlContent = inlineHtmlOverride
            isLoading = false
            errorMessage = null
            return@LaunchedEffect
        }
        if (bridge == null) {
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        errorMessage = null
        val res = bridge.fetchText(filePath, reloadTick > 0)
        res.onSuccess { text ->
            htmlContent = text
            isLoading = false
        }.onFailure { err ->
            errorMessage = err.message ?: "Could not load widget"
            isLoading = false
        }
    }

    val displayName = title.ifBlank {
        filePath.substringAfterLast('/').substringAfterLast('\\').ifBlank { "Interactive widget" }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MintShapes.md))
            .background(colors.surface)
            .testTag("inline_preview_widget"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = displayName,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = colors.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (htmlContent != null) {
                val expandInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .tactilePress(expandInteraction, 0.90f)
                        .clip(CircleShape)
                        .clickable(interactionSource = expandInteraction, indication = null) {
                            MintHaptics.tap(view)
                            expandedFullscreen = true
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = "Expand preview",
                        tint = colors.inkMuted,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }

        when {
            isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = colors.accent,
                        )
                        Text(
                            text = "Loading preview…",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkMuted,
                        )
                    }
                }
            }

            errorMessage != null || htmlContent == null -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = bridge != null) {
                            MintHaptics.tap(view)
                            reloadTick++
                        }
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Retry",
                        tint = colors.accent,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = if (bridge == null) displayName else "Tap to retry loading $displayName",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            else -> {
                val themedHtml = remember(htmlContent, colors.isDark, colors.ink, colors.accent) {
                    injectHermesWidgetPrelude(htmlContent.orEmpty(), colors)
                }
                SandboxedHtmlWebView(
                    html = themedHtml,
                    initialHeightDp = initialHeightDp ?: 220,
                    maxHeightDp = 620,
                    enableZoom = false,
                    onWidgetPrompt = bridge?.onWidgetPrompt,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp)
                        .padding(bottom = 10.dp),
                )
            }
        }
    }

    if (expandedFullscreen && htmlContent != null) {
        val themedHtml = remember(htmlContent, colors.isDark, colors.ink, colors.accent) {
            injectHermesWidgetPrelude(htmlContent.orEmpty(), colors)
        }
        FullscreenPreviewDialog(
            title = displayName,
            html = themedHtml,
            onWidgetPrompt = bridge?.onWidgetPrompt,
            onDismiss = { expandedFullscreen = false },
        )
    }
}

@Composable
internal fun InlineSvgBlock(
    svgCode: String,
    modifier: Modifier = Modifier,
) {
    val colors = Tinta.colors
    val view = LocalView.current
    var showCode by remember(svgCode) { mutableStateOf(false) }
    var expandedFullscreen by remember(svgCode) { mutableStateOf(false) }

    val wrappedHtml = remember(svgCode) {
        """
        <div style="width:100%;display:flex;justify-content:center;align-items:center;padding:4px 0;">
          $svgCode
        </div>
        """.trimIndent()
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MintShapes.md))
            .background(colors.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "SVG",
                style = HermesMonoStyle.copy(fontSize = 11.sp),
                color = colors.inkMuted,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            MintHaptics.tap(view)
                            showCode = !showCode
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            imageVector = if (showCode) Icons.Rounded.Visibility else Icons.Rounded.Code,
                            contentDescription = null,
                            tint = colors.inkSecondary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (showCode) "Preview" else "Code",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkSecondary,
                        )
                    }
                }
                if (!showCode) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable {
                                MintHaptics.tap(view)
                                expandedFullscreen = true
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInFull,
                            contentDescription = "Expand SVG",
                            tint = colors.inkMuted,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }

        if (showCode) {
            Text(
                text = svgCode,
                style = HermesMonoStyle.copy(fontSize = 12.sp, lineHeight = 18.sp),
                color = colors.inkSecondary,
                modifier = Modifier.padding(12.dp),
            )
        } else {
            val themed = remember(wrappedHtml, colors.isDark, colors.ink, colors.accent) {
                injectHermesWidgetPrelude(wrappedHtml, colors)
            }
            SandboxedHtmlWebView(
                html = themed,
                initialHeightDp = 180,
                maxHeightDp = 520,
                enableZoom = false,
                onWidgetPrompt = null,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp)
                    .padding(bottom = 10.dp),
            )
        }
    }

    if (expandedFullscreen) {
        val themed = remember(wrappedHtml, colors.isDark, colors.ink, colors.accent) {
            injectHermesWidgetPrelude(wrappedHtml, colors)
        }
        FullscreenPreviewDialog(
            title = "SVG graphic",
            html = themed,
            onWidgetPrompt = null,
            onDismiss = { expandedFullscreen = false },
        )
    }
}

@Composable
internal fun InlineMermaidBlock(
    diagramSource: String,
    modifier: Modifier = Modifier,
) {
    val colors = Tinta.colors
    val view = LocalView.current
    var showCode by remember(diagramSource) { mutableStateOf(false) }
    var expandedFullscreen by remember(diagramSource) { mutableStateOf(false) }

    val mermaidHtml = remember(diagramSource, colors.isDark, colors.ink, colors.accent, colors.surfaceElevated) {
        val escaped = diagramSource
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
        val themeName = if (colors.isDark) "dark" else "default"
        val raw = """
            <div id="m-wrap" style="padding:8px 0;width:100%;overflow-x:auto;">
              <pre class="mermaid" style="margin:0;text-align:center;">$escaped</pre>
            </div>
            <script src="https://cdn.jsdelivr.net/npm/mermaid@11/dist/mermaid.min.js"></script>
            <script>
              (function(){
                if (typeof mermaid !== "undefined") {
                  mermaid.initialize({
                    startOnLoad: true,
                    theme: "$themeName",
                    securityLevel: "strict",
                    fontFamily: '-apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif'
                  });
                }
              })();
            </script>
        """.trimIndent()
        injectHermesWidgetPrelude(raw, colors)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MintShapes.md))
            .background(colors.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "MERMAID",
                style = HermesMonoStyle.copy(fontSize = 11.sp),
                color = colors.inkMuted,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            MintHaptics.tap(view)
                            showCode = !showCode
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            imageVector = if (showCode) Icons.Rounded.Visibility else Icons.Rounded.Code,
                            contentDescription = null,
                            tint = colors.inkSecondary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (showCode) "Diagram" else "Code",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkSecondary,
                        )
                    }
                }
                if (!showCode) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable {
                                MintHaptics.tap(view)
                                expandedFullscreen = true
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInFull,
                            contentDescription = "Expand diagram",
                            tint = colors.inkMuted,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }

        if (showCode) {
            Text(
                text = diagramSource,
                style = HermesMonoStyle.copy(fontSize = 12.5.sp, lineHeight = 19.sp),
                color = colors.inkSecondary,
                modifier = Modifier.padding(12.dp),
            )
        } else {
            SandboxedHtmlWebView(
                html = mermaidHtml,
                initialHeightDp = 220,
                maxHeightDp = 560,
                enableZoom = false,
                onWidgetPrompt = null,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp)
                    .padding(bottom = 10.dp),
            )
        }
    }

    if (expandedFullscreen) {
        FullscreenPreviewDialog(
            title = "Diagram",
            html = mermaidHtml,
            onWidgetPrompt = null,
            onDismiss = { expandedFullscreen = false },
        )
    }
}

@Composable
internal fun ServerMediaFileCard(
    filePath: String,
    onImageClick: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val ext = filePath.substringAfterLast('.', "").lowercase()
    when {
        ext in HTML_EXTENSIONS -> {
            InlineHtmlPreviewWidget(filePath = filePath, modifier = modifier)
        }
        ext == "svg" -> {
            ServerSvgMediaView(filePath = filePath, modifier = modifier)
        }
        ext in IMAGE_EXTENSIONS -> {
            ServerImageMediaView(
                filePath = filePath,
                onImageClick = onImageClick,
                modifier = modifier,
            )
        }
        ext in AUDIO_EXTENSIONS -> {
            ServerAudioMediaView(filePath = filePath, modifier = modifier)
        }
        else -> {
            ServerDownloadableFileCard(filePath = filePath, modifier = modifier)
        }
    }
}

@Composable
private fun ServerSvgMediaView(
    filePath: String,
    modifier: Modifier = Modifier,
) {
    val bridge = LocalServerMediaBridge.current
    var svgText by remember(filePath) { mutableStateOf<String?>(null) }
    LaunchedEffect(filePath, bridge) {
        if (bridge == null) return@LaunchedEffect
        bridge.fetchText(filePath, false).onSuccess { svgText = it }
    }
    if (svgText != null) {
        InlineSvgBlock(svgCode = svgText!!, modifier = modifier)
    } else {
        ServerDownloadableFileCard(filePath = filePath, modifier = modifier)
    }
}

@Composable
private fun ServerImageMediaView(
    filePath: String,
    onImageClick: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = Tinta.colors
    val view = LocalView.current
    val bridge = LocalServerMediaBridge.current
    var reloadTick by remember(filePath) { mutableIntStateOf(0) }
    var imageBytes by remember(filePath) { mutableStateOf<ByteArray?>(null) }
    var dataUrl by remember(filePath) { mutableStateOf<String?>(null) }
    var isLoading by remember(filePath) { mutableStateOf(bridge != null) }
    var failed by remember(filePath) { mutableStateOf(false) }

    LaunchedEffect(filePath, bridge, reloadTick) {
        if (bridge == null) {
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        failed = false
        val res = bridge.fetchBytes(filePath, reloadTick > 0)
        res.onSuccess { (bytes, mime) ->
            val encoded = withContext(Dispatchers.Default) {
                "data:$mime;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
            }
            imageBytes = bytes
            dataUrl = encoded
            isLoading = false
        }.onFailure {
            failed = true
            isLoading = false
        }
    }

    val fileName = filePath.substringAfterLast('/').substringAfterLast('\\')

    when {
        imageBytes != null -> {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(MintShapes.md))
                    .background(colors.surface)
                    .then(
                        if (onImageClick != null && dataUrl != null) {
                            Modifier.clickable {
                                MintHaptics.tap(view)
                                onImageClick(dataUrl!!)
                            }
                        } else {
                            Modifier
                        },
                    )
                    .testTag("server_media_image"),
            ) {
                AsyncImage(
                    model = imageBytes,
                    contentDescription = fileName.ifBlank { "Generated chart" },
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 380.dp),
                )
            }
        }

        isLoading -> {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(MintShapes.md))
                    .background(colors.surface),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = colors.accent,
                    )
                    Text(
                        text = fileName.ifBlank { "Loading image…" },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        else -> {
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(MintShapes.md))
                    .background(colors.surface)
                    .clickable(enabled = bridge != null) {
                        MintHaptics.tap(view)
                        reloadTick++
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = if (failed) Icons.Rounded.Refresh else Icons.Rounded.Image,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = if (failed) "Tap to retry $fileName" else fileName.ifBlank { filePath },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ServerAudioMediaView(
    filePath: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = Tinta.colors
    val bridge = LocalServerMediaBridge.current
    val scope = rememberCoroutineScope()
    var localFile by remember(filePath) { mutableStateOf<File?>(null) }
    var isFetching by remember(filePath) { mutableStateOf(false) }
    var isPlaying by remember(filePath) { mutableStateOf(false) }
    var progress by remember(filePath) { mutableFloatStateOf(0f) }
    var player by remember(filePath) { mutableStateOf<MediaPlayer?>(null) }
    val fileName = filePath.substringAfterLast('/').substringAfterLast('\\').ifBlank { "Audio clip" }

    DisposableEffect(filePath) {
        onDispose {
            runCatching { player?.release() }
            player = null
        }
    }

    LaunchedEffect(isPlaying, player) {
        while (isPlaying) {
            val mp = player ?: break
            val dur = runCatching { mp.duration }.getOrDefault(0)
            val pos = runCatching { mp.currentPosition }.getOrDefault(0)
            if (dur > 0) progress = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            delay(120L)
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MintShapes.md))
            .background(colors.surface)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(colors.primary)
                .clickable(enabled = !isFetching && bridge != null) {
                    MintHaptics.tap(view)
                    if (isPlaying) {
                        runCatching { player?.pause() }
                        isPlaying = false
                    } else if (player != null) {
                        runCatching { player?.start() }
                        isPlaying = true
                    } else {
                        scope.launch {
                            isFetching = true
                            val target = localFile ?: bridge?.fetchBytes(filePath, false)?.getOrNull()?.let { (bytes, _) ->
                                withContext(Dispatchers.IO) {
                                    val dir = File(context.cacheDir, "shared_media").apply { mkdirs() }
                                    val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
                                    File(dir, "${filePath.hashCode().toUInt()}_$safeName").apply { writeBytes(bytes) }
                                }
                            }
                            isFetching = false
                            if (target != null && target.exists()) {
                                localFile = target
                                val mp = MediaPlayer().apply {
                                    setDataSource(target.absolutePath)
                                    setOnCompletionListener {
                                        isPlaying = false
                                        progress = 0f
                                    }
                                    prepare()
                                    start()
                                }
                                player = mp
                                isPlaying = true
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            if (isFetching) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = colors.onPrimary,
                )
            } else {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = colors.onPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Audiotrack,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = fileName,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceElevated),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(colors.accent),
                )
            }
        }
    }
}

@Composable
private fun ServerDownloadableFileCard(
    filePath: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = Tinta.colors
    val bridge = LocalServerMediaBridge.current
    val scope = rememberCoroutineScope()
    var isDownloading by remember(filePath) { mutableStateOf(false) }
    var statusText by remember(filePath) { mutableStateOf<String?>(null) }

    val fileName = filePath.substringAfterLast('/').substringAfterLast('\\').ifBlank { filePath }
    val extLabel = fileName.substringAfterLast('.', "").uppercase().take(6)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MintShapes.md))
            .background(colors.surface)
            .clickable(enabled = !isDownloading && bridge != null) {
                MintHaptics.tap(view)
                scope.launch {
                    isDownloading = true
                    statusText = null
                    val res = bridge?.fetchBytes(filePath, false)
                    isDownloading = false
                    res?.onSuccess { (bytes, mime) ->
                        val sharedFile = withContext(Dispatchers.IO) {
                            val dir = File(context.cacheDir, "shared_media").apply { mkdirs() }
                            val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
                            File(dir, safeName).apply { writeBytes(bytes) }
                        }
                        runCatching {
                            val uri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                sharedFile,
                            )
                            val openIntent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(uri, mime)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(Intent.createChooser(openIntent, fileName))
                        }.onFailure {
                            statusText = "Saved to cache (${bytes.size / 1024} KB)"
                        }
                    }?.onFailure {
                        statusText = "Could not download file"
                    }
                }
            }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceElevated),
            contentAlignment = Alignment.Center,
        ) {
            if (isDownloading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = colors.accent,
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Description,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = fileName,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = statusText ?: if (extLabel.isNotEmpty()) "$extLabel · Tap to open" else "Tap to open",
                style = MaterialTheme.typography.labelSmall,
                color = colors.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = if (statusText == null) Icons.Rounded.Download else Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = "Open file",
            tint = colors.inkMuted,
            modifier = Modifier.size(18.dp),
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SandboxedHtmlWebView(
    html: String,
    initialHeightDp: Int,
    maxHeightDp: Int,
    enableZoom: Boolean,
    onWidgetPrompt: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val latestOnPrompt by rememberUpdatedState(onWidgetPrompt)
    var measuredHeightDp by remember(html) { mutableIntStateOf(initialHeightDp.coerceIn(120, maxHeightDp)) }
    val animatedHeight by animateDpAsState(
        targetValue = measuredHeightDp.dp,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "widgetWebViewHeight",
    )

    val bridgeObj = remember {
        object {
            @JavascriptInterface
            fun reportHeight(px: Int) {
                if (px in 60..2400) {
                    val clamped = (px + 14).coerceIn(120, maxHeightDp)
                    measuredHeightDp = clamped
                }
            }

            @JavascriptInterface
            fun sendPrompt(prompt: String) {
                val clean = prompt.trim()
                if (clean.isNotEmpty()) {
                    latestOnPrompt?.invoke(clean)
                }
            }
        }
    }

    AndroidView(
        modifier = if (enableZoom) {
            modifier.fillMaxSize()
        } else {
            modifier.height(animatedHeight)
        },
        factory = { ctx ->
            WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                setBackgroundColor(AndroidColor.TRANSPARENT)
                isVerticalScrollBarEnabled = enableZoom
                isHorizontalScrollBarEnabled = true
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = false
                    allowFileAccess = false
                    allowContentAccess = false
                    @Suppress("DEPRECATION")
                    allowFileAccessFromFileURLs = false
                    @Suppress("DEPRECATION")
                    allowUniversalAccessFromFileURLs = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    loadWithOverviewMode = true
                    useWideViewPort = true
                    builtInZoomControls = enableZoom
                    displayZoomControls = false
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?,
                    ): Boolean {
                        val url = request?.url?.toString().orEmpty()
                        if (url.startsWith("http://") || url.startsWith("https://")) {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                            return true
                        }
                        return true
                    }
                }
                addJavascriptInterface(bridgeObj, "DoomiePreview")
                tag = html.hashCode()
                loadDataWithBaseURL("https://doomie.local/", html, "text/html", "UTF-8", null)
            }
        },
        update = { webView ->
            val hash = html.hashCode()
            if (webView.tag != hash) {
                webView.tag = hash
                webView.loadDataWithBaseURL("https://doomie.local/", html, "text/html", "UTF-8", null)
            }
        },
        onRelease = { webView ->
            runCatching {
                webView.removeJavascriptInterface("DoomiePreview")
                webView.stopLoading()
                webView.destroy()
            }
        },
    )
}

@Composable
private fun FullscreenPreviewDialog(
    title: String,
    html: String,
    onWidgetPrompt: ((String) -> Unit)?,
    onDismiss: () -> Unit,
) {
    val colors = Tinta.colors
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bg)
                .statusBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close preview",
                        tint = colors.ink,
                    )
                }
            }
            SandboxedHtmlWebView(
                html = html,
                initialHeightDp = 500,
                maxHeightDp = 1200,
                enableZoom = true,
                onWidgetPrompt = onWidgetPrompt,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}
