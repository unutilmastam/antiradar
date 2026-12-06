package uz.itcode.ogoh.data.cameras

import java.util.Locale
import uz.itcode.ogoh.core.model.RegionInfo

/**
 * The server's pack list as one line per pack, kept in Room so the packs screen shows sizes
 * without network: `code;cameras;bytes;south;west;north;east`. Broken lines are skipped.
 */
internal object RegionCatalog {
    private const val FIELDS = 7
    private const val CODE = 0
    private const val CAMERAS = 1
    private const val BYTES = 2
    private const val SOUTH = 3
    private const val WEST = 4
    private const val NORTH = 5
    private const val EAST = 6

    fun encode(regions: List<RegionInfo>): String = regions.joinToString("\n") {
        listOf(it.code, it.cameras, it.bytes, it.south, it.west, it.north, it.east)
            .joinToString(";") { value -> String.format(Locale.ROOT, "%s", value) }
    }

    fun decode(text: String?): List<RegionInfo> = text.orEmpty().lines().mapNotNull(::line)

    private fun line(line: String): RegionInfo? {
        val parts = line.split(";").takeIf { it.size == FIELDS } ?: return null
        val numbers = parts.drop(CAMERAS).mapNotNull { it.toDoubleOrNull() }.takeIf { it.size == FIELDS - CAMERAS }
        return numbers?.let { n ->
            RegionInfo(
                code = parts[CODE],
                cameras = n[CAMERAS - CAMERAS].toInt(),
                bytes = n[BYTES - CAMERAS].toLong(),
                south = n[SOUTH - CAMERAS],
                west = n[WEST - CAMERAS],
                north = n[NORTH - CAMERAS],
                east = n[EAST - CAMERAS],
            )
        }
    }
}
