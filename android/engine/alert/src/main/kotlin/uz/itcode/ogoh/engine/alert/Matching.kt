package uz.itcode.ogoh.engine.alert

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import uz.itcode.ogoh.core.model.Camera
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.core.model.GeoMath
import uz.itcode.ogoh.core.model.GeoPoint

/**
 * Position of a camera relative to the car (03 §3): [along] ahead on the heading, [cross] to the
 * side, [bearingDiff] = |Δ| between heading and the direction to the camera, [cameraDiff] =
 * |angle between heading and the direction the camera watches|, `null` for two-way cameras.
 */
internal class Relative(
    val distance: Double,
    val along: Double,
    val cross: Double,
    val bearingDiff: Double,
    val cameraDiff: Double?,
) {
    companion object {
        private const val RAD = Math.PI / 180.0

        fun of(car: GeoPoint, headingDeg: Double, camera: Camera): Relative =
            of(car, headingDeg, camera.point, camera.headingDeg)

        fun of(car: GeoPoint, headingDeg: Double, point: GeoPoint, watchesDeg: Int?): Relative {
            val distance = GeoMath.distanceM(car, point)
            val delta = GeoMath.angleDiff(headingDeg, GeoMath.bearingDeg(car, point))
            val cameraDiff = watchesDeg?.let { abs(GeoMath.angleDiff(it.toDouble(), headingDeg)) }
            return Relative(
                distance = distance,
                along = distance * cos(delta * RAD),
                cross = abs(distance * sin(delta * RAD)),
                bearingDiff = abs(delta),
                cameraDiff = cameraDiff,
            )
        }
    }
}

/** The five start conditions (03 §3.2) and the relaxed keep conditions (03 §3.3). */
internal class Matcher(private val config: AlertConfig) {
    /** L = clamp(v · 25 s, 300 m, 1200 m). */
    fun lookAhead(speedMps: Double): Double =
        (speedMps * config.lookAheadSeconds).coerceIn(config.minLookAheadM, config.maxLookAheadM)

    /** L for a camera type: some types are announced earlier (03 §3.1). */
    fun reach(type: CameraType, lookAhead: Double): Double = when (type) {
        CameraType.AVG_START, CameraType.POLICE_POST -> lookAhead + config.earlyExtraM
        CameraType.MOBILE_RADAR -> lookAhead + config.mobileExtraM
        else -> lookAhead
    }

    /** Widest search radius any type can need at this speed. */
    fun searchRadius(lookAhead: Double): Double = lookAhead + config.earlyExtraM + config.groupGapM

    /** Conditions 2–4: the camera is on this road and watches this direction. */
    fun onRoad(rel: Relative, speedKmh: Double): Boolean {
        val maxCross = if (speedKmh > config.highwayKmh) config.crossHighwayM else config.crossCityM
        val cameraOk = rel.cameraDiff == null || rel.cameraDiff <= config.cameraHeadingTolDeg
        val bearingOk = rel.distance <= config.bearingCheckFromM || rel.bearingDiff <= config.bearingTolDeg
        return rel.cross <= maxCross && cameraOk && bearingOk
    }

    /** All start conditions except "moving" (the engine checks speed once per fix). */
    fun starts(rel: Relative, speedKmh: Double, reach: Double): Boolean =
        rel.along > -config.behindToleranceM && rel.along <= reach && onRoad(rel, speedKmh)

    /** Keep conditions of a started alert. */
    fun keeps(rel: Relative): Boolean {
        val cameraOk = rel.cameraDiff == null || rel.cameraDiff <= config.keepAngleDeg
        val bearingOk = rel.distance <= config.bearingCheckFromM || rel.bearingDiff <= config.keepAngleDeg
        return rel.cross <= config.keepCrossM && cameraOk && bearingOk
    }

    fun nearAt(speedMps: Double): Double = maxOf(config.nearMinM, speedMps * config.nearSeconds)
}
