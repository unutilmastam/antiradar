package uz.itcode.ogoh.service.drive

import uz.itcode.ogoh.core.model.CameraStatus
import uz.itcode.ogoh.core.model.Fix
import uz.itcode.ogoh.core.model.GeoPoint
import uz.itcode.ogoh.data.reports.BrakeSample
import uz.itcode.ogoh.data.reports.TelemetryRepository
import uz.itcode.ogoh.engine.alert.CameraIndex
import uz.itcode.ogoh.engine.brake.BrakeDetector
import uz.itcode.ogoh.engine.brake.BrakeRules
import uz.itcode.ogoh.engine.brake.PassCounter

/**
 * Passive detection during a drive (02 §5): braking events go to the outbox as they happen,
 * pass counts at the end of the trip. Same thread as the drive pipeline.
 */
internal class PassiveRecorder(private val telemetry: TelemetryRepository, nearKnownCamera: (GeoPoint) -> Boolean) {
    private val detector = BrakeDetector(BrakeRules(), nearKnownCamera)
    private val passes = PassCounter()

    fun onFix(fix: Fix) {
        passes.onFix(fix)
        detector.onFix(fix)?.let { e ->
            telemetry.recordBrake(
                BrakeSample(e.point.lat, e.point.lng, e.headingDeg, e.v0, e.vmin, e.v1, e.accuracyM),
            )
        }
    }

    /** Sends the trip's pass counts (unless telemetry is off) and starts afresh. */
    fun endTrip(send: Boolean) {
        if (send) telemetry.recordPasses(passes.snapshot())
        passes.clear()
        passes.breakTrip()
        detector.reset()
    }
}

/** A known ACTIVE camera within 120 m: slowdowns there are not reported (02 §5.1). */
internal fun CameraIndex.hasActiveCameraNear(point: GeoPoint, radiusM: Double = BrakeRules().knownCameraM): Boolean =
    within(point, radiusM).any { (camera, _) -> !camera.isLive && camera.status == CameraStatus.ACTIVE }
