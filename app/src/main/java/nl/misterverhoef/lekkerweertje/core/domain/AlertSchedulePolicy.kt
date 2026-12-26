package nl.misterverhoef.lekkerweertje.core.domain

import java.time.Duration
import java.time.LocalTime
import java.util.Locale

object AlertSchedulePolicy {

    /**
     * Checks if [localHour] (0..23) falls inside the configured quiet hours window.
     * Supports both overnight windows (e.g., 22:00 -> 07:00) and daytime windows (e.g., 13:00 -> 15:00).
     */
    fun isWithinQuietHours(localHour: Int, prefs: AlertPreferences): Boolean {
        if (!prefs.quietHoursEnabled) return false
        val hour = ((localHour % 24) + 24) % 24
        val start = prefs.quietStartHour.coerceIn(0, 23)
        val end = prefs.quietEndHour.coerceIn(0, 23)
        if (start == end) return false
        return if (start > end) {
            hour >= start || hour < end
        } else {
            hour in start until end
        }
    }

    /**
     * Returns true if an alert of [maxSeverity] should be muted during quiet hours.
     * When [AlertPreferences.quietHoursAllowRed] is enabled, Code Rood always breaks through.
     */
    fun shouldSuppressAlertInQuietHours(
        localHour: Int,
        maxSeverity: AlertSeverity,
        prefs: AlertPreferences
    ): Boolean {
        if (!isWithinQuietHours(localHour, prefs)) return false
        if (prefs.quietHoursAllowRed && maxSeverity == AlertSeverity.RED) return false
        return true
    }

    /**
     * Determines whether the daily morning weather briefing should fire right now.
     * Fires at most once per calendar date when local time is within
     * [scheduledTime, scheduledTime + windowMinutes] so WorkManager's periodic cadence reliably hits it
     * without firing unexpectedly late in the day.
     */
    fun isMorningBriefingDue(
        localTime: LocalTime,
        todayDateIso: String,
        lastSentDateIso: String?,
        prefs: AlertPreferences,
        windowMinutes: Long = 180L
    ): Boolean {
        if (!prefs.morningBriefingEnabled) return false
        if (lastSentDateIso == todayDateIso) return false
        val scheduled = LocalTime.of(
            prefs.morningBriefingHour.coerceIn(0, 23),
            prefs.morningBriefingMinute.coerceIn(0, 59)
        )
        if (localTime.isBefore(scheduled)) return false
        val elapsedMinutes = Duration.between(scheduled, localTime).toMinutes()
        return elapsedMinutes in 0L..windowMinutes
    }

    fun formatQuietWindowLabel(startHour: Int, endHour: Int): String =
        String.format(Locale.ROOT, "%02d:00–%02d:00", startHour.coerceIn(0, 23), endHour.coerceIn(0, 23))

    fun formatBriefingTimeLabel(hour: Int, minute: Int): String =
        String.format(Locale.ROOT, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))
}
