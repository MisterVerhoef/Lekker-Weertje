package nl.misterverhoef.lekkerweertje.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient

@Serializable
data class RemoteAppVersionManifest(
    val appName: String = "Lekker Weertje?",
    val versionName: String,
    val versionCode: Int? = null,
    val buildNumber: Int? = null,
    val tag: String = "",
    val releaseDate: String = "",
    val apkFileName: String = "",
    val apkUrl: String = "",
    val releaseUrl: String = "",
    val pageUrl: String = "",
    val sha256: String = "",
    val apkSizeMb: String = "",
    val releaseNotes: String = ""
)

data class AppUpdateCheckResult(
    val isUpdateAvailable: Boolean,
    val currentVersionName: String,
    val currentVersionCode: Int,
    val remoteVersionName: String,
    val remoteVersionCode: Int?,
    val buildNumber: Int?,
    val releaseDate: String,
    val releaseNotes: String,
    val downloadPageUrl: String,
    val directApkUrl: String?,
    val sha256: String,
    val sourceLabel: String
)

sealed interface AppUpdateUiState {
    data object Idle : AppUpdateUiState
    data object Checking : AppUpdateUiState
    data class UpToDate(val result: AppUpdateCheckResult) : AppUpdateUiState
    data class UpdateAvailable(val result: AppUpdateCheckResult) : AppUpdateUiState
    data class Error(val message: String) : AppUpdateUiState
}

object AppVersionComparator {

    private val repoRegex = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")

    /**
     * Normalizes either "owner/repo" or "https://github.com/owner/repo" into Pair(owner, repo).
     */
    fun parseRepoSlug(raw: String): Pair<String, String>? {
        val cleaned = raw.trim()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removeSuffix("/")
            .removeSuffix(".git")
        if (!repoRegex.matches(cleaned)) return null
        val parts = cleaned.split("/")
        return parts[0] to parts[1]
    }

    fun isSafeHttpsUrl(url: String): Boolean {
        val trimmed = url.trim()
        return trimmed.startsWith("https://", ignoreCase = true) && trimmed.length > 10 && !trimmed.contains(" ")
    }

    /**
     * Compares remote version against installed version using versionCode when present,
     * falling back to semantic numeric comparison (e.g. "0.3.1" > "0.3.0").
     */
    fun isNewerVersion(
        remoteVersionName: String,
        remoteVersionCode: Int?,
        currentVersionName: String,
        currentVersionCode: Int
    ): Boolean {
        val semverCmp = compareSemanticVersions(remoteVersionName, currentVersionName)
        if (semverCmp != 0) return semverCmp > 0
        if (remoteVersionCode != null && remoteVersionCode > currentVersionCode) return true
        return false
    }

    internal fun compareSemanticVersions(remote: String, current: String): Int {
        val rParts = extractVersionParts(remote)
        val cParts = extractVersionParts(current)
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val rv = rParts.getOrElse(i) { 0 }
            val cv = cParts.getOrElse(i) { 0 }
            if (rv != cv) return rv.compareTo(cv)
        }
        return 0
    }

    private fun extractVersionParts(raw: String): List<Int> {
        val cleaned = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")
            .substringBefore("+")
        return cleaned.split(".")
            .mapNotNull { it.trim().toIntOrNull() }
            .ifEmpty { listOf(0) }
    }
}

/**
 * Play-policy compliant update checker: reads version metadata from GitHub Pages (version.json)
 * or GitHub Releases API, and returns verified https:// download links to open in the system browser.
 * Never downloads or executes APKs inside the app.
 */
