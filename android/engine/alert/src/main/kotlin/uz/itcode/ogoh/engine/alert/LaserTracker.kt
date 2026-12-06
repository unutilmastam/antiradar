package uz.itcode.ogoh.engine.alert

import uz.itcode.ogoh.core.model.ExternalSignal
import uz.itcode.ogoh.core.model.LaserAlert
import uz.itcode.ogoh.core.model.SignalKind

/**
 * Laser alerts (03 §6): no filter, no waiting for fixes. An alert starts with the first LASER
 * (or TEST) packet, lasts [holdMs] and every new packet extends it. NOISE (a constant lidar,
 * 08 §3.3) and RADAR (Rev B) do not alert.
 */
class LaserTracker(private val holdMs: Long = HOLD_MS) {
    private var current: LaserAlert? = null

    /** What a signal did: the caller starts the alarm sound only on [STARTED]. */
    enum class Update { STARTED, EXTENDED, IGNORED }

    fun onSignal(signal: ExternalSignal, nowMs: Long): Update {
        if (signal.kind != SignalKind.LASER && signal.kind != SignalKind.TEST) return Update.IGNORED
        val test = signal.kind == SignalKind.TEST
        val active = active(nowMs)
        return if (active == null) {
            current = LaserAlert(signal.sensor, nowMs, nowMs + holdMs, test)
            Update.STARTED
        } else {
            // A real packet during a test alert turns it into a real alert.
            current = active.copy(sensor = signal.sensor, untilMs = nowMs + holdMs, test = active.test && test)
            Update.EXTENDED
        }
    }

    /** The alert at [nowMs], or null once it has run out. */
    fun active(nowMs: Long): LaserAlert? {
        current = current?.takeIf { nowMs < it.untilMs }
        return current
    }

    fun reset() {
        current = null
    }

    companion object {
        const val HOLD_MS = 6_000L
    }
}
