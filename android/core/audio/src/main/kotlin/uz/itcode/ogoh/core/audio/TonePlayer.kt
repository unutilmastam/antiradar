package uz.itcode.ogoh.core.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.delay

/** Plays [Tone]s through a static AudioTrack; PCM is rendered once per tone and cached. */
internal class TonePlayer(private val attributes: AudioAttributes) {
    private val cache = HashMap<Tone, ShortArray>()

    suspend fun play(tone: Tone) {
        val pcm = cache.getOrPut(tone) { ToneSynth.render(tone) }
        val track = AudioTrack(
            attributes,
            AudioFormat.Builder()
                .setSampleRate(ToneSynth.SAMPLE_RATE)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build(),
            pcm.size * Short.SIZE_BYTES,
            AudioTrack.MODE_STATIC,
            android.media.AudioManager.AUDIO_SESSION_ID_GENERATE,
        )
        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            delay(pcm.size * MS_PER_S / ToneSynth.SAMPLE_RATE + TAIL_MS)
        } finally {
            track.release()
        }
    }

    private companion object {
        const val MS_PER_S = 1000L
        const val TAIL_MS = 20L
    }
}
