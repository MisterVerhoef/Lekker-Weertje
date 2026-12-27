package nl.misterverhoef.lekkerweertje.core.update

import nl.misterverhoef.lekkerweertje.core.network.AppUpdateCheckResult
import nl.misterverhoef.lekkerweertje.core.network.AppUpdateUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HybridUpdatePolicyTest {

    private fun sampleGithubUpdate(
        remoteVersionName: String = "0.5.0",
        remoteVersionCode: Int? = 5001,
        buildNumber: Int? = 18
    ) = AppUpdateCheckResult(
        isUpdateAvailable = true,
        currentVersionName = "0.4.0",
        currentVersionCode = 4010,
        currentBuildNumber = 10,
        remoteVersionName = remoteVersionName,
        remoteVersionCode = remoteVersionCode,
        buildNumber = buildNumber,
        releaseDate = "2026-12-27",
        releaseNotes = "Nieuwe functies",
        downloadPageUrl = "https://misterverhoef.github.io/Lekker-Weertje/",
        directApkUrl = "https://github.com/MisterVerhoef/Lekker-Weertje/releases/download/v0.5.0-b18/app.apk",
        sha256 = "",
        sourceLabel = "GitHub Pages"
    )

    @Test
    fun shouldRunAutoCheck_allowsFirstRunAndRespectsSixHourThrottle() {
        val base = 1_700_000_000_000L
        assertTrue(HybridUpdatePolicy.shouldRunAutoCheck(lastCheckEpochMs = 0L, nowEpochMs = base))
        assertFalse(
            HybridUpdatePolicy.shouldRunAutoCheck(
                lastCheckEpochMs = base,
                nowEpochMs = base + 5L * 60L * 60L * 1000L
            )
        )
        assertTrue(
            HybridUpdatePolicy.shouldRunAutoCheck(
                lastCheckEpochMs = base,
                nowEpochMs = base + 6L * 60L * 60L * 1000L
            )
        )
    }

    @Test
    fun resolveSummary_prioritizesPlayStoreOverGithub() {
        val summary = HybridUpdatePolicy.resolveSummary(
            playState = PlayUpdateState.Available(availableVersionCode = 5002),
            githubState = AppUpdateUiState.UpdateAvailable(sampleGithubUpdate()),
            dismissedUpdateKey = ""
        )
        assertEquals(HybridUpdateChannel.PLAY_STORE, summary.activeChannel)
        assertEquals("play:5002", summary.updateKey)
        assertTrue(summary.hasUpdateBadge)
        assertTrue(summary.showHomeBanner)
        assertTrue(summary.canDismissBanner)
    }

    @Test
    fun resolveSummary_fallsBackToGithubWhenPlayUnavailable() {
        val gh = sampleGithubUpdate()
        val summary = HybridUpdatePolicy.resolveSummary(
            playState = PlayUpdateState.Unavailable,
            githubState = AppUpdateUiState.UpdateAvailable(gh),
            dismissedUpdateKey = ""
        )
        assertEquals(HybridUpdateChannel.GITHUB, summary.activeChannel)
        assertEquals("github:0.5.0#18", summary.updateKey)
        assertTrue(summary.hasUpdateBadge)
        assertTrue(summary.showHomeBanner)
        assertEquals(gh, summary.githubResult)
    }

    @Test
    fun resolveSummary_dismissHidesHomeBannerButKeepsMoreBadgeUntilNewerBuild() {
        val gh18 = sampleGithubUpdate(buildNumber = 18)
        val dismissedSummary = HybridUpdatePolicy.resolveSummary(
            playState = PlayUpdateState.Unavailable,
            githubState = AppUpdateUiState.UpdateAvailable(gh18),
            dismissedUpdateKey = "github:0.5.0#18"
        )
        assertFalse(dismissedSummary.showHomeBanner)
        assertTrue(dismissedSummary.hasUpdateBadge)

        val gh19 = sampleGithubUpdate(buildNumber = 19)
        val newerSummary = HybridUpdatePolicy.resolveSummary(
            playState = PlayUpdateState.Unavailable,
            githubState = AppUpdateUiState.UpdateAvailable(gh19),
            dismissedUpdateKey = "github:0.5.0#18"
        )
        assertTrue(newerSummary.showHomeBanner)
        assertTrue(newerSummary.hasUpdateBadge)
    }

    @Test
    fun resolveSummary_playDownloadingAndDownloadedCannotBeDismissed() {
        val downloading = HybridUpdatePolicy.resolveSummary(
            playState = PlayUpdateState.Downloading(bytesDownloaded = 640, totalBytesToDownload = 1000),
            githubState = AppUpdateUiState.Idle,
            dismissedUpdateKey = "play:downloading"
        )
        assertTrue(downloading.showHomeBanner)
        assertFalse(downloading.canDismissBanner)
        assertTrue(downloading.isDownloading)
        assertEquals(0.64f, downloading.downloadProgress ?: 0f, 0.001f)

        val downloaded = HybridUpdatePolicy.resolveSummary(
            playState = PlayUpdateState.Downloaded,
            githubState = AppUpdateUiState.Idle,
            dismissedUpdateKey = "play:downloaded"
        )
        assertTrue(downloaded.showHomeBanner)
        assertFalse(downloaded.canDismissBanner)
        assertTrue(downloaded.isReadyToRestart)
        assertEquals("Herstart nu", downloaded.primaryActionLabel)
    }

    @Test
    fun resolveSummary_idleWhenNoUpdatesAvailable() {
        val summary = HybridUpdatePolicy.resolveSummary(
            playState = PlayUpdateState.Unavailable,
            githubState = AppUpdateUiState.UpToDate(sampleGithubUpdate().copy(isUpdateAvailable = false)),
            dismissedUpdateKey = ""
        )
        assertNull(summary.activeChannel)
        assertFalse(summary.hasUpdateBadge)
        assertFalse(summary.showHomeBanner)
    }
}
