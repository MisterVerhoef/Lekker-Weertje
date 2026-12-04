package nl.misterverhoef.lekkerweertje.ui.weather

import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import retrofit2.HttpException
import retrofit2.Response
import org.junit.Assert.assertEquals
import org.junit.Test

class FriendlyWeatherErrorTest {
    @Test fun unknownHostHasConnectionMessage() {
        assertEquals("Geen internetverbinding of de weerserver is niet bereikbaar.", friendlyWeatherError(UnknownHostException()))
    }

    @Test fun nestedTimeoutIsRecognized() {
        assertEquals("De weerserver reageert te langzaam. Probeer het opnieuw.", friendlyWeatherError(IOException("wrapper", SocketTimeoutException())))
    }

    @Test fun connectionRefusedHasConnectionMessage() {
        assertEquals("Verbinding met de weerserver kon niet worden gemaakt.", friendlyWeatherError(ConnectException("refused")))
    }

    @Test fun nestedHttpRateLimitIsRecognized() {
        assertEquals("De weerserver heeft tijdelijk te veel verzoeken ontvangen. Probeer het later opnieuw.", friendlyWeatherError(IOException("wrapper", httpError(429))))
    }

    @Test fun requestTimeoutHasTimeoutMessage() {
        assertEquals("De weerserver reageert te langzaam. Probeer het opnieuw.", friendlyWeatherError(httpError(408)))
    }

