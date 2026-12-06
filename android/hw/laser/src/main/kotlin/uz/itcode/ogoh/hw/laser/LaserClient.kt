package uz.itcode.ogoh.hw.laser

import android.annotation.SuppressLint
import android.content.Context
import android.os.SystemClock
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import uz.itcode.ogoh.core.model.ExternalSignal

/**
 * The laser module from the app's side (08 §4.7): pairing, automatic reconnection every 10 s
 * while [keepConnected] runs, EVENT/RAW streams, config, commands and firmware updates.
 */
// Every entry point checks LaserPermissions before touching the adapter.
@SuppressLint("MissingPermission")
@Singleton
class LaserClient @Inject constructor(@ApplicationContext private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val store = PairedStore(context)
    private val connectLock = Mutex()
    private val otaResponses = Channel<OtaResponse>(Channel.UNLIMITED)
    private val ota = LaserOta(otaResponses)
    private val _link = MutableStateFlow<LaserLink>(
        store.load()?.let { LaserLink.Disconnected(it) } ?: LaserLink.Unpaired,
    )
    private val _events = MutableSharedFlow<ExternalSignal>(extraBufferCapacity = BUFFER)
    private val _raw = MutableSharedFlow<RawPacket>(extraBufferCapacity = RAW_BUFFER)
    private var keeper: Job? = null
    private val holders = HashSet<String>()

    @Volatile private var session: GattSession? = null

    val link: StateFlow<LaserLink> = _link.asStateFlow()
    val events: SharedFlow<ExternalSignal> = _events
    val raw: SharedFlow<RawPacket> = _raw
    val scanner = LaserScanner(context)

    /**
     * Reconnects to the paired module whenever it is in range (08 §4.7) while at least one
     * [holder] (the drive service, the module screen) wants it. Main thread only.
     */
    fun keepConnected(holder: String) {
        holders += holder
        if (keeper?.isActive == true) return
        keeper = scope.launch {
            while (isActive) {
                val paired = store.load()
                if (paired != null && session == null && LaserPermissions.granted(context)) connect(paired)
                delay(RECONNECT_MS)
            }
        }
    }

    fun stopKeeping(holder: String) {
        holders -= holder
        if (holders.isNotEmpty()) return
        keeper?.cancel()
        keeper = null
        session?.close()
    }

    /** Pairs with [module] (chosen in the module screen) and connects now. */
    fun pair(module: FoundModule) {
        scanner.stop()
        val paired = PairedModule(module.address, module.name)
        session?.takeIf { it.address != paired.address }?.close()
        store.save(paired)
        _link.value = LaserLink.Disconnected(paired)
        scope.launch { connect(paired) }
    }

    /** "Modulni unutish": disconnects and stops reconnecting to it. */
    fun forget() {
        store.clear()
        session?.close()
        _link.value = LaserLink.Unpaired
    }

    suspend fun setConfig(config: ModuleConfig): Boolean {
        val ok = session?.write(LaserUuids.CONFIG, LaserProtocol.encode(config)) == true
        if (ok) _link.update { if (it is LaserLink.Connected) it.copy(config = config) else it }
        return ok
    }

    suspend fun command(command: ModuleCommand): Boolean =
        session?.write(LaserUuids.COMMAND, LaserProtocol.encode(command)) == true

    suspend fun update(image: OtaImage, onProgress: (Float) -> Unit): OtaResult {
        val current = session ?: return OtaResult.NotConnected
        return ota.run(current, image, onProgress)
    }

    private suspend fun connect(paired: PairedModule) = connectLock.withLock {
        val device = LaserPermissions.adapter(context)?.takeIf { it.isEnabled }?.getRemoteDevice(paired.address)
        if (session == null && device != null) {
            _link.value = LaserLink.Connecting(paired)
            val created = GattSession(device, ::onNotify) { onClosed(paired) }
            session = created
            if (created.open(context)) {
                val config = created.read(LaserUuids.CONFIG)?.let(LaserProtocol::config)
                val status = created.read(LaserUuids.STATUS)?.let(LaserProtocol::status)
                _link.value = LaserLink.Connected(paired, status, config)
            }
        }
    }

    private fun onClosed(paired: PairedModule) {
        session = null
        _link.value = if (store.load() == paired) LaserLink.Disconnected(paired) else LaserLink.Unpaired
    }

    private fun onNotify(uuid: UUID, value: ByteArray) {
        when (uuid) {
            LaserUuids.EVENT -> LaserProtocol.event(value, SystemClock.elapsedRealtime())?.let { _events.tryEmit(it) }
            LaserUuids.RAW -> LaserProtocol.raw(value)?.let { _raw.tryEmit(it) }
            LaserUuids.OTA_CTRL -> OtaResponse.parse(value)?.let { otaResponses.trySend(it) }
            LaserUuids.STATUS -> LaserProtocol.status(value)?.let { status ->
                _link.update { if (it is LaserLink.Connected) it.copy(status = status) else it }
            }
        }
    }

    private companion object {
        const val RECONNECT_MS = 10_000L
        const val BUFFER = 32
        const val RAW_BUFFER = 256
    }
}

/** The paired module's address, kept across restarts. */
private class PairedStore(context: Context) {
    private val prefs = context.getSharedPreferences("laser_module", Context.MODE_PRIVATE)

    fun load(): PairedModule? {
        val address = prefs.getString(ADDRESS, null) ?: return null
        return PairedModule(address, prefs.getString(NAME, null) ?: address)
    }

    fun save(module: PairedModule) {
        prefs.edit().putString(ADDRESS, module.address).putString(NAME, module.name).apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val ADDRESS = "address"
        const val NAME = "name"
    }
}
