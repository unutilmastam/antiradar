package uz.itcode.ogoh.engine.alert

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import uz.itcode.ogoh.core.model.ExternalSignal
import uz.itcode.ogoh.core.model.LaserSensor
import uz.itcode.ogoh.core.model.SignalKind

class LaserTrackerTest {
    private fun signal(kind: SignalKind, atMs: Long, sensor: LaserSensor = LaserSensor.FRONT) =
        ExternalSignal(kind, sensor, prfHz = 1000, strength = 120, pulses = 40, timeMs = atMs)

    @Test
    fun `first packet starts at once and lasts six seconds`() {
        val tracker = LaserTracker()

        assertEquals(LaserTracker.Update.STARTED, tracker.onSignal(signal(SignalKind.LASER, 1_000), 1_000))
        assertNotNull(tracker.active(6_999))
        assertNull(tracker.active(7_000))
    }

    @Test
    fun `every new packet extends the alert`() {
        val tracker = LaserTracker()
        tracker.onSignal(signal(SignalKind.LASER, 0), 0)

        assertEquals(
            LaserTracker.Update.EXTENDED,
            tracker.onSignal(signal(SignalKind.LASER, 5_000, LaserSensor.REAR), 5_000),
        )

        val alert = tracker.active(10_000)
        assertNotNull(alert)
        assertEquals(LaserSensor.REAR, alert?.sensor)
        assertEquals(0L, alert?.startedAtMs)
        assertNull(tracker.active(11_000))
        assertEquals(LaserTracker.Update.STARTED, tracker.onSignal(signal(SignalKind.LASER, 12_000), 12_000))
    }

    @Test
    fun `noise and radar do not alert`() {
        val tracker = LaserTracker()

        assertEquals(LaserTracker.Update.IGNORED, tracker.onSignal(signal(SignalKind.NOISE, 0), 0))
        assertEquals(LaserTracker.Update.IGNORED, tracker.onSignal(signal(SignalKind.RADAR, 0), 0))
        assertNull(tracker.active(1))
    }

    @Test
    fun `test signal is marked and a real packet clears the mark`() {
        val tracker = LaserTracker()
        tracker.onSignal(signal(SignalKind.TEST, 0), 0)
        assertTrue(tracker.active(100)?.test == true)

        tracker.onSignal(signal(SignalKind.LASER, 200), 200)

        assertFalse(tracker.active(300)?.test ?: true)
    }

    @Test
    fun `engine forwards signals and reset clears them`() {
        val engine = AlertEngine()
        engine.laser.onSignal(signal(SignalKind.LASER, 0), 0)
        assertNotNull(engine.laser.active(100))

        engine.reset()

        assertNull(engine.laser.active(100))
    }
}