class AppUpdateChecker(
    private val httpClient: OkHttpClient
) {
    private val json = NetworkConfig.json

    suspend fun checkForUpdate(
        repoInput: String,
        currentVersionName: String,
        currentVersionCode: Int
    ): Result<AppUpdateCheckResult> = runCatching {
        val (owner, repo) = AppVersionComparator.parseRepoSlug(repoInput)
            ?: throw IllegalArgumentException("Ongeldige GitHub repository. Gebruik het formaat eigenaar/repository.")

        val pagesBaseUrl = "https://$owner.github.io/$repo"
        val pagesManifestUrl = "$pagesBaseUrl/version.json"

        // 1. Prefer fast version.json published on GitHub Pages
        val pagesResult = runCatching {
            val body = httpClient.getBodyString(pagesManifestUrl)
            val manifest = json.decodeFromString<RemoteAppVersionManifest>(body)
            val safePage = manifest.pageUrl.takeIf { AppVersionComparator.isSafeHttpsUrl(it) } ?: "$pagesBaseUrl/"
            val safeApk = manifest.apkUrl.takeIf { AppVersionComparator.isSafeHttpsUrl(it) }
            val safeRelease = manifest.releaseUrl.takeIf { AppVersionComparator.isSafeHttpsUrl(it) }
                ?: "https://github.com/$owner/$repo/releases"

            val isNewer = AppVersionComparator.isNewerVersion(
                remoteVersionName = manifest.versionName,
                remoteVersionCode = manifest.versionCode,
                currentVersionName = currentVersionName,
                currentVersionCode = currentVersionCode
            )
            AppUpdateCheckResult(
                isUpdateAvailable = isNewer,
                currentVersionName = currentVersionName,
                currentVersionCode = currentVersionCode,
                remoteVersionName = manifest.versionName,
                remoteVersionCode = manifest.versionCode,
                buildNumber = manifest.buildNumber,
                releaseDate = manifest.releaseDate,
                releaseNotes = manifest.releaseNotes,
                downloadPageUrl = safePage,
                directApkUrl = safeApk ?: safeRelease,
                sha256 = manifest.sha256,
                sourceLabel = "GitHub Pages ($owner/$repo)"
            )
        }
        if (pagesResult.isSuccess) {
            return@runCatching pagesResult.getOrThrow()
        }

        // 2. Fallback to GitHub Releases API when Pages is not yet enabled
        val releaseApiUrl = "https://api.github.com/repos/$owner/$repo/releases/latest"
        val releaseBody = httpClient.getBodyString(
            url = releaseApiUrl,
            headers = mapOf("Accept" to "application/vnd.github+json")
        )
        val dto = json.decodeFromString<GitHubLatestReleaseDto>(releaseBody)
        val normalizedVersion = dto.tagName.removePrefix("v").removePrefix("V").substringBefore("-b")
        val apkAssetUrl = dto.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
            ?.browserDownloadUrl
            ?.takeIf { AppVersionComparator.isSafeHttpsUrl(it) }
        val htmlUrl = dto.htmlUrl.takeIf { AppVersionComparator.isSafeHttpsUrl(it) }
            ?: "https://github.com/$owner/$repo/releases"

        val isNewer = AppVersionComparator.isNewerVersion(
            remoteVersionName = normalizedVersion,
            remoteVersionCode = null,
            currentVersionName = currentVersionName,
            currentVersionCode = currentVersionCode
        )

        AppUpdateCheckResult(
            isUpdateAvailable = isNewer,
            currentVersionName = currentVersionName,
            currentVersionCode = currentVersionCode,
            remoteVersionName = normalizedVersion.ifBlank { dto.tagName },
            remoteVersionCode = null,
            buildNumber = null,
            releaseDate = dto.publishedAt.take(10),
            releaseNotes = dto.body.orEmpty().take(240),
            downloadPageUrl = htmlUrl,
            directApkUrl = apkAssetUrl,
            sha256 = "",
            sourceLabel = "GitHub Releases ($owner/$repo)"
        )
    }
}

@Serializable
private data class GitHubLatestReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("published_at") val publishedAt: String = "",
    val body: String? = null,
    val assets: List<GitHubReleaseAssetDto> = emptyList()
)

@Serializable
private data class GitHubReleaseAssetDto(
    val name: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = ""
)
