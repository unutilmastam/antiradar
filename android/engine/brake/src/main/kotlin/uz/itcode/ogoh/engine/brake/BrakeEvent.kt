package uz.itcode.ogoh.engine.brake

import uz.itcode.ogoh.core.model.GeoPoint

/**
 * One slowdown worth reporting (docs/02-data-pipeline.md §5.1). [point] is where the speed
 * was lowest. Speeds are km/h, [accuracyM] the worst GPS accuracy during the event.
 */
data class BrakeEvent(
    val point: GeoPoint,
    val headingDeg: Int,
    val v0: Int,
    val vmin: Int,
    val v1: Int,
    val accuracyM: Int,
)
