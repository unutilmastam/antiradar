package uz.itcode.ogoh.engine.alert

import uz.itcode.ogoh.core.model.AlertEvent
import uz.itcode.ogoh.core.model.AlertFrame
import uz.itcode.ogoh.core.model.Camera
import uz.itcode.ogoh.core.model.CameraStatus
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.core.model.Fix
import uz.itcode.ogoh.core.model.GeoMath
import uz.itcode.ogoh.core.model.GeoPoint
import uz.itcode.ogoh.core.model.GpsStatus
import uz.itcode.ogoh.core.model.LocationState

/** Test helper: drives a straight line at 1 Hz and records what the engine says. */
internal class Drive(val engine: AlertEngine, val index: CameraIndex, var position: GeoPoint = ORIGIN) {
    var timeMs = 1_000_000L
    val events = ArrayList<AlertEvent>()
    var frame: AlertFrame = AlertFrame.Idle

    fun go(headingDeg: Double, kmh: Double, seconds: Int): Drive {
        repeat(seconds) {
            position = GeoMath.offset(position, headingDeg, kmh / Fix.MPS_TO_KMH)
            timeMs += 1_000
            fix(headingDeg, kmh)
        }
        return this
    }

    fun fix(headingDeg: Double?, kmh: Double, status: GpsStatus = GpsStatus.OK) {
        val fix = Fix(position, kmh / Fix.MPS_TO_KMH, headingDeg, accuracyM = 5.0, timeMs = timeMs)
        frame = engine.update(LocationState(status, fix), timeMs, index)
        events += frame.events
    }

    fun lost(seconds: Int) {
        repeat(seconds) {
            timeMs += 1_000
            frame = engine.update(LocationState(GpsStatus.LOST, null), timeMs, index)
            events += frame.events
        }
    }

    inline fun <reified T : AlertEvent> count(): Int = events.count { it is T }

    companion object {
        val ORIGIN = GeoPoint(41.27, 69.15)

        fun camera(
            id: Int,
            point: GeoPoint,
            heading: Int? = 90,
            limit: Int? = 70,
            type: CameraType = CameraType.SPEED_FIXED,
        ) = Camera(id, type, point, heading, limit, 0.9f, CameraStatus.ACTIVE, 0)

        fun ahead(meters: Double, side: Double = 0.0): GeoPoint {
            val onRoad = GeoMath.offset(ORIGIN, 90.0, meters)
            return if (side == 0.0) onRoad else GeoMath.offset(onRoad, 0.0, side)
        }
    }
}
