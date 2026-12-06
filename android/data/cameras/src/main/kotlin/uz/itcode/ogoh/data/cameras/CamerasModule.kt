package uz.itcode.ogoh.data.cameras

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import uz.itcode.ogoh.core.database.CameraLocalStore
import uz.itcode.ogoh.core.database.LocalCameras
import uz.itcode.ogoh.core.database.RegionCatalogStore
import uz.itcode.ogoh.core.model.AvgSection
import uz.itcode.ogoh.core.model.Camera
import uz.itcode.ogoh.core.network.OgohApi

@Module
@InstallIn(SingletonComponent::class)
object CamerasModule {
    @Provides
    @Singleton
    fun source(api: OgohApi): CameraSource = object : CameraSource {
        override suspend fun snapshot(country: String, etag: String?) = api.snapshot(country, etag)

        override suspend fun delta(country: String, since: Long) = api.delta(country, since)

        override suspend fun regions() = api.regions()
    }

    @Provides
    @Singleton
    fun catalog(store: RegionCatalogStore): CatalogStore = object : CatalogStore {
        override suspend fun load(): String? = store.load()

        override suspend fun save(text: String) = store.save(text)
    }

    @Provides
    @Singleton
    fun cache(store: CameraLocalStore): CameraCache = object : CameraCache {
        override suspend fun load(): LocalCameras = store.load()

        override suspend fun packs() = store.packs()

        override suspend fun addPack(country: String) = store.addPack(country)

        override suspend fun removePack(country: String) = store.removePack(country)

        override suspend fun etag(country: String) = store.etag(country)

        override suspend fun replaceAll(
            country: String,
            cameras: List<Camera>,
            sections: List<AvgSection>,
            version: Long,
            etag: String?,
        ) = store.replaceAll(country, cameras, sections, version, etag)

        override suspend fun applyDelta(
            country: String,
            upserts: List<Camera>,
            deletes: List<Int>,
            sections: List<AvgSection>,
            version: Long,
        ) = store.applyDelta(country, upserts, deletes, sections, version)

        override suspend fun touch(country: String) = store.touch(country)
    }

    @Provides
    @Singleton
    fun sync(source: CameraSource, cache: CameraCache): CameraSync = CameraSync(source, cache)
}
