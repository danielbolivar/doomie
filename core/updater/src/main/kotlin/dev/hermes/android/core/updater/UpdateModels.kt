package dev.hermes.android.core.updater

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

data class SemVer(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val previewNumber: Int? = null,
) : Comparable<SemVer> {
    val isPreview: Boolean get() = previewNumber != null

    override fun compareTo(other: SemVer): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        if (patch != other.patch) return patch.compareTo(other.patch)
        return when {
            previewNumber == null && other.previewNumber == null -> 0
            previewNumber == null -> 1 // Stable 1.0.0 > 1.0.0-preview.N
            other.previewNumber == null -> -1 // 1.0.0-preview.N < Stable 1.0.0
            else -> previewNumber.compareTo(other.previewNumber)
        }
    }

    override fun toString(): String = if (previewNumber != null) {
        "$major.$minor.$patch-preview.$previewNumber"
    } else {
        "$major.$minor.$patch"
    }

    companion object {
        private val PREVIEW_SUFFIX_RE = Regex("""(?i)(?:^|[-.])preview\.?(\d+)?""")

        fun parse(raw: String): SemVer? {
            val trimmed = raw.trim().removePrefix("v").removePrefix("V")
                .substringBefore("+")
            if (trimmed.isEmpty()) return null
            val corePart = trimmed.substringBefore("-")
            val suffixPart = trimmed.substringAfter("-", "")
                .replace(Regex("""(?i)-?debug$"""), "")
            val parts = corePart.split(".")
            if (parts.size < 2) return null
            val major = parts.getOrNull(0)?.toIntOrNull() ?: return null
            val minor = parts.getOrNull(1)?.toIntOrNull() ?: return null
            val patch = parts.getOrNull(2)?.toIntOrNull() ?: 0
            val previewMatch = if (suffixPart.isNotBlank()) PREVIEW_SUFFIX_RE.find(suffixPart) else null
            val previewNum = previewMatch?.let { m -> m.groupValues.getOrNull(1)?.toIntOrNull() ?: 0 }
            return SemVer(major, minor, patch, previewNumber = previewNum)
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
    val prerelease: Boolean = false,
    val assets: List<GitHubReleaseAssetDto> = emptyList(),
)

data class ReleaseChangelogEntry(
    val tagName: String,
    val title: String,
    val publishedAtIso: String,
    val bodyMarkdown: String,
    val htmlUrl: String,
    val isPreview: Boolean = false,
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
    val isPreview: Boolean = false,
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
