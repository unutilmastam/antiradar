package uz.itcode.ogoh.service.drive.simulation

import java.io.InputStream
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import uz.itcode.ogoh.core.location.RawLocation
import uz.itcode.ogoh.core.location.simulation.Gpx
import uz.itcode.ogoh.core.model.AvgSection
import uz.itcode.ogoh.core.model.Camera
import uz.itcode.ogoh.core.model.CameraStatus
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.core.model.GeoPoint
import uz.itcode.ogoh.engine.alert.CameraIndex

/**
 * A simulation route from `tools/routes/` (docs/11-quality.md §2): the GPX track and its own
 * cameras, so a scenario plays the same way on a desk as in the JVM tests.
 */
class Scenario(val name: String, val points: List<RawLocation>, val index: CameraIndex) {
    companion object {
        /** `name.gpx` + `name.cameras.json`, the files `generate.py` writes. */
        fun load(name: String, gpx: InputStream, cameras: InputStream): Scenario {
            val points = gpx.use { Gpx.parse(it) }
            val json = cameras.use { Json.parseToJsonElement(it.readBytes().decodeToString()) }.jsonObject
            val list = json["cameras"]?.jsonArray.orEmpty().map { camera(it.jsonArray) }
            val sections = json["avg_sections"]?.jsonArray.orEmpty().map { section(it.jsonArray) }
            return Scenario(name, points, CameraIndex.build(list, sections, version = 1))
        }

        private fun camera(row: JsonArray): Camera = Camera(
            id = row.int(Field.ID),
            type = CameraType.valueOf(row[Field.TYPE].jsonPrimitive.content),
            point = GeoPoint(row.double(Field.LAT), row.double(Field.LNG)),
            headingDeg = row[Field.HEADING].nullableInt(),
            speedLimit = row[Field.LIMIT].nullableInt(),
            confidence = row.double(Field.CONFIDENCE).toFloat(),
            status = CameraStatus.fromWire(row[Field.STATUS].jsonPrimitive.content) ?: CameraStatus.ACTIVE,
            flags = row.int(Field.FLAGS),
        )

        @Suppress("MagicNumber") // Positions in the wire array [id, start, end, length, limit].
        private fun section(row: JsonArray) = AvgSection(row.int(0), row.int(1), row.int(2), row.int(3), row.int(4))

        private fun JsonArray.int(i: Int): Int = requireNotNull(this[i].jsonPrimitive.intOrNull) { "field $i" }

        private fun JsonArray.double(i: Int): Double = requireNotNull(this[i].jsonPrimitive.doubleOrNull) { "field $i" }

        private fun JsonElement.nullableInt(): Int? =
            if (this is JsonNull) null else (this as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
    }

    /** Wire format [id, type, lat, lng, heading, limit, conf, status, flags] (04 §3.2). */
    private object Field {
        const val ID = 0
        const val TYPE = 1
        const val LAT = 2
        const val LNG = 3
        const val HEADING = 4
        const val LIMIT = 5
        const val CONFIDENCE = 6
        const val STATUS = 7
        const val FLAGS = 8
    }
}
