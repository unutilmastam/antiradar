package uz.itcode.ogoh.core.model

/** WGS-84 point in degrees. */
data class GeoPoint(val lat: Double, val lng: Double)

/**
 * One filtered position (docs/03-alert-engine.md §1.2).
 *
 * @property timeMs monotonic time (elapsed realtime) in milliseconds, not wall clock.
 * @property speedMps smoothed GPS speed, m/s.
 * @property headingDeg 0..360 course over ground; `null` until a reliable heading is known.
 * @property isPredicted dead-reckoning position (§1.3), not a real GPS fix.
 */
data class Fix(
    val point: GeoPoint,
    val speedMps: Double,
    val headingDeg: Double?,
    val accuracyM: Double,
    val timeMs: Long,
    val isPredicted: Boolean = false,
) {
    val speedKmh: Double get() = speedMps * MPS_TO_KMH

    companion object {
        const val MPS_TO_KMH = 3.6
    }
}

/** GPS state for the UI and the alert engine (03 §1.3.1). */
enum class GpsStatus { SEARCHING, OK, PREDICTED, WEAK, LOST }

/** Output of the location engine at every fix or tick. */
data class LocationState(val status: GpsStatus, val fix: Fix?, val satellitesUsed: Int? = null) {
    companion object {
        val Initial = LocationState(GpsStatus.SEARCHING, fix = null)
    }
}
