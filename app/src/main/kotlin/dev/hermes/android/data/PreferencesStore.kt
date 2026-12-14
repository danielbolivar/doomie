package dev.hermes.android.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.hermes.android.core.model.AuthMode
import dev.hermes.android.core.model.BackgroundSyncMode
import dev.hermes.android.core.model.BuddyShape
import dev.hermes.android.core.model.BusySendBehavior
import dev.hermes.android.core.model.DEFAULT_BUDDY_VISOR_HEX
import dev.hermes.android.core.model.NotificationScope
import dev.hermes.android.core.model.PhoneCapabilityKind
import dev.hermes.android.core.model.SavedServerEntry
import dev.hermes.android.core.model.SttEngineMode
import dev.hermes.android.core.model.ThemeMode
import dev.hermes.android.core.model.TimeFormatMode
import dev.hermes.android.core.protocol.HermesJson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer

private val Context.hermesDataStore: DataStore<Preferences> by preferencesDataStore(name = "hermes_prefs")

/**
 * Non-secret user preferences persisted in DataStore Preferences.
 * Secrets (access tokens, refresh tokens, preview keys, device tokens) live exclusively in [dev.hermes.android.security.TokenVault].
 */
data class StoredSettings(
    val serverUrl: String = "",
    val authMode: AuthMode = AuthMode.NONE,
    val pinnedKeys: Set<String> = emptySet(),
    val defaultTalkAgentId: String = "",
    val defaultTalkAgentName: String = "",
    val lastReleaseEtag: String? = null,
    val lastUpdateCheckAtMillis: Long = 0L,
    val privateNotificationsEnabled: Boolean = true,
    val enabledCapabilities: Set<PhoneCapabilityKind> = emptySet(),
    val pushRelayUrl: String = "",
    val agentBuddyShapes: Map<String, BuddyShape> = emptyMap(),
    val agentBuddyVisors: Map<String, Long> = emptyMap(),
    val sttEngineMode: SttEngineMode = SttEngineMode.SERVER_HERMES,
    val lastNotifiedSignatures: Map<String, String> = emptyMap(),
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val notificationScope: NotificationScope = NotificationScope.ALL,
    val notifiedAgentIds: Set<String> = emptySet(),
    val backgroundSyncMode: BackgroundSyncMode = BackgroundSyncMode.QUIET,
    val sessionDrafts: Map<String, String> = emptyMap(),
    val showGroups: Boolean = true,
    val showProjects: Boolean = true,
    val showKanban: Boolean = true,
    val showKanbanInAttachMenu: Boolean = true,
    val showRoutines: Boolean = true,
    val showAgentTechnicalTags: Boolean = false,
    val showUsageMetrics: Boolean = false,
    val streamRepliesLive: Boolean = false,
    val showSilentAcknowledgements: Boolean = false,
    val hapticFeedbackEnabled: Boolean = true,
    val timeFormatMode: TimeFormatMode = TimeFormatMode.TWENTY_FOUR_HOUR,
    val globalBuddyVisorHex: Long = DEFAULT_BUDDY_VISOR_HEX,
    val busySendBehavior: BusySendBehavior = BusySendBehavior.STEER,
    val universalSearchEnabled: Boolean = true,
    val savedServers: List<SavedServerEntry> = emptyList(),
    val pushEnabled: Boolean = false,
    val pushEndpoint: String = "",
) {
    fun isAgentNotificationsAllowed(agentId: String?, defaultAgentId: String): Boolean {
        if (!privateNotificationsEnabled) return false
        val cleanId = agentId?.trim().orEmpty()
        return when (notificationScope) {
            NotificationScope.ALL -> true
            NotificationScope.DEFAULT_ONLY -> {
                cleanId.isEmpty() ||
                    cleanId.equals(defaultAgentId, ignoreCase = true) ||
                    cleanId.equals("default", ignoreCase = true) ||
                    cleanId.equals("doomie", ignoreCase = true)
            }
            NotificationScope.CUSTOM -> {
                if (cleanId.isEmpty()) true else notifiedAgentIds.any { it.equals(cleanId, ignoreCase = true) }
            }
        }
    }
}

