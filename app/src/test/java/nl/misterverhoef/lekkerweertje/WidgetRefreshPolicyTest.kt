package nl.misterverhoef.lekkerweertje

import nl.misterverhoef.lekkerweertje.feature.widgets.WidgetRefreshInterval
import nl.misterverhoef.lekkerweertje.feature.widgets.WidgetSettingsResolver
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetRefreshPolicyTest {

    @Test
    fun `isRefreshingEffective expires stale refreshing flags after timeout`() {
        val now = 1_000_000L

        assertFalse(WidgetSettingsResolver.isRefreshingEffective(false, now - 1_000L, now))
        assertFalse(WidgetSettingsResolver.isRefreshingEffective(true, 0L, now))
        assertTrue(WidgetSettingsResolver.isRefreshingEffective(true, now - 5_000L, now))
        assertTrue(
            WidgetSettingsResolver.isRefreshingEffective(
                true,
                now - WidgetSettingsResolver.REFRESHING_STALE_TIMEOUT_MS,
                now
            )
        )
        assertFalse(
            WidgetSettingsResolver.isRefreshingEffective(
                true,
                now - WidgetSettingsResolver.REFRESHING_STALE_TIMEOUT_MS - 1L,
                now
            )
        )
    }

    @Test
    fun `shouldAutoRefreshSnapshot honors interval and manual mode`() {
        val now = 10_000_000L

        // Missing snapshot always refreshes even in MANUAL mode so initial data loads
        assertTrue(
            WidgetSettingsResolver.shouldAutoRefreshSnapshot(
                fetchedAtEpochMs = null,
                interval = WidgetRefreshInterval.MANUAL,
                nowEpochMs = now
            )
        )

        // Cached snapshot in MANUAL mode never auto-refreshes
        assertFalse(
            WidgetSettingsResolver.shouldAutoRefreshSnapshot(
                fetchedAtEpochMs = now - 6 * 3_600_000L,
                interval = WidgetRefreshInterval.MANUAL,
                nowEpochMs = now
            )
        )

        // 15-minute interval: 5 minutes old -> fresh, 14 minutes old -> due (1 min tolerance)
        assertFalse(
            WidgetSettingsResolver.shouldAutoRefreshSnapshot(
                fetchedAtEpochMs = now - 5 * 60_000L,
                interval = WidgetRefreshInterval.MINUTES_15,
                nowEpochMs = now
            )
        )
        assertTrue(
            WidgetSettingsResolver.shouldAutoRefreshSnapshot(
                fetchedAtEpochMs = now - 14 * 60_000L,
                interval = WidgetRefreshInterval.MINUTES_15,
                nowEpochMs = now
            )
        )

        // 30-minute interval: 20 minutes old -> fresh, 29 minutes old -> due
        assertFalse(
            WidgetSettingsResolver.shouldAutoRefreshSnapshot(
                fetchedAtEpochMs = now - 20 * 60_000L,
                interval = WidgetRefreshInterval.MINUTES_30,
                nowEpochMs = now
            )
        )
        assertTrue(
            WidgetSettingsResolver.shouldAutoRefreshSnapshot(
                fetchedAtEpochMs = now - 29 * 60_000L,
                interval = WidgetRefreshInterval.MINUTES_30,
                nowEpochMs = now
            )
        )
    }
}
