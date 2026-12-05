package uz.itcode.ogoh.service.drive

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import uz.itcode.ogoh.core.audio.AudioCue
import uz.itcode.ogoh.core.audio.Phrase
import uz.itcode.ogoh.core.model.GpsStatus

class GpsAnnouncerTest {
    private fun AudioCue?.phrase() = (this as? AudioCue.Speak)?.parts?.single()

    @Test
    fun `quiet at start, once when lost, once when back`() {
        val a = GpsAnnouncer()
        assertNull(a.onStatus(GpsStatus.SEARCHING))
        assertNull(a.onStatus(GpsStatus.LOST), "never had a fix")
        assertNull(a.onStatus(GpsStatus.OK))
        assertNull(a.onStatus(GpsStatus.PREDICTED))
        assertEquals(Phrase.GPS_LOST, a.onStatus(GpsStatus.LOST).phrase())
        assertNull(a.onStatus(GpsStatus.LOST))
        assertEquals(Phrase.GPS_BACK, a.onStatus(GpsStatus.OK).phrase())
        assertNull(a.onStatus(GpsStatus.OK))
    }
}
