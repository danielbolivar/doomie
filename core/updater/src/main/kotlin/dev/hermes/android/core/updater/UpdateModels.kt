package dev.hermes.android.core.updater

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

data class SemVer(
    val major: Int,
    val minor: Int,
    val patch: Int,
) : Comparable<SemVer> {
    override fun compareTo(other: SemVer): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        return patch.compareTo(other.patch)
    }

    override fun toString(): String = "$major.$minor.$patch"

    companion object {
        fun parse(raw: String): SemVer? {
            val cleaned = raw.trim().removePrefix("v").removePrefix("V")
                .substringBefore("-")
                .substringBefore("+")
            val parts = cleaned.split(".")
            if (parts.size < 2) return null
            val major = parts.getOrNull(0)?.toIntOrNull() ?: return null
            val minor = parts.getOrNull(1)?.toIntOrNull() ?: return null
            val patch = parts.getOrNull(2)?.toIntOrNull() ?: 0
            return SemVer(major, minor, patch)
        }
    }
}

@Serializable
data class GitHubReleaseAssetDto(
    val name: String,
    @SerialName("browser_download_url")
    val downloadUrl: String,
    val size: Long = 0L,
    val digest: String? = null,
)

@Serializable
data class GitHubReleaseDto(
    @SerialName("tag_name")
    val tagName: String,
    val name: String = "",
    val body: String = "",
    @SerialName("html_url")
    val htmlUrl: String = "",
    @SerialName("published_at")
    val publishedAt: String = "",
    val draft: Boolean = false,
    val assets: List<GitHubReleaseAssetDto> = emptyList(),
)

data class ReleaseChangelogEntry(
    val tagName: String,
    val title: String,
    val publishedAtIso: String,
    val bodyMarkdown: String,
    val htmlUrl: String,
)

data class ReleaseInfo(
    val versionTag: String,
    val title: String,
    val changelogNotes: List<String>,
    val apkAssetName: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val checksumsUrl: String?,
    val expectedSha256FromApi: String?,
    val releaseHtmlUrl: String,
    val etag: String?,
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val release: ReleaseInfo) : UpdateCheckResult
    data class UpToDate(val etag: String?) : UpdateCheckResult
    data class NotModified(val etag: String?) : UpdateCheckResult
    data class Failed(val message: String) : UpdateCheckResult
}

sealed interface UpdateDownloadState {
    data object Idle : UpdateDownloadState
    data class Downloading(val progress: Float) : UpdateDownloadState
    data object VerifyingChecksum : UpdateDownloadState
    data class ReadyToInstall(val apkPath: String, val verifiedSha256: String) : UpdateDownloadState
    data class Failed(val reason: String) : UpdateDownloadState
}
