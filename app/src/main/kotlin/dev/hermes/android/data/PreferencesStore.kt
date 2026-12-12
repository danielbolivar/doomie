package dev.hermes.android.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.hermesDataStore: DataStore<Preferences> by preferencesDataStore(name = "hermes_prefs")

data class StoredSettings(
    val serverUrl: String = "https://your-hermes-host:9120",
    val bearerToken: String = "",
    val pinnedKeys: Set<String> = setOf("agent:hermes", "project:hermes-android"),
    val defaultTalkAgentId: String = "hermes",
    val demoMode: Boolean = true,
    val lastReleaseEtag: String? = null,
)

class PreferencesStore(private val context: Context) {
    private object Keys {
        val SERVER_URL = stringPreferencesKey("server_url")
        val BEARER_TOKEN = stringPreferencesKey("bearer_token")
        val PINNED_KEYS = stringSetPreferencesKey("pinned_keys")
        val DEFAULT_TALK_AGENT_ID = stringPreferencesKey("default_talk_agent_id")
        val DEMO_MODE = booleanPreferencesKey("demo_mode")
        val LAST_RELEASE_ETAG = stringPreferencesKey("last_release_etag")
    }

    val settingsFlow: Flow<StoredSettings> = context.hermesDataStore.data.map { prefs ->
        StoredSettings(
            serverUrl = prefs[Keys.SERVER_URL] ?: "https://your-hermes-host:9120",
            bearerToken = prefs[Keys.BEARER_TOKEN] ?: "",
            pinnedKeys = prefs[Keys.PINNED_KEYS] ?: setOf("agent:hermes", "project:hermes-android"),
            defaultTalkAgentId = prefs[Keys.DEFAULT_TALK_AGENT_ID] ?: "hermes",
            demoMode = prefs[Keys.DEMO_MODE] ?: true,
            lastReleaseEtag = prefs[Keys.LAST_RELEASE_ETAG],
        )
    }

    suspend fun saveConnection(serverUrl: String, bearerToken: String) {
        context.hermesDataStore.edit { prefs ->
            prefs[Keys.SERVER_URL] = serverUrl.trim()
            prefs[Keys.BEARER_TOKEN] = bearerToken.trim()
        }
    }

    suspend fun togglePin(itemKey: String) {
        context.hermesDataStore.edit { prefs ->
            val current = prefs[Keys.PINNED_KEYS]?.toMutableSet()
                ?: mutableSetOf("agent:hermes", "project:hermes-android")
            if (!current.add(itemKey)) {
                current.remove(itemKey)
            }
            prefs[Keys.PINNED_KEYS] = current
        }
    }

    suspend fun setDefaultTalkAgent(agentId: String) {
        context.hermesDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_TALK_AGENT_ID] = agentId
        }
    }

    suspend fun setDemoMode(enabled: Boolean) {
        context.hermesDataStore.edit { prefs ->
            prefs[Keys.DEMO_MODE] = enabled
        }
    }

    suspend fun saveReleaseEtag(etag: String?) {
        if (etag.isNullOrBlank()) return
        context.hermesDataStore.edit { prefs ->
            prefs[Keys.LAST_RELEASE_ETAG] = etag
        }
    }
}
