package dev.hermes.android.core.updater

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PreviewChannelUpdaterTest {

    @Test
    fun semVerOrdersPreviewAndStableCorrectly() {
        val v0611 = SemVer.parse("0.6.11")!!
        val p1 = SemVer.parse("v1.0.0-preview.1")!!
        val p1Debug = SemVer.parse("1.0.0-preview.1-debug")!!
        val p2 = SemVer.parse("v1.0.0-preview.2")!!
        val stable100 = SemVer.parse("v1.0.0")!!

        assertEquals(p1, p1Debug)
        assertTrue(v0611 < p1)
        assertTrue(p1 < p2)
        assertTrue(p2 < stable100)
        assertTrue(p1.isPreview)
        assertFalse(stable100.isPreview)
    }

    @Test
    fun selectApkAssetStrictlySeparatesStableAndPreviewChannels() {
        val stableAsset = GitHubReleaseAssetDto(
            name = "doomie-v1.0.0-release.apk",
            downloadUrl = "https://example.com/doomie-v1.0.0-release.apk",
            size = 20_000_000L,
        )
        val previewAsset = GitHubReleaseAssetDto(
            name = "doomie-preview-v1.0.0-preview.1-release.apk",
            downloadUrl = "https://example.com/doomie-preview-v1.0.0-preview.1-release.apk",
            size = 21_000_000L,
        )

        val pickedStable = GitHubReleaseUpdater.selectApkAsset(
            assets = listOf(previewAsset, stableAsset),
            previewChannel = false,
        )
        assertEquals(stableAsset.name, pickedStable?.name)

        val pickedPreview = GitHubReleaseUpdater.selectApkAsset(
            assets = listOf(stableAsset, previewAsset),
            previewChannel = true,
        )
        assertEquals(previewAsset.name, pickedPreview?.name)

        // Preview channel must NEVER accidentally select a Stable APK when no preview asset exists
        val missingPreview = GitHubReleaseUpdater.selectApkAsset(
            assets = listOf(stableAsset),
            previewChannel = true,
        )
        assertNull(missingPreview)
    }

    @Test
    fun previewUpdaterAndHistoryFilterPrereleasesCleanly() = runBlocking {
        val releasesJson = """
            [
              {
                "tag_name": "v1.0.0-preview.2",
                "name": "Doomie Preview v1.0.0-preview.2",
                "body": "- Preview polish",
                "html_url": "https://github.com/Daniel1229/hermes-android/releases/tag/v1.0.0-preview.2",
                "published_at": "2026-12-14T19:00:00Z",
                "draft": false,
                "prerelease": true,
                "assets": [
                  {
                    "name": "doomie-preview-v1.0.0-preview.2-release.apk",
                    "browser_download_url": "https://example.com/doomie-preview-v1.0.0-preview.2-release.apk",
                    "size": 22000000,
                    "digest": "sha256:aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
                  }
                ]
              },
              {
                "tag_name": "v1.0.0",
                "name": "Doomie v1.0.0",
                "body": "- Stable launch",
                "html_url": "https://github.com/Daniel1229/hermes-android/releases/tag/v1.0.0",
                "published_at": "2026-12-14T18:00:00Z",
                "draft": false,
                "prerelease": false,
                "assets": [
                  {
                    "name": "doomie-v1.0.0-release.apk",
                    "browser_download_url": "https://example.com/doomie-v1.0.0-release.apk",
                    "size": 21000000,
                    "digest": "sha256:bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb"
                  }
                ]
              }
            ]
        """.trimIndent()

        val engine = MockEngine {
            respond(
                content = releasesJson,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }
        val updater = GitHubReleaseUpdater(engine = engine)

        // Preview app on v1.0.0-preview.1 gets v1.0.0-preview.2
        val update = updater.checkLatestRelease(
            currentVersionName = "1.0.0-preview.1",
            previewChannel = true,
        )
        assertTrue(update is UpdateCheckResult.UpdateAvailable)
        val info = (update as UpdateCheckResult.UpdateAvailable).release
        assertEquals("v1.0.0-preview.2", info.versionTag)
        assertEquals("doomie-preview-v1.0.0-preview.2-release.apk", info.apkAssetName)
        assertTrue(info.isPreview)

        // Preview app already on v1.0.0-preview.2 is UpToDate
        val upToDate = updater.checkLatestRelease(
            currentVersionName = "1.0.0-preview.2",
            previewChannel = true,
        )
        assertTrue(upToDate is UpdateCheckResult.UpToDate)

        // Stable app requesting side-by-side Preview install gets v1.0.0-preview.2 even from Stable v1.0.0
        val sideBySide = updater.fetchLatestPreviewRelease(currentVersionName = "1.0.0")
        assertTrue(sideBySide is UpdateCheckResult.UpdateAvailable)
        assertEquals("v1.0.0-preview.2", (sideBySide as UpdateCheckResult.UpdateAvailable).release.versionTag)

        // Stable changelog history excludes prereleases; Preview changelog history includes them
        val stableHistory = updater.fetchReleaseHistory("1.0.0", includePrereleases = false).getOrNull()
        assertNotNull(stableHistory)
        assertEquals(listOf("v1.0.0"), stableHistory!!.map { it.tagName })

        val previewHistory = updater.fetchReleaseHistory("1.0.0-preview.2", includePrereleases = true).getOrNull()
        assertNotNull(previewHistory)
        assertEquals(listOf("v1.0.0-preview.2", "v1.0.0"), previewHistory!!.map { it.tagName })
        assertTrue(previewHistory[0].isPreview)
        assertFalse(previewHistory[1].isPreview)
    }
}
