package dev.hermes.android.security

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.crypto.tink.Aead
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.aead.AesGcmKeyManager
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import dev.hermes.android.core.model.AuthSession
import dev.hermes.android.core.protocol.HermesJson
import dev.hermes.android.core.protocol.TokenProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import java.util.Base64
import javax.crypto.KeyGenerator

private val Context.doomieVaultDataStore: DataStore<Preferences> by preferencesDataStore(name = "doomie_vault")

@Serializable
data class ConnectorKeyBundle(
    val installKey: String,
    val installId: String,
    val previewKeyBase64: String,
    val relayUrl: String = "",
    val deviceId: String = "",
    val deviceToken: String? = null,
)

interface TokenVault {
    suspend fun saveAuthSession(session: AuthSession)
    suspend fun getAuthSession(): AuthSession?
    suspend fun clearAuthSession()
    suspend fun saveConnectorKeys(bundle: ConnectorKeyBundle)
    suspend fun getConnectorKeys(): ConnectorKeyBundle?
    suspend fun clearConnectorKeys()
}

class InMemoryTokenVault : TokenVault {
    private val mutex = Mutex()
    private var authSession: AuthSession? = null
    private var connectorKeys: ConnectorKeyBundle? = null

    override suspend fun saveAuthSession(session: AuthSession) {
        mutex.withLock {
            authSession = session
        }
    }

    override suspend fun getAuthSession(): AuthSession? =
        mutex.withLock { authSession }

    override suspend fun clearAuthSession() {
        mutex.withLock {
            authSession = null
        }
    }

    override suspend fun saveConnectorKeys(bundle: ConnectorKeyBundle) {
        mutex.withLock {
            connectorKeys = bundle
        }
    }

    override suspend fun getConnectorKeys(): ConnectorKeyBundle? =
        mutex.withLock { connectorKeys }

    override suspend fun clearConnectorKeys() {
        mutex.withLock {
            connectorKeys = null
        }
    }
}

