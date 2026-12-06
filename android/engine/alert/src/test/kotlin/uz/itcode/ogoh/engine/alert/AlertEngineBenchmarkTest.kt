package uz.itcode.ogoh.engine.alert

import kotlin.random.Random
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import uz.itcode.ogoh.core.model.Camera
import uz.itcode.ogoh.core.model.CameraStatus
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.core.model.GeoMath
import uz.itcode.ogoh.core.model.GeoPoint

/**
 * `onFix` budget (03 §8): ≤ 2 ms on a Cortex-A7 head unit. The JVM is much faster, so this test
 * uses a 4× stricter limit (0.5 ms) as a stand-in, on a city-dense base of 10 000 cameras.
 */
class AlertEngineBenchmarkTest {
    @Test
    fun `update stays below budget with 10k cameras`() {
        val random = Random(42)
        val center = GeoPoint(41.31, 69.27)
        // 10 000 cameras in a 30 × 30 km square: ~11 per km², denser than any real city.
        val cameras = (1..10_000).map { id ->
            val point = GeoMath.offset(
                GeoMath.offset(center, 0.0, random.nextDouble(-15_000.0, 15_000.0)),
                90.0,
                random.nextDouble(-15_000.0, 15_000.0),
            )
            Camera(
                id,
                CameraType.entries[id % CameraType.entries.size],
                point,
                random.nextInt(360),
                70,
                0.9f,
                CameraStatus.ACTIVE,
                0,
            )
        }
        val index = CameraIndex.build(cameras, emptyList(), version = 1)
        val drive = Drive(AlertEngine(), index, GeoMath.offset(center, 270.0, 14_000.0))
        drive.go(90.0, 120.0, WARMUP)

        val started = System.nanoTime()
        drive.go(90.0, 120.0, MEASURED)
        val perFixMs = (System.nanoTime() - started) / 1e6 / MEASURED
        println("AlertEngine.update: %.4f ms per fix".format(perFixMs))
        assertTrue(perFixMs < JVM_BUDGET_MS, "per fix $perFixMs ms")
    }

    private companion object {
        const val WARMUP = 300
        const val MEASURED = 800
        const val JVM_BUDGET_MS = 0.5
    }
}
