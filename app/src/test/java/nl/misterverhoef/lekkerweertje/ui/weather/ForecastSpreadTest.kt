package nl.misterverhoef.lekkerweertje.ui.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ForecastSpreadTest {
    @Test fun calculatesRangeAndAverageIgnoringMissingValues() {
        val result = calculateForecastSpread(listOf(12.0, null, 15.0, 9.0))
        assertEquals(3, result?.modelCount)
        assertEquals(9.0, result?.minimum ?: 0.0, 0.001)
        assertEquals(15.0, result?.maximum ?: 0.0, 0.001)
        assertEquals(12.0, result?.average ?: 0.0, 0.001)
        assertEquals(6.0, result?.range ?: 0.0, 0.001)
    }

    @Test fun returnsNullWhenNoValidValues() {
        assertNull(calculateForecastSpread(emptyList()))
        assertNull(calculateForecastSpread(listOf(null, Double.NaN, Double.POSITIVE_INFINITY)))
    }

    @Test fun singleModelHasZeroSpread() {
        val result = calculateForecastSpread(listOf(7.5, null))
        assertEquals(1, result?.modelCount)
        assertEquals(0.0, result?.range ?: -1.0, 0.001)
        assertEquals(7.5, result?.average ?: 0.0, 0.001)
    }
}
