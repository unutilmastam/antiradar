package uz.itcode.ogoh.hw.laser

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import uz.itcode.ogoh.core.model.LaserSensor
import uz.itcode.ogoh.core.model.SignalKind

/** Same byte vectors as firmware/laser-module/test/test_protocol: both sides agree on 08 §4. */
class LaserProtocolTest {
    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    @Test
    fun `event layout`() {
        val signal = LaserProtocol.event(bytes(1, 1, 1, 200, 0x34, 0x12, 0x56, 0x00, 0xD4, 0xC3, 0xB2, 0xA1), 99)

        assertEquals(SignalKind.LASER, signal?.kind)
        assertEquals(LaserSensor.REAR, signal?.sensor)
        assertEquals(200, signal?.strength)
        assertEquals(0x1234, signal?.prfHz)
        assertEquals(0x56, signal?.pulses)
        assertEquals(99L, signal?.timeMs)
    }

    @Test
    fun `malformed events are dropped`() {
        assertNull(LaserProtocol.event(bytes(1, 1, 0), 0))
        assertNull(LaserProtocol.event(bytes(2, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0), 0))
        assertNull(LaserProtocol.event(bytes(1, 9, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0), 0))
        assertNull(LaserProtocol.event(bytes(1, 1, 5, 0, 0, 0, 0, 0, 0, 0, 0, 0), 0))
    }

    @Test
    fun `status layout and firmware version`() {
        val status = LaserProtocol.status(bytes(1, 3, 0x70, 0x30, 0xFB, 130, 0x40, 0x02))

        assertEquals(ModuleStatus(true, true, false, 12_400, -5, 130, FirmwareVersion(0, 9, 0)), status)
        assertEquals("1.1.2", FirmwareVersion.of(0x0842).toString())
        assertEquals(0x0842, FirmwareVersion(1, 1, 2).code)
    }

    @Test
    fun `config round trip`() {
        val config = ModuleConfig(Sensitivity.HIGH, buzzer = false, rear = true)

        assertArrayEquals(bytes(2, 0, 1, 0), LaserProtocol.encode(config))
        assertEquals(config, LaserProtocol.config(bytes(2, 0, 1, 0)))
        assertNull(LaserProtocol.config(bytes(3, 0, 0, 0)))
        assertArrayEquals(bytes(2), LaserProtocol.encode(ModuleCommand.LEARN_ON))
    }

    @Test
    fun `raw packet`() {
        val raw = LaserProtocol.raw(bytes(1, 3, 0, 0, 0x09, 0x03, 0, 0, 0xE8, 0x03, 0xFF, 0xFF, 0x01, 0x00))

        assertEquals(RawPacket(LaserSensor.FRONT, 777, listOf(1000, 65535, 1)), raw)
        assertNull(LaserProtocol.raw(bytes(1, 5, 0, 0, 0, 0, 0, 0, 1, 0)))
    }
}
