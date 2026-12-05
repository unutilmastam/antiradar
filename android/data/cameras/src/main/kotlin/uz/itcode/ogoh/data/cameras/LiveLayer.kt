package uz.itcode.ogoh.data.cameras

import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import timber.log.Timber
import uz.itcode.ogoh.core.model.GeoPoint
import uz.itcode.ogoh.core.model.LiveSnapshot
import uz.itcode.ogoh.core.network.ApiException
import uz.itcode.ogoh.core.network.OgohApi
import uz.itcode.ogoh.core.network.ServerClock

/**
 * The live layer around the driver (02 §4, 04 §3.4): mobile radars and police posts from other
 * drivers go into [CameraRepository.index] so the alert engine warns about them like cameras;
 * candidates and verification picks are kept in [snapshot] for the verification prompt.
 * Network failures keep the last data; events still disappear at their expiry time.
 */
@Singleton
class LiveLayer @Inject constructor(
    private val api: OgohApi,
    private val clock: ServerClock,
    private val cameras: CameraRepository,
) {
    private val policy = LivePollPolicy()
    private val busy = Mutex()
    private val _snapshot = MutableStateFlow(LiveSnapshot.Empty)

    val snapshot: StateFlow<LiveSnapshot> = _snapshot.asStateFlow()

    /** Called with every position while driving; queries the server when [LivePollPolicy] says so. */
    suspend fun onPosition(point: GeoPoint, nowMs: Long) {
        prune()
        if (!policy.due(nowMs, point) || !busy.tryLock()) return
        try {
            policy.onAttempt(nowMs, point)
            publish(api.live(point, RADIUS_KM).withoutExpired(clock.nowSeconds()))
        } catch (e: IOException) {
            Timber.i(e, "Live layer: offline")
        } catch (e: ApiException) {
            Timber.w(e, "Live layer failed")
            if (e.isRateLimited) policy.onRateLimited(nowMs, e.retryAfterS)
        } finally {
            busy.unlock()
        }
    }

    /** Drive ended: the next drive starts with a fresh query. Known events stay until expiry. */
    fun reset() = policy.reset()

    private fun prune() {
        val current = _snapshot.value
        val pruned = current.withoutExpired(clock.nowSeconds())
        if (pruned !== current) publish(pruned)
    }

    private fun publish(live: LiveSnapshot) {
        _snapshot.value = live
        cameras.setLive(live.events)
    }

    private companion object {
        /** 04 §3.4 example radius: covers 15+ minutes of driving at highway speed. */
        const val RADIUS_KM = 30
    }
}
