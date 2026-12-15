package dev.hermes.android

import android.Manifest
import android.app.Application
import android.app.UiModeManager
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.Display
import android.view.animation.AccelerateInterpolator
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.lifecycleScope
import dev.hermes.android.core.model.ThemeMode
import dev.hermes.android.data.HermesRepository
import dev.hermes.android.ui.HermesApp
import dev.hermes.android.widget.DoomieDeepLinks
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class PendingSharePayload(
    val text: String? = null,
    val uris: List<String> = emptyList(),
    val mimeType: String? = null,
    val isProcessText: Boolean = false,
    val shortcutId: String? = null,
)

sealed interface DeepLinkTarget {
    data class Chat(
        val agentId: String?,
        val sessionKey: String?,
        val startDictation: Boolean = false,
    ) : DeepLinkTarget

    data class NewChat(val agentId: String?) : DeepLinkTarget
    data class Project(val projectId: String) : DeepLinkTarget
    data class ConnectPairing(val rawUri: String) : DeepLinkTarget
    data class Share(
        val text: String?,
        val uris: List<String>,
        val mimeType: String?,
        val shortcutId: String? = null,
    ) : DeepLinkTarget

    data class ProcessText(val selectedText: String) : DeepLinkTarget
}

fun DeepLinkTarget.toPendingSharePayloadOrNull(): PendingSharePayload? = when (this) {
    is DeepLinkTarget.Share -> PendingSharePayload(
        text = text,
        uris = uris,
        mimeType = mimeType,
        isProcessText = false,
        shortcutId = shortcutId,
    )
    is DeepLinkTarget.ProcessText -> PendingSharePayload(
        text = selectedText,
        uris = emptyList(),
        mimeType = "text/plain",
        isProcessText = true,
    )
    else -> null
}

class HermesViewModel(application: Application) : AndroidViewModel(application) {
    private val ownsRepository: Boolean = application !is DoomieApplication
    val repository: HermesRepository = (application as? DoomieApplication)?.repository
        ?: HermesRepository(application)

    override fun onCleared() {
        if (ownsRepository) {
            repository.close()
        }
    }
}

