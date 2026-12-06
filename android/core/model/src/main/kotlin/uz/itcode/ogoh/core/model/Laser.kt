package uz.itcode.ogoh.core.model

/** Which photodiode saw the beam (08 §4.1 `sensor`). */
enum class LaserSensor { FRONT, REAR }

/** EVENT types of the laser module (08 §4.1); RADAR is reserved for Rev B. */
enum class SignalKind { LASER, RADAR, NOISE, TEST }

/**
 * One EVENT from the laser module (03 §6), already decoded.
 *
 * @property timeMs monotonic time the phone received it.
 */
data class ExternalSignal(
    val kind: SignalKind,
    val sensor: LaserSensor,
    val prfHz: Int,
    val strength: Int,
    val pulses: Int,
    val timeMs: Long,
)

/**
 * A laser alert on screen (07 §3): lasts until [untilMs] and is extended by every new packet.
 * [test] marks the "Sinov signali" check from the module screen.
 */
data class LaserAlert(val sensor: LaserSensor, val startedAtMs: Long, val untilMs: Long, val test: Boolean)

/** The module as the status strip shows it (08 §4.7). NONE: no module was ever paired. */
enum class ModuleLink { NONE, CONNECTING, CONNECTED, DISCONNECTED }
