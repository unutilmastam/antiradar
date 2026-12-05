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

    val state: StateFlow<LocationState> = _state.asStateFlow()

    val hasPermission: Boolean get() = source.hasPermission()

    @OptIn(ExperimentalCoroutinesApi::class)
    fun start(scope: CoroutineScope) {
        if (job?.isActive == true) return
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
        job?.cancel()
        job = null
        _state.value = LocationState.Initial
    }

    private companion object {
        const val TICK_MS = 1_000L
    }
}
