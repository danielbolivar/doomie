package dev.hermes.android.core.updater

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.utils.io.readAvailable
import kotlinx.serialization.json.Json
import java.io.File

class GitHubReleaseUpdater(
    private val owner: String = DEFAULT_REPO_OWNER,
    private val repo: String = DEFAULT_REPO_NAME,
    engine: HttpClientEngine = OkHttp.create(),
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val client = HttpClient(engine) {
        install(ContentNegotiation) {
            json(json)
        }
    }

    suspend fun checkLatestRelease(
        currentVersionName: String,
        previousEtag: String? = null,
    ): UpdateCheckResult = runCatching {
        val response = client.get("https://api.github.com/repos/$owner/$repo/releases/latest") {
            header(HttpHeaders.Accept, "application/vnd.github+json")
            header(HttpHeaders.UserAgent, "doomie-android/$currentVersionName")
            if (!previousEtag.isNullOrBlank()) {
                header(HttpHeaders.IfNoneMatch, previousEtag)
            }
        }

        val etag = response.headers[HttpHeaders.ETag]
        if (response.status == HttpStatusCode.NotModified) {
            return UpdateCheckResult.NotModified(etag ?: previousEtag)
        }
        if (response.status != HttpStatusCode.OK) {
            return UpdateCheckResult.Failed("GitHub API returned ${response.status.value}")
        }

        val dto: GitHubReleaseDto = response.body()
        val remoteVer = SemVer.parse(dto.tagName)
        val localVer = SemVer.parse(currentVersionName)
        if (remoteVer == null || localVer == null || remoteVer <= localVer) {
            return UpdateCheckResult.UpToDate(etag)
        }

        val apkAsset = selectApkAsset(dto.assets)
            ?: return UpdateCheckResult.Failed("No APK asset found in ${dto.tagName}")

        val sumsAsset = dto.assets.firstOrNull {
            it.name.equals("SHA256SUMS.txt", ignoreCase = true) ||
                it.name.endsWith(".sha256", ignoreCase = true)
        }

        val notes = dto.body
            .lineSequence()
            .map { raw ->
                raw.trim()
                    .removePrefix("- ")
                    .removePrefix("* ")
                    .replace("**", "")
                    .replace("__", "")
                    .replace("`", "")
                    .trim()
            }
            .filter { line ->
                line.isNotEmpty() &&
                    !line.startsWith("#") &&
                    !line.startsWith("Full Changelog:", ignoreCase = true)
            }
            .take(5)
            .toList()
            .ifEmpty { listOf("Stability improvements and bug fixes.") }

        UpdateCheckResult.UpdateAvailable(
            ReleaseInfo(
                versionTag = dto.tagName,
                title = dto.name.ifBlank { dto.tagName },
                changelogNotes = notes,
                apkAssetName = apkAsset.name,
                apkDownloadUrl = apkAsset.downloadUrl,
                apkSizeBytes = apkAsset.size,
                checksumsUrl = sumsAsset?.downloadUrl,
                expectedSha256FromApi = Sha256Verifier.normalizeApiDigest(apkAsset.digest),
                releaseHtmlUrl = dto.htmlUrl,
                etag = etag,
            ),
        )
    }.getOrElse { err ->
        UpdateCheckResult.Failed(err.message ?: "Could not check for updates")
    }

    suspend fun downloadAndVerify(
        release: ReleaseInfo,
        updatesDir: File,
        onProgress: (Float) -> Unit,
    ): Result<Pair<File, String>> = runCatching {
        updatesDir.mkdirs()
        // Clean stale APKs before downloading
        updatesDir.listFiles()?.filter { it.extension == "apk" }?.forEach { it.delete() }

        val expectedSha = release.expectedSha256FromApi ?: run {
            val sumsUrl = release.checksumsUrl
                ?: error("Release ${release.versionTag} has no SHA256SUMS.txt or digest")
            val sumsText = client.get(sumsUrl).bodyAsText()
            val map = Sha256Verifier.parseSha256Sums(sumsText)
            map[release.apkAssetName]
                ?: error("Checksum for ${release.apkAssetName} missing in SHA256SUMS.txt")
        }

        val targetFile = File(updatesDir, release.apkAssetName)
        val response = client.get(release.apkDownloadUrl)
        val channel = response.bodyAsChannel()
        val total = release.apkSizeBytes.coerceAtLeast(1L)
        var downloaded = 0L
        val buffer = ByteArray(16 * 1024)

        targetFile.outputStream().use { out ->
            while (!channel.isClosedForRead) {
                val read = channel.readAvailable(buffer, 0, buffer.size)
                if (read < 0) break
                if (read > 0) {
                    out.write(buffer, 0, read)
                    downloaded += read
                    onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                }
            }
        }

        val actualSha = Sha256Verifier.sha256Hex(targetFile)
        if (!actualSha.equals(expectedSha, ignoreCase = true)) {
            targetFile.delete()
            error("SHA-256 verification failed. File was deleted for safety.")
        }

        targetFile to actualSha
    }

    fun close() {
        client.close()
    }

    companion object {
        const val DEFAULT_REPO_OWNER = "danielbolivar"
        const val DEFAULT_REPO_NAME = "hermes-android"

        internal fun selectApkAsset(assets: List<GitHubReleaseAssetDto>): GitHubReleaseAssetDto? {
            val apkAssets = assets.filter { it.name.endsWith(".apk", ignoreCase = true) }
            val signedApks = apkAssets.filterNot { it.name.contains("unsigned", ignoreCase = true) }
            val candidates = signedApks.ifEmpty { apkAssets }
            val isArm64: (String) -> Boolean = { name ->
                name.contains("arm64-v8a", ignoreCase = true) || name.contains("arm64", ignoreCase = true)
            }
            return candidates.firstOrNull { it.name.startsWith("doomie-", ignoreCase = true) && isArm64(it.name) }
                ?: candidates.firstOrNull { it.name.startsWith("hermes-android-", ignoreCase = true) && isArm64(it.name) }
                ?: candidates.firstOrNull { it.name.startsWith("doomie-", ignoreCase = true) && it.name.contains("release", ignoreCase = true) }
                ?: candidates.firstOrNull { it.name.startsWith("doomie-", ignoreCase = true) }
                ?: candidates.firstOrNull { it.name.startsWith("hermes-android-", ignoreCase = true) }
                ?: candidates.firstOrNull { isArm64(it.name) }
                ?: candidates.firstOrNull()
        }
    }
}
