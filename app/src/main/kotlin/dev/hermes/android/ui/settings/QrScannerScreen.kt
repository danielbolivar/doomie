package dev.hermes.android.ui.settings

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.Settings
import android.util.Size as AndroidSize
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import dev.hermes.android.R
import dev.hermes.android.core.model.BuddyMood
import dev.hermes.android.core.protocol.HermesPairingPayload
import dev.hermes.android.core.protocol.HermesQrParser
import dev.hermes.android.ui.components.MidnightMintBuddy
import dev.hermes.android.ui.components.tintaMinTouchTarget
import dev.hermes.android.ui.theme.MintHaptics
import dev.hermes.android.ui.theme.MintTouch
import dev.hermes.android.ui.theme.Tinta
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 100% FOSS QR Scanner powered by CameraX + ZXing (Apache-2.0, zero Play Services ML Kit).
 * Midnight Mint matte viewfinder brackets — zero glow/blur.
 */
@Composable
fun QrScannerScreen(
    onCancel: () -> Unit,
    onQrPaired: (HermesPairingPayload) -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val colors = Tinta.colors
    val coroutineScope = rememberCoroutineScope()
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current

    val defaultPrompt = stringResource(R.string.qr_point_at_code)
    val invalidQrMessage = stringResource(R.string.qr_invalid_code)
    val notPairingMessage = stringResource(R.string.qr_not_pairing_try_again)
    val clipboardEmptyMessage = stringResource(R.string.qr_clipboard_empty)
    val cameraUnavailableMessage = stringResource(R.string.qr_camera_unavailable)

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var permissionRequestedOnce by remember { mutableStateOf(false) }
    var isPermanentlyDenied by remember { mutableStateOf(false) }
    var torchEnabled by remember { mutableStateOf(false) }
    var hasFlash by remember { mutableStateOf(false) }
    var zoomRatio by remember { mutableFloatStateOf(1f) }
    var maxZoomRatio by remember { mutableFloatStateOf(2f) }
    var minZoomRatio by remember { mutableFloatStateOf(1f) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var focusRingPoint by remember { mutableStateOf<Offset?>(null) }
    var feedbackMessage by remember { mutableStateOf(defaultPrompt) }
    var isErrorFeedback by remember { mutableStateOf(false) }
    var lastWarningMs by remember { mutableLongStateOf(0L) }
    val handled = remember { AtomicBoolean(false) }

    fun handleRawQrInput(rawText: String?, errorMessage: String = invalidQrMessage) {
        val parsed = validateQrPayload(rawText)
        if (parsed != null) {
            if (handled.compareAndSet(false, true)) {
                MintHaptics.confirm(view)
                onQrPaired(parsed)
            }
        } else {
            MintHaptics.reject(view)
            lastWarningMs = System.currentTimeMillis()
            isErrorFeedback = true
            feedbackMessage = errorMessage
        }
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val decodedText = withContext(Dispatchers.IO) {
                decodeQrFromImageUri(context, uri)
            }
            handleRawQrInput(decodedText, invalidQrMessage)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        permissionRequestedOnce = true
        if (!granted) {
            val activity = context as? Activity
            val canShowRationale = activity != null &&
                ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
            isPermanentlyDenied = !canShowRationale
        } else {
            isPermanentlyDenied = false
        }
    }

    // Force light status bar icons over the dark camera preview and restore on dispose
    DisposableEffect(hasCameraPermission, view) {
        val window = (context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val previousLightIcons = controller?.isAppearanceLightStatusBars
        if (hasCameraPermission && controller != null) {
            controller.isAppearanceLightStatusBars = false
        }
        onDispose {
            if (hasCameraPermission && controller != null && previousLightIcons != null) {
                controller.isAppearanceLightStatusBars = previousLightIcons
            }
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        hasCameraPermission = granted
        if (granted) {
            isPermanentlyDenied = false
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(isErrorFeedback, lastWarningMs) {
        if (isErrorFeedback) {
            delay(2500)
            isErrorFeedback = false
            feedbackMessage = defaultPrompt
        }
    }

    LaunchedEffect(focusRingPoint) {
        if (focusRingPoint != null) {
            delay(700)
            focusRingPoint = null
        }
    }

    BackHandler(onBack = onCancel)

    val launchGalleryScan: () -> Unit = {
        MintHaptics.tap(view)
        imagePickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
        )
    }

    val pasteFromClipboard: () -> Unit = {
        val clip = clipboardManager.getText()?.text?.trim()
        if (clip.isNullOrBlank()) {
            MintHaptics.reject(view)
            lastWarningMs = System.currentTimeMillis()
            isErrorFeedback = true
            feedbackMessage = clipboardEmptyMessage
        } else {
            handleRawQrInput(clip, invalidQrMessage)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .testTag("qr_scanner_screen"),
    ) {
        if (!hasCameraPermission) {
            CameraPermissionFallback(
                isPermanentlyDenied = isPermanentlyDenied && permissionRequestedOnce,
                feedbackMessage = if (isErrorFeedback) feedbackMessage else null,
                onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                onOpenAppSettings = {
                    val intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null),
                    )
                    runCatching { context.startActivity(intent) }
                },
                onScanFromImage = launchGalleryScan,
                onPasteLink = pasteFromClipboard,
                onCancel = onCancel,
            )
        } else {
            val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

            DisposableEffect(Unit) {
                onDispose {
                    runCatching { boundCamera?.cameraControl?.enableTorch(false) }
                    runCatching { cameraProviderRef?.unbindAll() }
                    cameraProviderRef = null
                    boundCamera = null
                    analysisExecutor.shutdown()
                }
            }

            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(boundCamera, previewViewRef) {
                        detectTapGestures { offset ->
                            val pv = previewViewRef ?: return@detectTapGestures
                            val cam = boundCamera ?: return@detectTapGestures
                            focusRingPoint = offset
                            MintHaptics.tap(view)
                            runCatching {
                                val point = pv.meteringPointFactory.createPoint(offset.x, offset.y)
                                val action = FocusMeteringAction.Builder(point)
                                    .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                    .build()
                                cam.cameraControl.startFocusAndMetering(action)
                            }
                        }
                    }
                    .pointerInput(boundCamera, minZoomRatio, maxZoomRatio) {
                        detectTransformGestures { _, _, zoom, _ ->
                            val cam = boundCamera ?: return@detectTransformGestures
                            if (zoom != 1f) {
                                val nextZoom = (zoomRatio * zoom).coerceIn(minZoomRatio, maxZoomRatio)
                                zoomRatio = nextZoom
                                runCatching { cam.cameraControl.setZoomRatio(nextZoom) }
                            }
                        }
                    },
                factory = { ctx ->
                    val previewView = PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }
                    previewViewRef = previewView
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                    cameraProviderFuture.addListener(
                        {
                            runCatching {
                                val cameraProvider = cameraProviderFuture.get()
                                cameraProviderRef = cameraProvider
                                val preview = Preview.Builder().build().also {
                                    it.surfaceProvider = previewView.surfaceProvider
                                }
                                val analyzer = ZxingQrAnalyzer { rawText ->
                                    val parsed = validateQrPayload(rawText)
                                    if (parsed != null) {
                                        if (handled.compareAndSet(false, true)) {
                                            previewView.post {
                                                MintHaptics.confirm(view)
                                                onQrPaired(parsed)
                                            }
                                        }
                                    } else {
                                        val now = System.currentTimeMillis()
                                        if (now - lastWarningMs >= 1200L) {
                                            lastWarningMs = now
                                            previewView.post {
                                                MintHaptics.reject(view)
                                                isErrorFeedback = true
                                                feedbackMessage = notPairingMessage
                                            }
                                        }
                                    }
                                }
                                val resolutionSelector = ResolutionSelector.Builder()
                                    .setResolutionStrategy(
                                        ResolutionStrategy(
                                            AndroidSize(1280, 720),
                                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                                        ),
                                    )
                                    .build()
                                val analysis = ImageAnalysis.Builder()
                                    .setResolutionSelector(resolutionSelector)
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                    .build()
                                    .also { it.setAnalyzer(analysisExecutor, analyzer) }

                                cameraProvider.unbindAll()
                                val camera = cameraProvider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    analysis,
                                )
                                boundCamera = camera
                                hasFlash = camera.cameraInfo.hasFlashUnit()
                                camera.cameraInfo.zoomState.value?.let { zs ->
                                    minZoomRatio = zs.minZoomRatio
                                    maxZoomRatio = zs.maxZoomRatio.coerceAtLeast(zs.minZoomRatio)
                                    zoomRatio = zs.zoomRatio
                                }
                            }.onFailure {
                                previewView.post {
                                    isErrorFeedback = true
                                    feedbackMessage = cameraUnavailableMessage
                                }
                            }
                        },
                        ContextCompat.getMainExecutor(ctx),
                    )
                    previewView
                },
            )

            // Crisp matte viewfinder brackets (ZERO glow/blur)
            ViewfinderOverlay(modifier = Modifier.fillMaxSize())

            // Tap-to-focus visual ring
            AnimatedVisibility(
                visible = focusRingPoint != null,
                enter = fadeIn(tween(120)),
                exit = fadeOut(tween(240)),
            ) {
                focusRingPoint?.let { pt ->
                    Box(
                        modifier = Modifier
                            .offset { IntOffset((pt.x - 28.dp.toPx()).roundToInt(), (pt.y - 28.dp.toPx()).roundToInt()) }
                            .size(56.dp)
                            .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                    )
                }
            }

            // Top bar: Cancel + Zoom pill + Torch toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .align(Alignment.TopCenter),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .tintaMinTouchTarget()
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.surface.copy(alpha = 0.92f))
                        .clickable {
                            MintHaptics.tap(view)
                            onCancel()
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("qr_cancel_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_cancel),
                        tint = colors.ink,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.action_cancel),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.ink,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val isZoomed2x = zoomRatio >= 1.6f
                    val zoomLabel = stringResource(R.string.action_zoom_level, if (isZoomed2x) 2 else 1)
                    Box(
                        modifier = Modifier
                            .tintaMinTouchTarget()
                            .clip(CircleShape)
                            .background(if (isZoomed2x) colors.primary else colors.surface.copy(alpha = 0.92f))
                            .clickable {
                                val target = if (isZoomed2x) 1f else 2f.coerceAtMost(maxZoomRatio)
                                MintHaptics.segmentTick(view)
                                zoomRatio = target
                                runCatching { boundCamera?.cameraControl?.setZoomRatio(target) }
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("qr_zoom_pill"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = zoomLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isZoomed2x) colors.onPrimary else colors.ink,
                        )
                    }

                    if (hasFlash) {
                        Box(
                            modifier = Modifier
                                .size(MintTouch.icon)
                                .clip(CircleShape)
                                .background(if (torchEnabled) colors.primary else colors.surface.copy(alpha = 0.92f))
                                .clickable {
                                    val next = !torchEnabled
                                    MintHaptics.toggle(view, next)
                                    torchEnabled = next
                                    boundCamera?.cameraControl?.enableTorch(next)
                                }
                                .testTag("qr_torch_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                                contentDescription = stringResource(R.string.action_toggle_flash),
                                tint = if (torchEnabled) colors.onPrimary else colors.ink,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            // Bottom matte instruction card + Scan from image & Paste link actions
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 20.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.surface.copy(alpha = 0.95f))
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCodeScanner,
                        contentDescription = null,
                        tint = if (isErrorFeedback) colors.danger else colors.ink,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = feedbackMessage,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isErrorFeedback) colors.danger else colors.ink,
                        modifier = Modifier.testTag("qr_feedback_text"),
                    )
                }
                Text(
                    text = stringResource(R.string.qr_supported_formats),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkMuted,
                    textAlign = TextAlign.Center,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = launchGalleryScan,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.surfaceElevated,
                            contentColor = colors.ink,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .tintaMinTouchTarget()
                            .testTag("qr_scan_from_image_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            tint = colors.ink,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = stringResource(R.string.qr_scan_from_image),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.ink,
                        )
                    }
                    Button(
                        onClick = pasteFromClipboard,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.surfaceElevated,
                            contentColor = colors.ink,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .tintaMinTouchTarget()
                            .testTag("qr_paste_link_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentPaste,
                            contentDescription = null,
                            tint = colors.ink,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = stringResource(R.string.qr_paste_link),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.ink,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraPermissionFallback(
    isPermanentlyDenied: Boolean,
    feedbackMessage: String?,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onScanFromImage: () -> Unit,
    onPasteLink: () -> Unit,
    onCancel: () -> Unit,
) {
    val colors = Tinta.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        MidnightMintBuddy(mood = BuddyMood.IDLE, size = 92.dp, showDisc = false)
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.qr_camera_access_needed),
            style = MaterialTheme.typography.titleLarge,
            color = colors.ink,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (isPermanentlyDenied) {
                stringResource(R.string.qr_camera_denied_settings)
            } else {
                stringResource(R.string.qr_camera_rationale)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = colors.inkMuted,
            textAlign = TextAlign.Center,
        )
        if (!feedbackMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = feedbackMessage,
                style = MaterialTheme.typography.labelMedium,
                color = colors.danger,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("qr_feedback_text"),
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = if (isPermanentlyDenied) onOpenAppSettings else onRequestPermission,
            modifier = Modifier
                .fillMaxWidth()
                .height(MintTouch.std),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.primary,
                contentColor = colors.onPrimary,
            ),
        ) {
            Text(
                text = if (isPermanentlyDenied) {
                    stringResource(R.string.action_open_settings)
                } else {
                    stringResource(R.string.qr_allow_camera)
                },
                style = MaterialTheme.typography.labelLarge,
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = onScanFromImage,
                modifier = Modifier
                    .weight(1f)
                    .tintaMinTouchTarget()
                    .testTag("qr_scan_from_image_button"),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.surfaceElevated,
                    contentColor = colors.ink,
                ),
            ) {
                Text(stringResource(R.string.qr_scan_from_image), color = colors.ink, style = MaterialTheme.typography.labelMedium)
            }
            Button(
                onClick = onPasteLink,
                modifier = Modifier
                    .weight(1f)
                    .tintaMinTouchTarget()
                    .testTag("qr_paste_link_button"),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.surfaceElevated,
                    contentColor = colors.ink,
                ),
            ) {
                Text(stringResource(R.string.qr_paste_link), color = colors.ink, style = MaterialTheme.typography.labelMedium)
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = onCancel,
            modifier = Modifier
                .fillMaxWidth()
                .height(MintTouch.std),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.surfaceElevated,
                contentColor = colors.ink,
            ),
        ) {
            Text(stringResource(R.string.qr_enter_url_manually), color = colors.ink)
        }
    }
}

