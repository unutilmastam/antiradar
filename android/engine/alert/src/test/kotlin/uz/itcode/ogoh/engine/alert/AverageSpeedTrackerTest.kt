package uz.itcode.ogoh.engine.alert

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import uz.itcode.ogoh.core.model.AlertEvent
import uz.itcode.ogoh.core.model.AvgSection
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.core.model.Fix
import uz.itcode.ogoh.core.model.GeoMath
import uz.itcode.ogoh.engine.alert.Drive.Companion.ORIGIN
import uz.itcode.ogoh.engine.alert.Drive.Companion.camera

class AverageSpeedTrackerTest {
    private val section = AvgSection(7, 1, 2, 1_000, 60)
    private val start = camera(1, ORIGIN, type = CameraType.AVG_START)
    private val events = ArrayList<AlertEvent>()

    private fun fix(meters: Double, seconds: Int) =
        Fix(GeoMath.offset(ORIGIN, 90.0, meters), 0.0, 90.0, 5.0, timeMs = seconds * 1_000L)

    @Test
    fun `allowed speed for the rest of the section (03 §5)`() {
        val tracker = AverageSpeedTracker()
        tracker.onPassed(start, fix(0.0, 0), listOf(section), events)
        tracker.onFix(fix(500.0, 20), events)
        val state = checkNotNull(tracker.state)
        // 500 m in 20 s = 90 km/h; 1000 m at 60 km/h is 60 s, so 500 m are left for 40 s = 45 km/h.
        assertEquals(90.0, checkNotNull(state.averageKmh), 0.5)
        assertEquals(45.0, checkNotNull(state.allowedKmh), 0.5)
        assertEquals(500.0, state.remainingM, 1.0)
        assertTrue(events.any { it is AlertEvent.AverageOver })
    }

    @Test
    fun `no time left means the section average is already broken`() {
        val tracker = AverageSpeedTracker()
        tracker.onPassed(start, fix(0.0, 0), listOf(section), events)
        tracker.onFix(fix(300.0, 61), events)
        val state = checkNotNull(tracker.state)
        assertTrue(state.exceeded)
        assertNull(state.allowedKmh)
    }

    @Test
    fun `allowed speed is capped at 150`() {
        val tracker = AverageSpeedTracker()
        tracker.onPassed(start, fix(0.0, 0), listOf(section), events)
        tracker.onFix(fix(50.0, 50), events)
        assertEquals(150.0, checkNotNull(tracker.state?.allowedKmh), 0.01)
    }

    @Test
    fun `leaving the road ends the section after 1·3 × length`() {
        val tracker = AverageSpeedTracker()
        tracker.onPassed(start, fix(0.0, 0), listOf(section), events)
        tracker.onFix(fix(1_250.0, 60), events)
        assertTrue(tracker.state != null)
        tracker.onFix(fix(1_350.0, 65), events)
        assertNull(tracker.state)
        assertTrue(events.last() is AlertEvent.AverageEnded)
    }

    @Test
    fun `unknown section and foreign AVG_END are ignored`() {
        val tracker = AverageSpeedTracker()
        tracker.onPassed(camera(9, ORIGIN, type = CameraType.AVG_START), fix(0.0, 0), listOf(section), events)
        assertNull(tracker.state)
        tracker.onPassed(start, fix(0.0, 0), listOf(section), events)
        tracker.onPassed(camera(3, ORIGIN, type = CameraType.AVG_END), fix(10.0, 1), listOf(section), events)
        assertTrue(tracker.state != null)
    }
}
