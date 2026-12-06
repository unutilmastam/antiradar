package uz.itcode.ogoh.feature.map

import java.util.Locale
import uz.itcode.ogoh.core.designsystem.map.MapImages
import uz.itcode.ogoh.core.model.Camera
import uz.itcode.ogoh.core.model.CameraStatus
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.core.model.GeoPoint

/**
 * GeoJSON for the style's `cameras` and `user` sources. Written by hand: 10 000 cameras become
 * ~1 MB of text in a few milliseconds, without building an object per feature.
 */
object CameraGeoJson {
    private const val FEATURE_BYTES = 110

    fun cameras(cameras: List<Camera>): String {
        val out = StringBuilder(cameras.size * FEATURE_BYTES + HEADER.length)
        out.append(HEADER)
        cameras.forEachIndexed { i, camera ->
            if (i > 0) out.append(',')
            val icon = MapImages.markerId(
                camera.type,
                stale = camera.status == CameraStatus.STALE,
                live = camera.type == CameraType.MOBILE_RADAR,
            )
            out.append("{\"type\":\"Feature\",\"geometry\":")
            point(out, camera.point)
            out.append(",\"properties\":{\"id\":").append(camera.id).append(",\"icon\":\"").append(icon).append('"')
            camera.headingDeg?.let { out.append(",\"heading\":").append(it) }
            out.append("}}")
        }
        return out.append("]}").toString()
    }

    /** The user arrow; empty when there is no position yet. */
    fun user(point: GeoPoint?, headingDeg: Double?): String {
        if (point == null) return EMPTY
        val out = StringBuilder(HEADER).append("{\"type\":\"Feature\",\"geometry\":")
        point(out, point)
        out.append(",\"properties\":{")
        headingDeg?.let { out.append("\"heading\":").append(format(it)) }
        return out.append("}}]}").toString()
    }

    private fun point(out: StringBuilder, p: GeoPoint) {
        out.append(
            "{\"type\":\"Point\",\"coordinates\":[",
        ).append(format(p.lng)).append(',').append(format(p.lat)).append("]}")
    }

    /** 7 decimals ≈ 1 cm; Locale.US keeps the dot. */
    private fun format(value: Double): String = String.format(Locale.US, "%.7f", value)

    private const val HEADER = "{\"type\":\"FeatureCollection\",\"features\":["
    const val EMPTY = "{\"type\":\"FeatureCollection\",\"features\":[]}"
}
