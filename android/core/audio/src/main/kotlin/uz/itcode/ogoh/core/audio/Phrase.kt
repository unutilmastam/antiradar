package uz.itcode.ogoh.core.audio

/**
 * Voice fragments from docs/09-voice.md §2. [key] is the recording name (`v_{voice}_{key}.ogg`)
 * and the `voice_{key}` string used by the TTS fallback (§1.1).
 */
enum class Phrase(val key: String) {
    CAM_SPEED("cam_speed"),
    CAM_DUMMY("cam_dummy"),
    CAM_AVERAGE_START("cam_average_start"),
    CAM_AVERAGE_END("cam_average_end"),
    CAM_REDLIGHT("cam_redlight"),
    CAM_LANE("cam_lane"),
    CAM_STOPLINE("cam_stopline"),
    RADAR_MOBILE("radar_mobile"),
    POLICE_POST("police_post"),
    TWO_CAMERAS("two_cameras"),
    THREE_CAMERAS("three_cameras"),
    LIMIT("limit"),
    LASER("laser"),
    GPS_LOST("gps_lost"),
    GPS_BACK("gps_back"),
    MODULE_LOST("module_lost"),
    MODULE_BACK("module_back"),
    OVER_AVG("over_avg"),
    AHEAD("ahead"),
    N_10("n_10"),
    N_20("n_20"),
    N_30("n_30"),
    N_40("n_40"),
    N_50("n_50"),
    N_60("n_60"),
    N_70("n_70"),
    N_80("n_80"),
    N_90("n_90"),
    N_100("n_100"),
    N_110("n_110"),
    N_120("n_120"),
    N_130("n_130"),
    N_140("n_140"),
    N_150("n_150"),
    N_100M("n_100m"),
    N_200M("n_200m"),
    N_300M("n_300m"),
    N_400M("n_400m"),
    N_500M("n_500m"),
    N_600M("n_600m"),
    N_700M("n_700m"),
    N_800M("n_800m"),
    N_900M("n_900m"),
    N_1KM("n_1km"),
    N_1_5KM("n_1_5km"),
    SLOW_DOWN("slow_down"),
    REPORT_SENT("report_sent"),
    THANKS("thanks"),
    VERIFY_ASK("verify_ask"),
    SOUND_ON("sound_on"),
}

/** Queue priority (09 §3): a new cue interrupts the current one only when it is higher. */
enum class CuePriority { SERVICE, APPROACH, OVER, LASER }

/** What the audio layer plays for one event. */
sealed interface AudioCue {
    val priority: CuePriority

    data class Speak(val parts: List<Phrase>, override val priority: CuePriority) : AudioCue

    data class Beep(val tone: Tone, override val priority: CuePriority) : AudioCue

    /** Speaks [parts] once, then repeats [tone] until [AlertAudio.stopAlarm] (09 §4, `tone_laser`). */
    data class Alarm(val parts: List<Phrase>, val tone: Tone) : AudioCue {
        override val priority: CuePriority get() = CuePriority.LASER
    }
}
