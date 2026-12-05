package uz.itcode.ogoh.core.location

/**
 * Platform-independent copy of an `android.location.Location`, so the filter is plain Kotlin.
 *
 * @property timeMs `elapsedRealtimeNanos / 1e6` of the fix (monotonic clock).
 */
data class RawLocation(
    val lat: Double,
    val lng: Double,
    val accuracyM: Double,
    val timeMs: Long,
    val speedMps: Double? = null,
    val speedAccuracyMps: Double? = null,
    val bearingDeg: Double? = null,
)
