package uz.itcode.ogoh.feature.map

import android.graphics.PointF
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Point
import uz.itcode.ogoh.core.model.GeoPoint

/** What a tap on the map hit. */
internal sealed interface MapHit {
    data class Marker(val cameraId: Int) : MapHit

    data class Cluster(val point: GeoPoint) : MapHit
}

/** Thin wrapper over one loaded MapLibre style; called from the main thread only. */
internal class MapController(private val map: MapLibreMap, private val style: Style) {
    private var tilt = 0.0

    fun setCameras(json: String) {
        style.getSourceAs<GeoJsonSource>(MapStyle.SOURCE_CAMERAS)?.setGeoJson(json)
    }

    fun setUser(json: String) {
        style.getSourceAs<GeoJsonSource>(MapStyle.SOURCE_USER)?.setGeoJson(json)
    }

    /** 3D buildings and the follow tilt go together (07 §7). */
    fun setThreeD(enabled: Boolean) {
        tilt = if (enabled) FOLLOW_TILT else 0.0
        val visibility = if (enabled) Property.VISIBLE else Property.NONE
        style.getLayer(MapStyle.LAYER_BUILDINGS)?.setProperties(PropertyFactory.visibility(visibility))
    }

    /** "Kuzatish": the car in view, map turned to the heading. */
    fun follow(point: GeoPoint, headingDeg: Double?, animate: Boolean) {
        val current = map.cameraPosition
        val position = CameraPosition.Builder()
            .target(LatLng(point.lat, point.lng))
            .zoom(if (animate) current.zoom.coerceAtLeast(MIN_FOLLOW_ZOOM) else FOLLOW_ZOOM)
            .bearing(headingDeg ?: current.bearing)
            .tilt(tilt)
            .build()
        val update = CameraUpdateFactory.newCameraPosition(position)
        if (animate) map.easeCamera(update, FOLLOW_MS) else map.moveCamera(update)
    }

    fun showOverview(point: GeoPoint) {
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(point.lat, point.lng), OVERVIEW_ZOOM))
    }

    fun zoomBy(delta: Double) {
        map.animateCamera(CameraUpdateFactory.zoomBy(delta), ZOOM_MS)
    }

    fun zoomInto(point: GeoPoint) {
        val zoom = map.cameraPosition.zoom + CLUSTER_ZOOM_STEP
        map.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(point.lat, point.lng), zoom), ZOOM_MS)
    }

    fun hitAt(latLng: LatLng): MapHit? {
        val screen: PointF = map.projection.toScreenLocation(latLng)
        val feature = map.queryRenderedFeatures(screen, MapStyle.LAYER_CLUSTER, MapStyle.LAYER_MARKER).firstOrNull()
            ?: return null
        val point = feature.geometry() as? Point
        return when {
            feature.hasProperty(PROP_ID) -> MapHit.Marker(feature.getNumberProperty(PROP_ID).toInt())
            point != null -> MapHit.Cluster(GeoPoint(point.latitude(), point.longitude()))
            else -> null
        }
    }

    companion object {
        const val FOLLOW_ZOOM = 16.0
        const val MIN_FOLLOW_ZOOM = 13.0
        const val OVERVIEW_ZOOM = 11.0
        const val FOLLOW_TILT = 50.0
        const val FOLLOW_MS = 900
        const val ZOOM_MS = 250
        const val CLUSTER_ZOOM_STEP = 2.0
        private const val PROP_ID = "id"

        /** Tashkent, until the first fix. */
        val DefaultCenter = GeoPoint(41.3111, 69.2797)
    }
}
