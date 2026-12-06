package uz.itcode.ogoh.data.cameras

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import uz.itcode.ogoh.core.model.RegionInfo

class RegionCatalogTest {
    @Test
    fun `round trip, and broken lines are skipped`() {
        val regions = listOf(
            RegionInfo("UZ", 4120, 51234, 37.17, 55.99, 45.59, 73.15),
            RegionInfo("RU", 31870, 402311, 41.18, 19.6, 81.9, 180.0),
        )
        val text = RegionCatalog.encode(regions)

        assertEquals(regions, RegionCatalog.decode(text))
        assertEquals(regions.take(1), RegionCatalog.decode(text.lines().first() + "\nKZ;x;1;2;3;4;5\n"))
        assertEquals(emptyList<RegionInfo>(), RegionCatalog.decode(null))
    }
}
