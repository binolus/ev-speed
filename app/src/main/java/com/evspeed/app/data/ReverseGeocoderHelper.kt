package com.evspeed.app.data

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

object ReverseGeocoderHelper {

    suspend fun resolvePlaceName(context: Context, lat: Double, lng: Double): String {
        val fallback = formatFallbackCoords(lat, lng)
        if (!Geocoder.isPresent()) return fallback

        val locale = if (AppPreferences.settings.value.language == AppLanguage.EN) {
            Locale.US
        } else {
            Locale("id", "ID")
        }
        val geocoder = Geocoder(context, locale)
        val address = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            fetchApi33(geocoder, lat, lng)
        } else {
            fetchLegacy(geocoder, lat, lng)
        }
        return formatAddress(address) ?: fallback
    }

    private suspend fun fetchApi33(geocoder: Geocoder, lat: Double, lng: Double): Address? {
        return withTimeoutOrNull(8_000L) {
            suspendCancellableCoroutine { cont ->
                try {
                    geocoder.getFromLocation(
                        lat,
                        lng,
                        1,
                        object : Geocoder.GeocodeListener {
                            override fun onGeocode(addresses: MutableList<Address>) {
                                if (cont.isActive) {
                                    cont.resume(addresses.firstOrNull())
                                }
                            }

                            override fun onError(errorMessage: String?) {
                                if (cont.isActive) {
                                    cont.resume(null)
                                }
                            }
                        }
                    )
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun fetchLegacy(geocoder: Geocoder, lat: Double, lng: Double): Address? {
        return withContext(Dispatchers.IO) {
            try {
                geocoder.getFromLocation(lat, lng, 1)?.firstOrNull()
            } catch (_: Exception) {
                null
            }
        }
    }

    internal fun formatAddress(address: Address?): String? {
        if (address == null) return null
        val subLocality = address.subLocality?.trim().orEmpty()
        val locality = address.locality?.trim().orEmpty()
        val subAdmin = address.subAdminArea?.trim().orEmpty()
        val thoroughfare = address.thoroughfare?.trim().orEmpty()

        return when {
            subLocality.isNotEmpty() && locality.isNotEmpty() && subLocality != locality ->
                "$subLocality, $locality"
            locality.isNotEmpty() -> locality
            subLocality.isNotEmpty() && subAdmin.isNotEmpty() -> "$subLocality, $subAdmin"
            subAdmin.isNotEmpty() -> subAdmin
            thoroughfare.isNotEmpty() -> thoroughfare
            else -> address.adminArea?.trim()?.takeIf { it.isNotEmpty() }
        }
    }

    fun formatFallbackCoords(lat: Double, lng: Double): String {
        return String.format(Locale.US, "%.4f, %.4f", lat, lng)
    }
}
