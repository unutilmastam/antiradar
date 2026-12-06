package uz.itcode.ogoh.core.audio

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import uz.itcode.ogoh.core.model.AlertEvent
import uz.itcode.ogoh.core.model.CameraType

class PhraseComposerTest {
    private fun started(
        type: CameraType = CameraType.SPEED_FIXED,
        limit: Int? = 70,
        group: Int = 1,
        distance: Double = 420.0,
    ) = AlertEvent.Started(1, type, limit, group, distance)

    @Test
    fun `type and limit, distance not said by default (09 §3)`() {
        val cue = PhraseComposer.compose(started()) as AudioCue.Speak
        assertEquals(listOf(Phrase.CAM_SPEED, Phrase.LIMIT, Phrase.N_70), cue.parts)
        assertEquals(CuePriority.APPROACH, cue.priority)
    }

    @Test
    fun `distance rounded to 100 m when enabled`() {
        val cue = PhraseComposer.compose(started(distance = 449.0), VoiceOptions(sayDistance = true)) as AudioCue.Speak
        assertEquals(listOf(Phrase.CAM_SPEED, Phrase.LIMIT, Phrase.N_70, Phrase.AHEAD, Phrase.N_400M), cue.parts)
        assertEquals(Phrase.N_1KM, PhraseComposer.distancePhrase(960.0))
        assertEquals(Phrase.N_100M, PhraseComposer.distancePhrase(20.0))
        assertEquals(Phrase.N_1KM, PhraseComposer.distancePhrase(1_240.0))
        assertEquals(Phrase.N_1_5KM, PhraseComposer.distancePhrase(1_260.0))
    }

    @Test
    fun `group says two cameras with the first limit`() {
        val cue = PhraseComposer.compose(started(group = 2, limit = 60)) as AudioCue.Speak
        assertEquals(listOf(Phrase.TWO_CAMERAS, Phrase.LIMIT, Phrase.N_60), cue.parts)
        val three = PhraseComposer.compose(started(group = 4, limit = null)) as AudioCue.Speak
        assertEquals(listOf(Phrase.THREE_CAMERAS), three.parts)
    }

    @Test
    fun `limits without a recording are not said`() {
        assertNull(PhraseComposer.limitPhrase(null))
        assertNull(PhraseComposer.limitPhrase(65))
        assertNull(PhraseComposer.limitPhrase(160))
        val cue = PhraseComposer.compose(started(type = CameraType.RED_LIGHT, limit = null)) as AudioCue.Speak
        assertEquals(listOf(Phrase.CAM_REDLIGHT), cue.parts)
    }

    @Test
    fun `tones and silent events`() {
        assertEquals(
            AudioCue.Beep(Tone.NEAR, CuePriority.OVER),
            PhraseComposer.compose(AlertEvent.Near(1, overLimit = true)),
        )
        assertNull(PhraseComposer.compose(AlertEvent.Near(1, overLimit = false)))
        assertEquals(Tone.OVER, (PhraseComposer.compose(AlertEvent.OverBeep(1, near = true)) as AudioCue.Beep).tone)
        assertEquals(Tone.PASSED, (PhraseComposer.compose(AlertEvent.Passed(1)) as AudioCue.Beep).tone)
        assertNull(PhraseComposer.compose(AlertEvent.Passed(1), VoiceOptions(passedTone = false)))
        assertNull(PhraseComposer.compose(AlertEvent.Cancelled(1)))
        assertNull(PhraseComposer.compose(AlertEvent.Joined(2, 1)))
    }

    @Test
    fun `every camera type has a phrase`() {
        CameraType.entries.forEach { PhraseComposer.typePhrase(it) }
        assertEquals(Phrase.CAM_DUMMY, PhraseComposer.typePhrase(CameraType.DUMMY))
    }
}
