package uz.itcode.ogoh.engine.brake

import uz.itcode.ogoh.core.model.Fix
import uz.itcode.ogoh.core.model.GeoMath

/**
 * Counts passes for the braking ratio (02 §5.2): every 50 m driven adds one to
 * `geohash7:heading_bucket`, each cell at most once per stretch of road, so a car standing at
 * a light is one pass, not twenty. Only counts leave the device — no times, no order.
 */
class PassCounter(private val stepM: Double = 50.0) {
    private val counts = HashMap<String, Int>()
    private var anchor: Fix? = null
    private var lastKey: String? = null

    fun onFix(fix: Fix) {
        val heading = fix.headingDeg
        if (fix.isPredicted || heading == null) return
        val from = anchor
        if (from != null && GeoMath.distanceM(from.point, fix.point) < stepM) return
        anchor = fix
        val key = Geohash.encode(fix.point.lat, fix.point.lng) + ":" + Geohash.headingBucket(heading)
        if (key != lastKey) {
            counts[key] = (counts[key] ?: 0) + 1
            lastKey = key
        }
    }

    /** Counts so far; the caller sends them and calls [clear]. */
    fun snapshot(): Map<String, Int> = HashMap(counts)

    fun clear() {
        counts.clear()
    }

    /** A new trip: the next fix starts a new stretch. */
    fun breakTrip() {
        anchor = null
        lastKey = null
    }
}
