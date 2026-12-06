package uz.itcode.ogoh.core.designsystem

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import uz.itcode.ogoh.core.designsystem.theme.OgohPalette
import uz.itcode.ogoh.core.designsystem.theme.OgohPalette.Companion.nightDimmed
import uz.itcode.ogoh.core.designsystem.theme.contrastRatio

/** Contrast requirements from docs/06-design-system.md §1.3. */
class PaletteContrastTest {
    @ParameterizedTest
    @MethodSource("dayPalettes")
    fun `primary text on base is at least 15 to 1`(palette: OgohPalette) {
        assertAtLeast(15.0, palette.textPrimary, palette.bgBase)
    }

    @Test
    fun `night dimmed primary text keeps at least 7 to 1`() {
        val night = OgohPalette.Dark.nightDimmed()
        assertAtLeast(7.0, night.textPrimary, night.bgBase)
    }

    @ParameterizedTest
    @MethodSource("palettes")
    fun `secondary text on raised is at least 6 to 1`(palette: OgohPalette) {
        assertAtLeast(6.0, palette.textSecondary, palette.bgRaised)
    }

    @ParameterizedTest
    @MethodSource("palettes")
    fun `state colors on cards are at least 4_5 to 1`(palette: OgohPalette) {
        listOf(palette.caution, palette.danger, palette.ok, palette.info).forEach {
            assertAtLeast(4.5, it, palette.bgRaised)
        }
    }

    @ParameterizedTest
    @MethodSource("palettes")
    fun `button text is readable`(palette: OgohPalette) {
        assertAtLeast(4.5, palette.textInverse, palette.fillPrimary)
        assertAtLeast(4.5, palette.textInverse, palette.fillPressed)
        assertAtLeast(3.0, palette.onDanger, palette.danger)
    }

    private fun assertAtLeast(min: Double, fg: Long, bg: Long) {
        val ratio = contrastRatio(fg, bg)
        assertTrue(ratio >= min, "contrast %.2f < %.1f for %08X on %08X".format(ratio, min, fg, bg))
    }

    companion object {
        @JvmStatic
        fun palettes() = dayPalettes() + OgohPalette.Dark.nightDimmed()

        /** 06 §1.4: night dimming lowers primary text on purpose. */
        @JvmStatic
        fun dayPalettes() = listOf(OgohPalette.Dark, OgohPalette.Light)
    }
}
