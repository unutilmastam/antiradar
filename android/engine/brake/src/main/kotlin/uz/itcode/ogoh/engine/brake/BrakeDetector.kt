package uz.itcode.ogoh.engine.brake

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import uz.itcode.ogoh.core.model.Fix
import uz.itcode.ogoh.core.model.GeoMath
import uz.itcode.ogoh.core.model.GeoPoint

/**
 * Finds "drivers slow down here" moments (docs/02-data-pipeline.md §5.1): from ≥ 45 km/h the
 * speed falls by ≥ 15 % and ≥ 10 km/h within 400 m, stays ≥ 20 km/h (no traffic light or
 * jam stop), comes back by 8 km/h within 600 m, without a turn and with good GPS. Pure Kotlin,
 * one thread; feed every real fix (1 Hz) to [onFix].
 *
 * @param nearKnownCamera true when a known ACTIVE camera is within 120 m of a point: those
 *   slowdowns teach nothing new and are not reported.
 */
class BrakeDetector(
    private val rules: BrakeRules = BrakeRules(),
    private val nearKnownCamera: (GeoPoint) -> Boolean = { false },
) {
    private val history = ArrayDeque<Fix>()
    private var event: Slowdown? = null
    private var last: Fix? = null

    fun reset() {
        history.clear()
        event = null
        last = null
    }

    /** @return an event when one just completed */
    fun onFix(fix: Fix): BrakeEvent? {
        val previous = last
        if (fix.isPredicted || previous != null && fix.timeMs <= previous.timeMs) return null
        last = fix
        val moved = previous?.let { GeoMath.distanceM(it.point, fix.point) } ?: 0.0
        val current = event
        val result = if (current != null) advance(current, fix, moved) else maybeStart(fix)
        remember(fix)
        return result
    }

    /** Opens a slowdown when the speed falls below the entry speed; never completes an event. */
    private fun maybeStart(fix: Fix): BrakeEvent? {
        val heading = fix.headingDeg
        val v0 = entrySpeed(fix.timeMs)
        if (heading != null && v0 != null && opens(v0, fix)) event = Slowdown(v0, heading, fix)
        return null
    }

    private fun opens(v0: Double, fix: Fix): Boolean =
        v0 >= rules.minEntryKmh && fix.speedKmh <= v0 - rules.startDropKmh && fix.accuracyM <= rules.maxAccuracyM

    /** Median speed of the last 10 s, if there are enough fixes. */
    private fun entrySpeed(nowMs: Long): Double? {
        val speeds = history.filter { nowMs - it.timeMs <= rules.entryWindowMs }.map { it.speedKmh }.sorted()
        return if (speeds.size < rules.minEntrySamples) null else speeds[speeds.size / 2]
    }

    private fun remember(fix: Fix) {
        history.addLast(fix)
        while (history.isNotEmpty() && fix.timeMs - history.first().timeMs > rules.entryWindowMs) history.removeFirst()
    }

    @Suppress("ReturnCount")
    private fun advance(s: Slowdown, fix: Fix, stepM: Double): BrakeEvent? {
        s.travelled += stepM
        s.worstAccuracy = max(s.worstAccuracy, fix.accuracyM)
        val heading = fix.headingDeg
        val turned = heading == null || abs(GeoMath.angleDiff(heading, s.headingDeg)) > rules.maxHeadingChangeDeg
        if (turned || fix.accuracyM > rules.maxAccuracyM || fix.speedKmh < rules.minLowKmh) return abandon()
        if (fix.speedKmh < s.low.speedKmh) {
            s.low = fix
            s.lowAtM = s.travelled
        }
        val vmin = s.low.speedKmh
        val deepEnough = vmin <= s.v0 * rules.maxRatio && s.v0 - vmin >= rules.minDropKmh
        return when {
            fix.speedKmh >= vmin + rules.recoverKmh -> if (deepEnough) finish(s, fix) else abandon()
            s.lowAtM > rules.maxDecelM || s.travelled - s.lowAtM > rules.maxRecoverM -> abandon()
            else -> null
        }
    }

    private fun finish(s: Slowdown, fix: Fix): BrakeEvent? {
        settle()
        if (s.lowAtM > rules.maxDecelM || nearKnownCamera(s.low.point)) return null
        return BrakeEvent(
            point = s.low.point,
            headingDeg = GeoMath.normalize(s.headingDeg).roundToInt() % FULL_CIRCLE,
            v0 = s.v0.roundToInt(),
            vmin = s.low.speedKmh.roundToInt(),
            v1 = fix.speedKmh.roundToInt(),
            accuracyM = s.worstAccuracy.roundToInt(),
        )
    }

    private fun abandon(): BrakeEvent? {
        settle()
        return null
    }

    /**
     * After a slowdown the entry speed must be measured afresh: otherwise the median of the
     * braking itself would look like a cruise and a half-finished slowdown could restart.
     */
    private fun settle() {
        event = null
        history.clear()
    }

    private class Slowdown(val v0: Double, val headingDeg: Double, start: Fix) {
        var low: Fix = start
        var lowAtM = 0.0
        var travelled = 0.0
        var worstAccuracy = start.accuracyM
    }

    private companion object {
        const val FULL_CIRCLE = 360
    }
}
