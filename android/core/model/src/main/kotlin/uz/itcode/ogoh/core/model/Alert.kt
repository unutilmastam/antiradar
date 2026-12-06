package uz.itcode.ogoh.core.model

/** Alert stages from docs/03-alert-engine.md §4. OVER is a flag on top of APPROACH/NEAR. */
enum class AlertStage { APPROACH, NEAR, PASSED }

/**
 * One camera the driver is approaching (03 §3–4).
 *
 * @property distanceM distance ahead along the heading ("along"), meters; negative after passing.
 * @property progress 0..1 for the card bar: `1 − along / along at start`.
 * @property groupSize cameras closer than 80 m to each other are announced as one group (03 §3.4);
 *   only the first camera of a group carries the size, the others have 0.
 */
data class ActiveAlert(
    val cameraId: Int,
    val type: CameraType,
    val distanceM: Double,
    val speedLimit: Int?,
    val stage: AlertStage,
    val over: Boolean,
    val progress: Float,
    val groupSize: Int = 1,
)

/** Average-speed section in progress (03 §5). `null` values: not enough data yet. */
data class AverageSpeedState(
    val sectionId: Int,
    val speedLimit: Int,
    val averageKmh: Double?,
    val remainingM: Double,
    /** Max speed for the rest of the section; `null` when it can no longer be kept ([exceeded]). */
    val allowedKmh: Double?,
    val exceeded: Boolean,
    val progress: Float,
)

/**
 * Something that happened at one fix. The audio layer turns these into phrases and tones
 * (docs/09-voice-and-sound.md); simulation tests compare them with `expected.json`.
 */
sealed interface AlertEvent {
    val cameraId: Int

    /** A new alert (or group) started: announce type and limit. */
    data class Started(
        override val cameraId: Int,
        val type: CameraType,
        val speedLimit: Int?,
        val groupSize: Int,
        val distanceM: Double,
    ) : AlertEvent

    /** Another camera joined an alert that is already announced (< 80 m apart): no new phrase. */
    data class Joined(override val cameraId: Int, val leaderId: Int) : AlertEvent

    data class Near(override val cameraId: Int, val overLimit: Boolean) : AlertEvent

    /** Entered OVER (2 fixes above limit + tolerance). */
    data class Over(override val cameraId: Int) : AlertEvent

    /** Periodic short beep while OVER: every 2 s, every 1 s when NEAR. */
    data class OverBeep(override val cameraId: Int, val near: Boolean) : AlertEvent

    data class Passed(override val cameraId: Int) : AlertEvent

    /** Driver turned away: card disappears without a sound (03 §3.3). */
    data class Cancelled(override val cameraId: Int) : AlertEvent

    data class AverageStarted(override val cameraId: Int, val sectionId: Int) : AlertEvent

    /** The section average went above limit + tolerance. */
    data class AverageOver(override val cameraId: Int, val sectionId: Int) : AlertEvent

    data class AverageEnded(override val cameraId: Int, val sectionId: Int) : AlertEvent
}

/**
 * Output of `AlertEngine` for one location update.
 *
 * @property alerts active alerts nearest first (passed ones stay 1.5 s with stage PASSED).
 * @property frozen alerts are kept as they were because the car stopped or GPS was lost.
 */
data class AlertFrame(
    val alerts: List<ActiveAlert>,
    val average: AverageSpeedState?,
    val frozen: Boolean,
    val events: List<AlertEvent>,
) {
    companion object {
        val Idle = AlertFrame(emptyList(), null, frozen = false, events = emptyList())
    }
}

/** Everything the drive screen and the notification show. */
data class DriveState(
    val location: LocationState = LocationState.Initial,
    val alerts: List<ActiveAlert> = emptyList(),
    val average: AverageSpeedState? = null,
    val frozen: Boolean = false,
    val muted: Boolean = false,
    val cameraCount: Int = 0,
    val dataVersion: Long = 0,
    val simulation: Boolean = false,
    /** Open "Bu yerda kamera bormidi?" prompt, if any (02 §7). */
    val verify: VerifyRequest? = null,
    /** Laser alert from the module (03 §6): above every other card while set. */
    val laser: LaserAlert? = null,
    val module: ModuleLink = ModuleLink.NONE,
)

/** A verification prompt shown since [startedAtMs] (monotonic); closes unanswered after 8 s. */
data class VerifyRequest(val target: CandidateObject, val startedAtMs: Long) {
    companion object {
        const val TIMEOUT_MS = 8_000L
    }
}
