package uz.itcode.ogoh.core.location

/**
 * 1D Kalman filter for speed (03 §1.2): process noise `q = 0.5` per second,
 * measurement noise `r = speedAccuracy²` or 1.0 when the receiver gives none.
 */
class SpeedKalman(private val q: Double = DEFAULT_Q) {
    private var estimate = 0.0
    private var variance = -1.0

    fun reset() {
        variance = -1.0
    }

    fun update(measuredMps: Double, speedAccuracyMps: Double?, dtSeconds: Double): Double {
        val r = speedAccuracyMps?.takeIf { it > 0 }?.let { it * it } ?: DEFAULT_R
        if (variance < 0) {
            estimate = measuredMps
            variance = r
            return estimate
        }
        variance += q * dtSeconds.coerceAtLeast(0.0)
        val gain = variance / (variance + r)
        estimate += gain * (measuredMps - estimate)
        variance *= 1 - gain
        return estimate.coerceAtLeast(0.0)
    }

    private companion object {
        const val DEFAULT_Q = 0.5
        const val DEFAULT_R = 1.0
    }
}
