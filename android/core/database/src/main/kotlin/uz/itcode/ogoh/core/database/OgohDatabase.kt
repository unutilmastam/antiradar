package uz.itcode.ogoh.core.database

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Local cache of the server camera database. Schema export starts with the first migration
 * (Phase 6 adds `outbox`, which must survive upgrades); until then the cache can be rebuilt
 * from the server.
 */
@Database(
    entities = [CameraEntity::class, AvgSectionEntity::class, SyncStateEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class OgohDatabase : RoomDatabase() {
    abstract fun cameras(): CameraDao

    abstract fun avgSections(): AvgSectionDao

    abstract fun syncState(): SyncStateDao

    companion object {
        const val NAME = "ogoh.db"
    }
}