class MainActivity : ComponentActivity() {
    private val viewModel: HermesViewModel by viewModels()
    private val deepLinkState = mutableStateOf<DeepLinkTarget?>(null)
    private var notificationPermissionRequested = false

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* Permission result handled automatically by NotificationHandler on next alert */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        splashScreen.setKeepOnScreenCondition { !viewModel.repository.state.value.isHydrated }
        splashScreen.setOnExitAnimationListener { splashProvider ->
            val splashView = splashProvider.view
            splashView.animate()
                .alpha(0f)
                .setDuration(150L)
                .setInterpolator(AccelerateInterpolator())
                .withEndAction { splashProvider.remove() }
                .start()
        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        requestPreferredMaxRefreshRate()
        extractDeepLink(intent)?.let { deepLinkState.value = it }

        setContent {
            val state by viewModel.repository.state.collectAsState()
            val systemDark = isSystemInDarkTheme()
            val useDark = when (state.settings.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> systemDark
            }
            val view = LocalView.current
            var appliedInitialNightMode by remember { mutableStateOf(false) }
            LaunchedEffect(state.settings.themeMode, state.isHydrated) {
                if (state.isHydrated && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val uiModeManager = getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
                    val nightMode = when (state.settings.themeMode) {
                        ThemeMode.DARK -> UiModeManager.MODE_NIGHT_YES
                        ThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
                        ThemeMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
                    }
                    // Defer live night-mode persistence until after the 480ms circular reveal finishes
                    // so OEM uiMode propagation never hitches the reveal animation; MainActivity also
                    // handles configChanges="uiMode" so it is never recreated on theme switches.
                    if (appliedInitialNightMode) {
                        delay(560L)
                    } else {
                        appliedInitialNightMode = true
                    }
                    runCatching { uiModeManager?.setApplicationNightMode(nightMode) }
                }
            }
            LaunchedEffect(useDark) {
                window.setBackgroundDrawable(
                    ColorDrawable(if (useDark) 0xFF09090B.toInt() else 0xFFFFFFFF.toInt()),
                )
                if (useDark) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                    )
                }
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !useDark
                    isAppearanceLightNavigationBars = !useDark
                }
            }
            HermesApp(
                repository = viewModel.repository,
                deepLinkTarget = deepLinkState.value,
                onConsumeDeepLink = { deepLinkState.value = null },
            )
        }

        requestNotificationPermissionIfNeeded()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (notificationPermissionRequested) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) return

        lifecycleScope.launch {
            val state = viewModel.repository.state.first { it.isHydrated }
            if (state.settings.privateNotificationsEnabled &&
                state.settings.serverUrl.isNotBlank() &&
                !notificationPermissionRequested
            ) {
                notificationPermissionRequested = true
                runCatching {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.repository.setAppInForeground(true)
    }

    override fun onResume() {
        super.onResume()
        viewModel.repository.setAppInForeground(true)
        requestPreferredMaxRefreshRate()
    }

    /**
     * Explicitly requests the display's highest native refresh rate mode at the current physical
     * resolution (e.g. 120Hz on LTPO/HyperOS panels like POCO F7 Ultra) so scrolling and
     * animations are never throttled to 60Hz by OEM power profiles.
     */
    private fun requestPreferredMaxRefreshRate() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        runCatching {
            val activeDisplay: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            }
            val currentMode = activeDisplay?.mode ?: return
            val bestMode = activeDisplay.supportedModes
                .filter {
                    it.physicalWidth == currentMode.physicalWidth &&
                        it.physicalHeight == currentMode.physicalHeight
                }
                .maxByOrNull { it.refreshRate }
                ?: currentMode
            val params = window.attributes
            val desiredModeId = bestMode.modeId
            val desiredRefreshRate = bestMode.refreshRate
            if (params.preferredDisplayModeId != desiredModeId ||
                params.preferredRefreshRate != desiredRefreshRate
            ) {
                params.preferredDisplayModeId = desiredModeId
                params.preferredRefreshRate = desiredRefreshRate
                window.attributes = params
            }
        }
    }

    override fun onStop() {
        super.onStop()
        viewModel.repository.setAppInForeground(false)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractDeepLink(intent)?.let { deepLinkState.value = it }
    }

    @Deprecated("Guarded against malformed OEM ActivityResult bundles")
    @Suppress("DEPRECATION")
    override fun startActivityForResult(intent: Intent, requestCode: Int, options: Bundle?) {
        super.startActivityForResult(sanitizeActivityResultIntent(intent) ?: intent, requestCode, options)
    }

    @Deprecated("Guarded against malformed OEM ActivityResult bundles")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val safeData = sanitizeActivityResultIntent(data)
        safeDispatchActivityResult {
            super.onActivityResult(requestCode, resultCode, safeData)
        }
    }

    companion object {
        private const val TAG = "DoomieMainActivity"

        /**
         * Ensures ActivityResult intents returned by Photo Picker / OEM documents providers
         * always carry a non-null extras [Bundle] (without touching data, clipData, or flags)
         * so HyperOS `ActivityThread.deliverResultsIfNeeded` and AndroidX contracts never
         * throw `NullPointerException: Bundle.getString(String) on null`.
         */
        internal fun sanitizeActivityResultIntent(intent: Intent?): Intent? {
            if (intent == null) return null
            val hasExtras = runCatching { intent.extras != null }.getOrDefault(false)
            if (!hasExtras) {
                runCatching { intent.replaceExtras(Bundle()) }
            }
            return intent
        }

        /**
         * Guards ActivityResult delivery against malformed/null OEM Bundle extras
         * (e.g. HyperOS `ActivityThread: fail in deliverResultsIfNeeded NullPointerException:
         * Bundle.getString on null object reference`).
         */
        internal fun safeDispatchActivityResult(dispatch: () -> Unit): Boolean {
            return try {
                dispatch()
                true
            } catch (e: NullPointerException) {
                Log.w(TAG, "Ignored malformed ActivityResult delivery NPE", e)
                false
            } catch (e: RuntimeException) {
                if (e.cause is NullPointerException) {
                    Log.w(TAG, "Ignored wrapped ActivityResult delivery NPE", e)
                    false
                } else {
                    throw e
                }
            }
        }

        fun extractDeepLink(intent: Intent?): DeepLinkTarget? {
            if (intent == null) return null
            return runCatching { extractDeepLinkUnsafe(intent) }.getOrNull()
        }

        private fun extractDeepLinkUnsafe(intent: Intent): DeepLinkTarget? {

            when (intent.action) {
                Intent.ACTION_SEND -> {
                    val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                    val extraText = intent.getStringExtra(Intent.EXTRA_TEXT)
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                    val clipText = if (extraText == null) extractClipText(intent.clipData) else null
                    val primaryText = extraText ?: clipText
                    val combinedText = when {
                        subject != null && primaryText != null && !primaryText.startsWith(subject) ->
                            "$subject\n$primaryText"
                        primaryText != null -> primaryText
                        else -> subject
                    }
                    val uris = buildList {
                        IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                            ?.let { add(it.toString()) }
                        addAll(extractClipUris(intent.clipData))
                    }.distinct()
                    val mimeType = intent.type?.trim()?.takeIf { it.isNotEmpty() }
                    val shortcutId = intent.getStringExtra(ShortcutManagerCompat.EXTRA_SHORTCUT_ID)
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                    return if (combinedText != null || uris.isNotEmpty()) {
                        DeepLinkTarget.Share(
                            text = combinedText,
                            uris = uris,
                            mimeType = mimeType,
                            shortcutId = shortcutId,
                        )
                    } else {
                        null
                    }
                }
                Intent.ACTION_SEND_MULTIPLE -> {
                    val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                        ?: extractClipText(intent.clipData)
                    val uris = buildList {
                        IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                            ?.forEach { uri ->
                                if (uri != null) add(uri.toString())
                            }
                        addAll(extractClipUris(intent.clipData))
                    }.distinct()
                    val mimeType = intent.type?.trim()?.takeIf { it.isNotEmpty() }
                    val shortcutId = intent.getStringExtra(ShortcutManagerCompat.EXTRA_SHORTCUT_ID)
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                    return if (text != null || uris.isNotEmpty()) {
                        DeepLinkTarget.Share(
                            text = text,
                            uris = uris,
                            mimeType = mimeType,
                            shortcutId = shortcutId,
                        )
                    } else {
                        null
                    }
                }
                Intent.ACTION_PROCESS_TEXT -> {
                    val selectedText = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)
                        ?.toString()
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                        ?: return null
                    return DeepLinkTarget.ProcessText(selectedText = selectedText)
                }
                Intent.ACTION_VIEW -> {
                    DoomieDeepLinks.parseHermesUri(intent.data)?.let { return it }
                }
            }

            val agentId = intent.getStringExtra(DoomieDeepLinks.EXTRA_AGENT_ID)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
            val sessionKey = intent.getStringExtra(DoomieDeepLinks.EXTRA_SESSION_KEY)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
            val projectId = intent.getStringExtra(DoomieDeepLinks.EXTRA_PROJECT_ID)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }

            return when (intent.action) {
                DoomieDeepLinks.ACTION_OPEN_VOICE -> DeepLinkTarget.Chat(
                    agentId = agentId,
                    sessionKey = sessionKey,
                    startDictation = true,
                )
                DoomieDeepLinks.ACTION_NEW_CHAT -> DeepLinkTarget.NewChat(agentId = agentId)
                DoomieDeepLinks.ACTION_OPEN_PROJECT -> projectId?.let { DeepLinkTarget.Project(projectId = it) }
                DoomieDeepLinks.ACTION_OPEN_CHAT -> DeepLinkTarget.Chat(
                    agentId = agentId,
                    sessionKey = sessionKey,
                    startDictation = false,
                )
                else -> DoomieDeepLinks.parseHermesUri(intent.data) ?: when {
                    projectId != null -> DeepLinkTarget.Project(projectId = projectId)
                    sessionKey != null -> DeepLinkTarget.Chat(agentId = agentId, sessionKey = sessionKey)
                    agentId != null -> DeepLinkTarget.Chat(agentId = agentId, sessionKey = null)
                    else -> null
                }
            }
        }

        private fun extractClipText(clipData: ClipData?): String? {
            if (clipData == null) return null
            for (i in 0 until clipData.itemCount) {
                val text = clipData.getItemAt(i)?.text?.toString()?.trim()
                if (!text.isNullOrEmpty()) return text
            }
            return null
        }

        private fun extractClipUris(clipData: ClipData?): List<String> {
            if (clipData == null) return emptyList()
            val uris = mutableListOf<String>()
            for (i in 0 until clipData.itemCount) {
                clipData.getItemAt(i)?.uri?.let { uris.add(it.toString()) }
            }
            return uris
        }
    }
}
