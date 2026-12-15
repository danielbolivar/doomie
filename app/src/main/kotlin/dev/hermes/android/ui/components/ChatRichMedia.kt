package dev.hermes.android.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.SurfaceTexture
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.util.Base64
import android.view.Surface
import android.view.TextureView
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import coil3.compose.AsyncImage
import dev.hermes.android.R
import dev.hermes.android.ui.theme.DarkTintaColors
import dev.hermes.android.ui.theme.HermesMonoStyle
import dev.hermes.android.ui.theme.LightTintaColors
import dev.hermes.android.ui.theme.MintHaptics
import dev.hermes.android.ui.theme.MintShapes
import dev.hermes.android.ui.theme.MintTouch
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
internal val VIDEO_EXTENSIONS = setOf("mp4", "m4v", "webm", "mov", "mkv", "3gp")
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
    isDark: Boolean,
): String = injectHermesWidgetPrelude(
    rawHtml = rawHtml,
    colors = if (isDark) DarkTintaColors else LightTintaColors,
)

internal fun injectHermesWidgetPrelude(
    rawHtml: String,
    colors: TintaColors,
): String {
    val fg = colors.ink.toCssColor()
    val inkSecondary = colors.inkSecondary.toCssColor()
    val muted = colors.inkMuted.toCssColor()
    val accent = colors.accent.toCssColor()
    val onAccent = colors.onAccent.toCssColor()
    val border = colors.hairlineStrong.toCssColor()
    val hairline = colors.hairline.toCssColor()
    val card = colors.surfaceElevated.toCssColor()
    val bg = colors.bg.toCssColor()
    val surface = colors.surface.toCssColor()
    val amber = colors.amber.toCssColor()
    val danger = colors.danger.toCssColor()
    val scheme = if (colors.isDark) "dark" else "light"

    val prelude = """
        <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=3.0" />
        <style id="doomie-tinta-theme">
          :root {
            color-scheme: $scheme;
            --foreground: $fg;
            --muted-foreground: $muted;
            --ink: $fg;
            --ink-secondary: $inkSecondary;
            --ink-muted: $muted;
            --accent: $accent;
            --on-accent: $onAccent;
            --border: $border;
            --hairline: $hairline;
            --card: $card;
            --bg: $bg;
            --background: transparent;
            --surface: $surface;
            --surface-elevated: $card;
            --amber: $amber;
            --danger: $danger;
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
          a { color: var(--accent); }
          hr { border: 0; border-top: 1px solid var(--border); }
          code, pre {
            background: var(--card);
            color: var(--foreground);
            border-radius: 6px;
          }
          table { border-collapse: collapse; }
          th, td { border-color: var(--hairline); }
          blockquote {
            border-left: 3px solid var(--border);
            color: var(--ink-secondary);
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
    return String.format(java.util.Locale.US, "#%02X%02X%02X", r, g, b)
}

private fun Color.toCssColor(): String {
    val argb = this.toArgb()
    val a = ((argb ushr 24) and 0xFF) / 255f
    if (a >= 0.995f) return toCssHex()
    val r = (argb shr 16) and 0xFF
    val g = (argb shr 8) and 0xFF
    val b = argb and 0xFF
    return String.format(java.util.Locale.US, "rgba(%d, %d, %d, %.3f)", r, g, b, a)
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

    val fallbackWidgetTitle = stringResource(R.string.media_interactive_widget)
    val couldNotLoadText = stringResource(R.string.media_could_not_load_widget)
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
            errorMessage = err.message ?: couldNotLoadText
            isLoading = false
        }
    }

    val displayName = title.ifBlank {
        filePath.substringAfterLast('/').substringAfterLast('\\').ifBlank { fallbackWidgetTitle }
    }

    val cardShape = RoundedCornerShape(MintShapes.md)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(colors.surface)
            .testTag("inline_preview_widget"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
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
                        .tintaMinTouchTarget(MintTouch.icon)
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
                        contentDescription = stringResource(R.string.media_expand_preview),
                        tint = colors.inkMuted,
                        modifier = Modifier.size(15.dp),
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
                            text = stringResource(R.string.media_loading_preview),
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
                        .defaultMinSize(minHeight = MintTouch.icon)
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
                        contentDescription = stringResource(R.string.action_retry),
                        tint = colors.accent,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = if (bridge == null) displayName else stringResource(R.string.media_tap_to_retry, displayName),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            else -> {
                val themedHtml = remember(htmlContent, colors) {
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
        val themedHtml = remember(htmlContent, colors) {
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

    val cardShape = RoundedCornerShape(MintShapes.md)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(colors.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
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
                        .defaultMinSize(minHeight = MintTouch.icon)
                        .clip(CircleShape)
                        .clickable {
                            MintHaptics.tap(view)
                            showCode = !showCode
                        }
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            imageVector = if (showCode) Icons.Rounded.Visibility else Icons.Rounded.Code,
                            contentDescription = null,
                            tint = colors.inkSecondary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (showCode) stringResource(R.string.media_tab_preview) else stringResource(R.string.media_tab_code),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkSecondary,
                        )
                    }
                }
                if (!showCode) {
                    Box(
                        modifier = Modifier
                            .tintaMinTouchTarget(MintTouch.icon)
                            .clip(CircleShape)
                            .clickable {
                                MintHaptics.tap(view)
                                expandedFullscreen = true
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInFull,
                            contentDescription = stringResource(R.string.media_expand_svg),
                            tint = colors.inkMuted,
                            modifier = Modifier.size(15.dp),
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
            val themed = remember(wrappedHtml, colors) {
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
        val themed = remember(wrappedHtml, colors) {
            injectHermesWidgetPrelude(wrappedHtml, colors)
        }
        FullscreenPreviewDialog(
            title = stringResource(R.string.media_svg_graphic),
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

    val mermaidHtml = remember(diagramSource, colors) {
        val escaped = diagramSource
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
        val themeName = if (colors.isDark) "dark" else "default"
        val primaryColor = colors.surfaceElevated.toCssHex()
        val primaryText = colors.ink.toCssHex()
        val lineColor = colors.inkMuted.toCssHex()
        val borderColor = colors.accent.toCssHex()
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
                    themeVariables: {
                      darkMode: ${colors.isDark},
                      background: "transparent",
                      primaryColor: "$primaryColor",
                      primaryTextColor: "$primaryText",
                      primaryBorderColor: "$borderColor",
                      lineColor: "$lineColor",
                      secondaryColor: "$primaryColor",
                      tertiaryColor: "$primaryColor"
                    },
                    securityLevel: "strict",
                    fontFamily: '-apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif'
                  });
                }
              })();
            </script>
        """.trimIndent()
        injectHermesWidgetPrelude(raw, colors)
    }

    val cardShape = RoundedCornerShape(MintShapes.md)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(colors.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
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
                        .defaultMinSize(minHeight = MintTouch.icon)
                        .clip(CircleShape)
                        .clickable {
                            MintHaptics.tap(view)
                            showCode = !showCode
                        }
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            imageVector = if (showCode) Icons.Rounded.Visibility else Icons.Rounded.Code,
                            contentDescription = null,
                            tint = colors.inkSecondary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (showCode) stringResource(R.string.media_tab_diagram) else stringResource(R.string.media_tab_code),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkSecondary,
                        )
                    }
                }
                if (!showCode) {
                    Box(
                        modifier = Modifier
                            .tintaMinTouchTarget(MintTouch.icon)
                            .clip(CircleShape)
                            .clickable {
                                MintHaptics.tap(view)
                                expandedFullscreen = true
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInFull,
                            contentDescription = stringResource(R.string.media_expand_diagram),
                            tint = colors.inkMuted,
                            modifier = Modifier.size(15.dp),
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
            title = stringResource(R.string.media_diagram),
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
        ext in VIDEO_EXTENSIONS -> {
            ServerVideoMediaView(filePath = filePath, modifier = modifier)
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
            val cardShape = RoundedCornerShape(MintShapes.md)
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(colors.surface)
                    .then(
                        if (onImageClick != null) {
                            Modifier.clickable {
                                MintHaptics.tap(view)
                                // Pass canonical server filePath so FullscreenImageViewer matches it
                                // inside collectSessionGalleryItems for full-chat swipe + caption overlay.
                                onImageClick(filePath)
                            }
                        } else {
                            Modifier
                        },
                    )
                    .testTag("server_media_image"),
            ) {
                AsyncImage(
                    model = imageBytes,
                    contentDescription = fileName.ifBlank { stringResource(R.string.media_generated_chart) },
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 380.dp),
                )
            }
        }

        isLoading -> {
            val cardShape = RoundedCornerShape(MintShapes.md)
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(cardShape)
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
                        text = fileName.ifBlank { stringResource(R.string.media_loading_image) },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        else -> {
            val cardShape = RoundedCornerShape(MintShapes.md)
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = MintTouch.icon)
                    .clip(cardShape)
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
                    text = if (failed) {
                        stringResource(R.string.media_tap_to_retry_file, fileName)
                    } else {
                        fileName.ifBlank { filePath }
                    },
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
    val defaultAudioLabel = stringResource(R.string.media_audio_clip)
    val fileName = filePath.substringAfterLast('/').substringAfterLast('\\').ifBlank { defaultAudioLabel }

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

    val cardShape = RoundedCornerShape(MintShapes.md)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(colors.surface)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(MintTouch.icon)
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
                    contentDescription = stringResource(if (isPlaying) R.string.media_pause else R.string.media_play),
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

private data class VideoPreviewMetadata(
    val poster: Bitmap?,
    val durationMs: Long,
    val aspectRatio: Float,
)

internal fun formatVideoDuration(durationMs: Long): String {
    if (durationMs <= 0L) return "0:00"
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

private fun extractVideoMetadata(file: File): VideoPreviewMetadata {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(file.absolutePath)
        val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull() ?: 0L
        val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
            ?.toFloatOrNull() ?: 0f
        val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
            ?.toFloatOrNull() ?: 0f
        val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
            ?.toIntOrNull() ?: 0
        val (w, h) = if (rotation == 90 || rotation == 270) rawH to rawW else rawW to rawH
        val aspect = if (w > 0f && h > 0f) (w / h).coerceIn(0.65f, 2.15f) else (16f / 9f)
        val frame = runCatching {
            retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        }.getOrNull()
        VideoPreviewMetadata(poster = frame, durationMs = durationMs, aspectRatio = aspect)
    } catch (_: Throwable) {
        VideoPreviewMetadata(poster = null, durationMs = 0L, aspectRatio = 16f / 9f)
    } finally {
        runCatching { retriever.release() }
    }
}

@Composable
private fun ServerVideoMediaView(
    filePath: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = Tinta.colors
    val bridge = LocalServerMediaBridge.current
    val fileName = filePath.substringAfterLast('/').substringAfterLast('\\').ifBlank { filePath }
    var reloadTick by remember(filePath) { mutableIntStateOf(0) }
    var localFile by remember(filePath) { mutableStateOf<File?>(null) }
    var localMime by remember(filePath) { mutableStateOf("video/mp4") }
    var metadata by remember(filePath) { mutableStateOf<VideoPreviewMetadata?>(null) }
    var isLoading by remember(filePath) { mutableStateOf(bridge != null) }
    var failed by remember(filePath) { mutableStateOf(false) }
    var openFullscreen by remember(filePath) { mutableStateOf(false) }

    LaunchedEffect(filePath, bridge, reloadTick) {
        if (bridge == null) {
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        failed = false
        val cachedTarget = withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "shared_media").apply { mkdirs() }
            val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            File(dir, "${filePath.hashCode().toUInt()}_$safeName")
        }
        val resolvedFile = if (reloadTick == 0 && cachedTarget.isFile && cachedTarget.length() > 0L) {
            cachedTarget
        } else {
            val fetched = bridge.fetchBytes(filePath, reloadTick > 0)
            fetched.fold(
                onSuccess = { (bytes, mime) ->
                    if (mime.isNotBlank()) localMime = mime
                    withContext(Dispatchers.IO) {
                        cachedTarget.writeBytes(bytes)
                        cachedTarget
                    }
                },
                onFailure = { null },
            )
        }
        if (resolvedFile != null && resolvedFile.isFile) {
            val meta = withContext(Dispatchers.IO) { extractVideoMetadata(resolvedFile) }
            localFile = resolvedFile
            metadata = meta
            isLoading = false
        } else {
            failed = true
            isLoading = false
        }
    }

    val cardShape = RoundedCornerShape(MintShapes.md)
    when {
        localFile != null -> {
            val aspect = metadata?.aspectRatio ?: (16f / 9f)
            val poster = metadata?.poster
            val durationLabel = metadata?.durationMs?.takeIf { it > 0L }?.let(::formatVideoDuration)
            val interaction = remember { MutableInteractionSource() }
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .heightIn(min = 160.dp, max = 380.dp)
                    .aspectRatio(aspect)
                    .tactilePress(interaction, 0.985f)
                    .clip(cardShape)
                    .background(Color(0xFF0A0B0E))
                    .clickable(interactionSource = interaction, indication = null) {
                        MintHaptics.tap(view)
                        openFullscreen = true
                    }
                    .testTag("server_media_video"),
                contentAlignment = Alignment.Center,
            ) {
                if (poster != null) {
                    Image(
                        bitmap = poster.asImageBitmap(),
                        contentDescription = fileName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.55f to Color.Transparent,
                                1.0f to Color.Black.copy(alpha = 0.62f),
                            ),
                        ),
                )
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.56f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.media_play_video),
                        tint = Color.White,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = fileName,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = Color.White.copy(alpha = 0.92f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (durationLabel != null) {
                        Text(
                            text = durationLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.52f))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }

        isLoading -> {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(cardShape)
                    .background(colors.surface)
                    .testTag("server_media_video_loading"),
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
                        text = fileName.ifBlank { stringResource(R.string.media_loading_video) },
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
                    .defaultMinSize(minHeight = MintTouch.icon)
                    .clip(cardShape)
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
                    imageVector = if (failed) Icons.Rounded.Refresh else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = if (failed) {
                        stringResource(R.string.media_tap_to_retry_file, fileName)
                    } else {
                        fileName
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    val activeFile = localFile
    if (openFullscreen && activeFile != null) {
        FullscreenVideoDialog(
            videoFile = activeFile,
            fileName = fileName,
            mimeType = localMime,
            aspectRatio = metadata?.aspectRatio ?: (16f / 9f),
            initialDurationMs = metadata?.durationMs ?: 0L,
            onDismiss = { openFullscreen = false },
        )
    }
}

@Composable
private fun FullscreenVideoDialog(
    videoFile: File,
    fileName: String,
    mimeType: String,
    aspectRatio: Float,
    initialDurationMs: Long,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = Tinta.colors
    var mediaPlayer by remember(videoFile) { mutableStateOf<MediaPlayer?>(null) }
    var isPlaying by remember(videoFile) { mutableStateOf(true) }
    var isMuted by remember(videoFile) { mutableStateOf(false) }
    var durationMs by remember(videoFile) { mutableIntStateOf(initialDurationMs.toInt().coerceAtLeast(0)) }
    var positionMs by remember(videoFile) { mutableIntStateOf(0) }
    var isScrubbing by remember(videoFile) { mutableStateOf(false) }
    var showChrome by remember(videoFile) { mutableStateOf(true) }

    DisposableEffect(videoFile) {
        onDispose {
            runCatching { mediaPlayer?.stop() }
            runCatching { mediaPlayer?.release() }
            mediaPlayer = null
        }
    }

    LaunchedEffect(isPlaying, mediaPlayer, isScrubbing) {
        while (isPlaying) {
            val mp = mediaPlayer
            if (mp != null && !isScrubbing) {
                val dur = runCatching { mp.duration }.getOrDefault(0)
                val pos = runCatching { mp.currentPosition }.getOrDefault(0)
                if (dur > 0) durationMs = dur
                if (pos >= 0) positionMs = pos
            }
            delay(150L)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    showChrome = !showChrome
                }
                .testTag("fullscreen_video_dialog"),
        ) {
            AndroidView(
                factory = { ctx ->
                    TextureView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                            private var activeSurface: Surface? = null
                            override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                                val surface = Surface(st)
                                activeSurface = surface
                                runCatching {
                                    val mp = MediaPlayer().apply {
                                        setDataSource(videoFile.absolutePath)
                                        setSurface(surface)
                                        isLooping = false
                                        setOnPreparedListener { ready ->
                                            durationMs = ready.duration.coerceAtLeast(0)
                                            val vol = if (isMuted) 0f else 1f
                                            ready.setVolume(vol, vol)
                                            ready.start()
                                            isPlaying = true
                                        }
                                        setOnCompletionListener {
                                            isPlaying = false
                                            positionMs = durationMs
                                            showChrome = true
                                        }
                                        prepareAsync()
                                    }
                                    mediaPlayer = mp
                                }
                            }
                            override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) = Unit
                            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                                runCatching { mediaPlayer?.setSurface(null) }
                                runCatching { mediaPlayer?.release() }
                                mediaPlayer = null
                                runCatching { activeSurface?.release() }
                                activeSurface = null
                                return true
                            }
                            override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                        }
                    }
                },
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .aspectRatio(aspectRatio),
            )

            AnimatedVisibility(
                visible = showChrome,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(200)),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Top bar
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color.Black.copy(alpha = 0.72f),
                                    1.0f to Color.Transparent,
                                ),
                            )
                            .statusBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        IconButton(onClick = {
                            MintHaptics.tap(view)
                            onDismiss()
                        }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_close),
                                tint = Color.White,
                            )
                        }
                        Text(
                            text = fileName,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = {
                            MintHaptics.tap(view)
                            val nextMuted = !isMuted
                            isMuted = nextMuted
                            val vol = if (nextMuted) 0f else 1f
                            runCatching { mediaPlayer?.setVolume(vol, vol) }
                        }) {
                            Icon(
                                imageVector = if (isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                                contentDescription = stringResource(
                                    if (isMuted) R.string.media_unmute else R.string.media_mute,
                                ),
                                tint = Color.White,
                            )
                        }
                        IconButton(onClick = {
                            MintHaptics.tap(view)
                            runCatching {
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    videoFile,
                                )
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = mimeType.ifBlank { "video/mp4" }
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, fileName))
                            }
                        }) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = stringResource(R.string.media_share_video),
                                tint = Color.White,
                            )
                        }
                    }

                    // Center play/pause button
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(62.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.56f))
                            .clickable {
                                MintHaptics.tap(view)
                                val mp = mediaPlayer ?: return@clickable
                                if (isPlaying) {
                                    runCatching { mp.pause() }
                                    isPlaying = false
                                } else {
                                    if (durationMs > 0 && positionMs >= durationMs - 200) {
                                        runCatching { mp.seekTo(0) }
                                        positionMs = 0
                                    }
                                    runCatching { mp.start() }
                                    isPlaying = true
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(if (isPlaying) R.string.media_pause else R.string.media_play),
                            tint = Color.White,
                            modifier = Modifier.size(32.dp),
                        )
                    }

                    // Bottom scrubber bar
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color.Transparent,
                                    1.0f to Color.Black.copy(alpha = 0.78f),
                                ),
                            )
                            .navigationBarsPadding()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                    ) {
                        val sliderFraction = if (durationMs > 0) {
                            (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        Slider(
                            value = sliderFraction,
                            onValueChange = { fraction ->
                                isScrubbing = true
                                if (durationMs > 0) {
                                    positionMs = (fraction * durationMs).toInt()
                                }
                            },
                            onValueChangeFinished = {
                                runCatching { mediaPlayer?.seekTo(positionMs) }
                                isScrubbing = false
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = colors.accent,
                                inactiveTrackColor = Color.White.copy(alpha = 0.28f),
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = formatVideoDuration(positionMs.toLong()),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f),
                            )
                            Text(
                                text = formatVideoDuration(durationMs.toLong()),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.7f),
                            )
                        }
                    }
                }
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

    val savedToCacheFormat = stringResource(R.string.media_saved_to_cache, 0)
    val downloadFailedText = stringResource(R.string.media_could_not_download)
    val cardShape = RoundedCornerShape(MintShapes.md)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = MintTouch.icon)
            .clip(cardShape)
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
                            val kb = bytes.size / 1024
                            statusText = savedToCacheFormat.replace("0", kb.toString())
                        }
                    }?.onFailure {
                        statusText = downloadFailedText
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
            val tapToOpenLabel = if (extLabel.isNotEmpty()) {
                stringResource(R.string.media_ext_tap_to_open, extLabel)
            } else {
                stringResource(R.string.media_tap_to_open)
            }
            Text(
                text = statusText ?: tapToOpenLabel,
                style = MaterialTheme.typography.labelSmall,
                color = colors.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = if (statusText == null) Icons.Rounded.Download else Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = stringResource(R.string.media_open_file),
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
                val jsBridge = DoomiePreviewJsBridge(
                    onReportHeight = { px ->
                        if (px in 60..2400) {
                            val clamped = (px + 14).coerceIn(120, maxHeightDp)
                            measuredHeightDp = clamped
                        }
                    },
                    onSendPrompt = { prompt ->
                        val clean = prompt.trim()
                        if (clean.isNotEmpty()) {
                            latestOnPrompt?.invoke(clean)
                        }
                    },
                )
                addJavascriptInterface(jsBridge, "DoomiePreview")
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
                    .background(colors.surface)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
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
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.tintaMinTouchTarget(MintTouch.icon),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.media_close_preview),
                        tint = colors.ink,
                    )
                }
            }
            HorizontalDivider(color = colors.hairline, thickness = 0.75.dp)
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

private class DoomiePreviewJsBridge(
    private val onReportHeight: (Int) -> Unit,
    private val onSendPrompt: (String) -> Unit,
) {
    @JavascriptInterface
    fun reportHeight(px: Int) {
        onReportHeight(px)
    }

    @JavascriptInterface
    fun sendPrompt(prompt: String) {
        onSendPrompt(prompt)
    }
}
