package uz.itcode.ogoh.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GeoCellTest {
    @Test
    fun `same formula as the server`() {
        // backend GeoTest: Geo::cell(41.311081, 69.240562) === 4131 * 100000 + 6924
        assertEquals(4131L * 100_000 + 6924, GeoCell.of(41.311081, 69.240562))
    }

    @Test
    fun `negative coordinates floor down`() {
        assertEquals(-1L * 100_000 + -1, GeoCell.of(-0.001, -0.001))
    }

    @Test
    fun `neighbourhood has nine distinct cells including the own cell`() {
        val p = GeoPoint(41.311081, 69.240562)
        val cells = GeoCell.around(p)
        assertEquals(9, cells.toSet().size)
        assertTrue(GeoCell.of(p) in cells)
        assertTrue(GeoCell.of(41.321081, 69.250562) in cells)
    }
}
