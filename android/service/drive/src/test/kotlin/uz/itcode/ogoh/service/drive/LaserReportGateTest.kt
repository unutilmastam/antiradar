package uz.itcode.ogoh.service.drive

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import uz.itcode.ogoh.core.model.ExternalSignal
import uz.itcode.ogoh.core.model.Fix
import uz.itcode.ogoh.core.model.GeoPoint
import uz.itcode.ogoh.core.model.LaserSensor
import uz.itcode.ogoh.core.model.SignalKind

class LaserReportGateTest {
    private val laser = ExternalSignal(SignalKind.LASER, LaserSensor.FRONT, 300, 80, 12, 0)

    // 0.001° of latitude ≈ 111 m.
    private fun fix(northM: Double, accuracy: Double = 5.0) =
        Fix(GeoPoint(41.3 + northM / 111_000.0, 69.24), 20.0, 0.0, accuracy, 0)

    @Test
    fun `reports a laser hit once per 300 m or 5 min`() {
        val gate = LaserReportGate()
        assertTrue(gate.accept(laser, fix(0.0), 0, simulating = false))
        assertFalse(gate.accept(laser, fix(100.0), 10_000, simulating = false), "same place, same minute")
        assertTrue(gate.accept(laser, fix(400.0), 20_000, simulating = false), "300 m further")
        assertTrue(gate.accept(laser, fix(450.0), 20_000 + 5 * 60_000L, simulating = false), "5 min later")
    }

    @Test
    fun `never tests, noise, poor fixes or simulations`() {
        val gate = LaserReportGate()
        assertFalse(gate.accept(laser.copy(kind = SignalKind.TEST), fix(0.0), 0, simulating = false))
        assertFalse(gate.accept(laser.copy(kind = SignalKind.NOISE), fix(0.0), 0, simulating = false))
        assertFalse(gate.accept(laser, fix(0.0, accuracy = 45.0), 0, simulating = false))
        assertFalse(gate.accept(laser, fix(0.0).copy(isPredicted = true), 0, simulating = false))
        assertFalse(gate.accept(laser, fix(0.0), 0, simulating = true))
        assertFalse(gate.accept(laser, null, 0, simulating = false))
        assertTrue(gate.accept(laser, fix(0.0), 0, simulating = false), "rejected hits do not count")
    }
}
