package uz.itcode.ogoh.core.designsystem

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import uz.itcode.ogoh.core.designsystem.format.AverageSpeedLevel
import uz.itcode.ogoh.core.designsystem.format.DistanceUnit
import uz.itcode.ogoh.core.designsystem.format.averageSpeedLevel
import uz.itcode.ogoh.core.designsystem.format.formatDistance
import uz.itcode.ogoh.core.designsystem.format.formatSpeed

class DistanceFormatTest {
    @ParameterizedTest
    @CsvSource(
        "0, 0, Meters",
        "42, 40, Meters",
        "43, 45, Meters",
        "97, 95, Meters",
        "99, 100, Meters",
        "104, 100, Meters",
        "425, 430, Meters",
        "994, 990, Meters",
        "995, 1.0, Kilometers",
        "1234, 1.2, Kilometers",
        "1250, 1.3, Kilometers",
        "12049, 12.0, Kilometers",
        "-5, 0, Meters",
    )
    fun `rounds as in 07 section 1_3`(meters: Int, value: String, unit: DistanceUnit) {
        val result = formatDistance(meters)
        assertEquals(value, result.value)
        assertEquals(unit, result.unit)
    }

    @ParameterizedTest
    @CsvSource("87, 87", "0, 0", "-3, 0")
    fun `formats speed`(kmh: Int, text: String) {
        assertEquals(text, formatSpeed(kmh))
    }

    @org.junit.jupiter.api.Test
    fun `unknown speed is a dash`() {
        assertEquals("—", formatSpeed(null))
    }

    @ParameterizedTest
    @CsvSource(
        "60, 70, Normal",
        "66, 70, Normal",
        "67, 70, Near",
        "70, 70, Near",
        "71, 70, Over",
    )
    fun `average speed tone follows 07 section 2`(avg: Int, limit: Int, level: AverageSpeedLevel) {
        assertEquals(level, averageSpeedLevel(avg, limit))
    }

    @org.junit.jupiter.api.Test
    fun `unknown limit is never a warning`() {
        assertEquals(AverageSpeedLevel.Normal, averageSpeedLevel(150, null))
    }
}
