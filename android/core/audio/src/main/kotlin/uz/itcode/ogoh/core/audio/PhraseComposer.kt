package uz.itcode.ogoh.core.audio

import kotlin.math.roundToInt
import uz.itcode.ogoh.core.model.AlertEvent
import uz.itcode.ogoh.core.model.CameraType

/** Voice settings that change what is said (docs/09-voice.md §3, 08 settings). */
data class VoiceOptions(val sayDistance: Boolean = false, val passedTone: Boolean = true)

/**
 * Turns engine events into phrases and tones (docs/09-voice.md §3). Pure: no Android, no state.
 * Phrases are said only when a stage is entered; OVER beeps are separate events.
 */
object PhraseComposer {
    private const val LIMIT_STEP = 10
    private const val GROUP_MIN = 2
    private const val GROUP_THREE = 3
    private const val MAX_SPOKEN_LIMIT = 150
    private const val DISTANCE_STEP_M = 100
    private const val KM_FROM_STEPS = 10
    private const val KM_HALF_FROM_STEPS = 13

    fun compose(event: AlertEvent, options: VoiceOptions = VoiceOptions()): AudioCue? = when (event) {
        is AlertEvent.Started -> AudioCue.Speak(started(event, options), CuePriority.APPROACH)
        is AlertEvent.Near -> if (event.overLimit) AudioCue.Beep(Tone.NEAR, CuePriority.OVER) else null
        is AlertEvent.Over -> AudioCue.Beep(Tone.OVER, CuePriority.OVER)
        is AlertEvent.OverBeep -> AudioCue.Beep(Tone.OVER, CuePriority.OVER)
        is AlertEvent.Passed -> if (options.passedTone) AudioCue.Beep(Tone.PASSED, CuePriority.SERVICE) else null
        is AlertEvent.AverageOver -> AudioCue.Speak(listOf(Phrase.OVER_AVG), CuePriority.OVER)
        is AlertEvent.Joined,
        is AlertEvent.Cancelled,
        is AlertEvent.AverageStarted,
        is AlertEvent.AverageEnded,
        -> null
    }

    fun gps(lost: Boolean): AudioCue =
        AudioCue.Speak(listOf(if (lost) Phrase.GPS_LOST else Phrase.GPS_BACK), CuePriority.SERVICE)

    /** `[type] [limit n_XX]` or `[two_cameras|three_cameras] [limit n_XX]`, optionally `[ahead n_400m]`. */
    private fun started(event: AlertEvent.Started, options: VoiceOptions): List<Phrase> {
        val parts = ArrayList<Phrase>()
        parts += when {
            event.groupSize >= GROUP_THREE -> Phrase.THREE_CAMERAS
            event.groupSize >= GROUP_MIN -> Phrase.TWO_CAMERAS
            else -> typePhrase(event.type)
        }
        limitPhrase(event.speedLimit)?.let {
            parts += Phrase.LIMIT
            parts += it
        }
        if (options.sayDistance) {
            parts += Phrase.AHEAD
            parts += distancePhrase(event.distanceM)
        }
        return parts
    }

    fun typePhrase(type: CameraType): Phrase = when (type) {
        CameraType.SPEED_FIXED -> Phrase.CAM_SPEED
        CameraType.DUMMY -> Phrase.CAM_DUMMY
        CameraType.AVG_START -> Phrase.CAM_AVERAGE_START
        CameraType.AVG_END -> Phrase.CAM_AVERAGE_END
        CameraType.RED_LIGHT -> Phrase.CAM_REDLIGHT
        CameraType.LANE -> Phrase.CAM_LANE
        CameraType.STOP_LINE -> Phrase.CAM_STOPLINE
        CameraType.POLICE_POST -> Phrase.POLICE_POST
        CameraType.MOBILE_RADAR -> Phrase.RADAR_MOBILE
    }

    /** Only limits that have a recording (10…150 by 10); others are shown, not said. */
    fun limitPhrase(limit: Int?): Phrase? {
        if (limit == null || limit % LIMIT_STEP != 0 || limit !in LIMIT_STEP..MAX_SPOKEN_LIMIT) return null
        return Phrase.valueOf("N_$limit")
    }

    /** Rounded to 100 m; 950 m is "bir kilometr", 1250 m and more "bir yarim kilometr". */
    fun distancePhrase(meters: Double): Phrase {
        val steps = (meters / DISTANCE_STEP_M).roundToInt().coerceAtLeast(1)
        return when {
            steps >= KM_HALF_FROM_STEPS -> Phrase.N_1_5KM
            steps >= KM_FROM_STEPS -> Phrase.N_1KM
            else -> Phrase.valueOf("N_${steps * DISTANCE_STEP_M}M")
        }
    }
}
