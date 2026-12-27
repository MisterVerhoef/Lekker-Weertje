package nl.misterverhoef.lekkerweertje

import nl.misterverhoef.lekkerweertje.core.network.AppVersionComparator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppVersionComparatorTest {

    @Test
    fun parseRepoSlug_acceptsSlugAndFullGitHubUrl() {
        assertEquals("MisterVerhoef" to "Lekker-Weertje", AppVersionComparator.parseRepoSlug("MisterVerhoef/Lekker-Weertje"))
        assertEquals(
            "misterverhoef" to "lekker-weertje",
            AppVersionComparator.parseRepoSlug("https://github.com/misterverhoef/lekker-weertje.git")
        )
        assertNull(AppVersionComparator.parseRepoSlug("not-a-valid-repo"))
    }

    @Test
    fun isNewerVersion_comparesSemverVersionCodeAndBuildNumber() {
        assertTrue(AppVersionComparator.isNewerVersion("v0.4.0", 4001, "0.3.0", 3))
        assertTrue(AppVersionComparator.isNewerVersion("0.3.1", null, "0.3.0", 3))
        assertTrue(AppVersionComparator.isNewerVersion("0.4.0", 4005, "0.4.0", 4004, remoteBuildNumber = 5, currentBuildNumber = 4))
        assertTrue(AppVersionComparator.isNewerVersion("0.3.0", null, "0.3.0", 3, remoteBuildNumber = 5, currentBuildNumber = 0))
        assertFalse(AppVersionComparator.isNewerVersion("0.4.0", 4005, "0.4.0", 4005, remoteBuildNumber = 5, currentBuildNumber = 5))
        assertFalse(AppVersionComparator.isNewerVersion("0.4.0", 4004, "0.4.0", 4005, remoteBuildNumber = 4, currentBuildNumber = 5))
        assertFalse(AppVersionComparator.isNewerVersion("0.2.9", 5, "0.3.0", 3))
    }

    @Test
    fun extractBuildNumberAndVersionCode_parsesGitHubReleaseMetadata() {
        assertEquals(12, AppVersionComparator.extractBuildNumber("v0.4.0-b12"))
        assertEquals(7, AppVersionComparator.extractBuildNumber("Lekker Weertje? v0.4.0 (build #7)"))
        assertNull(AppVersionComparator.extractBuildNumber("v0.4.0"))

        val releaseBody = "- **Versie:** `v0.4.0` (code `4012`, build `#12`)"
        assertEquals(4012, AppVersionComparator.extractVersionCodeFromReleaseBody(releaseBody))
        assertEquals(12, AppVersionComparator.extractBuildNumber(releaseBody))
    }

    @Test
    fun isSafeHttpsUrl_rejectsHttpAndMalformedLinks() {
        assertTrue(AppVersionComparator.isSafeHttpsUrl("https://misterverhoef.github.io/Lekker-Weertje/"))
        assertFalse(AppVersionComparator.isSafeHttpsUrl("http://misterverhoef.github.io/Lekker-Weertje/"))
        assertFalse(AppVersionComparator.isSafeHttpsUrl("javascript:alert(1)"))
    }
}