    @Test fun nestedRequestTimeoutHasTimeoutMessage() {
        assertEquals("De weerserver reageert te langzaam. Probeer het opnieuw.", friendlyWeatherError(IOException("wrapper", httpError(408))))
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

    @Test fun clientErrorBoundary499RemainsRequestFailure() {
        assertEquals("De weerserver kon het verzoek niet verwerken.", friendlyWeatherError(httpError(499)))
    }

    @Test fun nestedServerErrorBoundary500UsesTemporaryFailureMessage() {
        assertEquals("De weerserver heeft een storing. Probeer het later opnieuw.", friendlyWeatherError(IOException("wrapper", httpError(500))))
    }

    @Test fun serverErrorBoundary599UsesTemporaryFailureMessage() {
        assertEquals("De weerserver heeft een storing. Probeer het later opnieuw.", friendlyWeatherError(httpError(599)))
    }

    @Test fun unauthorizedHttpErrorDoesNotExposeRawResponseDetails() {
        assertEquals("De weerserver kon het verzoek niet verwerken.", friendlyWeatherError(httpError(401)))
    }

    @Test fun notFoundHttpErrorDoesNotExposeRawResponseDetails() {
        assertEquals("De weerserver kon het verzoek niet verwerken.", friendlyWeatherError(httpError(404)))
    }

    @Test fun genericIoFailureUsesConnectionFallback() {
        assertEquals("Weergegevens konden niet worden opgehaald. Controleer je verbinding.", friendlyWeatherError(IOException("socket closed")))
    }

    @Test fun nestedUnknownHostHasConnectionMessage() {
        assertEquals("Geen internetverbinding of de weerserver is niet bereikbaar.", friendlyWeatherError(IOException("wrapper", UnknownHostException())))
    }

    @Test fun nestedConnectionRefusedHasConnectionMessage() {
        assertEquals("Verbinding met de weerserver kon niet worden gemaakt.", friendlyWeatherError(IOException("wrapper", ConnectException("refused"))))
    }

    @Test fun badGatewayHasTemporaryFailureMessage() {
        assertEquals("De weerserver heeft een storing. Probeer het later opnieuw.", friendlyWeatherError(httpError(502)))
    }

    @Test fun unsupportedHttp418DoesNotExposeRawResponseDetails() {
        assertEquals("De weerserver kon het verzoek niet verwerken.", friendlyWeatherError(httpError(418)))
    }

    @Test fun cyclicCauseChainUsesSafeIoFallbackWithoutLooping() {
        val outer = IllegalStateException("outer")
        val inner = IOException("inner")
        outer.initCause(inner)
        inner.initCause(outer)

        assertEquals("Weergegevens konden niet worden opgehaald. Controleer je verbinding.", friendlyWeatherError(outer))
    }

    @Test fun cyclicCauseChainStillRecognizesNestedTransportFailure() {
        val outer = IllegalStateException("outer")
        val inner = IOException("inner")
        val unknownHost = UnknownHostException()
        outer.initCause(inner)
        inner.initCause(unknownHost)
        unknownHost.initCause(outer)

        assertEquals("Geen internetverbinding of de weerserver is niet bereikbaar.", friendlyWeatherError(outer))
    }


    @Test fun transportFailureAtMaximumCauseDepthIsRecognized() {
        val root = IllegalStateException("root")
        var current: Throwable = root
        repeat(6) { index ->
            val next = IllegalStateException("wrapper-$index")
            current.initCause(next)
            current = next
        }
        current.initCause(UnknownHostException())

        assertEquals("Geen internetverbinding of de weerserver is niet bereikbaar.", friendlyWeatherError(root))
    }

    @Test fun transportFailureBeyondMaximumCauseDepthIsIgnoredSafely() {
        val root = IllegalStateException("root")
        var current: Throwable = root
        repeat(8) { index ->
            val next = IllegalStateException("wrapper-$index")
            current.initCause(next)
            current = next
        }
        current.initCause(UnknownHostException())

        assertEquals("root", friendlyWeatherError(root))
    }

    @Test fun deeplyNestedHttpFailureAtBoundaryIsRecognized() {
        val root = IllegalStateException("root")
        var current: Throwable = root
        repeat(6) { index ->
            val next = IllegalStateException("wrapper-$index")
            current.initCause(next)
            current = next
        }
        current.initCause(httpError(503))

        assertEquals("De weerserver heeft een storing. Probeer het later opnieuw.", friendlyWeatherError(root))
    }

    @Test fun dnsFailureTakesPriorityOverNestedTimeout() {
        val error = IOException("wrapper", SocketTimeoutException("timeout"))
        error.cause!!.initCause(UnknownHostException("dns"))

        assertEquals("Geen internetverbinding of de weerserver is niet bereikbaar.", friendlyWeatherError(error))
    }

    @Test fun timeoutTakesPriorityOverNestedServerFailure() {
        val error = IOException("wrapper", httpError(503))
        error.cause!!.initCause(SocketTimeoutException("timeout"))

        assertEquals("De weerserver reageert te langzaam. Probeer het opnieuw.", friendlyWeatherError(error))
    }

    @Test fun requestTimeoutTakesPriorityOverNestedRateLimit() {
        val error = IOException("wrapper", httpError(429))
        error.cause!!.initCause(httpError(408))

        assertEquals("De weerserver reageert te langzaam. Probeer het opnieuw.", friendlyWeatherError(error))
    }

    @Test fun unknownFailureUsesUsefulMessage() {
        assertEquals("API antwoord ongeldig", friendlyWeatherError(IllegalStateException("API antwoord ongeldig")))
    }

    @Test fun blankUnknownFailureUsesFallback() {
        assertEquals("Weergegevens zijn tijdelijk niet beschikbaar.", friendlyWeatherError(IllegalStateException(" ")))
    }

    @Test fun rateLimitTakesPriorityOverNestedServerFailure() {
        val error = IOException("wrapper", httpError(503))
        error.cause!!.initCause(httpError(429))

        assertEquals("De weerserver heeft tijdelijk te veel verzoeken ontvangen. Probeer het later opnieuw.", friendlyWeatherError(error))
    }

    @Test fun serverFailureTakesPriorityOverNestedClientFailure() {
        val error = IOException("wrapper", httpError(404))
        error.cause!!.initCause(httpError(503))

        assertEquals("De weerserver heeft een storing. Probeer het later opnieuw.", friendlyWeatherError(error))
    }

    @Test fun connectionRefusalTakesPriorityOverGenericIoFailure() {
        val error = IOException("wrapper", IOException("generic"))
        error.cause!!.initCause(ConnectException("refused"))

        assertEquals("Verbinding met de weerserver kon niet worden gemaakt.", friendlyWeatherError(error))
    }

    @Test fun httpFailureBeyondMaximumCauseDepthIsIgnoredSafely() {
        val root = IllegalStateException("root")
        var current: Throwable = root
        repeat(7) { index ->
            val next = IllegalStateException("wrapper-$index")
            current.initCause(next)
            current = next
        }
        current.initCause(httpError(503))

        assertEquals("root", friendlyWeatherError(root))
    }

    @Test fun genericIoFailureAtMaximumCauseDepthUsesConnectionFallback() {
        val root = IllegalStateException("root")
        var current: Throwable = root
        repeat(6) { index ->
            val next = IllegalStateException("wrapper-$index")
            current.initCause(next)
            current = next
        }
        current.initCause(IOException("socket closed"))

        assertEquals("Weergegevens konden niet worden opgehaald. Controleer je verbinding.", friendlyWeatherError(root))
    }

    @Test fun cyclicCauseChainStillRecognizesHttpRateLimit() {
        val outer = IOException("wrapper")
        val rateLimit = httpError(429)
        outer.initCause(rateLimit)
        rateLimit.initCause(outer)

        assertEquals("De weerserver heeft tijdelijk te veel verzoeken ontvangen. Probeer het later opnieuw.", friendlyWeatherError(outer))
    }

    @Test fun dnsFailureTakesPriorityOverRateLimit() {
        val error = IOException("wrapper", httpError(429))
        error.cause!!.initCause(UnknownHostException("dns"))

        assertEquals("Geen internetverbinding of de weerserver is niet bereikbaar.", friendlyWeatherError(error))
    }

    @Test fun dnsFailureTakesPriorityOverServerFailure() {
        val error = IOException("wrapper", httpError(503))
        error.cause!!.initCause(UnknownHostException("dns"))

        assertEquals("Geen internetverbinding of de weerserver is niet bereikbaar.", friendlyWeatherError(error))
    }

    @Test fun connectionRefusalTakesPriorityOverHttpClientFailure() {
        val error = IOException("wrapper", httpError(404))
        error.cause!!.initCause(ConnectException("refused"))

        assertEquals("Verbinding met de weerserver kon niet worden gemaakt.", friendlyWeatherError(error))
    }

    private fun httpError(code: Int): HttpException =
        HttpException(Response.error<Any>(code, okhttp3.ResponseBody.create(null, "sensitive raw body")))
}