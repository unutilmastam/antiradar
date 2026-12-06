package uz.itcode.ogoh.core.audio

import kotlin.math.abs
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ToneSynthTest {
    private val rate = ToneSynth.SAMPLE_RATE

    @Test
    fun `durations follow 09 §4`() {
        assertEquals(rate * 120 / 1000, ToneSynth.render(Tone.NEAR).size)
        assertEquals(rate * 250 / 1000, ToneSynth.render(Tone.OVER).size)
        assertEquals(rate * 160 / 1000, ToneSynth.render(Tone.PASSED).size)
    }

    @Test
    fun `5 ms fade at the edges, silence in the OVER gap`() {
        val pcm = ToneSynth.render(Tone.OVER)
        assertEquals(0, pcm.first().toInt())
        assertTrue(abs(pcm.last().toInt()) < 200)
        val gapStart = rate * 90 / 1000
        val gap = pcm.copyOfRange(gapStart + 10, gapStart + rate * 70 / 1000 - 10)
        assertTrue(gap.all { it.toInt() == 0 })
        assertTrue(pcm.maxOf { it.toInt() } > Short.MAX_VALUE / 2)
    }

    @Test
    fun `passed tone is 6 dB quieter`() {
        val near = ToneSynth.render(Tone.NEAR).maxOf { it.toInt() }
        val passed = ToneSynth.render(Tone.PASSED).maxOf { it.toInt() }
        assertEquals(0.5, passed.toDouble() / near, 0.02)
    }

    @Test
    fun `frequency is right (zero crossings of NEAR = 880 Hz)`() {
        val pcm = ToneSynth.render(Tone.NEAR)
        val crossings = (1 until pcm.size).count { pcm[it - 1] < 0 && pcm[it] >= 0 }
        assertEquals(880.0 * 120 / 1000, crossings.toDouble(), 2.0)
    }
}
