package uz.itcode.ogoh.engine.alert

import kotlin.random.Random
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import uz.itcode.ogoh.core.model.Camera
import uz.itcode.ogoh.core.model.CameraStatus
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.core.model.GeoMath
import uz.itcode.ogoh.core.model.GeoPoint
import uz.itcode.ogoh.core.model.LiveEvent

class CameraIndexTest {
    private val tashkent = GeoPoint(41.311081, 69.240562)

    private fun camera(id: Int, point: GeoPoint) =
        Camera(id, CameraType.SPEED_FIXED, point, 90, 70, 0.9f, CameraStatus.ACTIVE, 0)

    @Test
    fun `finds cameras across a cell border and ignores far ones`() {
        // 41.311 sits near the 41.31 border: a camera 600 m north lies in the next cell row.
        val north = camera(1, GeoMath.offset(tashkent, 0.0, 600.0))
        val south = camera(2, GeoMath.offset(tashkent, 180.0, 300.0))
        val far = camera(3, GeoMath.offset(tashkent, 90.0, 10_000.0))
        val index = CameraIndex.build(listOf(north, south, far), emptyList(), version = 5)

        assertEquals(setOf(1, 2), index.near(tashkent).map { it.id }.toSet())
        assertEquals(listOf(2, 1), index.within(tashkent, 700.0).map { it.first.id })
        assertEquals(listOf(2), index.within(tashkent, 400.0).map { it.first.id })
        assertEquals(5, index.version)
        assertEquals(far, index[3])
        assertNull(index[4])
    }

    @Test
    fun `live events join the index with negated ids and replace the previous layer`() {
        val fixed = camera(10, tashkent)
        val radar = LiveEvent(10, CameraType.MOBILE_RADAR, GeoMath.offset(tashkent, 0.0, 200.0), 0, 1, 1_000)
        val post = LiveEvent(11, CameraType.POLICE_POST, GeoMath.offset(tashkent, 90.0, 200.0), null, 3, 1_000)
        val base = CameraIndex.build(listOf(fixed), emptyList(), version = 7)

        val first = base.withLive(listOf(radar, post))
        val second = first.withLive(listOf(post))

        assertEquals(setOf(10, -10, -11), first.near(tashkent).map { it.id }.toSet())
        assertEquals(10, first[-10]?.liveEventId)
        assertTrue(first[-10]?.isLive == true && first[10]?.isLive == false)
        assertEquals(setOf(10, -11), second.near(tashkent).map { it.id }.toSet())
        assertEquals(1, second.fixedCount)
        assertEquals(7, second.version)
    }

    @Test
    fun `matches a brute force search on random data`() {
        val random = Random(42)
        val cameras = (1..3000).map { id ->
            camera(id, GeoPoint(41.0 + random.nextDouble() * 0.5, 69.0 + random.nextDouble() * 0.5))
        }
        val index = CameraIndex.build(cameras, emptyList(), version = 1)
        repeat(200) {
            val p = GeoPoint(41.05 + random.nextDouble() * 0.4, 69.05 + random.nextDouble() * 0.4)
            val expected = cameras.filter { GeoMath.distanceM(p, it.point) <= 800.0 }.map { it.id }.toSet()
            assertEquals(expected, index.within(p, 800.0).map { it.first.id }.toSet())
        }
    }

    @Test
    fun `empty index answers without data`() {
        assertTrue(CameraIndex.Empty.near(tashkent).isEmpty())
        assertEquals(0, CameraIndex.Empty.size)
    }
}
