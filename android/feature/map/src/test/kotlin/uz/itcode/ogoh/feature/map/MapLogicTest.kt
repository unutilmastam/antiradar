package uz.itcode.ogoh.feature.map

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import uz.itcode.ogoh.core.datastore.Map3dSetting
import uz.itcode.ogoh.core.model.Camera
import uz.itcode.ogoh.core.model.CameraStatus
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.core.model.GeoPoint

class MapLogicTest {
    private fun camera(
        id: Int = 7,
        type: CameraType = CameraType.SPEED_FIXED,
        heading: Int? = 90,
        confidence: Float = 0.9f,
        status: CameraStatus = CameraStatus.ACTIVE,
        flags: Int = 0,
    ) = Camera(id, type, GeoPoint(41.3, 69.25), heading, 60, confidence, status, flags)

    @Test
    fun `3D auto is on for phones and 64-bit head units only`() {
        assertTrue(Map3dPolicy.enabled(Map3dSetting.AUTO, isHeadUnit = false, is64Bit = false, isLowRam = true))
        assertTrue(Map3dPolicy.enabled(Map3dSetting.AUTO, isHeadUnit = true, is64Bit = true, isLowRam = false))
        assertFalse(Map3dPolicy.enabled(Map3dSetting.AUTO, isHeadUnit = true, is64Bit = false, isLowRam = false))
        assertFalse(Map3dPolicy.enabled(Map3dSetting.AUTO, isHeadUnit = true, is64Bit = true, isLowRam = true))
        assertTrue(Map3dPolicy.enabled(Map3dSetting.ON, isHeadUnit = true, is64Bit = false, isLowRam = true))
        assertFalse(Map3dPolicy.enabled(Map3dSetting.OFF, isHeadUnit = false, is64Bit = true, isLowRam = false))
    }

    @Test
    fun `camera features carry id, icon and heading`() {
        val json = CameraGeoJson.cameras(listOf(camera(), camera(id = 8, heading = null, status = CameraStatus.STALE)))
        assertTrue(json.startsWith("{\"type\":\"FeatureCollection\",\"features\":[{"))
        assertTrue(json.contains("\"coordinates\":[69.2500000,41.3000000]"))
        assertTrue(json.contains("\"id\":7,\"icon\":\"ogoh-cam-speed_fixed\",\"heading\":90}"))
        assertTrue(json.contains("\"id\":8,\"icon\":\"ogoh-cam-speed_fixed-stale\"}"))
        assertEquals(2, Regex("\"Feature\"").findAll(json).count())
    }

    @Test
    fun `mobile radar uses the live marker and empty lists stay valid`() {
        assertTrue(
            CameraGeoJson.cameras(
                listOf(camera(type = CameraType.MOBILE_RADAR)),
            ).contains("ogoh-cam-mobile_radar-live"),
        )
        assertEquals(CameraGeoJson.EMPTY, CameraGeoJson.cameras(emptyList()))
        assertEquals(CameraGeoJson.EMPTY, CameraGeoJson.user(null, null))
    }

    @Test
    fun `user point has a heading only when known`() {
        val json = CameraGeoJson.user(GeoPoint(41.0, 69.0), 45.5)
        assertTrue(json.contains("\"properties\":{\"heading\":45.5000000}"))
        assertTrue(CameraGeoJson.user(GeoPoint(41.0, 69.0), null).contains("\"properties\":{}"))
    }

    @Test
    fun `confidence levels and source`() {
        assertEquals(Confidence.HIGH, CameraDetails.of(camera(confidence = 0.85f)).confidence)
        assertEquals(Confidence.MEDIUM, CameraDetails.of(camera(confidence = 0.7f)).confidence)
        assertEquals(Confidence.LOW, CameraDetails.of(camera(confidence = 0.69f)).confidence)
        assertTrue(CameraDetails.of(camera(flags = Camera.FLAG_OSM)).fromOsm)
        assertTrue(CameraDetails.of(camera(status = CameraStatus.STALE)).stale)
    }

    @Test
    fun `verify buttons only below 5 km per h and the tile placeholder is replaced`() {
        assertTrue(MapUi(speedKmh = 4.9).canVerify)
        assertFalse(MapUi(speedKmh = 5.0).canVerify)
        assertEquals(
            "{\"url\":\"https://t/planet\"}",
            MapStyle.resolve("{\"url\":\"{{TILES_URL}}\"}", "https://t/planet"),
        )
    }
}