@Composable
private fun ViewfinderOverlay(modifier: Modifier = Modifier) {
    val bracketColor = Color(0xFFFAFAFA)
    val hairlineColor = Color(0x33FFFFFF)
    Canvas(modifier = modifier) {
        val boxSize = size.minDimension * 0.66f
        val left = (size.width - boxSize) / 2f
        val top = (size.height - boxSize) / 2f - size.height * 0.04f
        val right = left + boxSize
        val bottom = top + boxSize
        val scrim = Color(0x9909090B)
        val cornerPx = 12.dp.toPx()
        val hairlinePx = 1.dp.toPx()
        val strokePx = 3.5.dp.toPx()

        // Matte scrim around the viewfinder window
        drawRect(color = scrim, topLeft = Offset.Zero, size = Size(size.width, top))
        drawRect(color = scrim, topLeft = Offset(0f, bottom), size = Size(size.width, size.height - bottom))
        drawRect(color = scrim, topLeft = Offset(0f, top), size = Size(left, boxSize))
        drawRect(color = scrim, topLeft = Offset(right, top), size = Size(size.width - right, boxSize))

        // Subtle inner hairline frame
        drawRoundRect(
            color = hairlineColor,
            topLeft = Offset(left, top),
            size = Size(boxSize, boxSize),
            cornerRadius = CornerRadius(cornerPx, cornerPx),
            style = Stroke(width = hairlinePx),
        )

        // Crisp matte Tinta corner brackets
        val bracketLen = boxSize * 0.16f
        drawLine(bracketColor, Offset(left, top + bracketLen), Offset(left, top), strokePx, StrokeCap.Round)
        drawLine(bracketColor, Offset(left, top), Offset(left + bracketLen, top), strokePx, StrokeCap.Round)
        drawLine(bracketColor, Offset(right - bracketLen, top), Offset(right, top), strokePx, StrokeCap.Round)
        drawLine(bracketColor, Offset(right, top), Offset(right, top + bracketLen), strokePx, StrokeCap.Round)
        drawLine(bracketColor, Offset(left, bottom - bracketLen), Offset(left, bottom), strokePx, StrokeCap.Round)
        drawLine(bracketColor, Offset(left, bottom), Offset(left + bracketLen, bottom), strokePx, StrokeCap.Round)
        drawLine(bracketColor, Offset(right - bracketLen, bottom), Offset(right, bottom), strokePx, StrokeCap.Round)
        drawLine(bracketColor, Offset(right, bottom), Offset(right, bottom - bracketLen), strokePx, StrokeCap.Round)
    }
}

