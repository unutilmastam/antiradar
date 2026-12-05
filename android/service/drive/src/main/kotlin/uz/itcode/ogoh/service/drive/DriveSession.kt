package uz.itcode.ogoh.service.drive

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import uz.itcode.ogoh.core.audio.AlertAudio
import uz.itcode.ogoh.core.location.LocationRepository
import uz.itcode.ogoh.core.model.DriveState
import uz.itcode.ogoh.data.cameras.CameraRepository
import uz.itcode.ogoh.data.cameras.LiveLayer
import uz.itcode.ogoh.engine.alert.AlertEngine
import uz.itcode.ogoh.engine.alert.CameraIndex
import uz.itcode.ogoh.service.drive.simulation.Scenario

/**
 * The drive pipeline (01 §2.5): every location state goes through the [AlertEngine] with the
 * current camera index; the result is published as [state] and played by [AlertAudio].
 * Runs inside `DriveService`; screens and the notification only read [state].
 */
@Singleton
class DriveSession @Inject constructor(
    private val location: LocationRepository,
    private val cameras: CameraRepository,
    private val live: LiveLayer,
    private val audio: AlertAudio,
) {
    private val engine = AlertEngine()
    private val gps = GpsAnnouncer()
    private val _state = MutableStateFlow(DriveState())
    private var pipeline: Job? = null
    private var livePolling: Job? = null
    private var scope: CoroutineScope? = null
    private var scenarioIndex: CameraIndex? = null
    private var wasSimulating = false

    val state: StateFlow<DriveState> = _state.asStateFlow()

    fun run(scope: CoroutineScope) {
        if (pipeline?.isActive == true) return
        this.scope = scope
        pipeline = scope.launch {
            combine(location.state, cameras.index, location.simulating) { state, index, simulating ->
                Triple(state, index, simulating)
            }.collect { (state, realIndex, simulating) ->
                if (simulating != wasSimulating) {
                    engine.reset()
                    wasSimulating = simulating
                }
                val index = if (simulating) scenarioIndex ?: realIndex else realIndex
                val frame = engine.update(state, location.now(), index)
                audio.onEvents(frame.events)
                gps.onStatus(state.status)?.let(audio::play)
                _state.value = DriveState(
                    location = state,
                    alerts = frame.alerts,
                    average = frame.average,
                    frozen = frame.frozen,
                    muted = audio.muted,
                    cameraCount = index.fixedCount,
                    dataVersion = index.version,
                    simulation = simulating,
                )
            }
        }
        // Separate from the pipeline: a slow /v1/live answer must never delay an alert.
        livePolling = scope.launch {
            combine(location.state, location.simulating) { state, simulating -> state.fix.takeUnless { simulating } }
                .collect { fix -> fix?.let { live.onPosition(it.point, location.now()) } }
        }
    }

    fun stop() {
        location.stopSimulation()
        pipeline?.cancel()
        pipeline = null
        livePolling?.cancel()
        livePolling = null
        live.reset()
        engine.reset()
        _state.value = DriveState(muted = audio.muted)
    }

    fun toggleMute() {
        audio.muted = !audio.muted
        _state.value = _state.value.copy(muted = audio.muted)
    }

    /**
     * Debug: replays a route from `tools/routes` with its own cameras. Needs the running service
     * (its scope); returns false otherwise.
     */
    fun simulate(scenario: Scenario, speedFactor: Int): Boolean {
        val scope = scope?.takeIf { pipeline?.isActive == true } ?: return false
        scenarioIndex = scenario.index
        location.simulate(scenario.points, speedFactor, scope)
        return true
    }

    fun stopSimulation() = location.stopSimulation()
}
