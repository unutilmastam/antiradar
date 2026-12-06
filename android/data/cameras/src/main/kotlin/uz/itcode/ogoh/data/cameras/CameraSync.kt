package uz.itcode.ogoh.data.cameras

import uz.itcode.ogoh.core.database.LocalCameras
import uz.itcode.ogoh.core.model.AvgSection
import uz.itcode.ogoh.core.model.Camera
import uz.itcode.ogoh.core.model.InstalledPack
import uz.itcode.ogoh.core.model.RegionInfo
import uz.itcode.ogoh.core.network.DeltaPayload
import uz.itcode.ogoh.core.network.SnapshotResult

/** Server side of the sync (implemented by OgohApi). */
interface CameraSource {
    suspend fun snapshot(country: String, etag: String?): SnapshotResult

    suspend fun delta(country: String, since: Long): DeltaPayload

    suspend fun regions(): List<RegionInfo>
}

/** Local side of the sync (implemented by CameraLocalStore), one country pack at a time. */
interface CameraCache {
    suspend fun load(): LocalCameras

    suspend fun packs(): List<InstalledPack>

    suspend fun addPack(country: String)

    suspend fun removePack(country: String)

    suspend fun etag(country: String): String?

    suspend fun replaceAll(
        country: String,
        cameras: List<Camera>,
        sections: List<AvgSection>,
        version: Long,
        etag: String?,
    )

    suspend fun applyDelta(
        country: String,
        upserts: List<Camera>,
        deletes: List<Int>,
        sections: List<AvgSection>,
        version: Long,
    )

    suspend fun touch(country: String)
}

enum class SyncOutcome { FULL, DELTA, UNCHANGED }

/**
 * Per country pack (04 §3.2a): snapshot the first time, delta afterwards, a snapshot again when
 * the server says the gap is too old (04 §3.2–3.3). With no pack installed the default one is
 * added first. Pure logic over two interfaces, unit-tested.
 */
class CameraSync(private val source: CameraSource, private val cache: CameraCache) {
    /** Syncs every installed pack; the first failure stops the round (the worker retries). */
    suspend fun run(): SyncOutcome {
        if (cache.packs().isEmpty()) cache.addPack(RegionInfo.DEFAULT)
        val outcomes = cache.packs().map { pack(it) }
        return when {
            SyncOutcome.FULL in outcomes -> SyncOutcome.FULL
            SyncOutcome.DELTA in outcomes -> SyncOutcome.DELTA
            else -> SyncOutcome.UNCHANGED
        }
    }

    suspend fun regions(): List<RegionInfo> = source.regions()

    /** Adds a pack and downloads it now. */
    suspend fun install(country: String): SyncOutcome {
        cache.addPack(country)
        return cache.packs().firstOrNull { it.code == country }?.let { pack(it) } ?: SyncOutcome.UNCHANGED
    }

    private suspend fun pack(pack: InstalledPack): SyncOutcome {
        val version = pack.version ?: return full(pack.code)
        val delta = source.delta(pack.code, version)
        return when {
            delta.fullRequired -> full(pack.code)
            delta.version == version && delta.upserts.isEmpty() && delta.deletes.isEmpty() -> {
                cache.touch(pack.code)
                SyncOutcome.UNCHANGED
            }
            else -> {
                cache.applyDelta(pack.code, delta.upserts, delta.deletes, delta.avgSections, delta.version)
                SyncOutcome.DELTA
            }
        }
    }

    private suspend fun full(country: String): SyncOutcome {
        val known = cache.packs().firstOrNull { it.code == country }?.version
        // A pack never downloaded must not be answered with 304.
        val etag = if (known == null) null else cache.etag(country)
        return when (val result = source.snapshot(country, etag)) {
            SnapshotResult.NotModified -> {
                cache.touch(country)
                SyncOutcome.UNCHANGED
            }
            is SnapshotResult.Data -> {
                val payload = result.payload
                cache.replaceAll(country, payload.cameras, payload.avgSections, payload.version, payload.etag)
                SyncOutcome.FULL
            }
        }
    }
}
