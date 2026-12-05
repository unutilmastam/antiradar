package uz.itcode.ogoh.core.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.os.ConfigurationCompat
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import timber.log.Timber

/**
 * Says a phrase (docs/09-voice.md §1.1): recordings first, then the system TTS in the app
 * language, otherwise reports `false` so the caller plays a tone instead.
 */
internal class VoicePlayer(private val context: Context, private val attributes: AudioAttributes) {
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private val listeners = HashMap<String, (Boolean) -> Unit>()

    /** Voice set from settings: `m` or `f`. */
    var voice: String = DEFAULT_VOICE

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            val engine = tts
            ttsReady = status == TextToSpeech.SUCCESS && engine != null && configure(engine)
        }
    }

    suspend fun speak(parts: List<Phrase>): Boolean {
        val recordings = parts.map { recording(it) }
        if (recordings.all { it != 0 }) {
            recordings.forEachIndexed { i, id ->
                if (i > 0) delay(PAUSE_MS)
                playRecording(id)
            }
            return true
        }
        val engine = tts?.takeIf { ttsReady }
        val text = parts.mapNotNull { it.text(context) }.joinToString(". ")
        return engine != null && text.isNotEmpty() && speakTts(engine, text)
    }

    fun release() {
        tts?.shutdown()
        tts = null
    }

    private fun configure(engine: TextToSpeech): Boolean {
        val locale = ConfigurationCompat.getLocales(context.resources.configuration)[0] ?: Locale.getDefault()
        val available = engine.isLanguageAvailable(locale) >= TextToSpeech.LANG_AVAILABLE
        if (!available) {
            Timber.i("No TTS for %s: tones only", locale)
            return false
        }
        engine.language = locale
        engine.setAudioAttributes(attributes)
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String) = Unit

            override fun onDone(utteranceId: String) {
                synchronized(listeners) { listeners.remove(utteranceId) }?.invoke(true)
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String) {
                synchronized(listeners) { listeners.remove(utteranceId) }?.invoke(false)
            }
        })
        return true
    }

    private suspend fun speakTts(engine: TextToSpeech, text: String): Boolean = suspendCancellableCoroutine { cont ->
        val id = "ogoh-${System.nanoTime()}"
        synchronized(listeners) { listeners[id] = { ok -> if (cont.isActive) cont.resume(ok) } }
        cont.invokeOnCancellation {
            synchronized(listeners) { listeners.remove(id) }
            engine.stop()
        }
        if (engine.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), id) != TextToSpeech.SUCCESS) {
            synchronized(listeners) { listeners.remove(id) }
            cont.resume(false)
        }
    }

    private suspend fun playRecording(resId: Int) = suspendCancellableCoroutine { cont ->
        val player = MediaPlayer()
        val fd = context.resources.openRawResourceFd(resId)
        player.setAudioAttributes(attributes)
        player.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
        fd.close()
        player.setOnCompletionListener {
            it.release()
            if (cont.isActive) cont.resume(Unit)
        }
        cont.invokeOnCancellation { player.release() }
        player.prepare()
        player.start()
    }

    /** Recordings are Uzbek (09 §1.1): other UI languages go to TTS. A missing voice falls back to `m`. */
    private fun recording(phrase: Phrase): Int {
        val locale = ConfigurationCompat.getLocales(context.resources.configuration)[0] ?: Locale.getDefault()
        if (locale.language != RECORDED_LANGUAGE) return 0
        return raw("v_${voice}_${phrase.key}").takeIf { it != 0 } ?: raw("v_${DEFAULT_VOICE}_${phrase.key}")
    }

    // Recordings arrive as files named by phrase key; the list is not known at compile time.
    @SuppressLint("DiscouragedApi")
    private fun raw(name: String): Int = context.resources.getIdentifier(name, "raw", context.packageName)

    private companion object {
        /** Pause between fragments (09 §3). */
        const val PAUSE_MS = 120L
        const val RECORDED_LANGUAGE = "uz"
        const val DEFAULT_VOICE = "m"
    }
}
