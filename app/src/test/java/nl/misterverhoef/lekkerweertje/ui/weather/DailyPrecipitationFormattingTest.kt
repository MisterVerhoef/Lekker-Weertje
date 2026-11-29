package nl.misterverhoef.lekkerweertje.ui.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class DailyPrecipitationFormattingTest {
    @Test fun formatsAmountWithOneDecimalAndUnit() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.US)
            assertEquals("0.0 mm", formatDailyPrecipitation(0.0))
            assertEquals("0.0 mm", formatDailyPrecipitation(-0.0))
            assertEquals("1.3 mm", formatDailyPrecipitation(1.26))
            assertEquals("12.5 inch", formatDailyPrecipitation(12.5, "inch"))
            assertEquals("12.5 mm", formatDailyPrecipitation(12.5, " mm "))
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test fun usesMillimetersForMissingOrBlankUnit() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.US)
            assertEquals("2.0 mm", formatDailyPrecipitation(2.0, null))
            assertEquals("2.0 mm", formatDailyPrecipitation(2.0, "  "))
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test fun respectsLocaleDecimalSeparator() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            assertEquals("1,3 mm", formatDailyPrecipitation(1.26))
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test fun rejectsMissingNegativeAndNonFiniteAmounts() {
        assertNull(formatDailyPrecipitation(null))
        assertNull(formatDailyPrecipitation(-0.1))
        assertNull(formatDailyPrecipitation(Double.NaN))
        assertNull(formatDailyPrecipitation(Double.POSITIVE_INFINITY))
        assertNull(formatDailyPrecipitation(Double.NEGATIVE_INFINITY))
    }
    @Test fun formatsCurrentPrecipitationAndRejectsInvalidValues() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.US)
            assertEquals("Nu 0.0 mm", formatCurrentPrecipitation(0.0))
            assertEquals("Nu 1.3 mm", formatCurrentPrecipitation(1.26))
            assertEquals("—", formatCurrentPrecipitation(null))
            assertEquals("—", formatCurrentPrecipitation(-0.1))
            assertEquals("—", formatCurrentPrecipitation(Double.NaN))
            assertEquals("—", formatCurrentPrecipitation(Double.POSITIVE_INFINITY))
        } finally {
            Locale.setDefault(previous)
        }
    }

}
