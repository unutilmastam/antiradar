package uz.itcode.ogoh.core.database

import androidx.room.Room
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import uz.itcode.ogoh.core.model.AvgSection
import uz.itcode.ogoh.core.model.Camera
import uz.itcode.ogoh.core.model.CameraStatus
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.core.model.GeoPoint
import uz.itcode.ogoh.core.model.InstalledPack

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CameraLocalStoreTest {
    private val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), OgohDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    private val store = CameraLocalStore(db) { NOW }

    private fun camera(id: Int, status: CameraStatus = CameraStatus.ACTIVE) =
        Camera(id, CameraType.SPEED_FIXED, GeoPoint(41.3 + id * 0.001, 69.2), 90, 70, 0.9f, status, 0)

    @After
    fun close() = db.close()

    @Test
    fun emptyStoreHasNoVersion() = runBlocking {
        val local = store.load()
        assertEquals(0, local.cameras.size)
        assertNull(local.version)
    }

    @Test
    fun snapshotReplacesOnlyItsPackAndKeepsVersionAndEtag() = runBlocking {
        store.replaceAll("UZ", (1..1200).map { camera(it) }, listOf(AvgSection(1, 1, 2, 5000, 70)), 10, "\"v10\"")
        store.replaceAll("RU", listOf(camera(5000)), emptyList(), 10, null)
        store.replaceAll("UZ", listOf(camera(7)), emptyList(), 11, "\"v11\"")

        val local = store.load()
        assertEquals(listOf(7, 5000), local.cameras.map { it.id }.sorted())
        assertEquals(emptyList<AvgSection>(), local.avgSections)
        assertEquals(listOf(InstalledPack("RU", 10, 1, NOW), InstalledPack("UZ", 11, 1, NOW)), local.packs)
        assertEquals("\"v11\"", store.etag("UZ"))
    }

    @Test
    fun deltaUpsertsDeletesAndMovesVersion() = runBlocking {
        store.replaceAll("UZ", listOf(camera(1), camera(2), camera(3)), emptyList(), 10, "\"e\"")
        store.applyDelta(
            country = "UZ",
            upserts = listOf(camera(2, CameraStatus.STALE), camera(4)),
            deletes = listOf(3, 99),
            sections = listOf(AvgSection(5, 1, 4, 3000, 60)),
            version = 12,
        )

        val local = store.load()
        assertEquals(listOf(1, 2, 4), local.cameras.map { it.id }.sorted())
        assertEquals(CameraStatus.STALE, local.cameras.first { it.id == 2 }.status)
        assertEquals(1, local.avgSections.size)
        assertEquals(listOf(InstalledPack("UZ", 12, 3, NOW)), store.packs())
        assertEquals("\"e\"", store.etag("UZ"))
    }

    @Test
    fun removingAPackDeletesOnlyItsData() = runBlocking {
        store.replaceAll("UZ", listOf(camera(1)), listOf(AvgSection(1, 1, 1, 100, 70)), 10, null)
        store.replaceAll("RU", listOf(camera(500), camera(501)), listOf(AvgSection(2, 500, 501, 900, 60)), 10, null)
        store.addPack("KZ")
        store.addPack("UZ")

        store.removePack("RU")

        val local = store.load()
        assertEquals(listOf(1), local.cameras.map { it.id })
        assertEquals(listOf(1), local.avgSections.map { it.id })
        assertEquals(listOf("KZ" to null, "UZ" to 10L), local.packs.map { it.code to it.version })
    }

    @Test
    fun unknownTypeFromANewerServerIsSkipped() = runBlocking {
        db.cameras().upsert(listOf(camera(1).toEntity().copy(type = "SPACE_LASER"), camera(2).toEntity()))
        assertEquals(listOf(2), store.load().cameras.map { it.id })
    }

    private companion object {
        const val NOW = 1_000L
    }
}
