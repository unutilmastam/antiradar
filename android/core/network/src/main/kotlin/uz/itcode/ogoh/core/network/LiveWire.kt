package uz.itcode.ogoh.core.network

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.core.model.CandidateObject
import uz.itcode.ogoh.core.model.GeoPoint
import uz.itcode.ogoh.core.model.LiveEvent
import uz.itcode.ogoh.core.model.LiveSnapshot

/**
 * `/v1/live` arrays (04 §3.4): events `[id, type, lat, lng, heading|null, confirmations, expires_at]`,
 * candidates `[id, type, lat, lng, heading|null]`. Unknown types are skipped.
 */
internal object LiveWire {
    private const val ID = 0
    private const val TYPE = 1
    private const val LAT = 2
    private const val LNG = 3
    private const val HEADING = 4
    private const val CONFIRMATIONS = 5
    private const val EXPIRES = 6
    private const val EVENT_FIELDS = 7
    private const val CANDIDATE_FIELDS = 5

    fun snapshot(root: JsonObject) = LiveSnapshot(
        events = rows(root["events"], EVENT_FIELDS).mapNotNull(::event),
        candidates = rows(root["candidates"], CANDIDATE_FIELDS).mapNotNull(::candidate),
        verifyIds = (root["verify_ids"] as? JsonArray).orEmpty()
            .mapNotNull { runCatching { it.jsonPrimitive.intOrNull }.getOrNull() }
            .toSet(),
    )

    private fun rows(element: JsonElement?, minSize: Int): List<JsonArray> =
        (element as? JsonArray).orEmpty().mapNotNull { row -> (row as? JsonArray)?.takeIf { it.size >= minSize } }

    @Suppress("ReturnCount")
    fun event(row: JsonArray): LiveEvent? {
        val head = candidate(row) ?: return null
        return LiveEvent(
            id = head.id,
            type = head.type,
            point = head.point,
            headingDeg = head.headingDeg,
            confirmations = row.int(CONFIRMATIONS) ?: return null,
            expiresAtS = row.primitive(EXPIRES)?.longOrNull ?: return null,
        )
    }

    @Suppress("ReturnCount")
    fun candidate(row: JsonArray): CandidateObject? {
        val type = CameraType.entries.firstOrNull { it.name == row.string(TYPE) } ?: return null
        return CandidateObject(
            id = row.int(ID) ?: return null,
            type = type,
            point = GeoPoint(row.double(LAT) ?: return null, row.double(LNG) ?: return null),
            headingDeg = row.int(HEADING),
        )
    }
}
