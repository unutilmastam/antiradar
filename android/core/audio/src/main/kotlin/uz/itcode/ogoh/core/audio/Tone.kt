package uz.itcode.ogoh.core.audio

import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * Synthesised signals (docs/09-voice.md §4): the same sound on every device, no files.
 * A tone is a list of [Segment]s; silence is a segment with frequency 0.
 */
@Suppress("MagicNumber") // Frequencies and durations are the documented values.
enum class Tone(val segments: List<Segment>) {
    NEAR(listOf(Segment(880.0, 120))),
    OVER(listOf(Segment(1320.0, 90), Segment(0.0, 70), Segment(1320.0, 90))),
    PASSED(listOf(Segment(660.0, 80, HALF_GAIN), Segment(990.0, 80, HALF_GAIN))),

    /** One period of the laser alarm; the player repeats it while the laser alert lasts. */
    LASER(listOf(Segment(1760.0, 150), Segment(1320.0, 150))),

    /** Voice-less approach announcement (09 §1.1, step 3). */
    APPROACH_FALLBACK(listOf(Segment(880.0, 120), Segment(0.0, 120), Segment(880.0, 120))),
    ;

    /** @property gain 0..1 linear; −6 dB ≈ 0.5. */
    data class Segment(val frequencyHz: Double, val durationMs: Int, val gain: Double = FULL_GAIN)
}

private const val FULL_GAIN = 0.8
private const val HALF_GAIN = FULL_GAIN / 2

/** Renders [Tone]s to 16-bit mono PCM with a 5 ms fade at every segment edge (no clicks). */
object ToneSynth {
    const val SAMPLE_RATE = 44_100
    private const val FADE_MS = 5
    private const val MS_PER_S = 1000

    fun render(tone: Tone, sampleRate: Int = SAMPLE_RATE): ShortArray {
        val total = tone.segments.sumOf { samples(it.durationMs, sampleRate) }
        val out = ShortArray(total)
        var offset = 0
        for (segment in tone.segments) {
            val n = samples(segment.durationMs, sampleRate)
            if (segment.frequencyHz > 0) writeSine(out, offset, n, segment, sampleRate)
            offset += n
        }
        return out
    }

    private fun writeSine(out: ShortArray, offset: Int, n: Int, segment: Tone.Segment, sampleRate: Int) {
        val fade = samples(FADE_MS, sampleRate)
        val step = 2 * PI * segment.frequencyHz / sampleRate
        for (i in 0 until n) {
            val edge = min(i, n - 1 - i)
            val envelope = if (edge < fade) edge.toDouble() / fade else 1.0
            out[offset + i] = (sin(step * i) * envelope * segment.gain * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun samples(ms: Int, sampleRate: Int): Int = sampleRate * ms / MS_PER_S
}
