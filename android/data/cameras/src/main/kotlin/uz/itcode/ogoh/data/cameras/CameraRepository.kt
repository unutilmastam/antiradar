package uz.itcode.ogoh.data.cameras

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber
import uz.itcode.ogoh.engine.alert.CameraIndex

/**
 * Owner of the camera data on the device (01 §2.5 p.6): restores the [CameraIndex] from Room
 * without network, syncs with the server and swaps the index atomically after each change.
 */
@Singleton
class CameraRepository @Inject constructor(private val sync: CameraSync, private val cache: CameraCache) {
    private val mutex = Mutex()
    private val _index = MutableStateFlow(CameraIndex.Empty)
    private var restored = false

    /** The live index. `CameraIndex.Empty` until [restore] or the first sync finishes. */
    val index: StateFlow<CameraIndex> = _index.asStateFlow()

    /** Loads the last synced data from Room. Offline-safe; cheap after the first call. */
    suspend fun restore() = mutex.withLock {
        if (!restored) rebuild()
    }

    /** One sync round. Network errors propagate to the caller (the worker retries). */
    suspend fun sync(): SyncOutcome = mutex.withLock {
        if (!restored) rebuild()
        val outcome = sync.run()
        if (outcome != SyncOutcome.UNCHANGED) rebuild()
        Timber.i("Camera sync: %s, %d objects, v%d", outcome, _index.value.size, _index.value.version)
        outcome
    }

    private suspend fun rebuild() {
        val local = cache.load()
        _index.value = CameraIndex.build(local.cameras, local.avgSections, local.version ?: 0)
        restored = true
    }
}
