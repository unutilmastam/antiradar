package uz.itcode.ogoh.core.model

/**
 * A short-lived event from other drivers (docs/02-data-pipeline.md §4): a mobile radar or a
 * police post. Ids are separate from camera ids.
 *
 * @property expiresAtS server wall-clock time (epoch seconds) when the event disappears.
 */
data class LiveEvent(
    val id: Int,
    val type: CameraType,
    val point: GeoPoint,
    val headingDeg: Int?,
    val confirmations: Int,
    val expiresAtS: Long,
)

/** A reported object still waiting for votes: not in the snapshot, only asked about (02 §7). */
data class CandidateObject(val id: Int, val type: CameraType, val point: GeoPoint, val headingDeg: Int?)

/** What `/v1/live` returns around the driver (04 §3.4). */
data class LiveSnapshot(
    val events: List<LiveEvent>,
    val candidates: List<CandidateObject>,
    /** ACTIVE cameras this device is asked to re-check today. */
    val verifyIds: Set<Int>,
) {
    companion object {
        val Empty = LiveSnapshot(emptyList(), emptyList(), emptySet())
    }
}
