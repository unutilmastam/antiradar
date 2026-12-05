package uz.itcode.ogoh.core.model

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Small-distance geometry (03 §2: equirectangular below 5 km, haversine only as a reference). */
object GeoMath {
    const val EARTH_RADIUS_M = 6_371_008.8
    private const val DEG = PI / 180.0
    private const val FULL_CIRCLE = 360.0
    private const val HALF_CIRCLE = 180.0

    /** Equirectangular distance in meters; error < 0.1% below 5 km. */
    fun distanceM(a: GeoPoint, b: GeoPoint): Double {
        val x = (b.lng - a.lng) * DEG * cos((a.lat + b.lat) / 2 * DEG)
        val y = (b.lat - a.lat) * DEG
        return sqrt(x * x + y * y) * EARTH_RADIUS_M
    }

    /** Great-circle distance; used by tests to check [distanceM]. */
    fun haversineM(a: GeoPoint, b: GeoPoint): Double {
        val dLat = (b.lat - a.lat) * DEG
        val dLng = (b.lng - a.lng) * DEG
        val h = sin(dLat / 2).let { it * it } +
            cos(a.lat * DEG) * cos(b.lat * DEG) * sin(dLng / 2).let { it * it }
        return 2 * EARTH_RADIUS_M * asin(sqrt(h))
    }

    /** Initial bearing a → b, 0..360 degrees (0 = north, clockwise). */
    fun bearingDeg(a: GeoPoint, b: GeoPoint): Double {
        val x = (b.lng - a.lng) * DEG * cos((a.lat + b.lat) / 2 * DEG)
        val y = (b.lat - a.lat) * DEG
        return normalize(atan2(x, y) / DEG)
    }

    /** Point at [distanceM] meters from [from] along [bearingDeg] (flat approximation). */
    fun offset(from: GeoPoint, bearingDeg: Double, distanceM: Double): GeoPoint {
        val angle = bearingDeg * DEG
        val dLat = distanceM * cos(angle) / EARTH_RADIUS_M / DEG
        val dLng = distanceM * sin(angle) / (EARTH_RADIUS_M * cos(from.lat * DEG)) / DEG
        return GeoPoint(from.lat + dLat, from.lng + dLng)
    }

    /** Signed difference b − a in −180..180 degrees. */
    fun angleDiff(a: Double, b: Double): Double {
        var d = (b - a) % FULL_CIRCLE
        if (d > HALF_CIRCLE) d -= FULL_CIRCLE
        if (d < -HALF_CIRCLE) d += FULL_CIRCLE
        return d
    }

    fun normalize(deg: Double): Double = ((deg % FULL_CIRCLE) + FULL_CIRCLE) % FULL_CIRCLE
}
