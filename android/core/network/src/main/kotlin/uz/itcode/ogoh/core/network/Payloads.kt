package uz.itcode.ogoh.core.network

import uz.itcode.ogoh.core.model.AvgSection
import uz.itcode.ogoh.core.model.Camera

data class SnapshotPayload(
    val version: Long,
    val cameras: List<Camera>,
    val avgSections: List<AvgSection>,
    val etag: String?,
)

sealed interface SnapshotResult {
    data object NotModified : SnapshotResult

    data class Data(val payload: SnapshotPayload) : SnapshotResult
}

data class DeltaPayload(
    val version: Long,
    val upserts: List<Camera>,
    val deletes: List<Int>,
    val fullRequired: Boolean,
    val avgSections: List<AvgSection>,
)

/** Server answered, but not with what we need (HTTP error after retries, bad JSON). */
class ApiException(message: String, val status: Int = 0, cause: Throwable? = null) : Exception(message, cause)
