package uz.itcode.ogoh.core.model

/** Distributed status (docs/04-backend-api.md §3.2): only these two reach the client. */
enum class CameraStatus(val wire: String) {
    ACTIVE("A"),
    STALE("S"),
    ;

    companion object {
        fun fromWire(value: String): CameraStatus? = entries.firstOrNull { it.wire == value }
    }
}

/**
 * A fixed object from the server database (docs/02-data-pipeline.md §1).
 *
 * @property headingDeg direction of traffic the camera watches, 0..359; `null` = both directions.
 * @property speedLimit km/h, `null` = unknown.
 */
data class Camera(
    val id: Int,
    val type: CameraType,
    val point: GeoPoint,
    val headingDeg: Int?,
    val speedLimit: Int?,
    val confidence: Float,
    val status: CameraStatus,
    val flags: Int,
) {
    val isHotspot: Boolean get() = flags and FLAG_HOTSPOT != 0
    val fromOsm: Boolean get() = flags and FLAG_OSM != 0

    /** A live event shown as a camera (see [LiveEvent.toCamera]). */
    val isLive: Boolean get() = flags and FLAG_LIVE != 0

    /** Server id of the live event, for votes; `null` for real cameras. */
    val liveEventId: Int? get() = if (isLive) -id else null

    companion object {
        const val FLAG_HOTSPOT = 1
        const val FLAG_OSM = 2
        const val FLAG_LOCKED = 4

        /** Client-only flag: never sent by the server. */
        const val FLAG_LIVE = 1 shl 30
    }
}

/** Average-speed section between two cameras (`avg_sections`). */
data class AvgSection(val id: Int, val startId: Int, val endId: Int, val lengthM: Int, val speedLimit: Int)

/** Grid cell shared with the server (docs/05-database.md §1): floor(lat*100)*100000 + floor(lng*100). */
object GeoCell {
    private const val CELLS_PER_DEGREE = 100
    private const val LAT_FACTOR = 100_000L

    fun of(lat: Double, lng: Double): Long = scaled(lat) * LAT_FACTOR + scaled(lng)

    fun of(point: GeoPoint): Long = of(point.lat, point.lng)

    /** The cell and its 8 neighbours (≈ 3.3 × 2.7 km around the point, 03 §2). */
    fun around(point: GeoPoint): LongArray {
        val lat = scaled(point.lat)
        val lng = scaled(point.lng)
        val result = LongArray(NEIGHBOURHOOD)
        var i = 0
        for (dLat in -1..1) {
            for (dLng in -1..1) {
                result[i++] = (lat + dLat) * LAT_FACTOR + lng + dLng
            }
        }
        return result
    }

    private fun scaled(value: Double): Long = kotlin.math.floor(value * CELLS_PER_DEGREE).toLong()

    private const val NEIGHBOURHOOD = 9
}
