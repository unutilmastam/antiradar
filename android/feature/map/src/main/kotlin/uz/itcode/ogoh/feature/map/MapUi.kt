package uz.itcode.ogoh.feature.map

import uz.itcode.ogoh.core.model.Camera
import uz.itcode.ogoh.core.model.GeoPoint

/**
 * What the map shows. [camerasVersion] changes when the database changes; the camera layer is
 * rebuilt only then, not on every fix.
 */
data class MapUi(
    val cameras: List<Camera> = emptyList(),
    val camerasVersion: Long = 0,
    val position: GeoPoint? = null,
    val headingDeg: Double? = null,
    val speedKmh: Double = 0.0,
) {
    /** Bor / Yo'q are offered only when the car (almost) stands (07 §7). */
    val canVerify: Boolean get() = speedKmh < VERIFY_MAX_KMH

    private companion object {
        const val VERIFY_MAX_KMH = 5.0
    }
}
