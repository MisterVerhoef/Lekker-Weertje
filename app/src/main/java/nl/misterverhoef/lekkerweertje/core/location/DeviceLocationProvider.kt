package nl.misterverhoef.lekkerweertje.core.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import nl.misterverhoef.lekkerweertje.core.domain.SavedLocation
import java.util.Locale
import java.util.TimeZone
import kotlin.coroutines.resume

class DeviceLocationProvider(private val context: Context) {

    fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentOptInLocation(): Result<SavedLocation> = withContext(Dispatchers.IO) {
        if (!hasLocationPermission()) {
            return@withContext Result.failure(SecurityException("Locatietoestemming niet verleend"))
        }

        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return@withContext Result.failure(IllegalStateException("Locatieservice niet beschikbaar"))

        val location = getFreshOrLastKnown(manager)
            ?: return@withContext Result.failure(
                IllegalStateException("Geen recente GPS- of netwerklocatie gevonden. Probeer het buiten of zoek handmatig.")
            )

        val resolved = reverseGeocode(location.latitude, location.longitude)
        Result.success(resolved)
    }

    @SuppressLint("MissingPermission")
    private suspend fun getFreshOrLastKnown(manager: LocationManager): Location? {
        val providers = listOf(
            LocationManager.NETWORK_PROVIDER,
            LocationManager.GPS_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        ).filter { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }

        val lastKnown = providers
            .mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }

        if (lastKnown != null && System.currentTimeMillis() - lastKnown.time < 15 * 60_000L) {
            return lastKnown
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && providers.isNotEmpty()) {
            val fresh = withTimeoutOrNull(6_000L) {
                suspendCancellableCoroutine<Location?> { cont ->
                    runCatching {
                        manager.getCurrentLocation(
                            providers.first(),
                            null,
                            context.mainExecutor
                        ) { loc ->
                            if (cont.isActive) cont.resume(loc)
                        }
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
            if (fresh != null) return fresh
        }

        return lastKnown
    }

    @Suppress("DEPRECATION")
    private fun reverseGeocode(lat: Double, lon: Double): SavedLocation {
        val address = runCatching {
            if (!Geocoder.isPresent()) return@runCatching null
            val geocoder = Geocoder(context, Locale("nl", "NL"))
            geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()
        }.getOrNull()

        val name = address?.locality
            ?: address?.subAdminArea
            ?: address?.adminArea
            ?: "Huidige locatie"
        val countryCode = (address?.countryCode ?: "NL").uppercase(Locale.ROOT)
        val countryName = address?.countryName ?: "Nederland"
        val adminRegion = address?.adminArea.orEmpty()

        return SavedLocation(
            id = "gps_current",
            name = name,
            adminRegion = adminRegion,
            countryName = countryName,
            countryCode = countryCode,
            latitude = lat,
            longitude = lon,
            timezone = TimeZone.getDefault().id,
            isActive = true,
            isCurrentGps = true,
            sortOrder = -1
        )
    }
}
