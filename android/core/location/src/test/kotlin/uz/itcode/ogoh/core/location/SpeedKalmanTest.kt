package uz.itcode.ogoh.core.location

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SpeedKalmanTest {
    @Test
    fun `first measurement is taken as is`() {
        assertEquals(12.0, SpeedKalman().update(12.0, null, 1.0), 1e-9)
    }

    @Test
    fun `converges to a constant speed`() {
        val k = SpeedKalman()
        var v = 0.0
        repeat(20) { v = k.update(25.0, 1.0, 1.0) }
        assertEquals(25.0, v, 0.01)
    }

    @Test
    fun `reset forgets history`() {
        val k = SpeedKalman()
        repeat(5) { k.update(30.0, 1.0, 1.0) }
        k.reset()
        assertEquals(5.0, k.update(5.0, 1.0, 1.0), 1e-9)
    }
}
