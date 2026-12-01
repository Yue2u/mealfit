package com.mealfit.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.core.content.ContextCompat
import com.mealfit.domain.location.Region
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

/**
 * Coarse, best-effort region detection. Any missing permission, provider or
 * Geocoder result returns null; the UI falls back to manual selection without
 * breaking anything.
 */
class LocationRepository(
    private val context: Context,
    private val regions: RegionRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    suspend fun detectRegion(): Region? = withContext(ioDispatcher) {
        if (!hasPermission()) return@withContext null
        val manager = context.getSystemService(LocationManager::class.java)
            ?: return@withContext null

        val location = lastKnownLocation(manager) ?: requestSingleLocation(manager)
            ?: return@withContext null

        val countryCode = runCatching {
            @Suppress("DEPRECATION")
            Geocoder(context, Locale.getDefault())
                .getFromLocation(location.latitude, location.longitude, 1)
                ?.firstOrNull()
                ?.countryCode
        }.getOrNull() ?: return@withContext null

        regions.catalog().regionForCountry(countryCode)
    }

    @SuppressLint("MissingPermission")
    private fun lastKnownLocation(manager: LocationManager): Location? =
        PROVIDERS
            .mapNotNull { provider ->
                runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
            }
            .maxByOrNull { it.time }

    /**
     * A cached fix is often missing (fresh install, emulator), so ask for one
     * update per enabled provider and wait briefly.
     */
    @SuppressLint("MissingPermission")
    private suspend fun requestSingleLocation(manager: LocationManager): Location? {
        val providers = PROVIDERS.filter { provider ->
            runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false)
        }
        providers.forEach { provider ->
            val location = withTimeoutOrNull(LOCATION_TIMEOUT_MS) {
                suspendCancellableCoroutine { continuation ->
                    val listener = object : LocationListener {
                        override fun onLocationChanged(location: Location) {
                            if (continuation.isActive) continuation.resume(location)
                        }

                        @Deprecated("Required by the platform")
                        override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) = Unit

                        override fun onProviderEnabled(provider: String) = Unit

                        override fun onProviderDisabled(provider: String) = Unit
                    }
                    continuation.invokeOnCancellation {
                        runCatching { manager.removeUpdates(listener) }
                    }
                    runCatching {
                        @Suppress("DEPRECATION")
                        manager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
                    }.onFailure {
                        if (continuation.isActive) continuation.resume(null)
                    }
                }
            }
            if (location != null) return location
        }
        return null
    }

    private companion object {
        val PROVIDERS = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        const val LOCATION_TIMEOUT_MS = 4_000L
    }
}
