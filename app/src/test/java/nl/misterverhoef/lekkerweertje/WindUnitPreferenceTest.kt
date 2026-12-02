package nl.misterverhoef.lekkerweertje

import org.junit.Assert.assertEquals
import org.junit.Test

class WindUnitPreferenceTest {
    @Test
    fun storedWindUnitNamesAreRestored() {
        assertEquals(WindUnit.Beaufort, parseWindUnitPreference("Beaufort"))
        assertEquals(WindUnit.Kmh, parseWindUnitPreference("Kmh"))
        assertEquals(WindUnit.Ms, parseWindUnitPreference("Ms"))
        assertEquals(WindUnit.Mph, parseWindUnitPreference("Mph"))
    }

    @Test
    fun storedWindUnitNamesIgnoreWhitespaceAndCase() {
        assertEquals(WindUnit.Kmh, parseWindUnitPreference("  KMH "))
        assertEquals(WindUnit.Ms, parseWindUnitPreference("ms"))
        assertEquals(WindUnit.Mph, parseWindUnitPreference("mph"))
    }

    @Test
    fun missingOrUnknownWindUnitFallsBackToBeaufort() {
        listOf<String?>(null, "", " ", "unknown", "km/h").forEach { storedValue ->
            assertEquals(WindUnit.Beaufort, parseWindUnitPreference(storedValue))
        }
    }
}