internal fun validateQrPayload(rawText: String?): HermesPairingPayload? {
    val trimmed = rawText?.trim().orEmpty()
    if (trimmed.isEmpty()) return null
    return HermesQrParser.parse(trimmed)
}

internal fun decodeQrFromBitmap(bitmap: Bitmap): String? {
    val width = bitmap.width
    val height = bitmap.height
    if (width <= 0 || height <= 0) return null
    val pixels = IntArray(width * height)
    bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
    val source = RGBLuminanceSource(width, height, pixels)
    val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
    val reader = MultiFormatReader().apply {
        setHints(
            mapOf(
                DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                DecodeHintType.TRY_HARDER to true,
                DecodeHintType.ALSO_INVERTED to true,
            ),
        )
    }
    return runCatching {
        reader.decode(binaryBitmap).text?.takeIf { it.isNotBlank() }
    }.getOrNull()
}

private fun decodeQrFromImageUri(context: Context, uri: Uri): String? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, bounds)
    }
    val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
    var sampleSize = 1
    while (maxDim / sampleSize > 1600) {
        sampleSize *= 2
    }
    val opts = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val bitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, opts)
    } ?: return null
    try {
        decodeQrFromBitmap(bitmap)
    } finally {
        bitmap.recycle()
    }
}.getOrNull()

