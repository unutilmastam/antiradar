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
class ApiException(
    message: String,
    val status: Int = 0,
    cause: Throwable? = null,
    /** Seconds from a 429 `Retry-After` header. */
    val retryAfterS: Long? = null,
) : Exception(message, cause) {
    val isRateLimited: Boolean get() = status == HTTP_TOO_MANY_REQUESTS

    /** The request itself is wrong (400, 404, 409...): sending it again cannot help. */
    val isPermanent: Boolean get() = status in CLIENT_ERRORS && !isRateLimited && status != HTTP_UNAUTHORIZED

    private companion object {
        const val HTTP_TOO_MANY_REQUESTS = 429
        const val HTTP_UNAUTHORIZED = 401
        val CLIENT_ERRORS = 400..499
    }
}

/** Server answer to a report or a vote: `created`, `merged`, `applied`, `duplicate`, `ignored`. */
data class SendResult(val status: String, val objectId: Int?)