class PreferencesStore(
    private val dataStore: DataStore<Preferences>,
) {
    constructor(context: Context) : this(context.applicationContext.hermesDataStore)

    private object Keys {
        val SERVER_URL = stringPreferencesKey("server_url")
        val AUTH_MODE = stringPreferencesKey("auth_mode")
        val PINNED_KEYS = stringSetPreferencesKey("pinned_keys")
        val DEFAULT_TALK_AGENT_ID = stringPreferencesKey("default_talk_agent_id")
        val DEFAULT_TALK_AGENT_NAME = stringPreferencesKey("default_talk_agent_name")
        val LAST_RELEASE_ETAG = stringPreferencesKey("last_release_etag")
        val LAST_UPDATE_CHECK_AT_MILLIS = longPreferencesKey("last_update_check_at_millis")
        val PRIVATE_NOTIFICATIONS_ENABLED = booleanPreferencesKey("private_notifications_enabled")
        val ENABLED_CAPABILITIES = stringSetPreferencesKey("enabled_capabilities")
        val PUSH_RELAY_URL = stringPreferencesKey("push_relay_url")
        val AGENT_BUDDY_SHAPES = stringSetPreferencesKey("agent_buddy_shapes")
        val AGENT_BUDDY_VISORS = stringSetPreferencesKey("agent_buddy_visors")
        val STT_ENGINE_MODE = stringPreferencesKey("stt_engine_mode")
        val LAST_NOTIFIED_SIGNATURES = stringSetPreferencesKey("last_notified_signatures")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val TIME_FORMAT_MODE = stringPreferencesKey("time_format_mode")
        val NOTIFICATION_SCOPE = stringPreferencesKey("notification_scope")
        val NOTIFIED_AGENT_IDS = stringSetPreferencesKey("notified_agent_ids")
        val BACKGROUND_SYNC_MODE = stringPreferencesKey("background_sync_mode")
        val SESSION_DRAFTS = stringSetPreferencesKey("session_drafts")
        val SHOW_GROUPS = booleanPreferencesKey("show_groups")
        val SHOW_PROJECTS = booleanPreferencesKey("show_projects")
        val SHOW_KANBAN = booleanPreferencesKey("show_kanban")
        val SHOW_KANBAN_IN_ATTACH_MENU = booleanPreferencesKey("show_kanban_in_attach_menu")
        val SHOW_ROUTINES = booleanPreferencesKey("show_routines")
        val SHOW_AGENT_TECHNICAL_TAGS = booleanPreferencesKey("show_agent_technical_tags")
        val SHOW_USAGE_METRICS = booleanPreferencesKey("show_usage_metrics")
        val STREAM_REPLIES_LIVE = booleanPreferencesKey("stream_replies_live")
        val SHOW_SILENT_ACKNOWLEDGEMENTS = booleanPreferencesKey("show_silent_acknowledgements")
        val HAPTIC_FEEDBACK_ENABLED = booleanPreferencesKey("haptic_feedback_enabled")
        val GLOBAL_BUDDY_VISOR_HEX = longPreferencesKey("global_buddy_visor_hex")
        val BUSY_SEND_BEHAVIOR = stringPreferencesKey("busy_send_behavior")
        val UNIVERSAL_SEARCH_ENABLED = booleanPreferencesKey("universal_search_enabled")
        val SAVED_SERVERS = stringPreferencesKey("saved_servers")
        val PUSH_ENABLED = booleanPreferencesKey("push_enabled")
        val PUSH_ENDPOINT = stringPreferencesKey("push_endpoint")

        // Legacy keys stripped unconditionally during reads/writes
        val LEGACY_BEARER_TOKEN = stringPreferencesKey("bearer_token")
        val LEGACY_DEMO_MODE = booleanPreferencesKey("demo_mode")
    }

    val settingsFlow: Flow<StoredSettings> = dataStore.data.map { prefs ->
        val parsedAuthMode = prefs[Keys.AUTH_MODE]
            ?.let { raw -> AuthMode.entries.firstOrNull { it.name == raw } }
            ?: AuthMode.NONE

        val parsedCapabilities = prefs[Keys.ENABLED_CAPABILITIES]
            .orEmpty()
            .mapNotNull { raw -> PhoneCapabilityKind.entries.firstOrNull { it.name == raw } }
            .toSet()

        val parsedBuddyShapes = prefs[Keys.AGENT_BUDDY_SHAPES]
            .orEmpty()
            .mapNotNull { entry ->
                val sep = entry.indexOf('=')
                if (sep <= 0) return@mapNotNull null
                val id = entry.substring(0, sep).trim()
                val shape = BuddyShape.fromWire(entry.substring(sep + 1)) ?: return@mapNotNull null
                id to shape
            }
            .toMap()

        val parsedBuddyVisors = prefs[Keys.AGENT_BUDDY_VISORS]
            .orEmpty()
            .mapNotNull { entry ->
                val sep = entry.indexOf('=')
                if (sep <= 0) return@mapNotNull null
                val id = entry.substring(0, sep).trim()
                val rawHex = entry.substring(sep + 1).trim().removePrefix("#").removePrefix("0x").removePrefix("0X")
                val hex = when (rawHex.length) {
                    6 -> rawHex.toLongOrNull(16)?.let { 0xFF000000L or it }
                    8 -> rawHex.toLongOrNull(16)
                    else -> null
                } ?: return@mapNotNull null
                id to hex
            }
            .toMap()

        val parsedSttEngineMode = prefs[Keys.STT_ENGINE_MODE]
            ?.let { raw -> SttEngineMode.entries.firstOrNull { it.name == raw } }
            ?: SttEngineMode.SERVER_HERMES

        val parsedThemeMode = prefs[Keys.THEME_MODE]
            ?.let { raw -> ThemeMode.entries.firstOrNull { it.name == raw } }
            ?: ThemeMode.SYSTEM

        val parsedNotifScope = prefs[Keys.NOTIFICATION_SCOPE]
            ?.let { raw -> NotificationScope.entries.firstOrNull { it.name == raw } }
            ?: NotificationScope.ALL

        val parsedSyncMode = prefs[Keys.BACKGROUND_SYNC_MODE]
            ?.let { raw -> BackgroundSyncMode.entries.firstOrNull { it.name == raw } }
            ?: BackgroundSyncMode.QUIET

        val parsedDrafts = prefs[Keys.SESSION_DRAFTS]
            .orEmpty()
            .mapNotNull { entry ->
                val sep = entry.indexOf('=')
                if (sep <= 0) return@mapNotNull null
                val key = entry.substring(0, sep).trim()
                val text = entry.substring(sep + 1)
                if (key.isEmpty() || text.isBlank()) null else key to text
            }
            .toMap()

        val parsedNotifiedSigs = prefs[Keys.LAST_NOTIFIED_SIGNATURES]
            .orEmpty()
            .mapNotNull { entry ->
                val sep = entry.indexOf('=')
                if (sep <= 0) return@mapNotNull null
                val key = entry.substring(0, sep).trim()
                val sig = entry.substring(sep + 1).trim()
                if (key.isEmpty() || sig.isEmpty()) null else key to sig
            }
            .toMap()

        val parsedSavedServers = decodeSavedServers(prefs[Keys.SAVED_SERVERS])

        StoredSettings(
            serverUrl = prefs[Keys.SERVER_URL]?.trim().orEmpty(),
            authMode = parsedAuthMode,
            pinnedKeys = prefs[Keys.PINNED_KEYS] ?: emptySet(),
            defaultTalkAgentId = prefs[Keys.DEFAULT_TALK_AGENT_ID].orEmpty(),
            defaultTalkAgentName = prefs[Keys.DEFAULT_TALK_AGENT_NAME].orEmpty(),
            lastReleaseEtag = prefs[Keys.LAST_RELEASE_ETAG],
            lastUpdateCheckAtMillis = prefs[Keys.LAST_UPDATE_CHECK_AT_MILLIS] ?: 0L,
            privateNotificationsEnabled = prefs[Keys.PRIVATE_NOTIFICATIONS_ENABLED] ?: true,
            enabledCapabilities = parsedCapabilities,
            pushRelayUrl = prefs[Keys.PUSH_RELAY_URL].orEmpty(),
            agentBuddyShapes = parsedBuddyShapes,
            agentBuddyVisors = parsedBuddyVisors,
            sttEngineMode = parsedSttEngineMode,
            lastNotifiedSignatures = parsedNotifiedSigs,
            themeMode = parsedThemeMode,
            notificationScope = parsedNotifScope,
            notifiedAgentIds = prefs[Keys.NOTIFIED_AGENT_IDS] ?: emptySet(),
            backgroundSyncMode = parsedSyncMode,
            sessionDrafts = parsedDrafts,
            showGroups = prefs[Keys.SHOW_GROUPS] ?: true,
            showProjects = prefs[Keys.SHOW_PROJECTS] ?: true,
            showKanban = prefs[Keys.SHOW_KANBAN] ?: true,
            showKanbanInAttachMenu = prefs[Keys.SHOW_KANBAN_IN_ATTACH_MENU] ?: true,
            showRoutines = prefs[Keys.SHOW_ROUTINES] ?: true,
            showAgentTechnicalTags = prefs[Keys.SHOW_AGENT_TECHNICAL_TAGS] ?: false,
            showUsageMetrics = prefs[Keys.SHOW_USAGE_METRICS] ?: false,
            streamRepliesLive = prefs[Keys.STREAM_REPLIES_LIVE] ?: false,
            showSilentAcknowledgements = prefs[Keys.SHOW_SILENT_ACKNOWLEDGEMENTS] ?: false,
            hapticFeedbackEnabled = prefs[Keys.HAPTIC_FEEDBACK_ENABLED] ?: true,
            timeFormatMode = prefs[Keys.TIME_FORMAT_MODE]
                ?.let { raw -> TimeFormatMode.entries.firstOrNull { it.name == raw } }
                ?: TimeFormatMode.TWENTY_FOUR_HOUR,
            globalBuddyVisorHex = prefs[Keys.GLOBAL_BUDDY_VISOR_HEX] ?: DEFAULT_BUDDY_VISOR_HEX,
            busySendBehavior = prefs[Keys.BUSY_SEND_BEHAVIOR]
                ?.let { raw -> BusySendBehavior.entries.firstOrNull { it.name == raw } }
                ?: BusySendBehavior.STEER,
            universalSearchEnabled = prefs[Keys.UNIVERSAL_SEARCH_ENABLED] ?: true,
            savedServers = parsedSavedServers,
            pushEnabled = prefs[Keys.PUSH_ENABLED] ?: false,
            pushEndpoint = prefs[Keys.PUSH_ENDPOINT].orEmpty(),
        )
    }

    suspend fun stripLegacyKeys() {
        dataStore.edit { prefs ->
            prefs.stripLegacy()
        }
    }

    suspend fun saveServerUrl(serverUrl: String) {
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            prefs[Keys.SERVER_URL] = serverUrl.trim()
        }
    }

    suspend fun saveAuthMode(authMode: AuthMode) {
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            prefs[Keys.AUTH_MODE] = authMode.name
        }
    }

    suspend fun saveServerConnection(serverUrl: String, authMode: AuthMode) {
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            prefs[Keys.SERVER_URL] = serverUrl.trim()
            prefs[Keys.AUTH_MODE] = authMode.name
        }
    }

    suspend fun togglePin(itemKey: String) {
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            val current = prefs[Keys.PINNED_KEYS]?.toMutableSet() ?: mutableSetOf()
            if (!current.add(itemKey)) {
                current.remove(itemKey)
            }
            prefs[Keys.PINNED_KEYS] = current
        }
    }

    suspend fun setDefaultTalkAgent(agentId: String, agentName: String = "") {
        val cleanId = agentId.trim()
        val cleanName = agentName.trim()
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            val previousId = prefs[Keys.DEFAULT_TALK_AGENT_ID]?.trim().orEmpty()
            prefs[Keys.DEFAULT_TALK_AGENT_ID] = cleanId
            if (cleanName.isNotEmpty()) {
                prefs[Keys.DEFAULT_TALK_AGENT_NAME] = cleanName
            } else if (cleanId.isEmpty() || !cleanId.equals(previousId, ignoreCase = false)) {
                prefs.remove(Keys.DEFAULT_TALK_AGENT_NAME)
            }
        }
    }

    suspend fun saveReleaseEtag(etag: String?) {
        if (etag.isNullOrBlank()) return
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            prefs[Keys.LAST_RELEASE_ETAG] = etag
        }
    }

    suspend fun saveLastUpdateCheckAt(timestampMillis: Long) {
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            prefs[Keys.LAST_UPDATE_CHECK_AT_MILLIS] = timestampMillis
        }
    }

    suspend fun setPrivateNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            prefs[Keys.PRIVATE_NOTIFICATIONS_ENABLED] = enabled
        }
    }

    suspend fun setEnabledCapabilities(capabilities: Set<PhoneCapabilityKind>) {
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            prefs[Keys.ENABLED_CAPABILITIES] = capabilities.map { it.name }.toSet()
        }
    }

    suspend fun setCapabilityEnabled(capability: PhoneCapabilityKind, enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            val current = prefs[Keys.ENABLED_CAPABILITIES]?.toMutableSet() ?: mutableSetOf()
            if (enabled) {
                current.add(capability.name)
            } else {
                current.remove(capability.name)
            }
            prefs[Keys.ENABLED_CAPABILITIES] = current
        }
    }

    suspend fun savePushRelayUrl(relayUrl: String) {
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            prefs[Keys.PUSH_RELAY_URL] = relayUrl.trim()
        }
    }

    suspend fun setPushEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            prefs[Keys.PUSH_ENABLED] = enabled
        }
    }

    suspend fun savePushEndpoint(endpoint: String) {
        val cleanEndpoint = endpoint.trim()
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            if (cleanEndpoint.isEmpty()) {
                prefs.remove(Keys.PUSH_ENDPOINT)
            } else {
                prefs[Keys.PUSH_ENDPOINT] = cleanEndpoint
            }
        }
    }

    suspend fun saveServerEntry(entry: SavedServerEntry) {
        val cleanUrl = normalizeServerUrl(entry.serverUrl)
        if (cleanUrl.isEmpty()) return
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            val existing = decodeSavedServers(prefs[Keys.SAVED_SERVERS])
            val previousMatch = existing.firstOrNull {
                normalizeServerUrl(it.serverUrl).equals(cleanUrl, ignoreCase = true)
            }
            val resolvedLabel = entry.displayLabel.trim().ifEmpty {
                previousMatch?.displayLabel?.trim().orEmpty()
            }
            val resolvedTimestamp = if (entry.lastConnectedAtMillis > 0L) {
                entry.lastConnectedAtMillis
            } else {
                previousMatch?.lastConnectedAtMillis ?: 0L
            }
            val normalizedEntry = SavedServerEntry(
                serverUrl = cleanUrl,
                displayLabel = resolvedLabel,
                lastConnectedAtMillis = resolvedTimestamp,
            )
            val updated = (listOf(normalizedEntry) + existing.filterNot {
                normalizeServerUrl(it.serverUrl).equals(cleanUrl, ignoreCase = true)
            }).take(MAX_SAVED_SERVERS)
            prefs[Keys.SAVED_SERVERS] = HermesJson.encodeToString(
                ListSerializer(SavedServerEntry.serializer()),
                updated,
            )
        }
    }

    suspend fun removeSavedServer(serverUrl: String) {
        val targetUrl = normalizeServerUrl(serverUrl)
        if (targetUrl.isEmpty()) return
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            val existing = decodeSavedServers(prefs[Keys.SAVED_SERVERS])
            val updated = existing.filterNot {
                normalizeServerUrl(it.serverUrl).equals(targetUrl, ignoreCase = true)
            }
            if (updated.isEmpty()) {
                prefs.remove(Keys.SAVED_SERVERS)
            } else {
                prefs[Keys.SAVED_SERVERS] = HermesJson.encodeToString(
                    ListSerializer(SavedServerEntry.serializer()),
                    updated,
                )
            }
        }
    }

    suspend fun saveAgentBuddyShape(agentId: String, shape: BuddyShape) {
        val cleanId = agentId.trim()
        if (cleanId.isEmpty()) return
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            val updated = prefs[Keys.AGENT_BUDDY_SHAPES]
                .orEmpty()
                .filterNot { it.startsWith("$cleanId=") }
                .toMutableSet()
            updated.add("$cleanId=${shape.wireValue}")
            prefs[Keys.AGENT_BUDDY_SHAPES] = updated
        }
    }

    suspend fun saveAgentBuddyVisor(agentId: String, visorHex: Long) {
        val cleanId = agentId.trim()
        if (cleanId.isEmpty()) return
        val formatted = String.format("#%06X", visorHex and 0xFFFFFFL)
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            val updated = prefs[Keys.AGENT_BUDDY_VISORS]
                .orEmpty()
                .filterNot { it.startsWith("$cleanId=") }
                .toMutableSet()
            updated.add("$cleanId=$formatted")
            prefs[Keys.AGENT_BUDDY_VISORS] = updated
        }
    }

    suspend fun setSttEngineMode(mode: SttEngineMode) {
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            prefs[Keys.STT_ENGINE_MODE] = mode.name
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setHapticFeedbackEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            prefs[Keys.HAPTIC_FEEDBACK_ENABLED] = enabled
        }
    }

    suspend fun setNotificationScope(scope: NotificationScope) {
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            prefs[Keys.NOTIFICATION_SCOPE] = scope.name
        }
    }

    suspend fun setNotifiedAgentIds(agentIds: Set<String>) {
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            prefs[Keys.NOTIFIED_AGENT_IDS] = agentIds.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        }
    }

    suspend fun setBackgroundSyncMode(mode: BackgroundSyncMode) {
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            prefs[Keys.BACKGROUND_SYNC_MODE] = mode.name
        }
    }

    suspend fun setShowGroups(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            prefs[Keys.SHOW_GROUPS] = enabled
        }
    }

    suspend fun setShowProjects(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            prefs[Keys.SHOW_PROJECTS] = enabled
        }
    }

    suspend fun setShowKanban(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            prefs[Keys.SHOW_KANBAN] = enabled
        }
    }

    suspend fun setShowKanbanInAttachMenu(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            prefs[Keys.SHOW_KANBAN_IN_ATTACH_MENU] = enabled
        }
    }

    suspend fun setShowRoutines(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            prefs[Keys.SHOW_ROUTINES] = enabled
        }
    }

    suspend fun setShowAgentTechnicalTags(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            prefs[Keys.SHOW_AGENT_TECHNICAL_TAGS] = enabled
        }
    }

    suspend fun setUniversalSearchEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            prefs[Keys.UNIVERSAL_SEARCH_ENABLED] = enabled
        }
    }

    suspend fun saveSessionDraft(sessionKey: String, draft: String) {
        val cleanKey = sessionKey.trim()
        if (cleanKey.isEmpty()) return
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            val updated = prefs[Keys.SESSION_DRAFTS]
                .orEmpty()
                .filterNot { it.startsWith("$cleanKey=") }
                .toMutableSet()
            if (draft.isNotBlank()) {
                updated.add("$cleanKey=${draft.take(4000)}")
            }
            prefs[Keys.SESSION_DRAFTS] = updated
        }
    }

    suspend fun saveLastNotifiedSignature(agentId: String, signature: String) {
        val cleanId = agentId.trim()
        val cleanSig = signature.trim()
        if (cleanId.isEmpty() || cleanSig.isEmpty()) return
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            val updated = prefs[Keys.LAST_NOTIFIED_SIGNATURES]
                .orEmpty()
                .filterNot { it.startsWith("$cleanId=") }
                .toMutableSet()
            updated.add("$cleanId=$cleanSig")
            prefs[Keys.LAST_NOTIFIED_SIGNATURES] = updated
        }
    }

    suspend fun setShowUsageMetrics(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            prefs[Keys.SHOW_USAGE_METRICS] = enabled
        }
    }

    suspend fun setTimeFormatMode(mode: TimeFormatMode) {
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            prefs[Keys.TIME_FORMAT_MODE] = mode.name
        }
    }

    suspend fun setStreamRepliesLive(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            prefs[Keys.STREAM_REPLIES_LIVE] = enabled
        }
    }

    suspend fun setShowSilentAcknowledgements(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            prefs[Keys.SHOW_SILENT_ACKNOWLEDGEMENTS] = enabled
        }
    }

    suspend fun setGlobalBuddyVisorHex(visorHex: Long) {
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            prefs[Keys.GLOBAL_BUDDY_VISOR_HEX] = visorHex
        }
    }

    suspend fun setBusySendBehavior(behavior: BusySendBehavior) {
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            prefs[Keys.BUSY_SEND_BEHAVIOR] = behavior.name
        }
    }

    suspend fun clearConnectionSettings() {
        dataStore.edit { prefs ->
            prefs.stripLegacy()
            prefs.remove(Keys.SERVER_URL)
            prefs.remove(Keys.AUTH_MODE)
            prefs.remove(Keys.PUSH_RELAY_URL)
            prefs.remove(Keys.PUSH_ENABLED)
            prefs.remove(Keys.PUSH_ENDPOINT)
            prefs.remove(Keys.LAST_NOTIFIED_SIGNATURES)
        }
    }

    private fun MutablePreferences.stripLegacy() {
        remove(Keys.LEGACY_BEARER_TOKEN)
        remove(Keys.LEGACY_DEMO_MODE)
    }

    private fun decodeSavedServers(rawJson: String?): List<SavedServerEntry> {
        val trimmed = rawJson?.trim().orEmpty()
        if (trimmed.isEmpty()) return emptyList()
        val decoded = runCatching {
            HermesJson.decodeFromString(ListSerializer(SavedServerEntry.serializer()), trimmed)
        }.getOrDefault(emptyList())
        if (decoded.isEmpty()) return emptyList()
        val deduped = mutableListOf<SavedServerEntry>()
        val seenUrls = mutableSetOf<String>()
        for (entry in decoded) {
            val cleanUrl = normalizeServerUrl(entry.serverUrl)
            if (cleanUrl.isEmpty()) continue
            val dedupKey = cleanUrl.lowercase()
            if (seenUrls.add(dedupKey)) {
                deduped.add(
                    entry.copy(
                        serverUrl = cleanUrl,
                        displayLabel = entry.displayLabel.trim(),
                    ),
                )
            }
            if (deduped.size >= MAX_SAVED_SERVERS) break
        }
        return deduped
    }

    companion object {
        const val MAX_SAVED_SERVERS = 10

        internal fun normalizeServerUrl(rawUrl: String): String {
            val trimmed = rawUrl.trim().trimEnd('/')
            if (trimmed.isEmpty()) return ""
            return when {
                trimmed.startsWith("https://", ignoreCase = true) ->
                    "https://" + trimmed.substring(8).trimEnd('/')
                trimmed.startsWith("http://", ignoreCase = true) ->
                    "http://" + trimmed.substring(7).trimEnd('/')
                else -> "https://$trimmed"
            }
        }
    }
}
