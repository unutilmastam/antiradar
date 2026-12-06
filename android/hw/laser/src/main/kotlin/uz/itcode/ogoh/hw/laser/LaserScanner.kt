package uz.itcode.ogoh.hw.laser

import android.annotation.SuppressLint
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.ParcelUuid
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import timber.log.Timber

/** Finds modules by their service UUID (docs/ble-uuids.md); results sorted by signal strength. */
// Callers check LaserPermissions first.
@SuppressLint("MissingPermission")
class LaserScanner internal constructor(private val context: Context) {
    private val _found = MutableStateFlow<List<FoundModule>>(emptyList())
    private val _scanning = MutableStateFlow(false)
    private var callback: ScanCallback? = null

    val found: StateFlow<List<FoundModule>> = _found.asStateFlow()
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    /** @return false without Bluetooth or permissions. */
    fun start(): Boolean {
        val scanner = LaserPermissions.adapter(context)?.takeIf { it.isEnabled }?.bluetoothLeScanner
        if (scanner == null || !LaserPermissions.granted(context)) return false
        stop()
        _found.value = emptyList()
        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) = add(result)

            override fun onScanFailed(errorCode: Int) {
                Timber.w("Laser: scan failed %d", errorCode)
                _scanning.value = false
            }
        }
        val filter = ScanFilter.Builder().setServiceUuid(ParcelUuid(LaserUuids.SERVICE)).build()
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        scanner.startScan(listOf(filter), settings, cb)
        callback = cb
        _scanning.value = true
        return true
    }

    fun stop() {
        val cb = callback ?: return
        callback = null
        _scanning.value = false
        runCatching { LaserPermissions.adapter(context)?.bluetoothLeScanner?.stopScan(cb) }
    }

    private fun add(result: ScanResult) {
        val name = result.scanRecord?.deviceName ?: result.device.name ?: DEFAULT_NAME
        val module = FoundModule(result.device.address, name, result.rssi)
        _found.update { list -> (list.filter { it.address != module.address } + module).sortedByDescending { it.rssi } }
    }

    private companion object {
        const val DEFAULT_NAME = "OGOH-L"
    }
}
