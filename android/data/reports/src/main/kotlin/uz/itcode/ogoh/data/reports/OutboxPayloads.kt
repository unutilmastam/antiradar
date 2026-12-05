package uz.itcode.ogoh.data.reports

import kotlin.math.roundToInt
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.core.model.Fix
import uz.itcode.ogoh.core.model.GeoPoint

/** Where a report came from (04 §3.5). */
enum class ReportSource(val wire: String) { BUTTON("button"), LASER("laser") }

/** What a vote is about: a camera (incl. candidates) or a live event; their ids are separate. */
enum class VoteTarget(val wire: String) { CAMERA("camera"), LIVE("live") }

/** Request bodies for `/v1/reports` and `/v1/votes` (04 §3.5–3.6), built once and queued as is. */
object OutboxPayloads {
    const val KIND_REPORT = "report"
    const val KIND_VOTE = "vote"
    const val REPORTS_PATH = "v1/reports"
    const val VOTES_PATH = "v1/votes"

    /** Types a driver may report (backend ReportRequest::TYPES). */
    val ReportableTypes: Set<CameraType> = setOf(
        CameraType.MOBILE_RADAR,
        CameraType.POLICE_POST,
        CameraType.SPEED_FIXED,
        CameraType.RED_LIGHT,
        CameraType.LANE,
        CameraType.STOP_LINE,
        CameraType.AVG_START,
    )

    private const val FULL_CIRCLE = 360

    fun report(clientId: String, type: CameraType, fix: Fix, tsSeconds: Long, source: ReportSource): String {
        require(type in ReportableTypes) { "Not reportable: $type" }
        return buildJsonObject {
            put("client_id", clientId)
            put("type", type.name)
            put("lat", fix.point.lat)
            put("lng", fix.point.lng)
            fix.headingDeg?.let { put("heading", it.roundToInt() % FULL_CIRCLE) }
            put("speed_kmh", fix.speedKmh.roundToInt())
            put("accuracy", fix.accuracyM.roundToInt())
            put("ts", tsSeconds)
            put("source", source.wire)
        }.toString()
    }

    fun vote(clientId: String, target: VoteTarget, objectId: Int, yes: Boolean, at: GeoPoint, tsSeconds: Long) =
        buildJsonObject {
            put("client_id", clientId)
            put("kind", target.wire)
            put("object_id", objectId)
            put("value", if (yes) 1 else -1)
            put("ts", tsSeconds)
            put("lat", at.lat)
            put("lng", at.lng)
        }.toString()

    fun path(kind: String): String? = when (kind) {
        KIND_REPORT -> REPORTS_PATH
        KIND_VOTE -> VOTES_PATH
        else -> null
    }
}
