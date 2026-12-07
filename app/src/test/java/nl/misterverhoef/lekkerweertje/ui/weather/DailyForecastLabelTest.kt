package nl.misterverhoef.lekkerweertje.ui.weather

import org.junit.Assert.assertEquals
import org.junit.Test

class DailyForecastLabelTest {
    @Test fun firstThreeDaysHaveExplicitRelativeLabels() {
        assertEquals("Vandaag", dailyForecastLabel(0, "2026-12-07"))
        assertEquals("Morgen", dailyForecastLabel(1, "2026-12-08"))
        assertEquals("Overmorgen", dailyForecastLabel(2, "2026-12-09"))
    }

    @Test fun laterDaysUseLocalizedWeekday() {
        assertEquals("Do", dailyForecastLabel(3, "2026-12-10"))
    }

    @Test fun malformedDateFallsBackToDayNumber() {
        assertEquals("Dag 5", dailyForecastLabel(4, "not-a-date"))
    }

    @Test fun accessibilityLabelAnnouncesDayAndAllKeyValues() {
        assertEquals("Morgen, maximum 18°, minimum 11°, neerslagkans 40%", dailyForecastAccessibilityLabel("Morgen", "18°", "11°", "40%"))
    }

    @Test fun accessibilityLabelKeepsUnavailableValuesExplicit() {
        assertEquals("Overmorgen, maximum —, minimum —, neerslagkans —", dailyForecastAccessibilityLabel("Overmorgen", "—", "—", "—"))
    }
}
