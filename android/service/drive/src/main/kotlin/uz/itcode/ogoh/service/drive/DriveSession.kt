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
import uz.itcode.ogoh.core.audio.AudioCue
import uz.itcode.ogoh.core.audio.CuePriority
import uz.itcode.ogoh.core.audio.Phrase
import uz.itcode.ogoh.core.datastore.SettingsRepository
import uz.itcode.ogoh.core.location.LocationRepository
import uz.itcode.ogoh.core.model.Camera
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.core.model.DriveState
import uz.itcode.ogoh.core.model.Fix
import uz.itcode.ogoh.data.cameras.CameraRepository
import uz.itcode.ogoh.data.cameras.LiveLayer
import uz.itcode.ogoh.data.reports.ReportRepository
import uz.itcode.ogoh.data.reports.ReportSource
import uz.itcode.ogoh.data.reports.TelemetryRepository
import uz.itcode.ogoh.data.reports.VoteTarget
import uz.itcode.ogoh.engine.alert.AlertEngine
import uz.itcode.ogoh.engine.alert.CameraIndex
import uz.itcode.ogoh.hw.laser.LaserClient
import uz.itcode.ogoh.service.drive.simulation.Scenario

/**
 * The drive pipeline (01 §2.5): every location state goes through the [AlertEngine] with the
 * current camera index; the result is published as [state] and played by [AlertAudio].
 * The laser module joins through [LaserDriver]. Runs inside `DriveService`; screens and the
 * notification only read [state].
 */
@Singleton
// Hilt constructor: one parameter per collaborator of the pipeline, none of them optional.
@Suppress("LongParameterList")
class DriveSession @Inject constructor(
    private val location: LocationRepository,
    private val cameras: CameraRepository,
    private val live: LiveLayer,
    private val reports: ReportRepository,
    private val telemetry: TelemetryRepository,
    private val settings: SettingsRepository,
    private val audio: AlertAudio,
    private val fieldLog: FieldLog,
    laserClient: LaserClient,
) {
    private val engine = AlertEngine()
    private val laser: LaserDriver = LaserDriver(
        laserClient,
        engine.laser,
        audio,
        reports,
        telemetry,
        object : LaserDriver.Host {
            override fun now() = location.now()

            override fun fix() = _state.value.location.fix

            override fun simulating() = location.simulating.value

            override fun onLaserChanged() {
                _state.value = _state.value.copy(laser = laser.alert(), module = laser.module)
            }
        },
    )
    private val gps = GpsAnnouncer()
    private val _state = MutableStateFlow(DriveState())
    private var pipeline: Job? = null
    private var livePolling: Job? = null
    private var settingsJob: Job? = null
    private val verify = VerifyDriver()
    private var verifyEnabled = true
    private val passive = PassiveRecorder(telemetry) { point -> cameras.index.value.hasActiveCameraNear(point) }
    private var telemetryEnabled = true
    private var fieldLogEnabled = false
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
                val nowMs = location.now()
                val frame = engine.update(state, nowMs, index)
                val prompt = verify.onFix(state.fix, nowMs, index, live.snapshot.value, verifyEnabled)
                // Simulated drives must never reach the server as braking data.
                if (telemetryEnabled && !simulating) state.fix?.let(passive::onFix)
                if (fieldLogEnabled && !simulating) fieldLog.onFrame(scope, state.fix, frame.events, nowMs)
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
                    verify = prompt,
                    laser = laser.alert(),
                    module = laser.module,
                )
            }
        }
        // Separate from the pipeline: a slow /v1/live answer must never delay an alert.
        livePolling = scope.launch {
            combine(location.state, location.simulating) { state, simulating -> state.fix.takeUnless { simulating } }
                .collect { fix -> fix?.let { live.onPosition(it.point, location.now()) } }
        }
        laser.start(scope)
        settingsJob = scope.launch {
            settings.settings.collect {
                verifyEnabled = it.verifyPrompts
                telemetryEnabled = it.telemetry
                fieldLogEnabled = it.fieldLog
                if (!it.fieldLog) fieldLog.close()
            }
        }
    }

    fun stop() {
        location.stopSimulation()
        pipeline?.cancel()
        pipeline = null
        livePolling?.cancel()
        livePolling = null
        settingsJob?.cancel()
        settingsJob = null
        live.reset()
        verify.reset()
        passive.endTrip(send = telemetryEnabled)
        laser.stop()
        fieldLog.close()
        engine.reset()
        _state.value = DriveState(muted = audio.muted)
    }

    /**
     * "Ha" / "Yo'q" on the verification prompt (07 §6). The vote is queued with the position of
     * the answer; the server checks it is within 300 m of the object.
     */
    fun answerVerify(yes: Boolean) {
        val request = verify.close() ?: return
        _state.value = _state.value.copy(verify = null)
        val at = _state.value.location.fix?.point ?: request.target.point
        val scope = scope ?: return
        logVote(scope, VoteTarget.CAMERA, request.target.id, yes)
        scope.launch { reports.vote(VoteTarget.CAMERA, request.target.id, yes, at) }
        audio.play(AudioCue.Speak(listOf(Phrase.THANKS), CuePriority.SERVICE))
    }

    /** "Bor" / "Yo'q" on a map marker: a camera or a live event the driver sees right now. */
    fun voteOnObject(camera: Camera, yes: Boolean) {
        val at = _state.value.location.fix?.point ?: return
        val target = if (camera.isLive) VoteTarget.LIVE else VoteTarget.CAMERA
        val id = camera.liveEventId ?: camera.id
        val scope = scope ?: return
        logVote(scope, target, id, yes)
        scope.launch { reports.vote(target, id, yes, at) }
        audio.play(AudioCue.Speak(listOf(Phrase.THANKS), CuePriority.SERVICE))
    }

    /**
     * Queues a report taken at [fix] (the moment "Xabar berish" was pressed, 07 §5).
     * @return client id for [undoReport]
     */
    suspend fun report(type: CameraType, fix: Fix): String {
        val id = reports.report(type, fix, ReportSource.BUTTON)
        audio.play(AudioCue.Speak(listOf(Phrase.REPORT_SENT), CuePriority.SERVICE))
        return id
    }

    suspend fun undoReport(clientId: String): Boolean = reports.undo(clientId)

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

    private fun logVote(scope: CoroutineScope, target: VoteTarget, id: Int, yes: Boolean) {
        if (fieldLogEnabled && !location.simulating.value) {
            fieldLog.onVote(scope, location.now(), _state.value.location.fix, target.wire, id, yes)
        }
    }
}
