package nl.misterverhoef.lekkerweertje.ui.weather

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherViewModelRefreshTest {
    @Test
    fun firstForecastLoadRefreshesModelsEvenAtDefaultLocation() {
        assertTrue(
            shouldRefreshModelsAfterLocationRefresh(
                previousLatitude = 52.0907,
                previousLongitude = 5.1214,
                newLatitude = 52.0907,
                newLongitude = 5.1214,
                hasExistingModelState = false
            )
        )
    }

    @Test
    fun changingLatitudeOrLongitudeRefreshesModels() {
        assertTrue(
            shouldRefreshModelsAfterLocationRefresh(
                previousLatitude = 52.0907,
                previousLongitude = 5.1214,
                newLatitude = 51.5072,
                newLongitude = 5.1214,
                hasExistingModelState = true
            )
        )
        assertTrue(
            shouldRefreshModelsAfterLocationRefresh(
                previousLatitude = 52.0907,
                previousLongitude = 5.1214,
                newLatitude = 52.0907,
                newLongitude = 4.8952,
                hasExistingModelState = true
            )
        )
    }

    @Test
    fun refreshingForecastForSameLocationDoesNotReloadModelsWhenModelStateExists() {
        assertFalse(
            shouldRefreshModelsAfterLocationRefresh(
                previousLatitude = 52.0907,
                previousLongitude = 5.1214,
                newLatitude = 52.0907,
                newLongitude = 5.1214,
                hasExistingModelState = true
            )
        )
    }

    @Test
    fun subMeterLocationJitterDoesNotReloadModelsForTheSameCacheEntry() {
        assertFalse(
            shouldRefreshModelsAfterLocationRefresh(
                previousLatitude = 52.0907,
                previousLongitude = 5.1214,
                newLatitude = 52.090704,
                newLongitude = 5.121404,
                hasExistingModelState = true
            )
        )
    }

    @Test
    fun coordinateChangeBeyondCachePrecisionReloadsModels() {
        assertTrue(
            shouldRefreshModelsAfterLocationRefresh(
                previousLatitude = 52.0907,
                previousLongitude = 5.1214,
                newLatitude = 52.09072,
                newLongitude = 5.1214,
                hasExistingModelState = true
            )
        )
    }
}
