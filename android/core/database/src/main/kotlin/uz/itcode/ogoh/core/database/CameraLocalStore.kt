package uz.itcode.ogoh.core.database

import androidx.room.withTransaction
import uz.itcode.ogoh.core.model.AvgSection
import uz.itcode.ogoh.core.model.Camera

/** Cached server data plus its sync position. */
data class LocalCameras(
    val cameras: List<Camera>,
    val avgSections: List<AvgSection>,
    /** Server version of this data; `null` = never synced. */
    val version: Long?,
    val etag: String?,
)

/**
 * Writes snapshots and deltas atomically (docs/05-database.md §2): a crash mid-sync leaves the
 * previous data and version, never a mix.
 */
class CameraLocalStore(private val db: OgohDatabase) {
    suspend fun load(): LocalCameras = db.withTransaction {
        LocalCameras(
            cameras = db.cameras().all().mapNotNull { it.toModel() },
            avgSections = db.avgSections().all().map { it.toModel() },
            version = db.syncState().get(KEY_VERSION)?.toLongOrNull(),
            etag = db.syncState().get(KEY_ETAG),
        )
    }

    suspend fun version(): Long? = db.syncState().get(KEY_VERSION)?.toLongOrNull()

    suspend fun etag(): String? = db.syncState().get(KEY_ETAG)

    suspend fun replaceAll(cameras: List<Camera>, sections: List<AvgSection>, version: Long, etag: String?) {
        db.withTransaction {
            db.cameras().clear()
            cameras.chunked(CHUNK).forEach { chunk -> db.cameras().upsert(chunk.map { it.toEntity() }) }
            replaceSections(sections)
            db.syncState().put(SyncStateEntity(KEY_VERSION, version.toString()))
            if (etag == null) db.syncState().remove(KEY_ETAG) else db.syncState().put(SyncStateEntity(KEY_ETAG, etag))
        }
    }

    suspend fun applyDelta(upserts: List<Camera>, deletes: List<Int>, sections: List<AvgSection>, version: Long) {
        db.withTransaction {
            deletes.chunked(CHUNK).forEach { db.cameras().delete(it) }
            upserts.chunked(CHUNK).forEach { chunk -> db.cameras().upsert(chunk.map { it.toEntity() }) }
            replaceSections(sections)
            db.syncState().put(SyncStateEntity(KEY_VERSION, version.toString()))
        }
    }

    private suspend fun replaceSections(sections: List<AvgSection>) {
        db.avgSections().clear()
        db.avgSections().insert(sections.map { it.toEntity() })
    }

    private companion object {
        const val KEY_VERSION = "version"
        const val KEY_ETAG = "etag"

        /** Below SQLite's 999 bound-variable limit on old Android versions. */
        const val CHUNK = 500
    }
}
