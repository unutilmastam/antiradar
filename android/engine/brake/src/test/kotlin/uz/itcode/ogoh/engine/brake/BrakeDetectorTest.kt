package uz.itcode.ogoh.engine.brake

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import uz.itcode.ogoh.core.model.Fix
import uz.itcode.ogoh.core.model.GeoMath
import uz.itcode.ogoh.core.model.GeoPoint

class BrakeDetectorTest {
    private val start = GeoPoint(39.654, 66.959)

    /** Drives east at 1 Hz through [speeds] (km/h); [heading] and [accuracy] per second. */
    private fun drive(
        detector: BrakeDetector,
        speeds: List<Double>,
        heading: (Int) -> Double = { 90.0 },
        accuracy: (Int) -> Double = { 5.0 },
    ): List<BrakeEvent> {
        var point = start
        val events = ArrayList<BrakeEvent>()
        speeds.forEachIndexed { second, kmh ->
            point = GeoMath.offset(point, heading(second), kmh / Fix.MPS_TO_KMH)
            val fix = Fix(point, kmh / Fix.MPS_TO_KMH, heading(second), accuracy(second), second * 1_000L)
            detector.onFix(fix)?.let(events::add)
        }
        return events
    }

    /** [cruise] for 15 s, down to [low] over [down] s, [hold] s there, back up, cruise again. */
    private fun profile(cruise: Double, low: Double, down: Int = 6, hold: Int = 2, up: Int = 6): List<Double> =
        List(15) { cruise } +
            List(down) { cruise - (cruise - low) * (it + 1) / down } +
            List(hold) { low } +
            List(up) { low + (cruise - low) * (it + 1) / up } +
            List(15) { cruise }

    @Test
    fun `slowing for a camera is an event at the slowest point`() {
        val events = drive(BrakeDetector(), profile(cruise = 82.0, low = 60.0))

        val event = events.single()
        assertEquals(60, event.vmin)
        assertTrue(event.v0 in 80..82, "v0 ${event.v0}")
        assertTrue(event.v1 >= 68)
        assertEquals(90, event.headingDeg)
        assertEquals(5, event.accuracyM)
    }

    @Test
    fun `a traffic light stop, a jam and a gentle lift are not events`() {
        assertEquals(emptyList<BrakeEvent>(), drive(BrakeDetector(), profile(cruise = 60.0, low = 0.0, hold = 20)))
        assertEquals(emptyList<BrakeEvent>(), drive(BrakeDetector(), profile(cruise = 70.0, low = 15.0)))
        assertEquals(emptyList<BrakeEvent>(), drive(BrakeDetector(), profile(cruise = 80.0, low = 74.0)))
    }

    @Test
    fun `a turn, a slow road and bad GPS are not events`() {
        val turnAt = 15..40
        val turned = drive(BrakeDetector(), profile(82.0, 60.0), heading = {
            if (it in
                turnAt
            ) {
                90.0 + (it - 15) * 4
            } else {
                90.0
            }
        })
        assertEquals(emptyList<BrakeEvent>(), turned)
        assertEquals(emptyList<BrakeEvent>(), drive(BrakeDetector(), profile(cruise = 40.0, low = 25.0)))
        assertEquals(
            emptyList<BrakeEvent>(),
            drive(BrakeDetector(), profile(82.0, 60.0), accuracy = {
                if (it ==
                    20
                ) {
                    25.0
                } else {
                    5.0
                }
            }),
        )
    }

    @Test
    fun `no recovery within 600 m, or a long slow decline, is not an event`() {
        val noRecovery = List(15) { 80.0 } + List(6) { 80.0 - (it + 1) * 4 } + List(60) { 56.0 }
        assertEquals(emptyList<BrakeEvent>(), drive(BrakeDetector(), noRecovery))
        // 80 → 60 over 40 s ≈ 780 m of braking: a road change, not a camera.
        val slow = List(15) { 80.0 } + List(40) { 80.0 - (it + 1) * 0.5 } + List(15) { 75.0 }
        assertEquals(emptyList<BrakeEvent>(), drive(BrakeDetector(), slow))
    }

    @Test
    fun `slowdowns at a known camera are left out`() {
        val known = BrakeDetector(nearKnownCamera = { true })
        assertEquals(emptyList<BrakeEvent>(), drive(known, profile(82.0, 60.0)))
        assertNotNull(drive(BrakeDetector(nearKnownCamera = { false }), profile(82.0, 60.0)).singleOrNull())
    }

    @Test
    fun `two cameras on one trip are two events`() {
        val trip = profile(82.0, 60.0) + profile(82.0, 58.0)
        assertEquals(listOf(60, 58), drive(BrakeDetector(), trip).map { it.vmin })
    }
}
