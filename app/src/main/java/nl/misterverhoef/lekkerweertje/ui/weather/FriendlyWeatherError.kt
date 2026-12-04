package nl.misterverhoef.lekkerweertje.ui.weather

import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import retrofit2.HttpException
import retrofit2.HttpException

/** Converts common transport failures into actionable Dutch UI messages without exposing raw stack details. */
internal fun friendlyWeatherError(error: Throwable): String {
    val causes = generateSequence(error) { it.cause }.take(8).toList()
    return when {
        causes.any { it is UnknownHostException } ->
            "Geen internetverbinding of de weerserver is niet bereikbaar."
        causes.any { it is SocketTimeoutException } ->
            "De weerserver reageert te langzaam. Probeer het opnieuw."
        causes.any { it is ConnectException } ->
            "Verbinding met de weerserver kon niet worden gemaakt."
        causes.filterIsInstance<HttpException>().any { it.code() == 429 } ->
            "De weerserver heeft tijdelijk te veel verzoeken ontvangen. Probeer het later opnieuw."
        causes.filterIsInstance<HttpException>().any { it.code() in 500..599 } ->
            "De weerserver heeft een storing. Probeer het later opnieuw."
        causes.filterIsInstance<HttpException>().any { it.code() in 400..499 } ->
            "De weerserver kon het verzoek niet verwerken."
        causes.filterIsInstance<HttpException>().any { it.code() == 429 } ->
            "De weerserver heeft tijdelijk te veel verzoeken ontvangen. Probeer het later opnieuw."
        causes.filterIsInstance<HttpException>().any { it.code() in 500..599 } ->
            "De weerserver heeft een storing. Probeer het later opnieuw."
        causes.filterIsInstance<HttpException>().any { it.code() in 400..499 } ->
            "De weerserver kon het verzoek niet verwerken."
        causes.any { it is IOException } ->
            "Weergegevens konden niet worden opgehaald. Controleer je verbinding."
        else -> error.localizedMessage?.takeIf { it.isNotBlank() }
            ?: "Weergegevens zijn tijdelijk niet beschikbaar."
    }
}
