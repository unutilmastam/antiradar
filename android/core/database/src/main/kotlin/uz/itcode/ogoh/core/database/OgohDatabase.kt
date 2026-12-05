package uz.itcode.ogoh.core.database

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Local cache of the server camera database plus the `outbox` of unsent reports and votes.
 * Version 1 held only the cache, so it is rebuilt from the server; from version 2 on the outbox
 * must survive upgrades and every schema change needs a real migration.
 */
@Database(
    entities = [CameraEntity::class, AvgSectionEntity::class, SyncStateEntity::class, OutboxEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class OgohDatabase : RoomDatabase() {
    abstract fun cameras(): CameraDao

    abstract fun avgSections(): AvgSectionDao

    abstract fun syncState(): SyncStateDao

    abstract fun outbox(): OutboxDao

    companion object {
        const val NAME = "ogoh.db"
    }
}
