package uz.itcode.ogoh.feature.settings

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import uz.itcode.ogoh.core.model.GeoPoint
import uz.itcode.ogoh.core.model.InstalledPack
import uz.itcode.ogoh.core.model.RegionInfo

class PacksUiTest {
    private val uz = RegionInfo("UZ", 4120, 51_234, 37.17, 55.99, 45.59, 73.15)
    private val ru = RegionInfo("RU", 31_870, 402_311, 41.18, 19.6, 81.9, 180.0)
    private val kz = RegionInfo("KZ", 900, 12_000, 40.56, 46.49, 55.45, 87.36)

    @Test
    fun `where the driver is first, then installed, then by size`() {
        val rows = PacksUi.from(
            catalog = listOf(uz, ru, kz),
            installed = listOf(InstalledPack("UZ", 10, 4100, 5)),
            busy = setOf("RU"),
            position = GeoPoint(51.17, 71.43),
        )

        assertEquals(listOf("KZ", "UZ", "RU"), rows.map { it.code })
        assertEquals(listOf(PackState.NOT_INSTALLED, PackState.INSTALLED, PackState.DOWNLOADING), rows.map { it.state })
        assertEquals(listOf(true, false, false), rows.map { it.here })
        assertEquals(4100, rows[1].cameras, "an installed pack shows what is on the phone")
        assertEquals(false, rows[1].removable, "the last pack stays")
    }

    @Test
    fun `an installed pack the server stopped listing can still be removed`() {
        val installed = listOf(
            InstalledPack("UZ", 10, 1, 5),
            InstalledPack("TM", 3, 7, 5),
            InstalledPack("KG", null, 0, null),
        )
        val rows = PacksUi.from(listOf(uz), installed, emptySet(), null)

        assertEquals(setOf("UZ", "TM", "KG"), rows.map { it.code }.toSet())
        assertEquals(PackState.WAITING, rows.first { it.code == "KG" }.state)
        assertEquals(true, rows.first { it.code == "TM" }.removable)
    }
}
