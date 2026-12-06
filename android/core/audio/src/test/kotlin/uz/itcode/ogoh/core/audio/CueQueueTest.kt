package uz.itcode.ogoh.core.audio

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class CueQueueTest {
    private fun speak(p: CuePriority, phrase: Phrase = Phrase.CAM_SPEED) = AudioCue.Speak(listOf(phrase), p)

    @Test
    fun `highest priority first, then oldest`() {
        val q = CueQueue()
        q.offer(speak(CuePriority.SERVICE))
        q.offer(speak(CuePriority.APPROACH, Phrase.CAM_LANE))
        q.offer(speak(CuePriority.OVER))
        q.offer(speak(CuePriority.APPROACH, Phrase.CAM_REDLIGHT))
        assertEquals(CuePriority.OVER, q.poll()?.priority)
        assertEquals(listOf(Phrase.CAM_LANE), (q.poll() as AudioCue.Speak).parts)
        assertEquals(listOf(Phrase.CAM_REDLIGHT), (q.poll() as AudioCue.Speak).parts)
        assertEquals(CuePriority.SERVICE, q.poll()?.priority)
        assertNull(q.poll())
    }

    @Test
    fun `when full the lowest is dropped, a lower newcomer is refused`() {
        val q = CueQueue(capacity = 2)
        q.offer(speak(CuePriority.SERVICE))
        q.offer(speak(CuePriority.OVER))
        q.offer(speak(CuePriority.APPROACH))
        assertEquals(2, q.size)
        assertEquals(CuePriority.OVER, q.poll()?.priority)
        assertEquals(CuePriority.APPROACH, q.poll()?.priority)
        q.offer(speak(CuePriority.OVER))
        q.offer(speak(CuePriority.OVER))
        q.offer(speak(CuePriority.SERVICE))
        assertEquals(2, q.size)
    }

    @Test
    fun `a stopped alarm leaves the queue`() {
        val q = CueQueue()
        q.offer(AudioCue.Alarm(listOf(Phrase.LASER), Tone.LASER))
        q.offer(speak(CuePriority.SERVICE))
        q.removeIf { it is AudioCue.Alarm }
        assertEquals(CuePriority.SERVICE, q.poll()?.priority)
        assertEquals(0, q.size)
    }
}
