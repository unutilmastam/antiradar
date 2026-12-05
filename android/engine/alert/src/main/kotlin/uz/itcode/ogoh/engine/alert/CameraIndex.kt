package uz.itcode.ogoh.engine.alert

import uz.itcode.ogoh.core.model.AvgSection
import uz.itcode.ogoh.core.model.Camera
import uz.itcode.ogoh.core.model.GeoCell
import uz.itcode.ogoh.core.model.GeoMath
import uz.itcode.ogoh.core.model.GeoPoint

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

    /** Cameras in the cell of [point] and its 8 neighbours, unsorted. */
    fun near(point: GeoPoint): List<Camera> {
        val result = ArrayList<Camera>()
        for (cell in GeoCell.around(point)) {
            cells[cell]?.forEach { result += cameras[it] }
        }
        return result
    }

    /** Cameras within [radiusM] of [point], nearest first. [radiusM] must stay below ~1 km (one cell). */
    fun within(point: GeoPoint, radiusM: Double): List<Pair<Camera, Double>> = near(point)
        .map { it to GeoMath.distanceM(point, it.point) }
        .filter { it.second <= radiusM }
        .sortedBy { it.second }

    companion object {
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
