package uz.itcode.ogoh.feature.module

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ModuleUiTest {
    @Test
    fun `found modules are listed strongest first`() {
        val ui = ModuleUi.searching(
            listOf(FoundRow("A", "OGOH-L", -80), FoundRow("B", "OGOH-L", -45), FoundRow("C", "OGOH-L", -60)),
            problem = null,
        )
        assertEquals(listOf("B", "C", "A"), ui.found.map { it.address })
    }

    @Test
    fun `voltage has one decimal and a dot`() {
        assertEquals("12.4 V", ModuleUi.voltageText(12_380))
        assertEquals("5.0 V", ModuleUi.voltageText(4_990))
    }

    @Test
    fun `seven quick taps unlock, a pause starts over`() {
        val unlock = TapUnlock()
        val results = (0 until 7).map { unlock.tap(it * 300L) }
        assertEquals(List(6) { false } + true, results)

        repeat(5) { unlock.tap(10_000L + it * 300) }
        assertFalse(unlock.tap(20_000L), "too slow: counting restarts")
        val again = (1..6).map { unlock.tap(20_000L + it * 300) }
        assertTrue(again.last())
    }

    @Test
    fun `paired state flags`() {
        val ui = ModuleUi.Paired("OGOH-L", PairedLink.CONNECTED, 1, 12_400, "0.9.0", UpdateUi.Running(0.3f))
        assertTrue(ui.connected)
        assertTrue(ui.updating)
    }
}
