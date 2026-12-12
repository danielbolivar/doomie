package dev.hermes.android.core.updater

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class UpdaterTest {

    @Test
    fun `parses and compares SemVer tags accurately`() {
        val v010 = SemVer.parse("v0.1.0")!!
        val v020 = SemVer.parse("0.2.0")!!
        val v100 = SemVer.parse("v1.0.0-beta.1")!!

        assertTrue(v020 > v010)
        assertTrue(v100 > v020)
        assertEquals(SemVer(1, 0, 0), v100)
    }

    @Test
    fun `parses SHA256SUMS and verifies file checksum`() {
        val tempFile = File.createTempFile("hermes-test", ".apk")
        try {
            val bytes = "hermes-android-release-binary".toByteArray()
            tempFile.writeBytes(bytes)
            val expectedHash = Sha256Verifier.sha256Hex(bytes)

            val sumsText = """
                # Release checksums
                $expectedHash  hermes-android-v0.2.0-arm64.apk
                0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef *dist/hermes-android-v0.2.0-universal.apk
            """.trimIndent()

            val parsed = Sha256Verifier.parseSha256Sums(sumsText)
            assertEquals(expectedHash, parsed["hermes-android-v0.2.0-arm64.apk"])
            assertEquals(
                "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
                parsed["hermes-android-v0.2.0-universal.apk"],
            )

            assertTrue(Sha256Verifier.verifyFile(tempFile, expectedHash))
            assertFalse(Sha256Verifier.verifyFile(tempFile, "0".repeat(64)))
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun `handles GitHub 304 Not Modified and newer release with ETag`() = runTest {
        var callCount = 0
        val engine = MockEngine { req ->
            callCount++
            if (req.headers[HttpHeaders.IfNoneMatch] == "\"etag-123\"") {
                respond(
                    content = "",
                    status = HttpStatusCode.NotModified,
                    headers = headersOf(HttpHeaders.ETag, "\"etag-123\""),
                )
            } else {
                respond(
                    content = """
                        {
                          "tag_name": "v0.2.0",
                          "name": "Hermes Android 0.2.0",
                          "body": "- Faster voice barge-in\n- Pin chats and default Talk agent",
                          "html_url": "https://github.com/danielbolivar/hermes-android/releases/tag/v0.2.0",
                          "assets": [
                            {
                              "name": "hermes-android-v0.2.0-arm64.apk",
                              "browser_download_url": "https://example.invalid/hermes.apk",
                              "size": 123456
                            },
                            {
                              "name": "SHA256SUMS.txt",
                              "browser_download_url": "https://example.invalid/SHA256SUMS.txt",
                              "size": 128
                            }
                          ]
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = headersOf(
                        HttpHeaders.ContentType to listOf(ContentType.Application.Json.toString()),
                        HttpHeaders.ETag to listOf("\"etag-123\""),
                    ),
                )
            }
        }

        val updater = GitHubReleaseUpdater(engine = engine)

        val first = updater.checkLatestRelease(currentVersionName = "0.1.0")
        assertTrue(first is UpdateCheckResult.UpdateAvailable)
        val release = (first as UpdateCheckResult.UpdateAvailable).release
        assertEquals("v0.2.0", release.versionTag)
        assertEquals("hermes-android-v0.2.0-arm64.apk", release.apkAssetName)
        assertEquals(2, release.changelogNotes.size)

        val cached = updater.checkLatestRelease(
            currentVersionName = "0.1.0",
            previousEtag = release.etag,
        )
        assertTrue(cached is UpdateCheckResult.NotModified)
        assertEquals(2, callCount)
    }

    @Test
    fun `matches release workflow naming hermes-android-v0_1_1_apk and compares 0_1_0 vs v0_1_1`() = runTest {
        val engine = MockEngine { _ ->
            respond(
                content = """
                    {
                      "tag_name": "v0.1.1",
                      "name": "v0.1.1",
                      "body": "- Added FOSS QR scanner\n- Added Room offline cache",
                      "html_url": "https://github.com/danielbolivar/hermes-android/releases/tag/v0.1.1",
                      "assets": [
                        {
                          "name": "hermes-android-v0.1.1-unsigned.apk",
                          "browser_download_url": "https://example.invalid/unsigned.apk",
                          "size": 1000
                        },
                        {
                          "name": "hermes-android-v0.1.1.apk",
                          "browser_download_url": "https://example.invalid/hermes-android-v0.1.1.apk",
                          "size": 9500000
                        },
                        {
                          "name": "SHA256SUMS.txt",
                          "browser_download_url": "https://example.invalid/SHA256SUMS.txt",
                          "size": 100
                        }
                      ]
                    }
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }

        val updater = GitHubReleaseUpdater(engine = engine)
        val result = updater.checkLatestRelease(currentVersionName = "0.1.0")
        assertTrue(result is UpdateCheckResult.UpdateAvailable)
        val info = (result as UpdateCheckResult.UpdateAvailable).release
        assertEquals("v0.1.1", info.versionTag)
        assertEquals("hermes-android-v0.1.1.apk", info.apkAssetName)
        assertEquals("https://example.invalid/SHA256SUMS.txt", info.checksumsUrl)

        val same = updater.checkLatestRelease(currentVersionName = "0.1.1")
        assertTrue(same is UpdateCheckResult.UpToDate)
    }
}
