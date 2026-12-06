package uz.itcode.ogoh.core.database

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): OgohDatabase =
        Room.databaseBuilder(context, OgohDatabase::class.java, OgohDatabase.NAME)
            // Version 1 held only a server cache (see OgohDatabase); later versions migrate.
            .fallbackToDestructiveMigrationFrom(1)
            .addMigrations(Migrations.FROM_2_TO_3)
            .build()

    @Provides
    @Singleton
    fun cameraStore(db: OgohDatabase): CameraLocalStore = CameraLocalStore(db)

    @Provides
    @Singleton
    fun catalogStore(db: OgohDatabase): RegionCatalogStore = RegionCatalogStore(db)

    @Provides
    fun outbox(db: OgohDatabase): OutboxDao = db.outbox()
}
