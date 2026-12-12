package dev.hermes.android.platform

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.aead.PredefinedAeadParameters
import dev.hermes.android.core.model.AuthMode
import dev.hermes.android.core.model.AuthSession
import dev.hermes.android.core.model.PhoneCapabilityKind
import dev.hermes.android.data.PreferencesStore
import dev.hermes.android.data.StoredSettings
import dev.hermes.android.security.ConnectorKeyBundle
import dev.hermes.android.security.TinkTokenVault
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File
import java.util.Base64

@RunWith(RobolectricTestRunner::class)
class TokenVaultAndPreferencesTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `TinkTokenVault encrypts and decrypts AuthSession and ConnectorKeyBundle with AAD`() = runBlocking {
        AeadConfig.register()
        val aead = KeysetHandle.generateNew(PredefinedAeadParameters.AES256_GCM)
            .getPrimitive(RegistryConfiguration.get(), Aead::class.java)

        val context: Context = RuntimeEnvironment.getApplication()
        val vaultFile = File(tempFolder.root, "vault_roundtrip.preferences_pb")
        val vaultStore = PreferenceDataStoreFactory.create(produceFile = { vaultFile })
        val vault = TinkTokenVault(context, aeadOverride = aead, dataStoreOverride = vaultStore)

        val session = AuthSession(
            serverUrl = "https://hermes.example:9120",
            mode = AuthMode.OAUTH_PKCE,
            accessToken = "acc_secret_123",
            refreshToken = "ref_secret_456",
            providerName = "nous",
            expiresAtEpochSec = 1799999999L,
        )
        val bundle = ConnectorKeyBundle(
            installKey = "ik-1",
            installId = "inst-42",
            previewKeyBase64 = Base64.getEncoder().encodeToString(ByteArray(32) { it.toByte() }),
            relayUrl = "https://ntfy.sh",
            deviceId = "dev-99",
            deviceToken = "dt-secret",
        )

        vault.saveAuthSession(session)
        vault.saveConnectorKeys(bundle)

        // Verify stored DataStore value is encrypted (does not contain plaintext secret)
        val rawStored = vaultStore.data.first()
        val rawAuthCiphertext = rawStored[stringPreferencesKey("encrypted_auth_session")].orEmpty()
        assertTrue(rawAuthCiphertext.isNotEmpty())
        assertFalse(rawAuthCiphertext.contains("acc_secret_123"))
        assertFalse(rawAuthCiphertext.contains("ref_secret_456"))

        assertEquals(session, vault.getAuthSession())
        assertEquals(bundle, vault.getConnectorKeys())