private class ZxingQrAnalyzer(
    private val onResult: (String) -> Unit,
) : ImageAnalysis.Analyzer {
    private val reader = MultiFormatReader().apply {
        setHints(
            mapOf(
                DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                DecodeHintType.TRY_HARDER to true,
                DecodeHintType.ALSO_INVERTED to true,
            ),
        )
    }
    private var reusableYBuffer = ByteArray(0)

    override fun analyze(image: ImageProxy) {
        try {
            val plane = image.planes.firstOrNull() ?: return
            val buffer = plane.buffer
            val remaining = buffer.remaining()
            if (reusableYBuffer.size < remaining) {
                reusableYBuffer = ByteArray(remaining)
            }
            buffer.get(reusableYBuffer, 0, remaining)
            val source = PlanarYUVLuminanceSource(
                reusableYBuffer,
                plane.rowStride,
                image.height,
                0,
                0,
                image.width.coerceAtMost(plane.rowStride),
                image.height,
                false,
            )
            val bitmap = BinaryBitmap(HybridBinarizer(source))
            val decoded = runCatching { reader.decodeWithState(bitmap) }.getOrNull()
            if (decoded != null && decoded.text.isNotBlank()) {
                onResult(decoded.text)
            }
        } finally {
            reader.reset()
            image.close()
        }
    }
}
