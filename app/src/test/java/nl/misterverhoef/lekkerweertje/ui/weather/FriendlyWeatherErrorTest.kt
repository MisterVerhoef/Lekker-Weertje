package nl.misterverhoef.lekkerweertje.ui.weather

import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import retrofit2.Response
import retrofit2.HttpException
import retrofit2.Response
import retrofit2.HttpException
import org.junit.Assert.assertEquals
import org.junit.Test

class FriendlyWeatherErrorTest {
    @Test fun unknownHostHasConnectionMessage() {
        assertEquals("Geen internetverbinding of de weerserver is niet bereikbaar.", friendlyWeatherError(UnknownHostException()))
    }

    @Test fun nestedTimeoutIsRecognized() {
        assertEquals("De weerserver reageert te langzaam. Probeer het opnieuw.", friendlyWeatherError(IOException("wrapper", SocketTimeoutException())))
    }

    @Test fun rateLimitHasRetryLaterMessage() {
        assertEquals("De weerserver heeft tijdelijk te veel verzoeken ontvangen. Probeer het later opnieuw.", friendlyWeatherError(httpError(429)))
    }

    @Test fun serverErrorHasTemporaryFailureMessage() {
        assertEquals("De weerserver heeft een storing. Probeer het later opnieuw.", friendlyWeatherError(httpError(503)))
    }

    @Test fun clientHttpErrorDoesNotExposeRawResponseDetails() {
        assertEquals("De weerserver kon het verzoek niet verwerken.", friendlyWeatherError(httpError(400)))
    }

    private fun httpError(code: Int): HttpException = HttpException(Response.error<Any>(code, okhttp3.ResponseBody.create(null, "sensitive raw body")))

    @Test fun rateLimitHasRetryLaterMessage() {
        assertEquals("De weerserver heeft tijdelijk te veel verzoeken ontvangen. Probeer het later opnieuw.", friendlyWeatherError(httpError(429)))
    }

    @Test fun serverErrorHasTemporaryFailureMessage() {
        assertEquals("De weerserver heeft een storing. Probeer het later opnieuw.", friendlyWeatherError(httpError(503)))
    }

    @Test fun clientHttpErrorDoesNotExposeRawResponseDetails() {
        assertEquals("De weerserver kon het verzoek niet verwerken.", friendlyWeatherError(httpError(400)))
    }

    private fun httpError(code: Int): HttpException = HttpException(Response.error<Any>(code, okhttp3.ResponseBody.create(null, "sensitive raw body")))

    @Test fun unknownFailureUsesUsefulMessage() {
        assertEquals("API antwoord ongeldig", friendlyWeatherError(IllegalStateException("API antwoord ongeldig")))
    }

    @Test fun blankUnknownFailureUsesFallback() {
        assertEquals("Weergegevens zijn tijdelijk niet beschikbaar.", friendlyWeatherError(IllegalStateException(" ")))
    }
}
