package uz.itcode.ogoh.core.model

import kotlin.math.abs
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GeoMathTest {
    private val tashkent = GeoPoint(41.311081, 69.240562)

    @Test
    fun `equirectangular is within 0_1 percent of haversine below 5 km`() {
        for (bearing in 0 until 360 step 15) {
            for (d in listOf(10.0, 300.0, 1200.0, 4900.0)) {
                val b = GeoMath.offset(tashkent, bearing.toDouble(), d)
                val flat = GeoMath.distanceM(tashkent, b)
                val sphere = GeoMath.haversineM(tashkent, b)
                assertTrue(abs(flat - sphere) / sphere < 0.001, "bearing $bearing d $d: $flat vs $sphere")
            }
        }
    }

    @Test
    fun `offset then distance and bearing round trip`() {
        val b = GeoMath.offset(tashkent, 45.0, 1000.0)
        assertEquals(1000.0, GeoMath.distanceM(tashkent, b), 1.0)
        assertEquals(45.0, GeoMath.bearingDeg(tashkent, b), 0.1)
    }

    @Test
    fun `angle difference wraps`() {
        assertEquals(20.0, GeoMath.angleDiff(350.0, 10.0), 1e-9)
        assertEquals(-20.0, GeoMath.angleDiff(10.0, 350.0), 1e-9)
        assertEquals(180.0, abs(GeoMath.angleDiff(0.0, 180.0)), 1e-9)
    }

    @Test
    fun `normalize keeps 0 to 360`() {
        assertEquals(350.0, GeoMath.normalize(-10.0), 1e-9)
        assertEquals(10.0, GeoMath.normalize(370.0), 1e-9)
    }
}
