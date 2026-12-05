package uz.itcode.ogoh.data.cameras

import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import uz.itcode.ogoh.core.database.LocalCameras
import uz.itcode.ogoh.core.model.AvgSection
import uz.itcode.ogoh.core.model.Camera
import uz.itcode.ogoh.core.model.CameraStatus
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.core.model.GeoPoint
import uz.itcode.ogoh.core.network.DeltaPayload
import uz.itcode.ogoh.core.network.SnapshotPayload
import uz.itcode.ogoh.core.network.SnapshotResult

class CameraSyncTest {
    private fun camera(id: Int) =
        Camera(id, CameraType.SPEED_FIXED, GeoPoint(41.3, 69.2), 90, 70, 0.9f, CameraStatus.ACTIVE, 0)

    private val server = FakeServer()
    private val cache = FakeCache()
    private val repository = CameraRepository(CameraSync(server, cache), cache)

    @Test
    fun `first run takes the snapshot, then only deltas`() = runTest {
        server.snapshot = SnapshotPayload(10, listOf(camera(1), camera(2)), emptyList(), "\"v10\"")
        assertEquals(SyncOutcome.FULL, repository.sync())
        assertEquals(2, repository.index.value.size)
        assertEquals(10, repository.index.value.version)

        server.delta = DeltaPayload(12, listOf(camera(3)), listOf(1), false, emptyList())
        assertEquals(SyncOutcome.DELTA, repository.sync())
        assertEquals(listOf("snapshot", "delta:10"), server.calls)
        assertEquals(setOf(2, 3), cache.cameras.map { it.id }.toSet())
        assertEquals(12, repository.index.value.version)

        server.delta = DeltaPayload(12, emptyList(), emptyList(), false, emptyList())
        assertEquals(SyncOutcome.UNCHANGED, repository.sync())
        assertEquals("delta:12", server.calls.last())
    }

    @Test
    fun `full_required falls back to the snapshot`() = runTest {
        cache.version = 5
        server.delta = DeltaPayload(9000, emptyList(), emptyList(), true, emptyList())
        server.snapshot = SnapshotPayload(9000, listOf(camera(7)), emptyList(), null)

        assertEquals(SyncOutcome.FULL, repository.sync())
        assertEquals(listOf("delta:5", "snapshot"), server.calls)
        assertEquals(9000L, cache.version)
    }

    @Test
    fun `offline restore builds the index from the cache without network`() = runTest {
        cache.cameras = listOf(camera(1), camera(2), camera(3))
        cache.version = 42
        server.offline = true

        repository.restore()

        assertEquals(3, repository.index.value.size)
        assertEquals(42, repository.index.value.version)
        assertEquals(emptyList<String>(), server.calls)
        val error = runCatching { repository.sync() }.exceptionOrNull()
        assertEquals(IOException::class, error?.let { it::class })
        assertEquals(3, repository.index.value.size, "a failed sync keeps the old index")
    }

    private class FakeServer : CameraSource {
        var snapshot: SnapshotPayload? = null
        var delta: DeltaPayload? = null
        var offline = false
        val calls = mutableListOf<String>()

        override suspend fun snapshot(etag: String?): SnapshotResult {
            if (offline) throw IOException("offline")
            calls += "snapshot"
            return snapshot?.let { SnapshotResult.Data(it) } ?: SnapshotResult.NotModified
        }

        override suspend fun delta(since: Long): DeltaPayload {
            if (offline) throw IOException("offline")
            calls += "delta:$since"
            return requireNotNull(delta)
        }
    }

    private class FakeCache : CameraCache {
        var cameras = listOf<Camera>()
        var version: Long? = null

        override suspend fun load() = LocalCameras(cameras, emptyList(), version, null)

        override suspend fun version() = version

        override suspend fun replaceAll(
            cameras: List<Camera>,
            sections: List<AvgSection>,
            version: Long,
            etag: String?,
        ) {
            this.cameras = cameras
            this.version = version
        }

        override suspend fun applyDelta(
            upserts: List<Camera>,
            deletes: List<Int>,
            sections: List<AvgSection>,
            version: Long,
        ) {
            val byId = cameras.associateBy { it.id }.toMutableMap()
            deletes.forEach { byId.remove(it) }
            upserts.forEach { byId[it.id] = it }
            cameras = byId.values.toList()
            this.version = version
        }
    }
}
