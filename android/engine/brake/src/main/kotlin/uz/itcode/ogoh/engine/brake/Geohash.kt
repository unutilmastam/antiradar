package uz.itcode.ogoh.engine.brake

import kotlin.math.floor

/** Geohash and 45° heading sectors, identical to the server's `Ogoh\Geo\Geohash` (02 §5.2). */
object Geohash {
    private const val ALPHABET = "0123456789bcdefghjkmnpqrstuvwxyz"
    private const val BITS_PER_CHAR = 5
    private const val SECTOR = 45.0
    private const val HALF_SECTOR = 22.5
    private const val FULL_CIRCLE = 360.0
    private const val MAX_LAT = 90.0
    private const val MAX_LNG = 180.0

    fun encode(lat: Double, lng: Double, precision: Int = 7): String {
        var latMin = -MAX_LAT
        var latMax = MAX_LAT
        var lngMin = -MAX_LNG
        var lngMax = MAX_LNG
        val hash = StringBuilder(precision)
        var bits = 0
        var value = 0
        var even = true
        while (hash.length < precision) {
            if (even) {
                val mid = (lngMin + lngMax) / 2
                value = value shl 1 or if (lng >= mid) 1 else 0
                if (lng >= mid) lngMin = mid else lngMax = mid
            } else {
                val mid = (latMin + latMax) / 2
                value = value shl 1 or if (lat >= mid) 1 else 0
                if (lat >= mid) latMin = mid else latMax = mid
            }
            even = !even
            if (++bits == BITS_PER_CHAR) {
                hash.append(ALPHABET[value])
                bits = 0
                value = 0
            }
        }
        return hash.toString()
    }

    /** 0..7, sector 0 = 337.5°..22.5°. */
    fun headingBucket(headingDeg: Double): Int {
        val normalized = ((headingDeg % FULL_CIRCLE) + FULL_CIRCLE) % FULL_CIRCLE
        return floor(((normalized + HALF_SECTOR) % FULL_CIRCLE) / SECTOR).toInt()
    }
}
