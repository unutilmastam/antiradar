package uz.itcode.ogoh.engine.alert

import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import uz.itcode.ogoh.core.model.AvgSection
import uz.itcode.ogoh.core.model.Camera
import uz.itcode.ogoh.core.model.GeoCell
import uz.itcode.ogoh.core.model.GeoMath
import uz.itcode.ogoh.core.model.GeoPoint
import uz.itcode.ogoh.core.model.LiveEvent

/**
 * Immutable in-memory camera grid (docs/03-alert-engine.md §2). Built once per sync and swapped
 * atomically; queries never lock. Cells are 0.01° × 0.01°, keyed like the server `cell` column.
 */
class CameraIndex private constructor(
    private val cameras: Array<Camera>,
    private val cells: Map<Long, IntArray>,
    private val byId: Map<Int, Camera>,
    val avgSections: List<AvgSection>,
    /** Server version this index was built from; 0 = nothing synced yet. */
    val version: Long,
) {
    val size: Int get() = cameras.size

    operator fun get(id: Int): Camera? = byId[id]

    /** Cameras from the server database, without live events. */
    val fixedCount: Int = cameras.count { !it.isLive }

    /**
     * The same cameras with [events] as the live layer, replacing earlier live events
     * (02 §4). Cheap enough for once a minute: one pass over the array.
     */
    fun withLive(events: List<LiveEvent>): CameraIndex =
        build(cameras.filterNot { it.isLive } + events.map { it.toCamera() }, avgSections, version)

    /** Every camera, for the map layer. Read-only view, no copy. */
    val all: List<Camera> get() = cameras.asList()

    /** Cameras in the cell of [point] and its 8 neighbours, unsorted. */
    fun near(point: GeoPoint): List<Camera> {
        val result = ArrayList<Camera>()
        for (cell in GeoCell.around(point)) {
            cells[cell]?.forEach { result += cameras[it] }
        }
        return result
    }

    /**
     * Calls [action] for every camera in the cells that cover a circle of [radiusM] around [point]
     * (a square of cells, so some cameras are farther than [radiusM]). No allocation per call;
     * the alert engine runs this on every fix.
     */
    inline fun forEachAround(point: GeoPoint, radiusM: Double, action: (Camera) -> Unit) {
        val latCells = ceil(radiusM / CELL_M).toInt()
        val lngCells = ceil(radiusM / (CELL_M * cos(Math.toRadians(point.lat)))).toInt()
        val centerLat = floor(point.lat * CELLS_PER_DEGREE).toLong()
        val centerLng = floor(point.lng * CELLS_PER_DEGREE).toLong()
        for (dLat in -latCells..latCells) {
            for (dLng in -lngCells..lngCells) {
                val ids = cellAt((centerLat + dLat) * LAT_FACTOR + centerLng + dLng) ?: continue
                for (i in ids) action(cameraAt(i))
            }
        }
    }

    @PublishedApi
    internal fun cellAt(key: Long): IntArray? = cells[key]

    @PublishedApi
    internal fun cameraAt(i: Int): Camera = cameras[i]

    /** Cameras within [radiusM] of [point], nearest first. [radiusM] must stay below ~1 km (one cell). */
    fun within(point: GeoPoint, radiusM: Double): List<Pair<Camera, Double>> = near(point)
        .map { it to GeoMath.distanceM(point, it.point) }
        .filter { it.second <= radiusM }
        .sortedBy { it.second }

    companion object {
        @PublishedApi
        internal const val CELL_M = 1_111.95

        @PublishedApi
        internal const val CELLS_PER_DEGREE = 100

        @PublishedApi
        internal const val LAT_FACTOR = 100_000L

        val Empty = build(emptyList(), emptyList(), version = 0)

        fun build(cameras: List<Camera>, avgSections: List<AvgSection>, version: Long): CameraIndex {
            val array = cameras.toTypedArray()
            val grouped = HashMap<Long, MutableList<Int>>()
            array.forEachIndexed { i, camera ->
                grouped.getOrPut(GeoCell.of(camera.point)) { ArrayList(2) } += i
            }
            val cells = HashMap<Long, IntArray>(grouped.size * 2)
            grouped.forEach { (cell, list) -> cells[cell] = list.toIntArray() }
            return CameraIndex(array, cells, cameras.associateBy { it.id }, avgSections, version)
        }
    }
}
