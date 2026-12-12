package dev.hermes.android.notifications

import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * End-to-end encrypted notification preview crypto for `hermes-mobile-app-connector` v2.0.3.
 * Uses AES-256-GCM with a 12-byte nonce, 16-byte authentication tag, and
 * `AAD = "hermes-preview-v1:$installId"`.
 */
object ConnectorCrypto {
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val NONCE_BYTES = 12
    private const val TAG_BITS = 128
    private const val TAG_BYTES = 16
    private const val KEY_BYTES = 32
    private val secureRandom = SecureRandom()

    fun buildAad(installId: String): ByteArray =
        "hermes-preview-v1:$installId".toByteArray(StandardCharsets.UTF_8)

    fun decryptPreview(
        sealedBase64: String,
        previewKeyBytes: ByteArray,
        installId: String,
    ): String {
        require(previewKeyBytes.size == KEY_BYTES) {
            "preview_key must be exactly 32 bytes (AES-256), got ${previewKeyBytes.size}"
        }
        val raw = decodeBase64Flexible(sealedBase64)
        require(raw.size >= NONCE_BYTES + TAG_BYTES) {
            "Sealed payload too short (${raw.size} bytes)"
        }

        val nonce = raw.copyOfRange(0, NONCE_BYTES)
        val ciphertextAndTag = raw.copyOfRange(NONCE_BYTES, raw.size)

        val cipher = Cipher.getInstance(TRANSFORMATION)
        val keySpec = SecretKeySpec(previewKeyBytes, "AES")
        val gcmSpec = GCMParameterSpec(TAG_BITS, nonce)
        cipher.init(Cipher.DECRYPT_MODE, keySpec, gcmSpec)
        cipher.updateAAD(buildAad(installId))
        val plaintext = cipher.doFinal(ciphertextAndTag)
        return String(plaintext, StandardCharsets.UTF_8)
    }

    fun encryptPreview(
        plaintext: String,
        previewKeyBytes: ByteArray,
        installId: String,
    ): String {
        require(previewKeyBytes.size == KEY_BYTES) {
            "preview_key must be exactly 32 bytes (AES-256), got ${previewKeyBytes.size}"
        }
        val nonce = ByteArray(NONCE_BYTES)
        secureRandom.nextBytes(nonce)

        val cipher = Cipher.getInstance(TRANSFORMATION)
        val keySpec = SecretKeySpec(previewKeyBytes, "AES")
        val gcmSpec = GCMParameterSpec(TAG_BITS, nonce)
        cipher.init(Cipher.ENCRYPT_MODE, keySpec, gcmSpec)
        cipher.updateAAD(buildAad(installId))
        val ciphertextAndTag = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))

        val combined = ByteArray(NONCE_BYTES + ciphertextAndTag.size)
        System.arraycopy(nonce, 0, combined, 0, NONCE_BYTES)
        System.arraycopy(ciphertextAndTag, 0, combined, NONCE_BYTES, ciphertextAndTag.size)
        return Base64.getEncoder().encodeToString(combined)
    }

    fun decodeBase64Flexible(encoded: String): ByteArray {
        val clean = encoded.trim()
        return runCatching { Base64.getDecoder().decode(clean) }
            .getOrElse { Base64.getUrlDecoder().decode(clean) }
    }
}
