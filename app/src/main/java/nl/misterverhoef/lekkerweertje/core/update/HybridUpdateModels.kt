package nl.misterverhoef.lekkerweertje.core.update

import nl.misterverhoef.lekkerweertje.core.network.AppUpdateCheckResult
import nl.misterverhoef.lekkerweertje.core.network.AppUpdateUiState

enum class HybridUpdateChannel {
    PLAY_STORE,
    GITHUB
}

sealed interface PlayUpdateState {
    data object Idle : PlayUpdateState
    data object Checking : PlayUpdateState
    data object Unavailable : PlayUpdateState
    data class Available(
        val availableVersionCode: Int,
        val stalenessDays: Int? = null
    ) : PlayUpdateState
    data class Downloading(
        val bytesDownloaded: Long,
        val totalBytesToDownload: Long
    ) : PlayUpdateState {
        val progressFraction: Float?
            get() = if (totalBytesToDownload > 0L) {
                (bytesDownloaded.toFloat() / totalBytesToDownload.toFloat()).coerceIn(0f, 1f)
            } else {
                null
            }
    }
    data object Downloaded : PlayUpdateState
    data object Installing : PlayUpdateState
    data class Failed(val message: String) : PlayUpdateState
}

/**
 * Unified UI summary for hybrid updates consumed by the Home screen banner,
 * the 'Meer' navigation badge, and the 'Over, Updates & Cache' screen.
 */
data class HybridUpdateSummary(
    val activeChannel: HybridUpdateChannel? = null,
    val updateKey: String? = null,
    val title: String = "",
    val subtitle: String = "",
    val primaryActionLabel: String = "",
    val hasUpdateBadge: Boolean = false,
    val showHomeBanner: Boolean = false,
    val canDismissBanner: Boolean = true,
    val isDownloading: Boolean = false,
    val downloadProgress: Float? = null,
    val isReadyToRestart: Boolean = false,
    val githubResult: AppUpdateCheckResult? = null,
    val playState: PlayUpdateState = PlayUpdateState.Idle
)

object HybridUpdatePolicy {
    const val AUTO_CHECK_INTERVAL_MS: Long = 6L * 60L * 60L * 1000L

    fun shouldRunAutoCheck(
        lastCheckEpochMs: Long,
        nowEpochMs: Long,
        intervalMs: Long = AUTO_CHECK_INTERVAL_MS
    ): Boolean {
        if (lastCheckEpochMs <= 0L) return true
        if (nowEpochMs < lastCheckEpochMs) return true
        return (nowEpochMs - lastCheckEpochMs) >= intervalMs
    }

    fun playUpdateKey(availableVersionCode: Int): String = "play:$availableVersionCode"

    fun githubUpdateKey(result: AppUpdateCheckResult): String {
        val buildPart = result.buildNumber ?: result.remoteVersionCode ?: 0
        return "github:${result.remoteVersionName}#$buildPart"
    }

    fun resolveSummary(
        playState: PlayUpdateState,
        githubState: AppUpdateUiState,
        dismissedUpdateKey: String
    ): HybridUpdateSummary {
        // 1. Active Play Flexible update states always take top priority and cannot be dismissed.
        when (playState) {
            is PlayUpdateState.Downloaded -> {
                return HybridUpdateSummary(
                    activeChannel = HybridUpdateChannel.PLAY_STORE,
                    updateKey = "play:downloaded",
                    title = "Update klaar om te installeren",
                    subtitle = "Herstart Lekker Weertje? om de nieuwe versie te voltooien.",
                    primaryActionLabel = "Herstart nu",
                    hasUpdateBadge = true,
                    showHomeBanner = true,
                    canDismissBanner = false,
                    isDownloading = false,
                    downloadProgress = 1f,
                    isReadyToRestart = true,
                    playState = playState
                )
            }

            is PlayUpdateState.Downloading -> {
                val pct = playState.progressFraction?.let { (it * 100f).toInt().coerceIn(0, 100) }
                val progressLabel = if (pct != null) "Update downloaden… $pct%" else "Update downloaden…"
                return HybridUpdateSummary(
                    activeChannel = HybridUpdateChannel.PLAY_STORE,
                    updateKey = "play:downloading",
                    title = progressLabel,
                    subtitle = "Je kunt de app tijdens het downloaden gewoon blijven gebruiken.",
                    primaryActionLabel = "",
                    hasUpdateBadge = true,
                    showHomeBanner = true,
                    canDismissBanner = false,
                    isDownloading = true,
                    downloadProgress = playState.progressFraction,
                    isReadyToRestart = false,
                    playState = playState
                )
            }

            is PlayUpdateState.Installing -> {
                return HybridUpdateSummary(
                    activeChannel = HybridUpdateChannel.PLAY_STORE,
                    updateKey = "play:installing",
                    title = "Update wordt geïnstalleerd…",
                    subtitle = "De app herstart automatisch zodra de installatie klaar is.",
                    primaryActionLabel = "",
                    hasUpdateBadge = true,
                    showHomeBanner = true,
                    canDismissBanner = false,
                    isDownloading = true,
                    downloadProgress = null,
                    isReadyToRestart = false,
                    playState = playState
                )
            }

            is PlayUpdateState.Available -> {
                val key = playUpdateKey(playState.availableVersionCode)
                return HybridUpdateSummary(
                    activeChannel = HybridUpdateChannel.PLAY_STORE,
                    updateKey = key,
                    title = "Nieuwe versie beschikbaar via Google Play",
                    subtitle = "Direct in de app bij te werken zonder je scherm te verlaten.",
                    primaryActionLabel = "Bijwerken",
                    hasUpdateBadge = true,
                    showHomeBanner = dismissedUpdateKey != key,
                    canDismissBanner = true,
                    playState = playState
                )
            }

            else -> Unit
        }

        // 2. Fallback to GitHub Pages / Releases update when installed outside Google Play
        if (githubState is AppUpdateUiState.UpdateAvailable) {
            val info = githubState.result
            val key = githubUpdateKey(info)
            val buildSuffix = info.buildNumber?.let { " (#$it)" }.orEmpty()
            return HybridUpdateSummary(
                activeChannel = HybridUpdateChannel.GITHUB,
                updateKey = key,
                title = "Nieuwe versie v${info.remoteVersionName}$buildSuffix beschikbaar",
                subtitle = "Open de update direct in de ingebouwde weergave.",
                primaryActionLabel = "Bijwerken",
                hasUpdateBadge = true,
                showHomeBanner = dismissedUpdateKey != key,
                canDismissBanner = true,
                githubResult = info,
                playState = playState
            )
        }

        return HybridUpdateSummary(playState = playState)
    }
}
