package uz.itcode.ogoh.core.network

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import uz.itcode.ogoh.core.model.AppRelease
import uz.itcode.ogoh.core.model.AvgSection
import uz.itcode.ogoh.core.model.Camera
import uz.itcode.ogoh.core.model.CameraStatus
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.core.model.GeoPoint
import uz.itcode.ogoh.core.model.RegionInfo

/**
 * Compact arrays of snapshot and delta (04 §3.2):
 * `[id, type, lat, lng, heading|null, limit|null, conf, status(A|S), flags]`,
 * sections `[id, start_id, end_id, length_m, limit]`.
 * Rows with an unknown type or status (newer server) are skipped, not fatal.
 */
internal object WireFormat {
    private const val ID = 0
    private const val TYPE = 1
    private const val LAT = 2
    private const val LNG = 3
    private const val HEADING = 4
    private const val LIMIT = 5
    private const val CONF = 6
    private const val STATUS = 7
    private const val FLAGS = 8
    private const val CAMERA_FIELDS = 9
    private const val SECTION_ID = 0
    private const val SECTION_START = 1
    private const val SECTION_END = 2
    private const val SECTION_LENGTH = 3
    private const val SECTION_LIMIT = 4
    private const val SECTION_FIELDS = 5
    private const val BBOX_FIELDS = 4
    private const val BBOX_EAST = 3

    fun snapshot(root: JsonObject, etag: String?) = SnapshotPayload(
        version = root.long("version"),
        cameras = cameras(root["cameras"]),
        avgSections = sections(root["avg_sections"]),
        etag = etag,
    )

    fun delta(root: JsonObject) = DeltaPayload(
        version = root.long("version"),
        upserts = cameras(root["upserts"]),
        deletes = root["deletes"]?.jsonArray?.mapNotNull { it.jsonPrimitive.intOrNull }.orEmpty(),
        fullRequired = root["full_required"]?.jsonPrimitive?.booleanOrNull ?: false,
        avgSections = sections(root["avg_sections"]),
    )

    /** `/v1/app/latest` (04 §3.8); null when a field is missing or the URL is not https. */
    fun appRelease(root: JsonObject): AppRelease? {
        fun text(key: String) = (root[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
        val code = (root["version_code"] as? JsonPrimitive)?.intOrNull?.takeIf { it > 0 }
        val name = text("version_name")
        val url = text("url")?.takeIf { it.startsWith("https://") }
        val sha = text("sha256")?.lowercase()?.takeIf { it.matches(SHA256) }
        if (code == null || name == null) return null
        return if (url == null || sha == null) {
            null
        } else {
            AppRelease(code, name, url, sha, text("notes_uz").orEmpty(), text("notes_ru").orEmpty())
        }
    }

    private val SHA256 = Regex("[0-9a-f]{64}")

    /** `{regions: [{code, cameras, bytes, bbox: [s, w, n, e]}]}`; unreadable entries are skipped. */
    fun regions(root: JsonObject): List<RegionInfo> =
        (root["regions"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonObject)?.let(::region) }

    private fun region(item: JsonObject): RegionInfo? {
        val code = (item["code"] as? JsonPrimitive)?.content?.takeIf { it.matches(Regex("[A-Z]{2}")) }
        val box = (item["bbox"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.doubleOrNull }
        return if (code == null || box == null || box.size != BBOX_FIELDS) {
            null
        } else {
            RegionInfo(
                code = code,
                cameras = (item["cameras"] as? JsonPrimitive)?.intOrNull ?: 0,
                bytes = (item["bytes"] as? JsonPrimitive)?.longOrNull ?: 0,
                south = box[0],
                west = box[1],
                north = box[2],
                east = box[BBOX_EAST],
            )
        }
    }

    // One early exit per unreadable field reads clearer than a single 6-way null check.
    @Suppress("ReturnCount")
    fun camera(row: JsonArray): Camera? {
        if (row.size < CAMERA_FIELDS) return null
        val type = CameraType.entries.firstOrNull { it.name == row.string(TYPE) } ?: return null
        val status = row.string(STATUS)?.let(CameraStatus::fromWire) ?: return null
        return Camera(
            id = row.int(ID) ?: return null,
            type = type,
            point = GeoPoint(row.double(LAT) ?: return null, row.double(LNG) ?: return null),
            headingDeg = row.int(HEADING),
            speedLimit = row.int(LIMIT),
            confidence = row.double(CONF)?.toFloat() ?: return null,
            status = status,
            flags = row.int(FLAGS) ?: 0,
        )
    }

    private fun cameras(element: JsonElement?): List<Camera> =
        (element as? JsonArray).orEmpty().mapNotNull { (it as? JsonArray)?.let(::camera) }

    private fun sections(element: JsonElement?): List<AvgSection> =
        (element as? JsonArray).orEmpty().mapNotNull { item ->
            val row = item as? JsonArray ?: return@mapNotNull null
            if (row.size < SECTION_FIELDS) return@mapNotNull null
            val v = (0 until SECTION_FIELDS).map { row.int(it) ?: return@mapNotNull null }
            AvgSection(v[SECTION_ID], v[SECTION_START], v[SECTION_END], v[SECTION_LENGTH], v[SECTION_LIMIT])
        }

    fun parseObject(text: String): JsonObject = try {
        kotlinx.serialization.json.Json.parseToJsonElement(text).jsonObject
    } catch (e: IllegalArgumentException) {
        throw ApiException("Bad JSON", cause = e)
    }
}

internal fun JsonObject.long(key: String): Long =
    this[key]?.jsonPrimitive?.longOrNull ?: throw ApiException("Missing $key")

internal fun JsonArray.primitive(i: Int): JsonPrimitive? = (this[i] as? JsonPrimitive)?.takeUnless { it is JsonNull }

internal fun JsonArray.int(i: Int): Int? = primitive(i)?.intOrNull

internal fun JsonArray.double(i: Int): Double? = primitive(i)?.doubleOrNull

internal fun JsonArray.string(i: Int): String? = primitive(i)?.takeIf { it.isString }?.content
