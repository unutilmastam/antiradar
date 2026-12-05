package uz.itcode.ogoh.core.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.GnssStatus
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.channels.trySendBlocking
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import timber.log.Timber

/** Events from the platform GPS. */
sealed interface GpsEvent {
    data class Location(val raw: RawLocation) : GpsEvent

    data class Satellites(val used: Int) : GpsEvent
}

private const val NANOS_PER_MS = 1_000_000L
private const val INTERVAL_MS = 1_000L

/**
 * GPS_PROVIDER only, 1 s / 0 m (03 §1.1). No Google Play Services: head units often lack them.
 */
class AndroidLocationSource(private val context: Context) {
    private val manager = context.getSystemService(LocationManager::class.java)

    fun hasPermission(): Boolean = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission") // checked by hasPermission() before registering
    fun events(): Flow<GpsEvent> = callbackFlow {
        if (!hasPermission() || manager == null) {
            Timber.w("GPS not started: permission=%s manager=%s", hasPermission(), manager != null)
            awaitClose {}
            return@callbackFlow
        }
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                trySendBlocking(GpsEvent.Location(location.toRaw()))
            }

            // Required on API < 30, where these are abstract.
            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

            override fun onProviderEnabled(provider: String) = Unit

            override fun onProviderDisabled(provider: String) = Unit
        }
        manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, INTERVAL_MS, 0f, listener, Looper.getMainLooper())
        val gnss = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            object : GnssStatus.Callback() {
                override fun onSatelliteStatusChanged(status: GnssStatus) {
                    val used = (0 until status.satelliteCount).count { status.usedInFix(it) }
                    trySendBlocking(GpsEvent.Satellites(used))
                }
            }.also { manager.registerGnssStatusCallback(it, null) }
        } else {
            null
        }
        awaitClose {
            manager.removeUpdates(listener)
            if (gnss != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                manager.unregisterGnssStatusCallback(gnss)
            }
        }
    }
}

internal fun Location.toRaw(): RawLocation = RawLocation(
    lat = latitude,
    lng = longitude,
    accuracyM = if (hasAccuracy()) accuracy.toDouble() else Double.MAX_VALUE,
    timeMs = elapsedRealtimeNanos / NANOS_PER_MS,
    speedMps = if (hasSpeed()) speed.toDouble() else null,
    speedAccuracyMps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && hasSpeedAccuracy()) {
        speedAccuracyMetersPerSecond.toDouble()
    } else {
        null
    },
    bearingDeg = if (hasBearing()) bearing.toDouble() else null,
)
