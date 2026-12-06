package uz.itcode.ogoh.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Schema changes that keep the outbox and the downloaded cameras (05 §2). */
object Migrations {
    /** v3: country packs. The single v2 cache becomes the "UZ" pack with its version and ETag. */
    private const val V2 = 2
    private const val V3 = 3

    val FROM_2_TO_3 = object : Migration(V2, V3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE cameras ADD COLUMN country TEXT NOT NULL DEFAULT 'UZ'")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_cameras_country ON cameras (country)")
            db.execSQL("ALTER TABLE avg_sections ADD COLUMN country TEXT NOT NULL DEFAULT 'UZ'")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS region_packs (code TEXT NOT NULL, version INTEGER, etag TEXT," +
                    " cameras INTEGER NOT NULL, syncedAt INTEGER, PRIMARY KEY(code))",
            )
            db.execSQL(
                "INSERT INTO region_packs (code, version, etag, cameras, syncedAt)" +
                    " SELECT 'UZ', CAST(value AS INTEGER), (SELECT value FROM sync_state WHERE `key` = 'etag')," +
                    " (SELECT COUNT(*) FROM cameras), NULL FROM sync_state WHERE `key` = 'version'",
            )
            db.execSQL("DELETE FROM sync_state WHERE `key` IN ('version', 'etag')")
        }
    }
}
