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
import kotlin.io.path.createTempDirectory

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
        val tempFile = File.createTempFile("doomie-test", ".apk")
        try {
            val bytes = "doomie-release-binary".toByteArray()
            tempFile.writeBytes(bytes)
            val expectedHash = Sha256Verifier.sha256Hex(bytes)

            val sumsText = """
                # Release checksums
                $expectedHash  doomie-v0.2.0-arm64-v8a.apk
                0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef *dist/hermes-android-v0.2.0-universal.apk
            """.trimIndent()

            val parsed = Sha256Verifier.parseSha256Sums(sumsText)
            assertEquals(expectedHash, parsed["doomie-v0.2.0-arm64-v8a.apk"])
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
    fun `handles GitHub 304 Not Modified and newer release with ETag and Doomie User-Agent`() = runTest {
        var callCount = 0
        val engine = MockEngine { req ->
            callCount++
            assertEquals("doomie-android/0.1.0", req.headers[HttpHeaders.UserAgent])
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
                          "name": "Doomie 0.2.0",
                          "body": "- Faster voice barge-in\n- Pin chats and default Talk agent",
                          "html_url": "https://github.com/danielbolivar/hermes-android/releases/tag/v0.2.0",
                          "assets": [
                            {
                              "name": "doomie-v0.2.0-unsigned.apk",
                              "browser_download_url": "https://example.invalid/unsigned.apk",
                              "size": 100000
                            },
                            {
                              "name": "doomie-v0.2.0-arm64-v8a.apk",
                              "browser_download_url": "https://example.invalid/doomie.apk",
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
        assertEquals("doomie-v0.2.0-arm64-v8a.apk", release.apkAssetName)
        assertEquals(2, release.changelogNotes.size)

        val cached = updater.checkLatestRelease(
            currentVersionName = "0.1.0",
            previousEtag = release.etag,
        )
        assertTrue(cached is UpdateCheckResult.NotModified)
        assertEquals(2, callCount)
    }

    @Test
    fun `matches both doomie release naming and legacy hermes-android apk naming`() = runTest {
        val engine = MockEngine { req ->
            when {
                req.url.encodedPath.endsWith("/releases/latest") -> respond(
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

                else -> respond("{}", HttpStatusCode.NotFound)
            }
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

        // Verify Doomie release asset priority: arm64 > release > doomie > hermes-android > signed
        val selectedRelease = GitHubReleaseUpdater.selectApkAsset(
            listOf(
                GitHubReleaseAssetDto("doomie-0.2.0-unsigned.apk", "https://example.invalid/u.apk"),
                GitHubReleaseAssetDto("hermes-android-0.2.0.apk", "https://example.invalid/h.apk"),
                GitHubReleaseAssetDto("doomie-0.2.0-release.apk", "https://example.invalid/r.apk"),
            ),
        )
        assertEquals("doomie-0.2.0-release.apk", selectedRelease?.name)
    }

    @Test
    fun `downloads and verifies doomie release apk against SHA256SUMS`() = runTest {
        val apkBytes = "doomie-signed-apk-payload".toByteArray()
        val expectedSha = Sha256Verifier.sha256Hex(apkBytes)
        val engine = MockEngine { req ->
            when {
                req.url.encodedPath.endsWith("/SHA256SUMS.txt") -> respond(
                    content = "$expectedSha  doomie-0.2.0-release.apk\n",
                    status = HttpStatusCode.OK,
                )

                req.url.encodedPath.endsWith("/doomie-0.2.0-release.apk") -> respond(
                    content = apkBytes,
                    status = HttpStatusCode.OK,
                )

                else -> respond("", HttpStatusCode.NotFound)
            }
        }

        val updater = GitHubReleaseUpdater(engine = engine)
        val tempDir = createTempDirectory("updater-dl-test").toFile()
        try {
            val release = ReleaseInfo(
                versionTag = "v0.2.0",
                title = "Doomie 0.2.0",
                changelogNotes = listOf("Release"),
                apkAssetName = "doomie-0.2.0-release.apk",
                apkDownloadUrl = "https://example.invalid/doomie-0.2.0-release.apk",
                apkSizeBytes = apkBytes.size.toLong(),
                checksumsUrl = "https://example.invalid/SHA256SUMS.txt",
                expectedSha256FromApi = null,
                releaseHtmlUrl = "https://github.com/danielbolivar/hermes-android/releases/tag/v0.2.0",
                etag = null,
            )
            val result = updater.downloadAndVerify(release, tempDir) {}
            assertTrue(result.isSuccess)
            val (file, sha) = result.getOrThrow()
            assertTrue(file.exists())
            assertEquals(expectedSha, sha)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `strips markdown markers and auto-generated Full Changelog URL lines from release notes`() = runTest {
        val engine = MockEngine {
            respond(
                content = """
                    {
                      "tag_name": "v0.2.2",
                      "name": "v0.2.2",
                      "body": "**Full Changelog**: https://github.com/danielbolivar/hermes-android/compare/v0.2.1...v0.2.2",
                      "html_url": "https://github.com/danielbolivar/hermes-android/releases/tag/v0.2.2",
                      "assets": [
                        {
                          "name": "doomie-0.2.2-release.apk",
                          "browser_download_url": "https://example.invalid/doomie-0.2.2-release.apk",
                          "size": 6500000
                        }
                      ]
                    }
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }

        val updater = GitHubReleaseUpdater(engine = engine)
        val result = updater.checkLatestRelease(currentVersionName = "0.2.1")
        assertTrue(result is UpdateCheckResult.UpdateAvailable)
        val notes = (result as UpdateCheckResult.UpdateAvailable).release.changelogNotes
        assertEquals(listOf("Stability improvements and bug fixes."), notes)
        assertTrue(notes.none { it.contains("**") || it.contains("Full Changelog") })

        ApkInstaller.resetInstallStatus()
        assertEquals(ApkInstallStatus.Idle, ApkInstaller.installStatus.value)
        ApkInstaller.onInstallStatus(ApkInstallStatus.AwaitingUserConfirmation)
        assertEquals(ApkInstallStatus.AwaitingUserConfirmation, ApkInstaller.installStatus.value)
        ApkInstaller.resetInstallStatus()
        assertEquals(ApkInstallStatus.Idle, ApkInstaller.installStatus.value)
    }

    @Test
    fun `parseChangelogNotes cleans markdown and conventional prefixes while parseHtmlReleaseNotes extracts bullets`() {
        val raw = """
            ## What's new in v0.5.3
            - feat(ux): elastic overscroll on Home, Chat, Projects & Routines
            - fix(groups): decode object actors so group replies render live
            - **Full Changelog**: https://github.com/danielbolivar/doomie/compare/v0.5.2...v0.5.3
        """.trimIndent()
        val notes = GitHubReleaseUpdater.parseChangelogNotes(raw)
        assertEquals(
            listOf(
                "Elastic overscroll on Home, Chat, Projects & Routines",
                "Decode object actors so group replies render live",
            ),
            notes,
        )

        val html = """
            <div class="markdown-body my-3">
              <ul>
                <li>Fixed <code>group chats</code> replies &amp; chorus indicator</li>
                <li>Styled @mention highlights in composer &amp; messages</li>
              </ul>
            </div>
        """.trimIndent()
        val htmlNotes = GitHubReleaseUpdater.parseHtmlReleaseNotes(html)
        assertEquals(
            listOf(
                "Fixed group chats replies & chorus indicator",
                "Styled @mention highlights in composer & messages",
            ),
            htmlNotes,
        )
    }
}
