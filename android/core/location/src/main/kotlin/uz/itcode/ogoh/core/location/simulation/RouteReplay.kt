package uz.itcode.ogoh.core.location.simulation

import uz.itcode.ogoh.core.location.LocationEngine
import uz.itcode.ogoh.core.location.RawLocation
import uz.itcode.ogoh.core.model.LocationState

/**
 * Plays a recorded route through a [LocationEngine] on a virtual clock, the way the device would
 * see it: every point arrives [latencyMs] after its timestamp, and a 1 s tick runs in between
 * (so tunnels produce dead-reckoning and LOST states).
 *
 * @property startMs virtual monotonic time of the first point.
 */
class RouteReplay(
    private val points: List<RawLocation>,
    private val startMs: Long = DEFAULT_START_MS,
    private val latencyMs: Long = DEFAULT_LATENCY_MS,
    private val tickMs: Long = DEFAULT_TICK_MS,
) {
    /** Virtual time when the replay ends. */
    val endMs: Long get() = startMs + (points.lastOrNull()?.timeMs ?: 0) + tickMs

    /** Ordered steps of the replay; [Step.nowMs] is the virtual monotonic clock. */
    fun steps(): Sequence<Step> = sequence {
        var next = 0
        var tick = startMs + tickMs / 2
        while (next < points.size || tick <= endMs) {
            val point = points.getOrNull(next)
            val pointAt = point?.let { startMs + it.timeMs + latencyMs }
            if (point != null && pointAt != null && pointAt <= tick) {
                yield(Step(pointAt, point.copy(timeMs = startMs + point.timeMs)))
                next++
            } else {
                yield(Step(tick, null))
                tick += tickMs
            }
        }
    }

    /** Runs the whole route through [engine] and calls [onState] after every step. */
    fun run(engine: LocationEngine = LocationEngine(), onState: (nowMs: Long, LocationState) -> Unit) {
        for (step in steps()) {
            val raw = step.location
            onState(step.nowMs, if (raw == null) engine.onTick(step.nowMs) else engine.onLocation(raw, step.nowMs))
        }
    }

    /** A point arriving ([location] set, time already shifted to the virtual clock) or a tick. */
    data class Step(val nowMs: Long, val location: RawLocation?)

    companion object {
        const val DEFAULT_START_MS = 1_000_000L
        const val DEFAULT_LATENCY_MS = 100L
        const val DEFAULT_TICK_MS = 1_000L
    }
}
