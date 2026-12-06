package uz.itcode.ogoh.core.audio

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import uz.itcode.ogoh.core.model.AlertEvent

/**
 * The single audio output of the app. Cues are played one at a time; a higher-priority cue
 * interrupts the current one (09 §3), lower ones wait in a short queue.
 */
@Singleton
class AlertAudio @Inject constructor(@ApplicationContext context: Context) {
    /** Main thread: every field below is touched only there, so no locks are needed. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val focus = AudioFocus(context)
    private val tones = TonePlayer(focus.attributes)
    private val voice = VoicePlayer(context, focus.attributes)
    private val queue = CueQueue()
    private var current: Job? = null
    private var currentPriority: CuePriority? = null
    private var currentCue: AudioCue? = null

    @Volatile var muted: Boolean = false

    @Volatile var options: VoiceOptions = VoiceOptions()

    fun onEvents(events: List<AlertEvent>) {
        if (events.isEmpty()) return
        val options = options
        events.mapNotNull { PhraseComposer.compose(it, options) }.forEach(::play)
    }

    fun play(cue: AudioCue) {
        if (muted) return
        scope.launch {
            val playing = currentPriority
            when {
                playing == null -> start(cue)
                cue.priority > playing -> {
                    current?.cancel()
                    start(cue)
                }
                else -> queue.offer(cue)
            }
        }
    }

    /** Ends a running [AudioCue.Alarm]; a queued one is dropped as well. */
    fun stopAlarm() {
        scope.launch {
            queue.removeIf { it is AudioCue.Alarm }
            if (currentCue is AudioCue.Alarm) current?.cancel()
        }
    }

    fun release() {
        current?.cancel()
        voice.release()
        focus.release()
    }

    private fun start(cue: AudioCue) {
        currentPriority = cue.priority
        currentCue = cue
        focus.acquire()
        val job = scope.launch { perform(cue) }
        current = job
        job.invokeOnCompletion {
            scope.launch {
                if (current !== job) return@launch
                current = null
                currentPriority = null
                currentCue = null
                val next = queue.poll()
                if (next != null && !muted) start(next) else focus.release()
            }
        }
    }

    private suspend fun perform(cue: AudioCue) {
        when (cue) {
            is AudioCue.Beep -> tones.play(cue.tone)
            is AudioCue.Speak -> if (!voice.speak(cue.parts)) fallbackTone(cue.priority)?.let { tones.play(it) }
            is AudioCue.Alarm -> {
                voice.speak(cue.parts)
                while (true) tones.play(cue.tone) // ends when the job is cancelled
            }
        }
    }

    private fun fallbackTone(priority: CuePriority): Tone? = when (priority) {
        CuePriority.APPROACH -> Tone.APPROACH_FALLBACK
        CuePriority.OVER -> Tone.OVER
        CuePriority.LASER -> Tone.LASER
        CuePriority.SERVICE -> null
    }
}
