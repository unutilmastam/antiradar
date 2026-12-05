package uz.itcode.ogoh.feature.map

import uz.itcode.ogoh.core.model.Camera
import uz.itcode.ogoh.core.model.CameraStatus

/** "Ishonch: yuqori / o'rta / past" (07 §7): conf ≥ 0.85 / ≥ 0.7 / below. */
enum class Confidence { HIGH, MEDIUM, LOW }

/** What the marker sheet shows about one camera. */
data class CameraDetails(val camera: Camera, val confidence: Confidence, val fromOsm: Boolean, val stale: Boolean) {
    companion object {
        private const val HIGH = 0.85f
        private const val MEDIUM = 0.7f

        fun of(camera: Camera) = CameraDetails(
            camera = camera,
            confidence = when {
                camera.confidence >= HIGH -> Confidence.HIGH
                camera.confidence >= MEDIUM -> Confidence.MEDIUM
                else -> Confidence.LOW
            },
            fromOsm = camera.fromOsm,
            stale = camera.status == CameraStatus.STALE,
        )
    }
}
