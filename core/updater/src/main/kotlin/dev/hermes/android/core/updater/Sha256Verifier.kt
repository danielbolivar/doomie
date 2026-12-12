package dev.hermes.android.core.updater

import java.io.File
import java.io.InputStream
import java.security.MessageDigest

object Sha256Verifier {
    /**
     * Parses standard `sha256sum` output lines such as:
     * `<64-hex>  hermes-android-v0.2.0.apk`
     * `<64-hex> *hermes-android-v0.2.0.apk`
     */
    fun parseSha256Sums(content: String): Map<String, String> {
        val result = linkedMapOf<String, String>()
        content.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .forEach { line ->
                val parts = line.split(Regex("\\s+"), limit = 2)
                if (parts.size == 2) {
                    val hash = parts[0].lowercase()
                    val fileName = parts[1].trimStart('*').substringAfterLast("/")
                    if (hash.length == 64 && hash.all { it in '0'..'9' || it in 'a'..'f' }) {
                        result[fileName] = hash
                    }
                }
            }
        return result
    }

    fun normalizeApiDigest(digest: String?): String? {
        if (digest.isNullOrBlank()) return null
        val cleaned = digest.trim().removePrefix("sha256:").lowercase()
        return cleaned.takeIf { it.length == 64 && it.all { c -> c in '0'..'9' || c in 'a'..'f' } }
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun sha256Hex(input: InputStream): String {
        val md = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(8192)
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            md.update(buffer, 0, read)
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun sha256Hex(file: File): String = file.inputStream().use(::sha256Hex)

    fun verifyFile(file: File, expectedSha256: String): Boolean {
        if (!file.exists()) return false
        val actual = sha256Hex(file)
        return actual.equals(expectedSha256.trim(), ignoreCase = true)
    }
}
