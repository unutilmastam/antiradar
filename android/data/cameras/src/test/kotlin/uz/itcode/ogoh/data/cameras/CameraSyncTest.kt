package uz.itcode.ogoh.data.cameras

import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import uz.itcode.ogoh.core.database.LocalCameras
import uz.itcode.ogoh.core.model.AvgSection
import uz.itcode.ogoh.core.model.Camera
import uz.itcode.ogoh.core.model.CameraStatus
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.core.model.GeoPoint
import uz.itcode.ogoh.core.model.InstalledPack
import uz.itcode.ogoh.core.model.RegionInfo
import uz.itcode.ogoh.core.network.DeltaPayload
import uz.itcode.ogoh.core.network.SnapshotPayload
import uz.itcode.ogoh.core.network.SnapshotResult

class CameraSyncTest {
    private fun camera(id: Int) =
        Camera(id, CameraType.SPEED_FIXED, GeoPoint(41.3, 69.2), 90, 70, 0.9f, CameraStatus.ACTIVE, 0)

    private val server = FakeServer()
    private val cache = FakeCache()
    private val catalog = FakeCatalog()
    private val repository = CameraRepository(CameraSync(server, cache), cache, catalog)

    @Test
    fun `first run installs the default pack, then only deltas`() = runTest {
        server.snapshots["UZ"] = SnapshotPayload(10, listOf(camera(1), camera(2)), emptyList(), "\"UZ-v10\"")
        assertEquals(SyncOutcome.FULL, repository.sync())
        assertEquals(2, repository.index.value.size)
        assertEquals(listOf("UZ"), repository.packs.value.map { it.code })

        server.deltas["UZ"] = DeltaPayload(12, listOf(camera(3)), listOf(1), false, emptyList())
        assertEquals(SyncOutcome.DELTA, repository.sync())
        assertEquals(listOf("snapshot:UZ", "delta:UZ:10"), server.calls)
        assertEquals(setOf(2, 3), cache.ids("UZ"))

        server.deltas["UZ"] = DeltaPayload(12, emptyList(), emptyList(), false, emptyList())
        assertEquals(SyncOutcome.UNCHANGED, repository.sync())
        assertEquals("delta:UZ:12", server.calls.last())
    }

    @Test
    fun `full_required falls back to the snapshot of that pack`() = runTest {
        cache.packs["UZ"] = InstalledPack("UZ", 5, 0, null)
        server.deltas["UZ"] = DeltaPayload(9000, emptyList(), emptyList(), true, emptyList())
        server.snapshots["UZ"] = SnapshotPayload(9000, listOf(camera(7)), emptyList(), null)

        assertEquals(SyncOutcome.FULL, repository.sync())
        assertEquals(listOf("delta:UZ:5", "snapshot:UZ"), server.calls)
        assertEquals(9000L, cache.packs["UZ"]?.version)
    }

    @Test
    fun `packs are added and removed without touching each other`() = runTest {
        server.snapshots["UZ"] = SnapshotPayload(10, listOf(camera(1)), emptyList(), null)
        server.snapshots["RU"] = SnapshotPayload(10, listOf(camera(50), camera(51)), emptyList(), null)
        repository.sync()

        assertEquals(SyncOutcome.FULL, repository.install("RU"))
        assertEquals(3, repository.index.value.size)
        assertEquals(listOf("RU", "UZ"), repository.packs.value.map { it.code }.sorted())

        assertTrue(repository.remove("UZ"))
        assertEquals(setOf(50, 51), repository.index.value.all.map { it.id }.toSet())
        assertFalse(repository.remove("RU"), "the last pack stays")
        assertEquals(2, repository.index.value.size)
    }

    @Test
    fun `a pack chosen offline is downloaded by the next sync`() = runTest {
        server.snapshots["UZ"] = SnapshotPayload(10, listOf(camera(1)), emptyList(), null)
        repository.sync()
        server.offline = true

        assertEquals(IOException::class, runCatching { repository.install("KZ") }.exceptionOrNull()?.let { it::class })
        assertEquals(null, repository.packs.value.first { it.code == "KZ" }.version)

        server.offline = false
        server.snapshots["KZ"] = SnapshotPayload(11, listOf(camera(70)), emptyList(), null)
        server.deltas["UZ"] = DeltaPayload(10, emptyList(), emptyList(), false, emptyList())
        assertEquals(SyncOutcome.FULL, repository.sync())
        assertEquals(setOf(1, 70), repository.index.value.all.map { it.id }.toSet())
    }

