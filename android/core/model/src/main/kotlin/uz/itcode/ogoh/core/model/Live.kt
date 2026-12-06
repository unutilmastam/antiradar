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
) {
    /**
     * The alert engine and the map handle live events like cameras. Live ids are a separate
     * sequence on the server, so the camera id is negated to never collide with a real camera.
     */
    fun toCamera() = Camera(
        id = -id,
        type = type,
        point = point,
        headingDeg = headingDeg,
        speedLimit = null,
        confidence = 1f,
        status = CameraStatus.ACTIVE,
        flags = Camera.FLAG_LIVE,
    )
}

/** A reported object still waiting for votes: not in the snapshot, only asked about (02 §7). */
data class CandidateObject(val id: Int, val type: CameraType, val point: GeoPoint, val headingDeg: Int?)

/** What `/v1/live` returns around the driver (04 §3.4). */
data class LiveSnapshot(
    val events: List<LiveEvent>,
    val candidates: List<CandidateObject>,
    /** ACTIVE cameras this device is asked to re-check today. */
    val verifyIds: Set<Int>,
) {
    /** Drops events past their expiry, e.g. while offline between polls. */
    fun withoutExpired(nowS: Long): LiveSnapshot =
        if (events.all { it.expiresAtS > nowS }) this else copy(events = events.filter { it.expiresAtS > nowS })

    companion object {
        val Empty = LiveSnapshot(emptyList(), emptyList(), emptySet())
    }
}
