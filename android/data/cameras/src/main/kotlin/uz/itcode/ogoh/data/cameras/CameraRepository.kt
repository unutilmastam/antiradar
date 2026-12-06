package uz.itcode.ogoh.data.cameras

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber
import uz.itcode.ogoh.core.model.InstalledPack
import uz.itcode.ogoh.core.model.LiveEvent
import uz.itcode.ogoh.core.model.RegionInfo
import uz.itcode.ogoh.engine.alert.CameraIndex

/**
 * Owner of the camera data on the device (01 §2.5 p.6): restores the [CameraIndex] from Room
 * without network, syncs the installed country packs (04 §3.2a) and swaps the index atomically
 * after each change.
 */
@Singleton
class CameraRepository @Inject constructor(
    private val sync: CameraSync,
    private val cache: CameraCache,
    private val catalogStore: CatalogStore,
) {
    private val mutex = Mutex()
    private val _index = MutableStateFlow(CameraIndex.Empty)
    private val _packs = MutableStateFlow<List<InstalledPack>>(emptyList())
    private var restored = false
    private var live: List<LiveEvent> = emptyList()

    /**
     * Server cameras of all installed packs plus the current live events. `CameraIndex.Empty`
     * until [restore] or the first sync finishes.
     */
    val index: StateFlow<CameraIndex> = _index.asStateFlow()

    /** Packs on the phone, for the packs screen. */
    val packs: StateFlow<List<InstalledPack>> = _packs.asStateFlow()

    /** Loads the last synced data from Room. Offline-safe; cheap after the first call. */
    suspend fun restore() = mutex.withLock {
        if (!restored) rebuild()
    }

    /** One sync round over all packs. Network errors propagate to the caller (the worker retries). */
    suspend fun sync(): SyncOutcome = mutex.withLock {
        if (!restored) rebuild()
        val outcome = sync.run()
        rebuild()
        Timber.i("Camera sync: %s, %d objects, v%d", outcome, _index.value.size, _index.value.version)
        outcome
    }

    /** Adds a country pack and downloads it now; on a network error it stays queued for the worker. */
    suspend fun install(country: String): SyncOutcome = mutex.withLock {
        try {
            sync.install(country)
        } finally {
            rebuild()
        }
    }

    /** Deletes a pack and its cameras. The last pack stays: without one there is nothing to warn of. */
    suspend fun remove(country: String): Boolean = mutex.withLock {
        val installed = cache.packs()
        if (installed.size <= 1 || installed.none { it.code == country }) return@withLock false
        cache.removePack(country)
        rebuild()
        true
    }

    /** Packs the server offers; the last known list when offline (an IOException otherwise). */
    suspend fun catalog(refresh: Boolean): List<RegionInfo> {
        val saved = RegionCatalog.decode(catalogStore.load())
        if (!refresh && saved.isNotEmpty()) return saved
        return try {
            sync.regions().also { if (it.isNotEmpty()) catalogStore.save(RegionCatalog.encode(it)) }
        } catch (e: java.io.IOException) {
            if (saved.isEmpty()) throw e
            saved
        }
    }

    /** Replaces the live layer (mobile radars, police posts) inside [index]. */
    fun setLive(events: List<LiveEvent>) = synchronized(this) {
        live = events
        _index.value = _index.value.withLive(events)
    }

    private suspend fun rebuild() {
        val local = cache.load()
        val base = CameraIndex.build(local.cameras, local.avgSections, local.version ?: 0)
        synchronized(this) { _index.value = base.withLive(live) }
        _packs.value = local.packs
        restored = true
    }
}

/** Where the last server pack list is kept (sync_state in Room). */
interface CatalogStore {
    suspend fun load(): String?

    suspend fun save(text: String)
}
