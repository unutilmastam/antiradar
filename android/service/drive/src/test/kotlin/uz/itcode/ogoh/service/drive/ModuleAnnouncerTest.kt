package uz.itcode.ogoh.service.drive

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import uz.itcode.ogoh.core.audio.AudioCue
import uz.itcode.ogoh.core.audio.Phrase
import uz.itcode.ogoh.core.model.ModuleLink

class ModuleAnnouncerTest {
    private fun AudioCue?.phrase() = (this as? AudioCue.Speak)?.parts?.single()

    @Test
    fun `quiet until connected, lost once per trip, back after it`() {
        val a = ModuleAnnouncer()
        assertNull(a.onLink(ModuleLink.DISCONNECTED), "never connected on this trip")
        assertNull(a.onLink(ModuleLink.CONNECTING))
        assertNull(a.onLink(ModuleLink.CONNECTED), "first connection is quiet")
        assertEquals(Phrase.MODULE_LOST, a.onLink(ModuleLink.DISCONNECTED).phrase())
        assertNull(a.onLink(ModuleLink.CONNECTING), "reconnect attempts stay quiet")
        assertNull(a.onLink(ModuleLink.DISCONNECTED))
        assertEquals(Phrase.MODULE_BACK, a.onLink(ModuleLink.CONNECTED).phrase())
        assertNull(a.onLink(ModuleLink.DISCONNECTED), "the loss is said only once per trip")
        assertNull(a.onLink(ModuleLink.CONNECTED), "so is the return")
    }

    @Test
    fun `a new trip may announce again`() {
        val a = ModuleAnnouncer()
        a.onLink(ModuleLink.CONNECTED)
        a.onLink(ModuleLink.DISCONNECTED)
        a.reset()
        a.onLink(ModuleLink.CONNECTED)
        assertEquals(Phrase.MODULE_LOST, a.onLink(ModuleLink.DISCONNECTED).phrase())
    }

    @Test
    fun `forgetting the module is not a loss`() {
        val a = ModuleAnnouncer()
        a.onLink(ModuleLink.CONNECTED)
        assertNull(a.onLink(ModuleLink.NONE))
        assertNull(a.onLink(ModuleLink.DISCONNECTED))
    }
}
