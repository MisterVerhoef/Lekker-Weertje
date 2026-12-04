package nl.misterverhoef.lekkerweertje.ui.weather

import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import org.junit.Assert.assertEquals
import org.junit.Test

class FriendlyWeatherErrorTest {
    @Test fun unknownHostHasConnectionMessage() {
        assertEquals("Geen internetverbinding of de weerserver is niet bereikbaar.", friendlyWeatherError(UnknownHostException()))
    }

    @Test fun nestedTimeoutIsRecognized() {
        assertEquals("De weerserver reageert te langzaam. Probeer het opnieuw.", friendlyWeatherError(IOException("wrapper", SocketTimeoutException())))
    }

    @Test fun unknownFailureUsesUsefulMessage() {
        assertEquals("API antwoord ongeldig", friendlyWeatherError(IllegalStateException("API antwoord ongeldig")))
    }

    @Test fun blankUnknownFailureUsesFallback() {
        assertEquals("Weergegevens zijn tijdelijk niet beschikbaar.", friendlyWeatherError(IllegalStateException(" ")))
    }
}
