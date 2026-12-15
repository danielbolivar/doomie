package dev.hermes.android.core.updater

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.net.ConnectException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

class GitHubReleaseUpdater(
    private val owner: String = DEFAULT_REPO_OWNER,
    private val repo: String = DEFAULT_REPO_NAME,
    engine: HttpClientEngine = defaultOkHttpEngine(),
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val client = HttpClient(engine) {
        install(ContentNegotiation) {
            json(json)
        }
        install(HttpTimeout) {
            connectTimeoutMillis = 25_000L
            socketTimeoutMillis = 60_000L
            requestTimeoutMillis = 60_000L
        }
    }

    suspend fun checkLatestRelease(
        currentVersionName: String,
        previousEtag: String? = null,
        previewChannel: Boolean = false,
    ): UpdateCheckResult {
        if (previewChannel) {
            return checkLatestPreviewRelease(
                currentVersionName = currentVersionName,
                previousEtag = previousEtag,
                requireNewerThanCurrent = true,
            )
        }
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
                return UpdateCheckResult.Failed(formatUserFacingError(io, fallback = "Could not check for updates"))
            } catch (t: Throwable) {
                val fallback = checkLatestReleaseViaWebFallback(currentVersionName)
                if (fallback != null) return fallback
                return UpdateCheckResult.Failed(formatUserFacingError(t, fallback = "Could not check for updates"))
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

            val releaseInfo = buildReleaseInfo(dto = dto, etag = etag, previewChannel = false)
                ?: return UpdateCheckResult.Failed("No APK asset found in ${dto.tagName}")

            UpdateCheckResult.UpdateAvailable(releaseInfo)
        } catch (ce: CancellationException) {
            throw ce
        } catch (err: Throwable) {
            UpdateCheckResult.Failed(formatUserFacingError(err, fallback = "Could not check for updates"))
        }
    }

    /**
     * Fetches the newest published `v*-preview.*` pre-release APK so Stable Doomie can install
     * Doomie Preview side-by-side (`dev.doomie.app.preview`) with SHA-256 verification.
     */
    suspend fun fetchLatestPreviewRelease(
        currentVersionName: String,
    ): UpdateCheckResult = checkLatestPreviewRelease(
        currentVersionName = currentVersionName,
        previousEtag = null,
        requireNewerThanCurrent = false,
    )

    private suspend fun checkLatestPreviewRelease(
        currentVersionName: String,
        previousEtag: String?,
        requireNewerThanCurrent: Boolean,
    ): UpdateCheckResult {
        return try {
            val response: HttpResponse = client.get(
                "https://api.github.com/repos/$owner/$repo/releases?per_page=20",
            ) {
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
            if (!response.status.isSuccess()) {
                return UpdateCheckResult.Failed("GitHub API returned ${response.status.value}")
            }

            val dtos: List<GitHubReleaseDto> = response.body()
            val candidates = dtos
                .filterNot { it.draft }
                .filter { it.prerelease || isPreviewTag(it.tagName) }
                .mapNotNull { dto ->
                    val ver = SemVer.parse(dto.tagName) ?: return@mapNotNull null
                    val info = buildReleaseInfo(dto = dto, etag = etag, previewChannel = true) ?: return@mapNotNull null
                    ver to info
                }
                .sortedByDescending { it.first }

            val newest = candidates.firstOrNull()
                ?: return if (requireNewerThanCurrent) {
                    UpdateCheckResult.UpToDate(etag)
                } else {
                    UpdateCheckResult.Failed("No Doomie Preview release is published yet.")
                }

            if (requireNewerThanCurrent) {
                val localVer = SemVer.parse(currentVersionName)
                if (localVer == null || newest.first <= localVer) {
                    return UpdateCheckResult.UpToDate(etag)
                }
            }
            UpdateCheckResult.UpdateAvailable(newest.second)
        } catch (ce: CancellationException) {
            throw ce
        } catch (err: Throwable) {
            UpdateCheckResult.Failed(formatUserFacingError(err, fallback = "Could not check for preview updates"))
        }
    }

    private fun buildReleaseInfo(
        dto: GitHubReleaseDto,
        etag: String?,
        previewChannel: Boolean,
    ): ReleaseInfo? {
        val apkAsset = selectApkAsset(dto.assets, previewChannel = previewChannel) ?: return null
        val sumsAsset = dto.assets.firstOrNull {
            it.name.equals("SHA256SUMS.txt", ignoreCase = true) ||
                it.name.endsWith(".sha256", ignoreCase = true)
        }
        val notes = parseChangelogNotes(dto.body)
            .ifEmpty { listOf("Stability improvements and bug fixes.") }
        val releaseHtmlUrl = dto.htmlUrl.ifBlank {
            "https://github.com/$owner/$repo/releases/tag/${dto.tagName}"
        }
        return ReleaseInfo(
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
            isPreview = previewChannel || dto.prerelease || isPreviewTag(dto.tagName),
        )
    }

    suspend fun fetchReleaseHistory(
        currentVersionName: String,
        limit: Int = 20,
        includePrereleases: Boolean = false,
    ): Result<List<ReleaseChangelogEntry>> {
        return try {
            val response: HttpResponse = client.get(
                "https://api.github.com/repos/$owner/$repo/releases?per_page=${limit.coerceIn(1, 50)}",
            ) {
                header(HttpHeaders.Accept, "application/vnd.github+json")
                header(HttpHeaders.UserAgent, "doomie-android/$currentVersionName")
            }
            if (!response.status.isSuccess()) {
                return Result.failure(IllegalStateException("GitHub returned ${response.status.value}"))
            }
            val dtos: List<GitHubReleaseDto> = response.body()
            val entries = dtos
                .filterNot { it.draft }
                .filter { dto ->
                    val isPre = dto.prerelease || isPreviewTag(dto.tagName)
                    includePrereleases || !isPre
                }
                .map { dto ->
                    val cleanedBody = sanitizeReleaseBodyForChangelog(dto.body, dto.tagName)
                    ReleaseChangelogEntry(
                        tagName = dto.tagName,
                        title = dto.name.ifBlank { dto.tagName },
                        publishedAtIso = dto.publishedAt,
                        bodyMarkdown = cleanedBody.ifBlank { "Stability improvements and bug fixes." },
                        htmlUrl = dto.htmlUrl.ifBlank {
                            "https://github.com/$owner/$repo/releases/tag/${dto.tagName}"
                        },
                        isPreview = dto.prerelease || isPreviewTag(dto.tagName),
                    )
                }
            Result.success(entries)
        } catch (ce: CancellationException) {
            throw ce
        } catch (err: Throwable) {
            Result.failure(IllegalStateException(formatUserFacingError(err, fallback = "Could not load changelog"), err))
        }
    }

    private fun sanitizeReleaseBodyForChangelog(rawBody: String, tagName: String): String {
        val normalizedTag = tagName.trim().removePrefix("v")
        val versionCodePattern = Regex("""(?i)\s*\((?:version\s*code|code\s*version)\s*\d+\)""")
        val fullChangelogLine = Regex("""(?i)^\s*\*\*Full Changelog\*\*:.*$""")
        val headingPattern = Regex("""(?i)^#{1,3}\s*What'?s new in\s+v?${Regex.escape(normalizedTag)}\s*$""")
        val duplicateTitleLine = Regex("""(?i)^(?:Doomie(?:\s+Preview)?\s+)?v?${Regex.escape(normalizedTag)}\s*$""")
        return rawBody
            .replace("\r\n", "\n")
            .lines()
            .map { line -> versionCodePattern.replace(line, "").trimEnd() }
            .filterNot { line ->
                val t = line.trim()
                headingPattern.matches(t) || duplicateTitleLine.matches(t) || fullChangelogLine.matches(t)
            }
            .joinToString("\n")
            .replace(Regex("""\n{3,}"""), "\n\n")
            .trim()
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

            var lastDownloadError: Throwable? = null
            for (attempt in 0..1) {
                try {
                    if (attempt > 0) {
                        tempFile.delete()
                        onProgress(0f)
                        delay(1_500L)
                    }
                    client.prepareGet(release.apkDownloadUrl) {
                        timeout {
                            connectTimeoutMillis = 30_000L
                            socketTimeoutMillis = 90_000L
                            requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
                        }
                    }.execute { response ->
                        if (!response.status.isSuccess()) {
                            error("APK download failed (HTTP ${response.status.value})")
                        }
                        val channel = response.bodyAsChannel()
                        val contentLength = response.headers[HttpHeaders.ContentLength]?.toLongOrNull() ?: 0L
                        val total = (if (contentLength > 0L) contentLength else release.apkSizeBytes).coerceAtLeast(1L)
                        var downloaded = 0L
                        val buffer = ByteArray(64 * 1024)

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
                    }
                    lastDownloadError = null
                    break
                } catch (ce: CancellationException) {
                    throw ce
                } catch (err: Throwable) {
                    lastDownloadError = err
                    if (attempt == 0 && isRetryableDownloadError(err)) {
                        continue
                    }
                    throw err
                }
            }
            if (lastDownloadError != null) throw lastDownloadError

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
            Result.failure(IOException(formatUserFacingError(t), t))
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

        private val KTOR_URL_BRACKET_RE = Regex("\\s*\\[url=[^]]*](?:\\s*ms)?", RegexOption.IGNORE_CASE)
        private val RAW_URL_RE = Regex("https?://\\S+", RegexOption.IGNORE_CASE)

        internal fun defaultOkHttpEngine(): HttpClientEngine = OkHttp.create {
            config {
                connectTimeout(30, TimeUnit.SECONDS)
                readTimeout(90, TimeUnit.SECONDS)
                writeTimeout(30, TimeUnit.SECONDS)
                callTimeout(0, TimeUnit.MILLISECONDS)
                retryOnConnectionFailure(true)
            }
        }

        internal fun isRetryableDownloadError(t: Throwable): Boolean {
            if (t is SocketTimeoutException ||
                t is java.net.SocketTimeoutException ||
                t is ConnectTimeoutException ||
                t is HttpRequestTimeoutException ||
                t is IOException
            ) {
                val msg = t.message.orEmpty()
                if (msg.contains("SHA-256", ignoreCase = true) || msg.contains("HTTP 4", ignoreCase = true)) {
                    return false
                }
                return true
            }
            val msg = t.message.orEmpty()
            return msg.contains("timeout", ignoreCase = true) ||
                msg.contains("reset by peer", ignoreCase = true) ||
                msg.contains("unexpected end of stream", ignoreCase = true)
        }

        fun formatUserFacingError(
            t: Throwable,
            fallback: String = "Download failed. Check your connection and try again.",
        ): String {
            val raw = t.message.orEmpty()
            return when {
                t is SocketTimeoutException ||
                    t is java.net.SocketTimeoutException ||
                    t is ConnectTimeoutException ||
                    t is HttpRequestTimeoutException ||
                    raw.contains("timeout", ignoreCase = true) ->
                    "Download timed out. Check your connection and try again."

                t is UnknownHostException ||
                    t is ConnectException ||
                    raw.contains("Unable to resolve host", ignoreCase = true) ||
                    raw.contains("Failed to connect", ignoreCase = true) ->
                    "Could not reach GitHub. Check your internet connection and try again."

                t is SSLException ->
                    "Secure connection to GitHub failed. Check your network and try again."

                else -> sanitizeErrorText(raw, fallback)
            }
        }

        fun sanitizeErrorText(
            raw: String,
            fallback: String = "Download failed. Check your connection and try again.",
        ): String {
            val cleaned = raw
                .replace(KTOR_URL_BRACKET_RE, "")
                .replace(RAW_URL_RE, "")
                .replace(Regex("\\s+"), " ")
                .trim()
                .trimEnd('.', ':', ',', ';')
            if (cleaned.isBlank()) return fallback
            return if (cleaned.length > 160) {
                cleaned.take(157).trimEnd() + "…"
            } else {
                cleaned
            }
        }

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

        internal fun isPreviewTag(tagName: String): Boolean =
            tagName.contains("-preview", ignoreCase = true)

        internal fun selectApkAsset(
            assets: List<GitHubReleaseAssetDto>,
            previewChannel: Boolean = false,
        ): GitHubReleaseAssetDto? {
            val apkAssets = assets.filter { it.name.endsWith(".apk", ignoreCase = true) }
            val signedApks = apkAssets.filterNot { it.name.contains("unsigned", ignoreCase = true) }
            val allCandidates = signedApks.ifEmpty { apkAssets }
            val isPreviewAsset: (String) -> Boolean = { name ->
                name.startsWith("doomie-preview-", ignoreCase = true) ||
                    name.contains("-preview", ignoreCase = true)
            }
            val isArm64: (String) -> Boolean = { name ->
                name.contains("arm64-v8a", ignoreCase = true) || name.contains("arm64", ignoreCase = true)
            }

            if (previewChannel) {
                val previewCandidates = allCandidates.filter { isPreviewAsset(it.name) }
                if (previewCandidates.isEmpty()) return null
                return previewCandidates.firstOrNull { it.name.startsWith("doomie-preview-", ignoreCase = true) && isArm64(it.name) }
                    ?: previewCandidates.firstOrNull { it.name.startsWith("doomie-preview-", ignoreCase = true) && it.name.contains("release", ignoreCase = true) }
                    ?: previewCandidates.firstOrNull { it.name.startsWith("doomie-preview-", ignoreCase = true) }
                    ?: previewCandidates.firstOrNull()
            }

            val stableCandidates = allCandidates.filterNot { isPreviewAsset(it.name) }.ifEmpty { allCandidates }
            return stableCandidates.firstOrNull { it.name.startsWith("doomie-", ignoreCase = true) && isArm64(it.name) }
                ?: stableCandidates.firstOrNull { it.name.startsWith("hermes-android-", ignoreCase = true) && isArm64(it.name) }
                ?: stableCandidates.firstOrNull { it.name.startsWith("doomie-", ignoreCase = true) && it.name.contains("release", ignoreCase = true) }
                ?: stableCandidates.firstOrNull { it.name.startsWith("doomie-", ignoreCase = true) }
                ?: stableCandidates.firstOrNull { it.name.startsWith("hermes-android-", ignoreCase = true) }
                ?: stableCandidates.firstOrNull { isArm64(it.name) }
                ?: stableCandidates.firstOrNull()
        }
    }
}
