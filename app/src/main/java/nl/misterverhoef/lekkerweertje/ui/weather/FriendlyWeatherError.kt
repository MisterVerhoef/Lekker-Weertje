package nl.misterverhoef.lekkerweertje.ui.weather

import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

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
        causes.any { it is IOException } ->
            "Weergegevens konden niet worden opgehaald. Controleer je verbinding."
        else -> error.localizedMessage?.takeIf { it.isNotBlank() }
            ?: "Weergegevens zijn tijdelijk niet beschikbaar."
    }
}
