package com.example.ui.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

sealed class LocationLookupResult {
    data class Success(
        val latitude: Double,
        val longitude: Double,
        val resolvedAddress: String? = null
    ) : LocationLookupResult()

    data class Error(val message: String) : LocationLookupResult()
}

/**
 * Option A (Zero API Key) location utility supporting:
 * - Foreground GPS coordinate capture via Android LocationManager
 * - Address-to-GPS tagging & reverse geocoding via Android Geocoder
 * - Launching Google Maps (with browser HTTPS fallback) via geo: URI intent
 */
object VenueLocationHelper {

    val FOREGROUND_LOCATION_PERMISSIONS: Array<String> = arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION
    )

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun formatCoordinates(latitude: Double, longitude: Double): String {
        return String.format(Locale.US, "%.5f, %.5f", latitude, longitude)
    }

    fun buildGoogleMapsGeoUri(latitude: Double, longitude: Double, label: String): Uri {
        val encodedLabel = Uri.encode(label.ifBlank { "Venue Location" })
        return Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude($encodedLabel)")
    }

    fun buildGoogleMapsWebUri(latitude: Double, longitude: Double): Uri {
        return Uri.parse("https://www.google.com/maps/search/?api=1&query=$latitude,$longitude")
    }

    fun openInGoogleMaps(
        context: Context,
        latitude: Double,
        longitude: Double,
        label: String
    ): Boolean {
        val geoUri = buildGoogleMapsGeoUri(latitude, longitude, label)
        val mapsIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            if (mapsIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(mapsIntent)
                true
            } else {
                val genericGeo = Intent(Intent.ACTION_VIEW, geoUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (genericGeo.resolveActivity(context.packageManager) != null) {
                    context.startActivity(genericGeo)
                    true
                } else {
                    val webIntent = Intent(
                        Intent.ACTION_VIEW,
                        buildGoogleMapsWebUri(latitude, longitude)
                    ).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(webIntent)
                    true
                }
            }
        } catch (_: Exception) {
            false
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentLocation(context: Context): LocationLookupResult {
        if (!hasLocationPermission(context)) {
            return LocationLookupResult.Error(
                "Location permission is required to tag your current GPS position."
            )
        }

        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return LocationLookupResult.Error("Location service is unavailable on this device.")

        val location: Location? = withContext(Dispatchers.IO) {
            var resolved: Location? = null
            val candidateProviders = buildList {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    locationManager.allProviders.contains(LocationManager.FUSED_PROVIDER)
                ) {
                    add(LocationManager.FUSED_PROVIDER)
                }
                if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                    add(LocationManager.GPS_PROVIDER)
                }
                if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                    add(LocationManager.NETWORK_PROVIDER)
                }
            }

            // Try fresh single-shot location on API 30+ with short timeout
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && candidateProviders.isNotEmpty()) {
                for (provider in candidateProviders) {
                    val fresh = withTimeoutOrNull(5_000L) {
                        suspendCancellableCoroutine<Location?> { cont ->
                            val cancellationSignal = CancellationSignal()
                            cont.invokeOnCancellation { cancellationSignal.cancel() }
                            try {
                                locationManager.getCurrentLocation(
                                    provider,
                                    cancellationSignal,
                                    context.mainExecutor
                                ) { loc ->
                                    if (cont.isActive) cont.resume(loc)
                                }
                            } catch (_: Exception) {
                                if (cont.isActive) cont.resume(null)
                            }
                        }
                    }
                    if (fresh != null) {
                        resolved = fresh
                        break
                    }
                }
            }

            // Fallback to freshest lastKnownLocation across all available providers
            if (resolved == null) {
                val lastKnownCandidates = listOf(
                    LocationManager.GPS_PROVIDER,
                    LocationManager.NETWORK_PROVIDER,
                    LocationManager.PASSIVE_PROVIDER
                ).mapNotNull { provider ->
                    try {
                        locationManager.getLastKnownLocation(provider)
                    } catch (_: Exception) {
                        null
                    }
                }
                resolved = lastKnownCandidates.maxByOrNull { it.time }
            }

            resolved
        }

        if (location == null) {
            return LocationLookupResult.Error(
                "Could not determine current GPS location. Make sure device Location is turned on, or tag your typed address instead."
            )
        }

        val reverseAddress = reverseGeocodeAddress(context, location.latitude, location.longitude)
        return LocationLookupResult.Success(
            latitude = location.latitude,
            longitude = location.longitude,
            resolvedAddress = reverseAddress
        )
    }

    suspend fun geocodeTypedAddress(context: Context, addressQuery: String): LocationLookupResult {
        val trimmed = addressQuery.trim()
        if (trimmed.isBlank()) {
            return LocationLookupResult.Error("Enter an address first before tagging it.")
        }
        if (!Geocoder.isPresent()) {
            return LocationLookupResult.Error(
                "Address geocoding service is unavailable on this device. Use Current Location instead."
            )
        }

        val addresses = withContext(Dispatchers.IO) {
            lookupAddressesByName(context, trimmed)
        }

        val first = addresses.firstOrNull()
            ?: return LocationLookupResult.Error(
                "Could not find GPS coordinates for \"$trimmed\". Try adding a city or postal code, or use Current Location."
            )

        val formattedAddress = formatGeocoderAddress(first)
        return LocationLookupResult.Success(
            latitude = first.latitude,
            longitude = first.longitude,
            resolvedAddress = formattedAddress
        )
    }

    private suspend fun reverseGeocodeAddress(
        context: Context,
        latitude: Double,
        longitude: Double
    ): String? {
        if (!Geocoder.isPresent()) return null
        return withContext(Dispatchers.IO) {
            val geocoder = Geocoder(context, Locale.getDefault())
            try {
                val results: List<Address> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    withTimeoutOrNull(4_000L) {
                        suspendCancellableCoroutine { cont ->
                            geocoder.getFromLocation(latitude, longitude, 1) { list ->
                                if (cont.isActive) cont.resume(list)
                            }
                        }
                    }.orEmpty()
                } else {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(latitude, longitude, 1).orEmpty()
                }
                results.firstOrNull()?.let { formatGeocoderAddress(it) }
            } catch (_: Exception) {
                null
            }
        }
    }

    private suspend fun lookupAddressesByName(
        context: Context,
        query: String
    ): List<Address> {
        val geocoder = Geocoder(context, Locale.getDefault())
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                withTimeoutOrNull(6_000L) {
                    suspendCancellableCoroutine { cont ->
                        geocoder.getFromLocationName(query, 1) { list ->
                            if (cont.isActive) cont.resume(list)
                        }
                    }
                }.orEmpty()
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocationName(query, 1).orEmpty()
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun formatGeocoderAddress(address: Address): String? {
        val line0 = address.getAddressLine(0)?.trim()
        if (!line0.isNullOrBlank()) return line0
        val parts = listOfNotNull(
            address.thoroughfare,
            address.locality,
            address.adminArea,
            address.countryName
        ).map { it.trim() }.filter { it.isNotBlank() }
        return parts.takeIf { it.isNotEmpty() }?.joinToString(", ")
    }
}
