package uz.itcode.ogoh.engine.alert

import uz.itcode.ogoh.core.model.AlertEvent
import uz.itcode.ogoh.core.model.AverageSpeedState
import uz.itcode.ogoh.core.model.AvgSection
import uz.itcode.ogoh.core.model.Camera
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.core.model.Fix
import uz.itcode.ogoh.core.model.GeoMath
import uz.itcode.ogoh.core.model.GeoPoint

/**
 * Average-speed section in progress (docs/03-alert-engine.md §5). Starts when the AVG_START
 * camera of a known section is passed; ends at its AVG_END, after driving 1.3 × the length
 * (another road) or after 60 minutes.
 */
class AverageSpeedTracker(private val config: AverageConfig = AverageConfig(), private val toleranceKmh: Int = 0) {
    private var session: Session? = null

    val state: AverageSpeedState? get() = session?.state()

    fun reset() {
        session = null
    }

    /** Called by the engine when a camera alert reaches PASSED. */
    fun onPassed(camera: Camera, fix: Fix, sections: List<AvgSection>, events: MutableList<AlertEvent>) {
        val current = session
        when {
            camera.type == CameraType.AVG_START -> sections.firstOrNull { it.startId == camera.id }?.let {
                session = Session(it, fix.timeMs, fix.point)
                events += AlertEvent.AverageStarted(camera.id, it.id)
            }
            camera.type == CameraType.AVG_END && current != null && current.section.endId == camera.id -> {
                session = null
                events += AlertEvent.AverageEnded(camera.id, current.section.id)
            }
        }
    }

    fun onFix(fix: Fix, events: MutableList<AlertEvent>) {
        val current = session ?: return
        current.driven += GeoMath.distanceM(current.last, fix.point)
        current.last = fix.point
        current.nowMs = fix.timeMs
        val section = current.section
        if (current.driven > section.lengthM * config.leftSectionFactor ||
            current.elapsedMs() > config.maxDurationMs
        ) {
            session = null
            events += AlertEvent.AverageEnded(section.endId, section.id)
            return
        }
        val average = current.averageKmh()
        if (!current.overAnnounced && average != null && average > section.speedLimit + toleranceKmh) {
            current.overAnnounced = true
            events += AlertEvent.AverageOver(section.startId, section.id)
        }
    }

    private inner class Session(val section: AvgSection, val startMs: Long, var last: GeoPoint) {
        var driven = 0.0
        var nowMs = startMs
        var overAnnounced = false

        fun elapsedMs(): Long = nowMs - startMs

        fun averageKmh(): Double? {
            val elapsed = elapsedMs()
            if (elapsed < config.minElapsedMs) return null
            return driven / (elapsed / MS_PER_S) * Fix.MPS_TO_KMH
        }

        fun state(): AverageSpeedState {
            val length = section.lengthM.toDouble()
            val remaining = (length - driven).coerceAtLeast(0.0)
            val limitMps = section.speedLimit / Fix.MPS_TO_KMH
            val timeLeftS = length / limitMps - elapsedMs() / MS_PER_S
            val allowedMps = if (timeLeftS > 0) remaining / timeLeftS else null
            val allowed = allowedMps?.let { minOf(it * Fix.MPS_TO_KMH, config.maxAllowedKmh) }
            return AverageSpeedState(
                sectionId = section.id,
                speedLimit = section.speedLimit,
                averageKmh = averageKmh(),
                remainingM = remaining,
                allowedKmh = allowed,
                exceeded = allowed == null,
                progress = (driven / length).coerceIn(0.0, 1.0).toFloat(),
            )
        }
    }

    private companion object {
        const val MS_PER_S = 1000.0
    }
}