class TinkTokenVault(
    private val context: Context,
    private val aeadOverride: Aead? = null,
    private val dataStoreOverride: DataStore<Preferences>? = null,
) : TokenVault {

    private object Keys {
        val AUTH_SESSION = stringPreferencesKey("encrypted_auth_session")
        val CONNECTOR_KEYS = stringPreferencesKey("encrypted_connector_keys")
    }

    private val mutex = Mutex()
    private val dataStore: DataStore<Preferences> =
        dataStoreOverride ?: context.applicationContext.doomieVaultDataStore

    @Volatile
    private var cachedAead: Aead? = aeadOverride

    init {
        AeadConfig.register()
    }

    override suspend fun saveAuthSession(session: AuthSession) {
        mutex.withLock {
            val json = HermesJson.encodeToString(session)
            encryptAndStore(Keys.AUTH_SESSION, json)
        }
    }

    override suspend fun getAuthSession(): AuthSession? =
        mutex.withLock {
            val json = readAndDecrypt(Keys.AUTH_SESSION) ?: return@withLock null
            runCatching { HermesJson.decodeFromString<AuthSession>(json) }
                .onFailure { clearCiphertextKey(Keys.AUTH_SESSION) }
                .getOrNull()
        }

    override suspend fun clearAuthSession() {
        mutex.withLock {
            clearCiphertextKey(Keys.AUTH_SESSION)
        }
    }

    override suspend fun saveConnectorKeys(bundle: ConnectorKeyBundle) {
        mutex.withLock {
            val json = HermesJson.encodeToString(bundle)
            encryptAndStore(Keys.CONNECTOR_KEYS, json)
        }
    }

    override suspend fun getConnectorKeys(): ConnectorKeyBundle? =
        mutex.withLock {
            val json = readAndDecrypt(Keys.CONNECTOR_KEYS) ?: return@withLock null
            runCatching { HermesJson.decodeFromString<ConnectorKeyBundle>(json) }
                .onFailure { clearCiphertextKey(Keys.CONNECTOR_KEYS) }
                .getOrNull()
        }

    override suspend fun clearConnectorKeys() {
        mutex.withLock {
            clearCiphertextKey(Keys.CONNECTOR_KEYS)
        }
    }

    private suspend fun encryptAndStore(key: Preferences.Key<String>, plaintextJson: String) {
        val aead = getOrCreateAead()
        val ciphertext = aead.encrypt(
            plaintextJson.toByteArray(StandardCharsets.UTF_8),
            ASSOCIATED_DATA,
        )
        val encoded = Base64.getEncoder().encodeToString(ciphertext)
        dataStore.edit { prefs ->
            prefs[key] = encoded
        }
    }

    private suspend fun readAndDecrypt(key: Preferences.Key<String>): String? {
        val prefs = dataStore.data.first()
        val encoded = prefs[key] ?: return null
        val ciphertext = try {
            Base64.getDecoder().decode(encoded)
        } catch (_: IllegalArgumentException) {
            clearCiphertextKey(key)
            return null
        }

        return try {
            val aead = getOrCreateAead()
            val plaintext = aead.decrypt(ciphertext, ASSOCIATED_DATA)
            String(plaintext, StandardCharsets.UTF_8)
        } catch (_: GeneralSecurityException) {
            recoverFromCorruption(key)
            null
        } catch (_: ProviderException) {
            recoverFromCorruption(key)
            null
        }
    }

    private suspend fun clearCiphertextKey(key: Preferences.Key<String>) {
        dataStore.edit { prefs ->
            prefs.remove(key)
        }
    }

    private suspend fun recoverFromCorruption(failedKey: Preferences.Key<String>) {
        dataStore.edit { prefs ->
            prefs.remove(failedKey)
        }
        if (aeadOverride == null) {
            clearKeysetPrefs()
            deleteMasterKey()
            cachedAead = null
        }
    }

    private fun getOrCreateAead(): Aead {
        cachedAead?.let { return it }
        aeadOverride?.let {
            cachedAead = it
            return it
        }
        return try {
            buildAndroidAead().also { cachedAead = it }
        } catch (err: GeneralSecurityException) {
            clearKeysetPrefs()
            deleteMasterKey()
            buildAndroidAead().also { cachedAead = it }
        } catch (err: ProviderException) {
            clearKeysetPrefs()
            deleteMasterKey()
            buildAndroidAead().also { cachedAead = it }
        }
    }

    private fun buildAndroidAead(): Aead {
        ensureMasterKey()
        return AndroidKeysetManager.Builder()
            .withSharedPref(context.applicationContext, KEYSET_NAME, KEYSET_PREF_FILE)
            .withKeyTemplate(AesGcmKeyManager.aes256GcmTemplate())
            .withMasterKeyUri(MASTER_KEY_URI)
            .build()
            .keysetHandle
            .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
    }

    private fun ensureMasterKey() {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (keyStore.containsAlias(MASTER_KEY_ALIAS)) {
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                generateMasterKey(strongBoxBacked = true)
                return
            } catch (_: StrongBoxUnavailableException) {
                // Fall back to TEE-backed AndroidKeyStore when StrongBox is absent
            } catch (_: ProviderException) {
                // Some OEMs throw ProviderException instead of StrongBoxUnavailableException
            }
        }
        generateMasterKey(strongBoxBacked = false)
    }

    private fun generateMasterKey(strongBoxBacked: Boolean) {
        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE,
        )
        val specBuilder = KeyGenParameterSpec.Builder(
            MASTER_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)

        if (strongBoxBacked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            specBuilder.setIsStrongBoxBacked(true)
        }
        keyGenerator.init(specBuilder.build())
        keyGenerator.generateKey()
    }

    private fun deleteMasterKey() {
        runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(MASTER_KEY_ALIAS)) {
                keyStore.deleteEntry(MASTER_KEY_ALIAS)
            }
        }
    }

    private fun clearKeysetPrefs() {
        context.applicationContext
            .getSharedPreferences(KEYSET_PREF_FILE, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    companion object {
        const val MASTER_KEY_ALIAS = "doomie_master_key"
        const val MASTER_KEY_URI = "android-keystore://$MASTER_KEY_ALIAS"
        const val KEYSET_NAME = "doomie_tink_keyset"
        const val KEYSET_PREF_FILE = "doomie_tink_prefs"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        val ASSOCIATED_DATA: ByteArray = "doomie-vault-v1".toByteArray(StandardCharsets.UTF_8)
    }
}

/**
 * [TokenProvider] backed by [TokenVault] and [PkceAuthManager] for single-flight 401 refresh.
 */
class VaultTokenProvider(
    private val tokenVault: TokenVault,
    private val pkceAuthManagerProvider: () -> PkceAuthManager? = { null },
) : TokenProvider {
    constructor(tokenVault: TokenVault, pkceAuthManager: PkceAuthManager?) : this(tokenVault, { pkceAuthManager })

    private val refreshMutex = Mutex()

    override suspend fun currentAccessToken(): String? =
        tokenVault.getAuthSession()?.accessToken?.takeIf { it.isNotBlank() }

    override suspend fun refreshAccessToken(): String? = refreshMutex.withLock {
        val current = tokenVault.getAuthSession() ?: return@withLock null
        val manager = pkceAuthManagerProvider() ?: return@withLock null
        if (current.refreshToken.isNullOrBlank()) return@withLock null
        manager.refreshNativeToken(serverUrl = current.serverUrl)?.accessToken?.takeIf { it.isNotBlank() }
    }
}
