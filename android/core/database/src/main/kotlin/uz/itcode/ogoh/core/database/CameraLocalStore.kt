package uz.itcode.ogoh.core.database

import androidx.room.withTransaction
import uz.itcode.ogoh.core.model.AvgSection
import uz.itcode.ogoh.core.model.Camera
import uz.itcode.ogoh.core.model.InstalledPack
import uz.itcode.ogoh.core.model.RegionInfo

/** Cached server data of all installed packs. */
data class LocalCameras(val cameras: List<Camera>, val avgSections: List<AvgSection>, val packs: List<InstalledPack>) {
    /** Changes whenever any pack is synced, added or removed; `null` = nothing downloaded yet. */
    val version: Long?
        get() = packs.mapNotNull { it.version }.takeIf { it.isNotEmpty() }?.sum()
}

/**
 * Writes snapshots and deltas of one country pack atomically (docs/05-database.md §2): a crash
 * mid-sync leaves the previous data and version of that pack, never a mix. Other packs are
 * never touched.
 */
class CameraLocalStore(private val db: OgohDatabase, private val now: () -> Long = System::currentTimeMillis) {
    suspend fun load(): LocalCameras = db.withTransaction {
        LocalCameras(
            cameras = db.cameras().all().mapNotNull { it.toModel() },
            avgSections = db.avgSections().all().map { it.toModel() },
            packs = db.regionPacks().all().map { it.toModel() },
        )
    }

    suspend fun packs(): List<InstalledPack> = db.regionPacks().all().map { it.toModel() }

    suspend fun etag(country: String): String? = db.regionPacks().get(country)?.etag

    /** Marks a pack as wanted; its data arrives with the next snapshot. No-op when installed. */
    suspend fun addPack(country: String) =
        db.regionPacks().add(RegionPackEntity(country, version = null, etag = null, cameras = 0, syncedAt = null))

    /** Deletes a pack and all of its cameras and sections. */
    suspend fun removePack(country: String) = db.withTransaction {
        db.cameras().clear(country)
        db.avgSections().clear(country)
        db.regionPacks().remove(country)
    }

    suspend fun replaceAll(
        country: String,
        cameras: List<Camera>,
        sections: List<AvgSection>,
        version: Long,
        etag: String?,
    ) = db.withTransaction {
        db.cameras().clear(country)
        cameras.chunked(CHUNK).forEach { chunk -> db.cameras().upsert(chunk.map { it.toEntity(country) }) }
        replaceSections(country, sections)
        db.regionPacks().put(RegionPackEntity(country, version, etag, cameras.size, now()))
    }

    suspend fun applyDelta(
        country: String,
        upserts: List<Camera>,
        deletes: List<Int>,
        sections: List<AvgSection>,
        version: Long,
    ) = db.withTransaction {
        deletes.chunked(CHUNK).forEach { db.cameras().delete(it) }
        upserts.chunked(CHUNK).forEach { chunk -> db.cameras().upsert(chunk.map { it.toEntity(country) }) }
        replaceSections(country, sections)
        val etag = db.regionPacks().get(country)?.etag
        db.regionPacks().put(RegionPackEntity(country, version, etag, db.cameras().count(country), now()))
    }

    /** Marks a successful check that found nothing new. */
    suspend fun touch(country: String) {
        db.withTransaction {
            val pack = db.regionPacks().get(country)
            if (pack != null) db.regionPacks().put(pack.copy(syncedAt = now()))
        }
    }

    private suspend fun replaceSections(country: String, sections: List<AvgSection>) {
        db.avgSections().clear(country)
        db.avgSections().insert(sections.map { it.toEntity(country) })
    }

    companion object {
        /** Packs installed when none is: what the app had before country packs. */
        val DEFAULT_PACKS = listOf(RegionInfo.DEFAULT)

        /** Below SQLite's 999 bound-variable limit on old Android versions. */
        private const val CHUNK = 500
    }
}
