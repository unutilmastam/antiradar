package uz.itcode.ogoh.engine.alert

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import uz.itcode.ogoh.core.model.AlertEvent
import uz.itcode.ogoh.core.model.AlertStage
import uz.itcode.ogoh.core.model.AvgSection
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.engine.alert.Drive.Companion.ahead
import uz.itcode.ogoh.engine.alert.Drive.Companion.camera

class AlertEngineTest {
    private fun drive(vararg cameras: uz.itcode.ogoh.core.model.Camera, config: AlertConfig = AlertConfig()) =
        Drive(AlertEngine(config), CameraIndex.build(cameras.toList(), emptyList(), version = 1))

    @Test
    fun `needs two matching fixes before the first announcement`() {
        val d = drive(camera(1, ahead(400.0)))
        d.fix(90.0, 60.0)
        assertEquals(0, d.count<AlertEvent.Started>())
        d.go(90.0, 60.0, 1)
        assertEquals(1, d.count<AlertEvent.Started>())
        assertEquals(AlertStage.APPROACH, d.frame.alerts.single().stage)
    }

    @Test
    fun `repeated state with the same fix is not counted twice`() {
        val d = drive(camera(1, ahead(400.0)))
        d.fix(90.0, 60.0)
        d.fix(90.0, 60.0)
        assertEquals(0, d.count<AlertEvent.Started>())
    }

    @Test
    fun `no new alert while standing, an existing one is frozen`() {
        val d = drive(camera(1, ahead(250.0)), camera(2, ahead(700.0)))
        d.fix(90.0, 2.0)
        d.go(90.0, 0.0, 5)
        assertEquals(0, d.count<AlertEvent.Started>())

        d.go(90.0, 40.0, 2)
        assertEquals(1, d.count<AlertEvent.Started>())
        d.go(90.0, 0.0, 120)
        assertTrue(d.frame.frozen)
        assertEquals(listOf(1), d.frame.alerts.map { it.cameraId })
        assertEquals(0, d.count<AlertEvent.Cancelled>())
    }

    @Test
    fun `GPS loss keeps alerts for 30 s, then drops them silently`() {
        val d = drive(camera(1, ahead(400.0)))
        d.go(90.0, 60.0, 3)
        d.lost(25)
        assertEquals(1, d.frame.alerts.size)
        assertTrue(d.frame.frozen)
        d.lost(10)
        assertTrue(d.frame.alerts.isEmpty())
        assertEquals(0, d.count<AlertEvent.Passed>() + d.count<AlertEvent.Cancelled>())
    }

    @Test
    fun `over needs two fixes above limit plus tolerance, beeps every 2 s then every 1 s`() {
        val d = drive(camera(1, ahead(450.0), limit = 60), config = AlertConfig(toleranceKmh = 5))
        d.go(90.0, 64.0, 5)
        assertEquals(1, d.count<AlertEvent.Started>())
        assertEquals(0, d.count<AlertEvent.Over>(), "64 is within +5")
        d.go(90.0, 80.0, 1)
        assertEquals(0, d.count<AlertEvent.Over>())
        d.go(90.0, 80.0, 1)
        assertEquals(1, d.count<AlertEvent.Over>())
        assertTrue(d.frame.alerts.single().over)

        d.events.clear()
        d.go(90.0, 80.0, 4)
        assertEquals(2, d.events.count { it is AlertEvent.OverBeep && !it.near })
        // Now within max(150, v·8 s) = 178 m: NEAR, beeps every second.
        d.go(90.0, 80.0, 8)
        assertTrue(d.events.any { it is AlertEvent.Near && it.overLimit })
        val nearBeeps = d.events.count { it is AlertEvent.OverBeep && it.near }
        assertTrue(nearBeeps >= 4, "near beeps: $nearBeeps")
    }

    @Test
    fun `unknown limit never goes OVER`() {
        val d = drive(camera(1, ahead(500.0), limit = null))
        d.go(90.0, 150.0, 10)
        assertEquals(0, d.count<AlertEvent.Over>())
    }

    @Test
    fun `passed camera is not announced again within 10 minutes in the same direction`() {
        val d = drive(camera(1, ahead(400.0), heading = null))
        d.go(90.0, 60.0, 26)
        assertEquals(1, d.count<AlertEvent.Passed>())
        assertEquals(AlertStage.PASSED, d.frame.alerts.single().stage, "card stays 1.5 s")
        d.go(90.0, 60.0, 2)
        assertTrue(d.frame.alerts.isEmpty())

        // Loop back to before the camera (as on a ring road) and pass again.
        d.position = Drive.ORIGIN
        d.go(90.0, 60.0, 30)
        assertEquals(1, d.count<AlertEvent.Started>())
        d.timeMs += 11 * 60_000L
        d.position = Drive.ORIGIN
        d.go(90.0, 60.0, 30)
        assertEquals(2, d.count<AlertEvent.Started>())
    }

    @Test
    fun `cameras closer than 80 m start as one group with one announcement`() {
        val d = drive(camera(1, ahead(300.0)), camera(2, ahead(370.0)))
        d.go(90.0, 30.0, 2)
        val started = d.events.filterIsInstance<AlertEvent.Started>()
        assertEquals(1, started.size)
        assertEquals(2, started.single().groupSize)
        assertEquals(2, d.frame.alerts.first().groupSize)
        assertEquals(0, d.frame.alerts[1].groupSize)
    }

    @Test
    fun `alerts are sorted nearest first`() {
        val d = drive(camera(1, ahead(700.0)), camera(2, ahead(450.0)))
        d.go(90.0, 100.0, 2)
        assertEquals(listOf(2, 1), d.frame.alerts.map { it.cameraId })
    }

    @Test
    fun `early types are announced from further away`() {
        val d = drive(camera(1, ahead(550.0), type = CameraType.POLICE_POST), camera(2, ahead(560.0, side = 400.0)))
        d.go(90.0, 40.0, 2)
        assertEquals(listOf(1), d.frame.alerts.map { it.cameraId }, "L = 300 + 300 for a police post")
    }

    @Test
    fun `average section from AVG_START to AVG_END`() {
        val start = camera(1, ahead(200.0), type = CameraType.AVG_START)
        val end = camera(2, ahead(2_200.0), type = CameraType.AVG_END)
        val index = CameraIndex.build(listOf(start, end), listOf(AvgSection(5, 1, 2, 2_000, 70)), version = 1)
        val d = Drive(AlertEngine(), index)
        d.go(90.0, 72.0, 15)
        assertEquals(1, d.count<AlertEvent.AverageStarted>())
        d.go(90.0, 72.0, 30)
        val state = checkNotNull(d.frame.average)
        assertEquals(72.0, checkNotNull(state.averageKmh), 0.5)
        assertEquals(1, d.count<AlertEvent.AverageOver>())
        d.go(90.0, 72.0, 90)
        assertEquals(1, d.count<AlertEvent.AverageEnded>())
        assertEquals(null, d.frame.average)
    }
}
