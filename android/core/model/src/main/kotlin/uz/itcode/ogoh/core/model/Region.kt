package uz.itcode.ogoh.core.model

/** A country pack the server offers (docs/04-backend-api.md §3.2a). */
data class RegionInfo(
    /** ISO 3166-1 alpha-2, e.g. "UZ". */
    val code: String,
    val cameras: Int,
    /** Size of the gzip snapshot. */
    val bytes: Long,
    val south: Double,
    val west: Double,
    val north: Double,
    val east: Double,
) {
    /** Coarse: the box of the country, used only to mark "you are here". */
    operator fun contains(point: GeoPoint): Boolean = point.lat in south..north && point.lng in west..east

    companion object {
        /** Installed on first start, and what an app before country packs had. */
        const val DEFAULT = "UZ"

        /** Of several boxes holding [point], the smallest is the most likely country. */
        fun here(regions: List<RegionInfo>, point: GeoPoint?): String? = point?.let { p ->
            regions.filter { p in it }.minByOrNull { (it.north - it.south) * (it.east - it.west) }?.code
        }
    }
}

/** A pack stored on the phone; [version] null = chosen but not downloaded yet. */
data class InstalledPack(val code: String, val version: Long?, val cameras: Int, val syncedAtMs: Long?)