    @Test
    fun `offline restore builds the index from the cache without network`() = runTest {
        cache.packs["UZ"] = InstalledPack("UZ", 42, 3, null)
        cache.cameras["UZ"] = listOf(camera(1), camera(2), camera(3))
        server.offline = true

        repository.restore()

        assertEquals(3, repository.index.value.size)
        assertEquals(42, repository.index.value.version)
        assertEquals(emptyList<String>(), server.calls)
        val error = runCatching { repository.sync() }.exceptionOrNull()
        assertEquals(IOException::class, error?.let { it::class })
        assertEquals(3, repository.index.value.size, "a failed sync keeps the old index")
    }

    @Test
    fun `the pack list is kept for offline use`() = runTest {
        val uz = RegionInfo("UZ", 4120, 51234, 37.17, 55.99, 45.59, 73.15)
        server.regions = listOf(uz)
        assertEquals(listOf(uz), repository.catalog(refresh = true))

        server.offline = true
        assertEquals(listOf(uz), repository.catalog(refresh = true))
        assertEquals(listOf(uz), repository.catalog(refresh = false))
    }

    private class FakeServer : CameraSource {
        val snapshots = mutableMapOf<String, SnapshotPayload>()
        val deltas = mutableMapOf<String, DeltaPayload>()
        var regions = emptyList<RegionInfo>()
        var offline = false
        val calls = mutableListOf<String>()

        override suspend fun snapshot(country: String, etag: String?): SnapshotResult {
            if (offline) throw IOException("offline")
            calls += "snapshot:$country"
            return snapshots[country]?.let { SnapshotResult.Data(it) } ?: SnapshotResult.NotModified
        }

        override suspend fun delta(country: String, since: Long): DeltaPayload {
            if (offline) throw IOException("offline")
            calls += "delta:$country:$since"
            return requireNotNull(deltas[country])
        }

        override suspend fun regions(): List<RegionInfo> {
            if (offline) throw IOException("offline")
            return regions
        }
    }

    private class FakeCatalog : CatalogStore {
        var text: String? = null

        override suspend fun load() = text

        override suspend fun save(text: String) {
            this.text = text
        }
    }

    private class FakeCache : CameraCache {
        val cameras = mutableMapOf<String, List<Camera>>()
        val packs = sortedMapOf<String, InstalledPack>()

        fun ids(country: String) = cameras[country].orEmpty().map { it.id }.toSet()

        override suspend fun load(): LocalCameras =
            LocalCameras(cameras.values.flatten(), emptyList(), packs.values.toList())

        override suspend fun packs() = packs.values.toList()

        override suspend fun addPack(country: String) {
            packs.putIfAbsent(country, InstalledPack(country, null, 0, null))
        }

        override suspend fun removePack(country: String) {
            packs.remove(country)
            cameras.remove(country)
        }

        override suspend fun etag(country: String): String? = null

        override suspend fun replaceAll(
            country: String,
            cameras: List<Camera>,
            sections: List<AvgSection>,
            version: Long,
            etag: String?,
        ) {
            this.cameras[country] = cameras
            packs[country] = InstalledPack(country, version, cameras.size, 1)
        }

        override suspend fun applyDelta(
            country: String,
            upserts: List<Camera>,
            deletes: List<Int>,
            sections: List<AvgSection>,
            version: Long,
        ) {
            val byId = cameras[country].orEmpty().associateBy { it.id }.toMutableMap()
            deletes.forEach { byId.remove(it) }
            upserts.forEach { byId[it.id] = it }
            cameras[country] = byId.values.toList()
            packs[country] = InstalledPack(country, version, byId.size, 1)
        }

        override suspend fun touch(country: String) = Unit
    }
}
