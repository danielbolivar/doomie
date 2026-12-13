package dev.hermes.android.core.updater

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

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
    ): UpdateCheckResult {
        return try {
            val apiResponse: HttpResponse = try {
                client.get("https://api.github.com/repos/$owner/$repo/releases/latest") {
                    header(HttpHeaders.Accept, "application/vnd.github+json")
                    header(HttpHeaders.UserAgent, "doomie-android/$currentVersionName")
                    if (!previousEtag.isNullOrBlank()) {
                        header(HttpHeaders.IfNoneMatch, previousEtag)
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (io: IOException) {
                val fallback = checkLatestReleaseViaWebFallback(currentVersionName)
                if (fallback != null) return fallback
                return UpdateCheckResult.Failed(io.message ?: "Could not check for updates")
            } catch (t: Throwable) {
                val fallback = checkLatestReleaseViaWebFallback(currentVersionName)
                if (fallback != null) return fallback
                return UpdateCheckResult.Failed(t.message ?: "Could not check for updates")
            }

            val etag = apiResponse.headers[HttpHeaders.ETag]
            if (apiResponse.status == HttpStatusCode.NotModified) {
                return UpdateCheckResult.NotModified(etag ?: previousEtag)
            }
            if (apiResponse.status != HttpStatusCode.OK) {
                // Fall back to rate-limit-free GitHub Releases web endpoints (handles 403/429 on shared mobile/VPN IPs)
                val fallback = checkLatestReleaseViaWebFallback(currentVersionName)
                if (fallback != null) return fallback
                return UpdateCheckResult.Failed("GitHub API returned ${apiResponse.status.value}")
            }

            val dto: GitHubReleaseDto = apiResponse.body()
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

            val notes = parseChangelogNotes(dto.body)
                .ifEmpty { listOf("Stability improvements and bug fixes.") }

            val releaseHtmlUrl = dto.htmlUrl.ifBlank {
                "https://github.com/$owner/$repo/releases/tag/${dto.tagName}"
            }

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
                    releaseHtmlUrl = releaseHtmlUrl,
                    etag = etag,
                ),
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (err: Throwable) {
            UpdateCheckResult.Failed(err.message ?: "Could not check for updates")
        }
    }

    suspend fun downloadAndVerify(
        release: ReleaseInfo,
        updatesDir: File,
        onProgress: (Float) -> Unit,
    ): Result<Pair<File, String>> = downloadAndVerify(
        release = release,
        updatesDir = updatesDir,
        onProgress = onProgress,
        onVerifying = {},
    )

    suspend fun downloadAndVerify(
        release: ReleaseInfo,
        updatesDir: File,
        onProgress: (Float) -> Unit,
        onVerifying: () -> Unit,
    ): Result<Pair<File, String>> {
        updatesDir.mkdirs()
        // Clean stale APKs and partial .tmp files before downloading
        updatesDir.listFiles()
            ?.filter { it.extension == "apk" || it.extension == "tmp" }
            ?.forEach { it.delete() }

        val safeFileName = File(release.apkAssetName).name
        val targetFile = File(updatesDir, safeFileName)
        val tempFile = File(updatesDir, "$safeFileName.tmp")
        var verifiedSuccess = false

        return try {
            val expectedSha = release.expectedSha256FromApi ?: run {
                val sumsUrl = release.checksumsUrl
                    ?: error("Release ${release.versionTag} has no SHA256SUMS.txt or digest")
                val sumsResp = client.get(sumsUrl)
                if (!sumsResp.status.isSuccess()) {
                    error("Failed to fetch checksums (HTTP ${sumsResp.status.value})")
                }
                val sumsText = sumsResp.bodyAsText()
                val map = Sha256Verifier.parseSha256Sums(sumsText)
                map[release.apkAssetName]
                    ?: error("Checksum for ${release.apkAssetName} missing in SHA256SUMS.txt")
            }

            val response = client.get(release.apkDownloadUrl)
            if (!response.status.isSuccess()) {
                error("APK download failed (HTTP ${response.status.value})")
            }
            val channel = response.bodyAsChannel()
            val total = release.apkSizeBytes.coerceAtLeast(1L)
            var downloaded = 0L
            val buffer = ByteArray(16 * 1024)

            tempFile.outputStream().use { out ->
                while (!channel.isClosedForRead) {
                    currentCoroutineContext().ensureActive()
                    val read = channel.readAvailable(buffer, 0, buffer.size)
                    if (read < 0) break
                    if (read > 0) {
                        out.write(buffer, 0, read)
                        downloaded += read
                        onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }

            currentCoroutineContext().ensureActive()
            onVerifying()

            val actualSha = Sha256Verifier.sha256Hex(tempFile)
            currentCoroutineContext().ensureActive()

            if (!actualSha.equals(expectedSha, ignoreCase = true)) {
                error("SHA-256 verification failed. File was deleted for safety.")
            }

            if (targetFile.exists()) {
                targetFile.delete()
            }
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }

            verifiedSuccess = true
            Result.success(targetFile to actualSha)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            if (!verifiedSuccess) {
                tempFile.delete()
            }
        }
    }

    /**
     * Fallback update check using GitHub's public web redirect & SHA256SUMS.txt
     * (avoids unauthenticated api.github.com 60 req/hr rate limits on shared VPN/mobile IPs).
     */
    private suspend fun checkLatestReleaseViaWebFallback(
        currentVersionName: String,
    ): UpdateCheckResult? {
        return try {
            val latestUrl = "https://github.com/$owner/$repo/releases/latest"
            val initialResp = client.get(latestUrl) {
                header(HttpHeaders.UserAgent, "doomie-android/$currentVersionName")
            }

            var latestResp = initialResp
            var tag = extractTagFromUrl(latestResp.call.request.url.toString())

            if (tag.isBlank() && latestResp.status.value in 300..399) {
                val location = latestResp.headers[HttpHeaders.Location].orEmpty()
                tag = extractTagFromUrl(location)
                if (tag.isNotBlank()) {
                    val tagUrl = if (location.startsWith("http", ignoreCase = true)) {
                        location
                    } else {
                        "https://github.com/$owner/$repo/releases/tag/$tag"
                    }
                    latestResp = client.get(tagUrl) {
                        header(HttpHeaders.UserAgent, "doomie-android/$currentVersionName")
                    }
                }
            }

            if (latestResp.status != HttpStatusCode.OK) return null

            val latestHtml = try {
                latestResp.bodyAsText()
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                ""
            }
            if (tag.isBlank()) {
                tag = extractTagFromHtml(latestHtml)
            }
            if (tag.isBlank()) return null

            val remoteVer = SemVer.parse(tag) ?: return null
            val localVer = SemVer.parse(currentVersionName) ?: return null
            if (remoteVer <= localVer) {
                return UpdateCheckResult.UpToDate(etag = null)
            }

            val parsedHtmlNotes = parseHtmlReleaseNotes(latestHtml)

            val sumsUrl = "https://github.com/$owner/$repo/releases/download/$tag/SHA256SUMS.txt"
            val sumsResp = client.get(sumsUrl) {
                header(HttpHeaders.UserAgent, "doomie-android/$currentVersionName")
            }
            if (sumsResp.status != HttpStatusCode.OK) return null
            val sumsMap = Sha256Verifier.parseSha256Sums(sumsResp.bodyAsText())
            val apkEntry = sumsMap.entries.firstOrNull { (name, _) ->
                name.endsWith(".apk", ignoreCase = true) && !name.contains("unsigned", ignoreCase = true)
            } ?: sumsMap.entries.firstOrNull { (name, _) ->
                name.endsWith(".apk", ignoreCase = true)
            } ?: return null

            val apkName = apkEntry.key
            val expectedSha = apkEntry.value
            val apkDownloadUrl = "https://github.com/$owner/$repo/releases/download/$tag/$apkName"

            UpdateCheckResult.UpdateAvailable(
                ReleaseInfo(
                    versionTag = tag,
                    title = tag,
                    changelogNotes = parsedHtmlNotes.ifEmpty { listOf("Stability improvements and bug fixes.") },
                    apkAssetName = apkName,
                    apkDownloadUrl = apkDownloadUrl,
                    apkSizeBytes = 0L,
                    checksumsUrl = sumsUrl,
                    expectedSha256FromApi = expectedSha,
                    releaseHtmlUrl = "https://github.com/$owner/$repo/releases/tag/$tag",
                    etag = null,
                ),
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        }
    }

    fun close() {
        client.close()
    }

    companion object {
        const val DEFAULT_REPO_OWNER = "danielbolivar"
        const val DEFAULT_REPO_NAME = "doomie"

        private val CONVENTIONAL_PREFIX_RE = Regex(
            "^(?:feat|fix|perf|refactor|chore|docs|style|test|build|ci)(?:\\([^)]+\\))?!?:\\s*",
            RegexOption.IGNORE_CASE,
        )
        private val MARKDOWN_LINK_RE = Regex("\\[([^\\]]+)]\\([^)]+\\)")
        private val HTML_TAG_RE = Regex("<[^>]+>")
        private val HTML_LI_RE = Regex("<li[^>]*>(.*?)</li>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        private val HTML_RELEASE_TAG_RE = Regex("/releases/tag/([^\"'\\s?#<>]+)")

        internal fun extractTagFromUrl(url: String): String {
            if (!url.contains("/releases/tag/")) return ""
            return url.substringAfter("/releases/tag/", "")
                .substringBefore("?")
                .substringBefore("#")
                .trim()
        }

        internal fun extractTagFromHtml(html: String): String {
            if (html.isBlank()) return ""
            return HTML_RELEASE_TAG_RE.findAll(html)
                .map { it.groupValues[1].trim() }
                .firstOrNull { candidate ->
                    candidate.isNotBlank() && SemVer.parse(candidate) != null
                }
                .orEmpty()
        }

        internal fun parseChangelogNotes(rawBody: String, maxItems: Int = 6): List<String> {
            return rawBody
                .lineSequence()
                .map { raw ->
                    raw.trim()
                        .removePrefix("- ")
                        .removePrefix("* ")
                        .removePrefix("• ")
                        .replace(MARKDOWN_LINK_RE, "$1")
                        .replace("**", "")
                        .replace("__", "")
                        .replace("`", "")
                        .replace(CONVENTIONAL_PREFIX_RE, "")
                        .trim()
                        .replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase() else ch.toString() }
                }
                .filter { line ->
                    line.isNotEmpty() &&
                        !line.startsWith("#") &&
                        !line.startsWith("---") &&
                        !line.startsWith("Full Changelog:", ignoreCase = true) &&
                        !line.startsWith("http://", ignoreCase = true) &&
                        !line.startsWith("https://", ignoreCase = true)
                }
                .distinct()
                .take(maxItems)
                .toList()
        }

        internal fun parseHtmlReleaseNotes(html: String, maxItems: Int = 6): List<String> {
            if (html.isBlank()) return emptyList()
            val bodyIdx = html.indexOf("markdown-body")
            val slice = if (bodyIdx >= 0) html.substring(bodyIdx, (bodyIdx + 12_000).coerceAtMost(html.length)) else html
            val bullets = HTML_LI_RE.findAll(slice)
                .map { match ->
                    match.groupValues[1]
                        .replace(HTML_TAG_RE, " ")
                        .replace("&amp;", "&")
                        .replace("&lt;", "<")
                        .replace("&gt;", ">")
                        .replace("&quot;", "\"")
                        .replace("&#39;", "'")
                        .replace(Regex("\\s+"), " ")
                        .trim()
                }
                .filter { it.isNotEmpty() }
                .joinToString("\n")
            return parseChangelogNotes(bullets, maxItems = maxItems)
        }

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
