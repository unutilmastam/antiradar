package uz.itcode.ogoh.data.reports

import java.util.UUID
import kotlin.math.roundToInt
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.core.model.Fix
import uz.itcode.ogoh.core.model.GeoPoint

/** Where a report came from (04 §3.5). */
enum class ReportSource(val wire: String) { BUTTON("button"), LASER("laser") }

/** A braking event as queued (the fields of 04 §3.7), independent of the detector's types. */
data class BrakeSample(
    val lat: Double,
    val lng: Double,
    val headingDeg: Int,
    val v0: Int,
    val vmin: Int,
    val v1: Int,
    val accuracyM: Int,
)

/** One learning-mode packet of the laser module (08 §3.5): `t` in server seconds, sensor 0 front / 1 rear. */
data class LaserSample(val tsSeconds: Long, val sensor: Int, val ipiUs: List<Int>)

/** What a vote is about: a camera (incl. candidates) or a live event; their ids are separate. */
enum class VoteTarget(val wire: String) { CAMERA("camera"), LIVE("live") }

/** Request bodies for `/v1/reports` and `/v1/votes` (04 §3.5–3.6), built once and queued as is. */
object OutboxPayloads {
    const val KIND_REPORT = "report"
    const val KIND_VOTE = "vote"
    const val KIND_BRAKE = "brake"
    const val KIND_PASSES = "passes"
    const val KIND_LASER_RAW = "laser_raw"
    const val REPORTS_PATH = "v1/reports"
    const val VOTES_PATH = "v1/votes"
    const val BRAKE_PATH = "v1/telemetry/brake"
    const val PASSES_PATH = "v1/telemetry/passes"
    const val LASER_RAW_PATH = "v1/telemetry/laser-raw"

    /** Events per `/telemetry/brake` request (04 §3.7). */
    const val MAX_BRAKES = 200
    private const val HOUR_S = 3600L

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

    /**
     * One braking event, queued alone and sent in a batch. The time is rounded down to the hour
     * (02 §5.1): the server never learns when exactly a car passed.
     */
    fun brake(event: BrakeSample, tsSeconds: Long) = buildJsonObject {
        put("lat", event.lat)
        put("lng", event.lng)
        put("heading", event.headingDeg)
        put("v0", event.v0)
        put("vmin", event.vmin)
        put("v1", event.v1)
        put("acc", event.accuracyM)
        put("hour", tsSeconds - tsSeconds % HOUR_S)
    }.toString()

    /**
     * Queued events → one request body. The batch id is derived from the entries, so a retry
     * of the same batch carries the same `client_id` and is not stored twice.
     */
    fun brakeBatch(entries: List<Pair<String, String>>): String = buildJsonObject {
        val ids = entries.joinToString(",") { it.first }
        put("client_id", UUID.nameUUIDFromBytes(ids.toByteArray(Charsets.UTF_8)).toString())
        put("events", JsonArray(entries.map { Json.parseToJsonElement(it.second) }))
    }.toString()

    /** Pass counts of one UTC day, `geohash7:bucket` → passes (04 §3.7). */
    fun passes(clientId: String, day: String, cells: Map<String, Int>) = buildJsonObject {
        put("client_id", clientId)
        put("day", day)
        put("cells", buildJsonObject { cells.forEach { (cell, count) -> put(cell, count) } })
    }.toString()

    /** Learning-mode packets for `/telemetry/laser-raw`; only lab devices are accepted (403 otherwise). */
    fun laserRaw(clientId: String, packets: List<LaserSample>) = buildJsonObject {
        put("client_id", clientId)
        put(
            "packets",
            JsonArray(
                packets.map { packet ->
                    buildJsonObject {
                        put("t", packet.tsSeconds)
                        put("sensor", packet.sensor)
                        put("ipi_us", JsonArray(packet.ipiUs.map(::JsonPrimitive)))
                    }
                },
            ),
        )
    }.toString()

    fun path(kind: String): String? = when (kind) {
        KIND_REPORT -> REPORTS_PATH
        KIND_VOTE -> VOTES_PATH
        KIND_BRAKE -> BRAKE_PATH
        KIND_PASSES -> PASSES_PATH
        KIND_LASER_RAW -> LASER_RAW_PATH
        else -> null
    }
}
