package uz.itcode.ogoh.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface CameraDao {
    @Query("SELECT * FROM cameras")
    suspend fun all(): List<CameraEntity>

    @Query("SELECT COUNT(*) FROM cameras")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(cameras: List<CameraEntity>)

    @Query("DELETE FROM cameras WHERE id IN (:ids)")
    suspend fun delete(ids: List<Int>)

    @Query("DELETE FROM cameras WHERE country = :country")
    suspend fun clear(country: String)

    @Query("SELECT COUNT(*) FROM cameras WHERE country = :country")
    suspend fun count(country: String): Int
}

@Dao
interface AvgSectionDao {
    @Query("SELECT * FROM avg_sections")
    suspend fun all(): List<AvgSectionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(sections: List<AvgSectionEntity>)

    @Query("DELETE FROM avg_sections WHERE country = :country")
    suspend fun clear(country: String)
}

@Dao
interface RegionPackDao {
    @Query("SELECT * FROM region_packs ORDER BY code")
    suspend fun all(): List<RegionPackEntity>

    @Query("SELECT * FROM region_packs WHERE code = :code")
    suspend fun get(code: String): RegionPackEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(pack: RegionPackEntity)

    /** Keeps an existing pack and its position. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(pack: RegionPackEntity)

    @Query("DELETE FROM region_packs WHERE code = :code")
    suspend fun remove(code: String)
}

@Dao
interface SyncStateDao {
    @Query("SELECT value FROM sync_state WHERE `key` = :key")
    suspend fun get(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entry: SyncStateEntity)

    @Query("DELETE FROM sync_state WHERE `key` = :key")
    suspend fun remove(key: String)
}

@Dao
interface OutboxDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entry: OutboxEntity)

    @Query("SELECT * FROM outbox WHERE kind IN (:kinds) ORDER BY createdAt LIMIT :limit")
    suspend fun oldest(kinds: List<String>, limit: Int): List<OutboxEntity>

    /** @return 1 if the entry was still waiting (an undo that came in time), 0 if already sent. */
    @Query("DELETE FROM outbox WHERE clientId = :clientId")
    suspend fun delete(clientId: String): Int

    @Query("DELETE FROM outbox WHERE clientId IN (:clientIds)")
    suspend fun deleteAll(clientIds: List<String>): Int

    @Query("UPDATE outbox SET attempts = attempts + 1 WHERE clientId IN (:clientIds)")
    suspend fun countAttempt(clientIds: List<String>)

    @Query("DELETE FROM outbox WHERE createdAt < :before")
    suspend fun deleteOlderThan(before: Long): Int

    @Query("SELECT COUNT(*) FROM outbox")
    suspend fun count(): Int
}
