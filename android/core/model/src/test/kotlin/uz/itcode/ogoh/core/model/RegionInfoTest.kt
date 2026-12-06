package uz.itcode.ogoh.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class RegionInfoTest {
    private val uz = RegionInfo("UZ", 10, 100, 37.17, 55.99, 45.59, 73.15)
    private val kz = RegionInfo("KZ", 10, 100, 40.56, 46.49, 55.45, 87.36)
    private val ru = RegionInfo("RU", 10, 100, 41.18, 19.6, 81.9, 180.0)

    @Test
    fun `the smallest box holding the point wins`() {
        val all = listOf(ru, kz, uz)
        assertEquals("UZ", RegionInfo.here(all, GeoPoint(41.31, 69.24)))
        assertEquals("KZ", RegionInfo.here(all, GeoPoint(51.17, 71.43)))
        assertEquals("RU", RegionInfo.here(all, GeoPoint(55.75, 37.62)))
        assertNull(RegionInfo.here(all, GeoPoint(0.0, 0.0)))
        assertNull(RegionInfo.here(all, null))
    }
}