        vault.clearAuthSession()
        assertNull(vault.getAuthSession())
        assertEquals(bundle, vault.getConnectorKeys())
    }

    @Test
    fun `TinkTokenVault recovers cleanly on AEAD corruption or wrong key without crashing`() = runBlocking {
        AeadConfig.register()
        val aead1 = KeysetHandle.generateNew(PredefinedAeadParameters.AES256_GCM)
            .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
        val aead2 = KeysetHandle.generateNew(PredefinedAeadParameters.AES256_GCM)
            .getPrimitive(RegistryConfiguration.get(), Aead::class.java)

        val context: Context = RuntimeEnvironment.getApplication()
        val vaultFile = File(tempFolder.root, "vault_corrupt.preferences_pb")
        val vaultStore = PreferenceDataStoreFactory.create(produceFile = { vaultFile })

        val writerVault = TinkTokenVault(context, aeadOverride = aead1, dataStoreOverride = vaultStore)
        writerVault.saveAuthSession(
            AuthSession(
                serverUrl = "https://hermes.example:9120",
                mode = AuthMode.SESSION_TOKEN,
                accessToken = "tok-initial",
            ),
        )

        // Simulate key invalidation by reading with a different AEAD key
        val invalidatedVault = TinkTokenVault(context, aeadOverride = aead2, dataStoreOverride = vaultStore)
        assertNull(invalidatedVault.getAuthSession())

        // Corrupted ciphertext entry should have been cleared
        val afterClear = vaultStore.data.first()
        assertNull(afterClear[stringPreferencesKey("encrypted_auth_session")])

        // Also test raw garbage ciphertext recovery
        vaultStore.edit { prefs ->
            prefs[stringPreferencesKey("encrypted_connector_keys")] = "not-valid-ciphertext!!!"
        }
        assertNull(invalidatedVault.getConnectorKeys())
        assertNull(vaultStore.data.first()[stringPreferencesKey("encrypted_connector_keys")])

        // Subsequent writes succeed cleanly
        val recovered = AuthSession(
            serverUrl = "https://hermes.example:9120",
            mode = AuthMode.SESSION_TOKEN,
            accessToken = "tok-recovered",
        )
        invalidatedVault.saveAuthSession(recovered)
        assertEquals(recovered, invalidatedVault.getAuthSession())
    }

    @Test
    fun `PreferencesStore defaults are unpaired and strips legacy bearer_token and demoMode`() = runBlocking {
        val defaults = StoredSettings()
        assertEquals("", defaults.serverUrl)
        assertEquals(AuthMode.NONE, defaults.authMode)
        assertTrue(defaults.pinnedKeys.isEmpty())
        assertEquals("", defaults.defaultTalkAgentId)
        assertEquals("", defaults.defaultTalkAgentName)
        assertEquals(0L, defaults.lastUpdateCheckAtMillis)
        assertTrue(defaults.privateNotificationsEnabled)
        assertTrue(defaults.enabledCapabilities.isEmpty())
        assertEquals("", defaults.pushRelayUrl)

        val prefsFile = File(tempFolder.root, "prefs_cleanup.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(produceFile = { prefsFile })

        // Seed legacy plaintext keys
        val legacyBearerKey = stringPreferencesKey("bearer_token")
        val legacyDemoKey = booleanPreferencesKey("demo_mode")
        dataStore.edit { prefs ->
            prefs[legacyBearerKey] = "plaintext-secret-token"
            prefs[legacyDemoKey] = true
        }

        val store = PreferencesStore(dataStore)
        val initial = store.settingsFlow.first()
        assertEquals("", initial.serverUrl)
        assertTrue(initial.pinnedKeys.isEmpty())

        store.saveServerConnection("https://doomie.example:9120", AuthMode.OAUTH_PKCE)
        store.setDefaultTalkAgent("spark", "Spark")
        store.setPrivateNotificationsEnabled(true)
        store.setCapabilityEnabled(PhoneCapabilityKind.TIMERS, true)
        store.saveLastUpdateCheckAt(1_765_500_000_000L)
        store.savePushRelayUrl("https://ntfy.sh/doomie")
        store.togglePin("agent:spark")
        store.setSttEngineMode(dev.hermes.android.core.model.SttEngineMode.ON_DEVICE_PARAKEET)

        val rawAfterEdit = dataStore.data.first()
        assertNull(rawAfterEdit[legacyBearerKey])
        assertNull(rawAfterEdit[legacyDemoKey])

        val updated = store.settingsFlow.first()
        assertEquals("https://doomie.example:9120", updated.serverUrl)
        assertEquals(AuthMode.OAUTH_PKCE, updated.authMode)
        assertEquals("spark", updated.defaultTalkAgentId)
        assertEquals("Spark", updated.defaultTalkAgentName)
        assertTrue(updated.privateNotificationsEnabled)
        assertEquals(setOf(PhoneCapabilityKind.TIMERS), updated.enabledCapabilities)
        assertEquals(1_765_500_000_000L, updated.lastUpdateCheckAtMillis)
        assertEquals("https://ntfy.sh/doomie", updated.pushRelayUrl)
        assertEquals(setOf("agent:spark"), updated.pinnedKeys)
        assertEquals(dev.hermes.android.core.model.SttEngineMode.ON_DEVICE_PARAKEET, updated.sttEngineMode)
    }
}
