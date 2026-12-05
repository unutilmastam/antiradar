package uz.itcode.ogoh.data.cameras

import uz.itcode.ogoh.core.database.LocalCameras
import uz.itcode.ogoh.core.model.AvgSection
import uz.itcode.ogoh.core.model.Camera
import uz.itcode.ogoh.core.network.DeltaPayload
import uz.itcode.ogoh.core.network.SnapshotResult

/** Server side of the sync (implemented by OgohApi). */
interface CameraSource {
    suspend fun snapshot(etag: String?): SnapshotResult

    suspend fun delta(since: Long): DeltaPayload
}

/** Local side of the sync (implemented by CameraLocalStore). */
interface CameraCache {
    suspend fun load(): LocalCameras

    suspend fun version(): Long?

    suspend fun replaceAll(cameras: List<Camera>, sections: List<AvgSection>, version: Long, etag: String?)

    suspend fun applyDelta(upserts: List<Camera>, deletes: List<Int>, sections: List<AvgSection>, version: Long)
}

enum class SyncOutcome { FULL, DELTA, UNCHANGED }

/**
 * Snapshot on first run, delta afterwards; a snapshot again when the server says the gap is too
 * old (docs/04-backend-api.md §3.2–3.3). Pure logic over two interfaces, unit-tested.
 */
class CameraSync(private val source: CameraSource, private val cache: CameraCache) {
    suspend fun run(): SyncOutcome {
        val version = cache.version() ?: return full(etag = null)
        val delta = source.delta(version)
        return when {
            delta.fullRequired -> full(etag = null)
            delta.version == version && delta.upserts.isEmpty() && delta.deletes.isEmpty() -> SyncOutcome.UNCHANGED
            else -> {
                cache.applyDelta(delta.upserts, delta.deletes, delta.avgSections, delta.version)
                SyncOutcome.DELTA
            }
        }
    }

    private suspend fun full(etag: String?): SyncOutcome = when (val result = source.snapshot(etag)) {
        SnapshotResult.NotModified -> SyncOutcome.UNCHANGED
        is SnapshotResult.Data -> {
            val payload = result.payload
            cache.replaceAll(payload.cameras, payload.avgSections, payload.version, payload.etag)
            SyncOutcome.FULL
        }
    }
}
