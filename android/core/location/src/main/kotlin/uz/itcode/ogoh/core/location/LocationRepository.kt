package uz.itcode.ogoh.core.location

import android.content.Context
import android.os.SystemClock
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import uz.itcode.ogoh.core.location.simulation.RouteReplay
import uz.itcode.ogoh.core.model.LocationState

/**
 * Single source of the filtered location (`StateFlow<LocationState>`). Started and stopped by
 * `DriveService`; screens only observe [state].
 */
@Singleton
class LocationRepository @Inject constructor(@ApplicationContext context: Context) {
    private val source = AndroidLocationSource(context)
    private val engine = LocationEngine()
    private val lock = Mutex()
    private val _state = MutableStateFlow(LocationState.Initial)
    private var job: Job? = null
    private var simulation: Job? = null
    private val _simulating = MutableStateFlow(false)

    @Volatile private var virtualNowMs: Long? = null
    private var simulationGeneration = 0
    private var resumeGpsAfterSimulation = false

    val state: StateFlow<LocationState> = _state.asStateFlow()

    /** True while a recorded route replaces the GPS (debug "Simulyatsiya", 11 §2). */
    val simulating: StateFlow<Boolean> = _simulating.asStateFlow()

    val hasPermission: Boolean get() = source.hasPermission()

    @OptIn(ExperimentalCoroutinesApi::class)
    fun start(scope: CoroutineScope) {
        if (job?.isActive == true || _simulating.value) return
        job = scope.launch {
            launch {
                source.events().collect { event ->
                    lock.withLock {
                        val now = SystemClock.elapsedRealtime()
                        _state.value = when (event) {
                            is GpsEvent.Location -> engine.onLocation(event.raw, now)
                            is GpsEvent.Satellites -> {
                                engine.onSatellites(event.used)
                                engine.onTick(now)
                            }
                        }
                    }
                }
            }
            while (isActive) {
                delay(TICK_MS)
                lock.withLock { _state.value = engine.onTick(SystemClock.elapsedRealtime()) }
            }
        }
    }

    fun stop() {
        resumeGpsAfterSimulation = false
        simulation?.cancel()
        job?.cancel()
        job = null
        _state.value = LocationState.Initial
    }

    /** Monotonic time of the current state: the virtual clock during a simulation. */
    fun now(): Long = virtualNowMs ?: SystemClock.elapsedRealtime()

    /**
     * Replays [points] instead of the GPS, [speedFactor] times faster than real time, through a
     * fresh filter. The real GPS resumes when the route ends or [stopSimulation] is called.
     */
    fun simulate(points: List<RawLocation>, speedFactor: Int, scope: CoroutineScope) {
        if (!_simulating.value) resumeGpsAfterSimulation = job?.isActive == true
        simulation?.cancel()
        job?.cancel()
        job = null
        _simulating.value = true
        val generation = ++simulationGeneration
        simulation = scope.launch {
            try {
                replay(points, speedFactor.coerceAtLeast(1))
            } finally {
                // A newer simulation may already have replaced this one.
                if (generation == simulationGeneration) {
                    virtualNowMs = null
                    _state.value = LocationState.Initial
                    _simulating.value = false
                    if (resumeGpsAfterSimulation) start(scope)
                }
            }
        }
    }

    fun stopSimulation() {
        simulation?.cancel()
    }

    private suspend fun replay(points: List<RawLocation>, speedFactor: Int) {
        val engine = LocationEngine()
        var previousMs: Long? = null
        for (step in RouteReplay(points).steps()) {
            previousMs?.let { delay((step.nowMs - it) / speedFactor) }
            previousMs = step.nowMs
            virtualNowMs = step.nowMs
            val raw = step.location
            _state.value = if (raw == null) engine.onTick(step.nowMs) else engine.onLocation(raw, step.nowMs)
        }
    }

    private companion object {
        const val TICK_MS = 1_000L
    }
}
