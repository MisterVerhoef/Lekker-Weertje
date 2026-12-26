package nl.misterverhoef.lekkerweertje

import nl.misterverhoef.lekkerweertje.core.domain.AlertPreferences
import nl.misterverhoef.lekkerweertje.core.domain.AlertSchedulePolicy
import nl.misterverhoef.lekkerweertje.core.domain.AlertSeverity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class AlertSchedulePolicyTest {

    @Test
    fun quietHours_wrapsAcrossMidnightCorrectly() {
        val prefs = AlertPreferences(quietHoursEnabled = true, quietStartHour = 22, quietEndHour = 7)

        assertTrue(AlertSchedulePolicy.isWithinQuietHours(22, prefs))
        assertTrue(AlertSchedulePolicy.isWithinQuietHours(23, prefs))
        assertTrue(AlertSchedulePolicy.isWithinQuietHours(0, prefs))
        assertTrue(AlertSchedulePolicy.isWithinQuietHours(6, prefs))
        assertFalse(AlertSchedulePolicy.isWithinQuietHours(7, prefs))
        assertFalse(AlertSchedulePolicy.isWithinQuietHours(14, prefs))
        assertFalse(AlertSchedulePolicy.isWithinQuietHours(21, prefs))
    }

    @Test
    fun quietHours_suppressesYellowAndOrangeButAllowsCodeRedWhenConfigured() {
        val prefs = AlertPreferences(
            quietHoursEnabled = true,
            quietStartHour = 22,
            quietEndHour = 7,
            quietHoursAllowRed = true
        )

        assertTrue(AlertSchedulePolicy.shouldSuppressAlertInQuietHours(23, AlertSeverity.YELLOW, prefs))
        assertTrue(AlertSchedulePolicy.shouldSuppressAlertInQuietHours(2, AlertSeverity.ORANGE, prefs))
        assertFalse(AlertSchedulePolicy.shouldSuppressAlertInQuietHours(2, AlertSeverity.RED, prefs))

        val strictPrefs = prefs.copy(quietHoursAllowRed = false)
        assertTrue(AlertSchedulePolicy.shouldSuppressAlertInQuietHours(2, AlertSeverity.RED, strictPrefs))
    }

    @Test
    fun morningBriefing_firesOnceWithinWindowAndSkipsIfAlreadySentToday() {
        val prefs = AlertPreferences(
            morningBriefingEnabled = true,
            morningBriefingHour = 7,
            morningBriefingMinute = 30
        )

        // Before 07:30 -> not yet due
        assertFalse(
            AlertSchedulePolicy.isMorningBriefingDue(
                localTime = LocalTime.of(7, 15),
                todayDateIso = "2026-12-26",
                lastSentDateIso = "2026-12-25",
                prefs = prefs
            )
        )

        // At 07:45 -> due
        assertTrue(
            AlertSchedulePolicy.isMorningBriefingDue(
                localTime = LocalTime.of(7, 45),
                todayDateIso = "2026-12-26",
                lastSentDateIso = "2026-12-25",
                prefs = prefs
            )
        )

        // Already sent today -> skip
        assertFalse(
            AlertSchedulePolicy.isMorningBriefingDue(
                localTime = LocalTime.of(8, 0),
                todayDateIso = "2026-12-26",
                lastSentDateIso = "2026-12-26",
                prefs = prefs
            )
        )

        // Late afternoon -> outside 3-hour morning window
        assertFalse(
            AlertSchedulePolicy.isMorningBriefingDue(
                localTime = LocalTime.of(14, 0),
                todayDateIso = "2026-12-26",
                lastSentDateIso = null,
                prefs = prefs
            )
        )
    }
}
