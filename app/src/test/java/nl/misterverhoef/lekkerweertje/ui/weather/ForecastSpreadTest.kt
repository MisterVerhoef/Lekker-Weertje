package nl.misterverhoef.lekkerweertje.ui.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    @Test fun averageDoesNotOverflowWhenFiniteInputsHaveLargeMagnitude() {
        val positive = calculateForecastSpread(listOf(Double.MAX_VALUE, Double.MAX_VALUE))
        assertTrue(positive?.average?.isFinite() == true)
        assertEquals(Double.MAX_VALUE, positive?.average ?: 0.0, 0.0)

        val negative = calculateForecastSpread(listOf(-Double.MAX_VALUE, -Double.MAX_VALUE))
        assertTrue(negative?.average?.isFinite() == true)
        assertEquals(-Double.MAX_VALUE, negative?.average ?: 0.0, 0.0)

        val mixed = calculateForecastSpread(listOf(Double.MAX_VALUE, -Double.MAX_VALUE))
        assertEquals(0.0, mixed?.average ?: Double.NaN, 0.0)
    }

    @Test fun averagePreservesSubnormalValuesThatWouldUnderflowWhenDividedFirst() {
        val smallest = Double.MIN_VALUE
        val sameValues = calculateForecastSpread(listOf(smallest, smallest))
        assertEquals(smallest, sameValues?.average ?: 0.0, 0.0)

        val uneven = calculateForecastSpread(listOf(smallest, smallest * 2.0))
        assertEquals(smallest * 2.0, uneven?.average ?: 0.0, 0.0)
    }

    @Test fun scaledAverageRemainsFiniteForLargeMixedInputs() {
        val result = calculateForecastSpread(listOf(Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE))
        assertTrue(result?.average?.isFinite() == true)
        assertEquals(Double.MAX_VALUE / 3.0, result?.average ?: 0.0, Double.MAX_VALUE * 1e-15)
    }

    @Test fun rangeSaturatesWhenFiniteEndpointsWouldOverflowTheirDifference() {
        val result = calculateForecastSpread(listOf(-Double.MAX_VALUE, Double.MAX_VALUE))
        assertTrue(result?.range?.isFinite() == true)
        assertEquals(Double.MAX_VALUE, result?.range ?: 0.0, 0.0)
    }
}
