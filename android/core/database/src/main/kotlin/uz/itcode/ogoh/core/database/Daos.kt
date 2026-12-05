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

    @Query("DELETE FROM cameras")
    suspend fun clear()
}

@Dao
interface AvgSectionDao {
    @Query("SELECT * FROM avg_sections")
    suspend fun all(): List<AvgSectionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(sections: List<AvgSectionEntity>)

    @Query("DELETE FROM avg_sections")
    suspend fun clear()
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
