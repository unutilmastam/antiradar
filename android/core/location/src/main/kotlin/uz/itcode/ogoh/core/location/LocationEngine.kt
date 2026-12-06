package uz.itcode.ogoh.core.location

import uz.itcode.ogoh.core.model.Fix
import uz.itcode.ogoh.core.model.GeoMath
import uz.itcode.ogoh.core.model.GeoPoint
import uz.itcode.ogoh.core.model.GpsStatus
import uz.itcode.ogoh.core.model.LocationState

/**
 * GPS filter and dead reckoning (03 §1). Pure Kotlin and not thread-safe: call it from one
 * thread. Time is the monotonic clock in ms (`SystemClock.elapsedRealtime()`).
 *
 * - [onLocation] for every raw GPS location;
 * - [onTick] about once a second, so dead reckoning and status changes happen without fixes.
 */
class LocationEngine(private val config: LocationConfig = LocationConfig()) {
    private val kalman = SpeedKalman()
    private var last: Fix? = null
    private var heading: Double? = null
    private var lastInaccurateAtMs: Long? = null
    private var consecutiveJumps = 0
    private var satellites: Int? = null

    var lastReject: RejectReason? = null
        private set

    fun onSatellites(used: Int?) {
        satellites = used
    }

    fun onLocation(raw: RawLocation, nowMs: Long): LocationState {
        val reason = rejectReason(raw, nowMs)
        lastReject = reason
        if (reason == null) accept(raw)
        return state(nowMs)
    }

    fun onTick(nowMs: Long): LocationState = state(nowMs)

    private fun rejectReason(raw: RawLocation, nowMs: Long): RejectReason? {
        val previous = last
        return when {
            nowMs - raw.timeMs > config.maxFixAgeMs -> RejectReason.STALE
            raw.accuracyM > config.maxAccuracyM -> {
                lastInaccurateAtMs = nowMs
                RejectReason.INACCURATE
            }
            previous != null && raw.timeMs <= previous.timeMs -> RejectReason.OUT_OF_ORDER
            previous != null && isJump(previous, raw) -> {
                consecutiveJumps++
                if (consecutiveJumps > config.maxConsecutiveJumps) null else RejectReason.JUMP
            }
            else -> null
        }
    }

    private fun isJump(previous: Fix, raw: RawLocation): Boolean {
        val dt = (raw.timeMs - previous.timeMs) / MS_PER_S
        val distance = GeoMath.distanceM(previous.point, GeoPoint(raw.lat, raw.lng))
        return distance / dt > config.maxJumpSpeedMps
    }

    private fun accept(raw: RawLocation) {
        consecutiveJumps = 0
        val point = GeoPoint(raw.lat, raw.lng)
        val previous = last
        val gapMs = previous?.let { raw.timeMs - it.timeMs }
        if (gapMs == null || gapMs > config.predictUpToMs) kalman.reset()
        val measured = raw.speedMps ?: derivedSpeed(previous, point, gapMs)
        val speed = kalman.update(measured, raw.speedAccuracyMps, (gapMs ?: 0) / MS_PER_S)
        if (measured >= config.minHeadingSpeedMps) {
            heading = raw.bearingDeg ?: previous?.let { derivedHeading(it.point, point) } ?: heading
        }
        last = Fix(point, speed, heading, raw.accuracyM, raw.timeMs)
    }

    private fun derivedSpeed(previous: Fix?, point: GeoPoint, gapMs: Long?): Double {
        if (previous == null || gapMs == null || gapMs > config.maxSpeedDerivationGapMs) return 0.0
        return GeoMath.distanceM(previous.point, point) / (gapMs / MS_PER_S)
    }

    private fun derivedHeading(from: GeoPoint, to: GeoPoint): Double? =
        if (GeoMath.distanceM(from, to) < MIN_HEADING_DISTANCE_M) null else GeoMath.bearingDeg(from, to)

    private fun state(nowMs: Long): LocationState {
        val fix = last ?: return LocationState(GpsStatus.SEARCHING, null, satellites)
        val gap = nowMs - fix.timeMs
        val weak = gap > config.weakAfterMs && lastInaccurateAtMs?.let { nowMs - it <= config.okWindowMs } == true
        return when {
            gap <= config.okWindowMs -> LocationState(GpsStatus.OK, fix, satellites)
            gap <= config.predictUpToMs -> LocationState(
                if (weak) GpsStatus.WEAK else GpsStatus.PREDICTED,
                predict(fix, gap),
                satellites,
            )
            else -> LocationState(GpsStatus.LOST, null, satellites)
        }
    }

    /** Dead reckoning (03 §1.3): straight line at the last speed and heading. */
    private fun predict(fix: Fix, gapMs: Long): Fix {
        val direction = fix.headingDeg
        val point = if (direction == null) {
            fix.point
        } else {
            GeoMath.offset(fix.point, direction, fix.speedMps * gapMs / MS_PER_S)
        }
        return fix.copy(point = point, timeMs = fix.timeMs + gapMs, isPredicted = true)
    }

    private companion object {
        const val MS_PER_S = 1000.0
        const val MIN_HEADING_DISTANCE_M = 1.0
    }
}
