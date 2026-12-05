package uz.itcode.ogoh.data.cameras

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import uz.itcode.ogoh.core.database.CameraLocalStore
import uz.itcode.ogoh.core.database.LocalCameras
import uz.itcode.ogoh.core.model.AvgSection
import uz.itcode.ogoh.core.model.Camera
import uz.itcode.ogoh.core.network.OgohApi

@Module
@InstallIn(SingletonComponent::class)
object CamerasModule {
    @Provides
    @Singleton
    fun source(api: OgohApi): CameraSource = object : CameraSource {
        override suspend fun snapshot(etag: String?) = api.snapshot(etag)

        override suspend fun delta(since: Long) = api.delta(since)
    }

    @Provides
    @Singleton
    fun cache(store: CameraLocalStore): CameraCache = object : CameraCache {
        override suspend fun load(): LocalCameras = store.load()

        override suspend fun version(): Long? = store.version()

        override suspend fun replaceAll(
            cameras: List<Camera>,
            sections: List<AvgSection>,
            version: Long,
            etag: String?,
        ) = store.replaceAll(cameras, sections, version, etag)

        override suspend fun applyDelta(
            upserts: List<Camera>,
            deletes: List<Int>,
            sections: List<AvgSection>,
            version: Long,
        ) = store.applyDelta(upserts, deletes, sections, version)
    }

    @Provides
    @Singleton
    fun sync(source: CameraSource, cache: CameraCache): CameraSync = CameraSync(source, cache)
}
