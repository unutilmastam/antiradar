package uz.itcode.ogoh.service.drive

import uz.itcode.ogoh.core.model.ExternalSignal
import uz.itcode.ogoh.core.model.Fix
import uz.itcode.ogoh.core.model.GeoMath
import uz.itcode.ogoh.core.model.GeoPoint
import uz.itcode.ogoh.core.model.SignalKind

/**
 * Which laser hits become a `MOBILE_RADAR` report (03 §6): real LASER packets only, with a GPS
 * fix of at most [maxAccuracyM], and not again within [minDistanceM] and [minIntervalMs] of the
 * previous one. Never during a simulated drive.
 */
class LaserReportGate(
    private val minDistanceM: Double = MIN_DISTANCE_M,
    private val minIntervalMs: Long = MIN_INTERVAL_MS,
    private val maxAccuracyM: Double = MAX_ACCURACY_M,
) {
    private var lastPoint: GeoPoint? = null
    private var lastMs = 0L

    /** True when [signal] should be reported at [fix]; the report is then counted as sent. */
    fun accept(signal: ExternalSignal, fix: Fix?, nowMs: Long, simulating: Boolean): Boolean {
        val usable = signal.kind == SignalKind.LASER &&
            !simulating &&
            fix != null &&
            !fix.isPredicted &&
            fix.accuracyM <= maxAccuracyM
        val previous = lastPoint
        val fresh = previous == null ||
            fix == null ||
            nowMs - lastMs >= minIntervalMs ||
            GeoMath.distanceM(previous, fix.point) >= minDistanceM
        if (usable && fresh && fix != null) {
            lastPoint = fix.point
            lastMs = nowMs
            return true
        }
        return false
    }

    fun reset() {
        lastPoint = null
        lastMs = 0L
    }

    companion object {
        const val MIN_DISTANCE_M = 300.0
        const val MIN_INTERVAL_MS = 5 * 60_000L
        const val MAX_ACCURACY_M = 30.0
    }
}
