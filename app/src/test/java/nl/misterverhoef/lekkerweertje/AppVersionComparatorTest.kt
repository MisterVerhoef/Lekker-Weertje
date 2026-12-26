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
        assertEquals("misterverhoef" to "lekker-weertje", AppVersionComparator.parseRepoSlug("misterverhoef/lekker-weertje"))
        assertEquals(
            "misterverhoef" to "lekker-weertje",
            AppVersionComparator.parseRepoSlug("https://github.com/misterverhoef/lekker-weertje.git")
        )
        assertNull(AppVersionComparator.parseRepoSlug("not-a-valid-repo"))
    }

    @Test
    fun isNewerVersion_comparesSemverAndVersionCode() {
        assertTrue(AppVersionComparator.isNewerVersion("v0.4.0", 4, "0.3.0", 3))
        assertTrue(AppVersionComparator.isNewerVersion("0.3.1", null, "0.3.0", 3))
        assertTrue(AppVersionComparator.isNewerVersion("0.3.0", 4, "0.3.0", 3))
        assertFalse(AppVersionComparator.isNewerVersion("0.3.0", 3, "0.3.0", 3))
        assertFalse(AppVersionComparator.isNewerVersion("0.2.9", 5, "0.3.0", 3))
    }

    @Test
    fun isSafeHttpsUrl_rejectsHttpAndMalformedLinks() {
        assertTrue(AppVersionComparator.isSafeHttpsUrl("https://misterverhoef.github.io/lekker-weertje/"))
        assertFalse(AppVersionComparator.isSafeHttpsUrl("http://misterverhoef.github.io/lekker-weertje/"))
        assertFalse(AppVersionComparator.isSafeHttpsUrl("javascript:alert(1)"))
    }
}
