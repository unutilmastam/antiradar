package uz.itcode.ogoh.core.database

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import uz.itcode.ogoh.core.model.InstalledPack

/** A v2 database (as Room created it) opens as v3 with its cameras as the UZ pack and the outbox kept. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MigrationTest {
    private val context = RuntimeEnvironment.getApplication()
    private val name = "migration-test.db"
    private var room: OgohDatabase? = null

    @After
    fun close() {
        room?.close()
        context.deleteDatabase(name)
    }

    @Test
    fun version2CacheBecomesTheUzbekPack() = runBlocking {
        createVersion2()

        val db = Room.databaseBuilder(context, OgohDatabase::class.java, name)
            .addMigrations(Migrations.FROM_2_TO_3)
            .allowMainThreadQueries()
            .build()
        room = db
        val store = CameraLocalStore(db)
        val local = store.load()

        assertEquals(listOf(1, 2), local.cameras.map { it.id })
        assertEquals(listOf(InstalledPack("UZ", 18342, 2, null)), local.packs)
        assertEquals("\"v18342\"", store.etag("UZ"))
        assertEquals(1, db.outbox().count())
        assertEquals("UZ", db.cameras().all().first().country)
    }

    private fun createVersion2() {
        val file = context.getDatabasePath(name)
        file.parentFile?.mkdirs()
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        V2_SCHEMA.forEach(db::execSQL)
        db.execSQL(
            "INSERT INTO cameras VALUES (1, 'SPEED_FIXED', 41.3, 69.2, 4130069020, 90, 70, 0.9, 'A', 0)," +
                " (2, 'RED_LIGHT', 41.31, 69.21, 4131069021, NULL, NULL, 0.8, 'S', 2)",
        )
        db.execSQL("INSERT INTO sync_state VALUES ('version', '18342'), ('etag', '\"v18342\"')")
        db.execSQL("INSERT INTO outbox VALUES ('c1', 'report', '{}', 1, 0)")
        db.version = 2
        db.close()
    }

    private companion object {
        /** Exactly what Room generated for OgohDatabase version 2. */
        val V2_SCHEMA = listOf(
            "CREATE TABLE IF NOT EXISTS `cameras` (`id` INTEGER NOT NULL, `type` TEXT NOT NULL, `lat` REAL NOT NULL," +
                " `lng` REAL NOT NULL, `cell` INTEGER NOT NULL, `heading` INTEGER, `speedLimit` INTEGER," +
                " `confidence` REAL NOT NULL, `status` TEXT NOT NULL, `flags` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE INDEX IF NOT EXISTS `index_cameras_cell` ON `cameras` (`cell`)",
            "CREATE TABLE IF NOT EXISTS `avg_sections` (`id` INTEGER NOT NULL, `startId` INTEGER NOT NULL," +
                " `endId` INTEGER NOT NULL, `lengthM` INTEGER NOT NULL, `speedLimit` INTEGER NOT NULL," +
                " PRIMARY KEY(`id`))",
            "CREATE TABLE IF NOT EXISTS `sync_state` (`key` TEXT NOT NULL, `value` TEXT NOT NULL, PRIMARY KEY(`key`))",
            "CREATE TABLE IF NOT EXISTS `outbox` (`clientId` TEXT NOT NULL, `kind` TEXT NOT NULL," +
                " `payloadJson` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `attempts` INTEGER NOT NULL," +
                " PRIMARY KEY(`clientId`))",
            "CREATE INDEX IF NOT EXISTS `index_outbox_createdAt` ON `outbox` (`createdAt`)",
        )
    }
}
