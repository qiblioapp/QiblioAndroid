package com.qiblio.app.data.repository

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Looper
import androidx.core.content.ContextCompat
import com.qiblio.app.data.catalog.CityCatalog
import com.qiblio.app.data.remote.GeocodingApi
import com.qiblio.app.domain.model.AppLanguage
import com.qiblio.app.domain.model.SavedLocation
import com.qiblio.app.domain.text.TextNormalizer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.ZoneId
import java.util.Locale
import java.util.concurrent.Executors
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

sealed interface GpsResult {
    data class Success(val location: SavedLocation) : GpsResult
    data object PermissionMissing : GpsResult
    data object LocationDisabled : GpsResult
    data object Timeout : GpsResult
}

/**
 * Device location (platform LocationManager – works without Google Play services), reverse
 * geocoding and online/offline city search.
 */
@Singleton
class LocationRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val geocodingApi: GeocodingApi,
) {
    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun isLocationEnabled(): Boolean = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            locationManager.isLocationEnabled
        } else {
            locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }
    } catch (e: Exception) {
        false
    }

    suspend fun locateWithGps(language: AppLanguage): GpsResult {
        if (!hasPermission()) return GpsResult.PermissionMissing
        if (!isLocationEnabled()) return GpsResult.LocationDisabled
        val location = withTimeoutOrNull(GPS_TIMEOUT_MS) { currentLocation() } ?: lastKnown()
            ?: return GpsResult.Timeout
        val zone = ZoneId.systemDefault().id
        val named = reverseGeocode(location.latitude, location.longitude, language)
        val nearest = CityCatalog.nearest(location.latitude, location.longitude)
        val name = named?.first ?: nearest?.name ?: formatCoordinates(location.latitude, location.longitude)
        val country = named?.second ?: nearest?.countryCode
        return GpsResult.Success(
            SavedLocation(
                name = name,
                countryCode = country,
                latitude = location.latitude,
                longitude = location.longitude,
                zoneId = zone,
                isGps = true,
                region = named?.third,
            ),
        )
    }

    @SuppressLint("MissingPermission")
    private fun lastKnown(): Location? = try {
        listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            .filter { runCatching { locationManager.isProviderEnabled(it) }.getOrDefault(false) }
            .mapNotNull { runCatching { locationManager.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
    } catch (e: SecurityException) {
        null
    }

    @SuppressLint("MissingPermission")
    private suspend fun currentLocation(): Location? {
        val provider = when {
            runCatching { locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false) ->
                LocationManager.NETWORK_PROVIDER
            runCatching { locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false) ->
                LocationManager.GPS_PROVIDER
            else -> return null
        }
        return suspendCancellableCoroutine { cont ->
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val signal = CancellationSignal()
                    val executor = Executors.newSingleThreadExecutor()
                    cont.invokeOnCancellation {
                        signal.cancel()
                        executor.shutdown()
                    }
                    locationManager.getCurrentLocation(provider, signal, executor) { location ->
                        executor.shutdown()
                        if (cont.isActive) cont.resume(location)
                    }
                } else {
                    val listener = object : LocationListener {
                        override fun onLocationChanged(location: Location) {
                            locationManager.removeUpdates(this)
                            if (cont.isActive) cont.resume(location)
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) = Unit
                        override fun onProviderEnabled(provider: String) = Unit
                        override fun onProviderDisabled(provider: String) = Unit
                    }
                    cont.invokeOnCancellation { locationManager.removeUpdates(listener) }
                    locationManager.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
                }
            } catch (e: SecurityException) {
                if (cont.isActive) cont.resume(null)
            } catch (e: IllegalArgumentException) {
                if (cont.isActive) cont.resume(null)
            }
        }
    }

    /** Returns (city, countryCode, region) using the platform Geocoder if available. */
    @Suppress("DEPRECATION")
    private suspend fun reverseGeocode(lat: Double, lng: Double, language: AppLanguage): Triple<String, String?, String?>? =
        withContext(Dispatchers.IO) {
            if (!Geocoder.isPresent()) return@withContext null
            try {
                val geocoder = Geocoder(context, Locale.forLanguageTag(language.tag))
                val address = geocoder.getFromLocation(lat, lng, 1)?.firstOrNull() ?: return@withContext null
                val city = address.locality ?: address.subAdminArea ?: address.adminArea ?: return@withContext null
                Triple(city, address.countryCode, address.adminArea?.takeIf { it != city })
            } catch (e: Exception) {
                null
            }
        }

    /** Online search (Open-Meteo, includes time zones); falls back to the offline city list. */
    suspend fun search(query: String, language: AppLanguage): Pair<List<SavedLocation>, Boolean> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.length < 2) return@withContext emptyList<SavedLocation>() to false
        try {
            val apiLanguage = if (language == AppLanguage.INDONESIAN) "id" else language.tag
            val results = geocodingApi.search(name = q, language = apiLanguage).results.orEmpty()
                .filter { it.timezone != null }
                .map {
                    SavedLocation(
                        name = it.name,
                        countryCode = it.countryCode,
                        latitude = it.latitude,
                        longitude = it.longitude,
                        zoneId = it.timezone!!,
                        isGps = false,
                        region = listOfNotNull(it.admin1, it.country).distinct().joinToString(", ").ifBlank { null },
                    )
                }
            results to true
        } catch (e: Exception) {
            offlineSearch(q) to false
        }
    }

    fun offlineSearch(query: String): List<SavedLocation> {
        val q = TextNormalizer.normalizeLatin(query)
        return CityCatalog.cities
            .filter { q.isBlank() || TextNormalizer.normalizeLatin(it.name).contains(q) }
            .map {
                SavedLocation(it.name, it.countryCode, it.latitude, it.longitude, it.zoneId, isGps = false, region = it.countryCode)
            }
    }

    private fun formatCoordinates(lat: Double, lng: Double) = String.format(Locale.ROOT, "%.3f, %.3f", lat, lng)

    companion object {
        private const val GPS_TIMEOUT_MS = 20_000L
    }
}
