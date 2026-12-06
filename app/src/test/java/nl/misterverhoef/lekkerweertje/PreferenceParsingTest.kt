package nl.misterverhoef.lekkerweertje

import org.junit.Assert.assertEquals
import org.junit.Test

class PreferenceParsingTest {
    @Test
    fun storedWindUnitsAreRestoredCaseInsensitively() {
        assertEquals(WindUnit.Beaufort, parseWindUnitPreference("Beaufort"))
        assertEquals(WindUnit.Kmh, parseWindUnitPreference("  KMH "))
        assertEquals(WindUnit.Ms, parseWindUnitPreference("ms"))
        assertEquals(WindUnit.Mph, parseWindUnitPreference("Mph"))
    }

    @Test
    fun malformedWindPreferencesFallBackToBeaufort() {
        listOf<Any?>(null, "", "unknown", "km/h", 1, true, listOf("Kmh")).forEach { value ->
            assertEquals(WindUnit.Beaufort, parseWindUnitPreference(value))
        }
    }

    @Test
    fun storedTemperatureUnitsAreRestoredCaseInsensitively() {
        assertEquals(TemperatureUnit.Celsius, parseTemperatureUnitPreference("c"))
        assertEquals(TemperatureUnit.Celsius, parseTemperatureUnitPreference(" C "))
        assertEquals(TemperatureUnit.Fahrenheit, parseTemperatureUnitPreference("f"))
        assertEquals(TemperatureUnit.Fahrenheit, parseTemperatureUnitPreference(" F "))
    }

    @Test
    fun malformedTemperaturePreferencesFallBackToCelsius() {
        listOf<Any?>(null, "", "unknown", 1, true, listOf("f")).forEach { value ->
            assertEquals(TemperatureUnit.Celsius, parseTemperatureUnitPreference(value))
        }
    }

    @Test
    fun whitespaceOnlyWindPreferenceFallsBackToBeaufort() {
        assertEquals(WindUnit.Beaufort, parseWindUnitPreference("   \\t "))
    }

    @Test
    fun whitespaceOnlyTemperaturePreferenceFallsBackToCelsius() {
        assertEquals(TemperatureUnit.Celsius, parseTemperatureUnitPreference("   \\t "))
    }

    @Test
    fun everyPersistedWindEnumNameRoundTrips() {
        WindUnit.entries.forEach { unit ->
            assertEquals(unit, parseWindUnitPreference(unit.name))
        }
    }

    @Test
    fun validWindEnumNamesAllowSurroundingWhitespace() {
        WindUnit.entries.forEach { unit ->
            assertEquals(unit, parseWindUnitPreference("  ${unit.name}  "))
        }
    }

    @Test
    fun temperaturePreferenceOnlyAcceptsSingleLetterPersistedValues() {
        assertEquals(TemperatureUnit.Fahrenheit, parseTemperatureUnitPreference("F"))
        assertEquals(TemperatureUnit.Celsius, parseTemperatureUnitPreference("C"))
        assertEquals(TemperatureUnit.Celsius, parseTemperatureUnitPreference("°C"))
        assertEquals(TemperatureUnit.Celsius, parseTemperatureUnitPreference("°F"))
    }

    @Test
    fun unsupportedDisplayAliasesDoNotSilentlyChangeStoredUnits() {
        assertEquals(WindUnit.Beaufort, parseWindUnitPreference("km/h"))
        assertEquals(TemperatureUnit.Celsius, parseTemperatureUnitPreference("fahrenheit"))
    }
}
