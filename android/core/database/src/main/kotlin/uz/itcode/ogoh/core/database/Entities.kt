package uz.itcode.ogoh.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import uz.itcode.ogoh.core.model.AvgSection
import uz.itcode.ogoh.core.model.Camera
import uz.itcode.ogoh.core.model.CameraStatus
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.core.model.GeoCell
import uz.itcode.ogoh.core.model.GeoPoint
import uz.itcode.ogoh.core.model.InstalledPack
import uz.itcode.ogoh.core.model.RegionInfo

/** docs/05-database.md §2. `status` is the wire letter: "A" | "S"; [country] is the pack. */
@Entity(tableName = "cameras", indices = [Index("cell"), Index("country")])
data class CameraEntity(
    @PrimaryKey val id: Int,
    val type: String,
    val lat: Double,
    val lng: Double,
    val cell: Long,
    val heading: Int?,
    val speedLimit: Int?,
    val confidence: Float,
    val status: String,
    val flags: Int,
    @ColumnInfo(defaultValue = RegionInfo.DEFAULT) val country: String = RegionInfo.DEFAULT,
)

@Entity(tableName = "avg_sections")
data class AvgSectionEntity(
    @PrimaryKey val id: Int,
    val startId: Int,
    val endId: Int,
    val lengthM: Int,
    val speedLimit: Int,
    @ColumnInfo(defaultValue = RegionInfo.DEFAULT) val country: String = RegionInfo.DEFAULT,
)

/** An installed country pack and its sync position (05 §2); [version] null = not downloaded yet. */
@Entity(tableName = "region_packs")
data class RegionPackEntity(
    @PrimaryKey val code: String,
    val version: Long?,
    val etag: String?,
    val cameras: Int,
    val syncedAt: Long?,
)

/**
 * A report or vote not yet accepted by the server (05 §2). [payloadJson] is the exact request
 * body, so a retry is byte-for-byte the same request and the server's `client_id` dedup holds.
 *
 * @property kind `report` | `vote` | `brake` (one event, sent in batches) | `passes`
 * @property createdAt wall clock, epoch ms (used to drop entries older than 7 days)
 */
@Entity(tableName = "outbox", indices = [Index("createdAt")])
data class OutboxEntity(
    @PrimaryKey val clientId: String,
    val kind: String,
    val payloadJson: String,
    val createdAt: Long,
    val attempts: Int = 0,
)

@Entity(tableName = "sync_state")
data class SyncStateEntity(@PrimaryKey val key: String, val value: String)

fun Camera.toEntity(country: String = RegionInfo.DEFAULT) = CameraEntity(
    id = id,
    type = type.name,
    lat = point.lat,
    lng = point.lng,
    cell = GeoCell.of(point),
    heading = headingDeg,
    speedLimit = speedLimit,
    confidence = confidence,
    status = status.wire,
    flags = flags,
    country = country,
)

/** `null` for rows a newer server wrote with a type or status this app version does not know. */
fun CameraEntity.toModel(): Camera? {
    val cameraType = CameraType.entries.firstOrNull { it.name == type }
    val cameraStatus = CameraStatus.fromWire(status)
    return if (cameraType == null || cameraStatus == null) {
        null
    } else {
        Camera(id, cameraType, GeoPoint(lat, lng), heading, speedLimit, confidence, cameraStatus, flags)
    }
}

fun AvgSection.toEntity(country: String = RegionInfo.DEFAULT) =
    AvgSectionEntity(id, startId, endId, lengthM, speedLimit, country)

fun RegionPackEntity.toModel() = InstalledPack(code, version, cameras, syncedAt)

fun AvgSectionEntity.toModel() = AvgSection(id, startId, endId, lengthM, speedLimit)
