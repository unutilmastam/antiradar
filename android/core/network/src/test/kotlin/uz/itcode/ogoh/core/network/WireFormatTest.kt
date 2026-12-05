package uz.itcode.ogoh.core.network

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import uz.itcode.ogoh.core.model.AvgSection
import uz.itcode.ogoh.core.model.CameraStatus
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.core.model.GeoPoint

class WireFormatTest {
    @Test
    fun `snapshot rows from the 04 example`() {
        val json = """
            {"version":18342,"generated_at":"2026-12-05T12:00:00Z",
             "cameras":[[10233,"SPEED_FIXED",38.27431,67.89712,215,70,0.92,"A",0],
                        [10234,"RED_LIGHT",38.1,67.2,null,null,0.4,"S",3],
                        [10235,"TELEPORT",38.1,67.2,null,null,0.4,"A",0],
                        [10236,"LANE",38.1]],
             "avg_sections":[[501,10240,10241,4820,70]]}
        """.trimIndent()
        val payload = WireFormat.snapshot(WireFormat.parseObject(json), "\"v18342\"")

        assertEquals(18342, payload.version)
        assertEquals(2, payload.cameras.size, "unknown type and short rows are skipped")
        val first = payload.cameras[0]
        assertEquals(CameraType.SPEED_FIXED, first.type)
        assertEquals(GeoPoint(38.27431, 67.89712), first.point)
        assertEquals(215, first.headingDeg)
        assertEquals(70, first.speedLimit)
        assertEquals(0.92f, first.confidence)
        val second = payload.cameras[1]
        assertEquals(CameraStatus.STALE, second.status)
        assertEquals(null, second.headingDeg)
        assertTrue(second.isHotspot && second.fromOsm)
        assertEquals(listOf(AvgSection(501, 10240, 10241, 4820, 70)), payload.avgSections)
        assertEquals("\"v18342\"", payload.etag)
    }

    @Test
    fun `delta with deletes and full_required`() {
        val delta = WireFormat.delta(
            WireFormat.parseObject(
                """{"version":9,"upserts":[],"deletes":[3,4],"full_required":true,"avg_sections":[]}""",
            ),
        )
        assertEquals(listOf(3, 4), delta.deletes)
        assertTrue(delta.fullRequired)
    }

    @Test
    fun `bad JSON is an ApiException`() {
        assertThrows<ApiException> { WireFormat.parseObject("<html>") }
        assertThrows<ApiException> { WireFormat.delta(WireFormat.parseObject("{}")) }
    }
}
