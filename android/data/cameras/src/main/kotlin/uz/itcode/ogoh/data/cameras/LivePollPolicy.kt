package uz.itcode.ogoh.data.cameras

import uz.itcode.ogoh.core.model.GeoMath
import uz.itcode.ogoh.core.model.GeoPoint

/**
 * When to ask `/v1/live` while driving (01 §2.5 p.6): every 60 s, sooner after driving far from
 * the last query centre, never more often than the server allows (1 per 30 s) or than a 429
 * `Retry-After` says. Times are monotonic milliseconds.
 */
class LivePollPolicy(
    private val intervalMs: Long = 60_000,
    private val minIntervalMs: Long = 30_000,
    private val recentreM: Double = 10_000.0,
) {
    private var lastAtMs: Long? = null
    private var lastPoint: GeoPoint? = null
    private var notBeforeMs = Long.MIN_VALUE

    fun due(nowMs: Long, point: GeoPoint): Boolean {
        val at = lastAtMs ?: return nowMs >= notBeforeMs
        val since = nowMs - at
        val far = lastPoint?.let { GeoMath.distanceM(it, point) > recentreM } ?: true
        return nowMs >= notBeforeMs && (since >= intervalMs || since >= minIntervalMs && far)
    }

    /** A query was sent (whatever its result): the next one waits a full interval. */
    fun onAttempt(nowMs: Long, point: GeoPoint) {
        lastAtMs = nowMs
        lastPoint = point
    }

    fun onRateLimited(nowMs: Long, retryAfterS: Long?) {
        notBeforeMs = nowMs + (retryAfterS ?: minIntervalMs / MILLIS) * MILLIS
    }

    fun reset() {
        lastAtMs = null
        lastPoint = null
        notBeforeMs = Long.MIN_VALUE
    }

    private companion object {
        const val MILLIS = 1000L
    }
}
