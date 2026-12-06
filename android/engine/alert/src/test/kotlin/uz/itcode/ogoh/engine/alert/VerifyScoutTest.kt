package uz.itcode.ogoh.engine.alert

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.core.model.CandidateObject
import uz.itcode.ogoh.core.model.Fix
import uz.itcode.ogoh.core.model.GeoMath
import uz.itcode.ogoh.core.model.GeoPoint

class VerifyScoutTest {
    private fun target(id: Int, meters: Double, side: Double = 0.0, heading: Int? = 90) =
        CandidateObject(id, CameraType.SPEED_FIXED, Drive.ahead(meters, side), heading)

    /** Drives east at [kmh] for [seconds] from [startM] along the test road; returns (metres, asked id). */
    private fun drive(
        scout: VerifyScout,
        targets: List<CandidateObject>,
        kmh: Double,
        seconds: Int,
        startM: Double = 0.0,
        startMs: Long = 0,
    ): List<Pair<Double, Int>> {
        val asked = ArrayList<Pair<Double, Int>>()
        var meters = startM
        repeat(seconds) { second ->
            meters += kmh / Fix.MPS_TO_KMH
            val point: GeoPoint = GeoMath.offset(Drive.ORIGIN, 90.0, meters)
            val fix = Fix(point, kmh / Fix.MPS_TO_KMH, 90.0, 5.0, startMs + second * 1_000L)
            scout.update(fix, targets)?.let { asked += meters to it.id }
        }
        return asked
    }

    @Test
    fun `asks once, 30 to 80 m after passing`() {
        val asked = drive(VerifyScout(), listOf(target(1, 500.0)), kmh = 60.0, seconds = 60)

        assertEquals(1, asked.size)
        val (at, id) = asked.single()
        assertEquals(1, id)
        assertTrue(at - 500.0 in 30.0..80.0, "asked at ${at - 500.0} m past")
    }

    @Test
    fun `no prompt above 110 kmh, for the other direction or a side road`() {
        val scout = VerifyScout()
        val fast = drive(scout, listOf(target(1, 500.0)), kmh = 120.0, seconds = 30)
        val other = drive(VerifyScout(), listOf(target(2, 500.0, heading = 270)), kmh = 60.0, seconds = 60)
        val side = drive(VerifyScout(), listOf(target(3, 500.0, side = 150.0)), kmh = 60.0, seconds = 60)

        assertEquals(emptyList<Pair<Double, Int>>(), fast + other + side)
    }

    @Test
    fun `at most 3 a trip and 3 minutes apart`() {
        val scout = VerifyScout()
        // Targets every 500 m at 60 km/h: one passed every 30 s.
        val targets = (1..8).map { target(it, it * 500.0) }

        val asked = drive(scout, targets, kmh = 60.0, seconds = 600)

        assertEquals(listOf(1, 7), asked.map { it.second }.take(2), "the 2nd prompt waits 3 minutes")
        val noGap = VerifyScout(rules = VerifyRules(minGapMs = 0))
        assertEquals(listOf(1, 2, 3), drive(noGap, targets, kmh = 60.0, seconds = 600).map { it.second })
        scout.reset()
        assertEquals(1, drive(scout, listOf(target(9, 500.0)), kmh = 60.0, seconds = 60).size)
    }
}
