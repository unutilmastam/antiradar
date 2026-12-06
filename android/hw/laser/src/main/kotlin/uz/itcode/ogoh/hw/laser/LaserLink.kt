package uz.itcode.ogoh.hw.laser

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import uz.itcode.ogoh.core.model.ModuleLink

/** The module connection as screens see it (07 §9). */
sealed interface LaserLink {
    /** No module paired yet (or forgotten). */
    data object Unpaired : LaserLink

    data class Disconnected(val module: PairedModule) : LaserLink

    data class Connecting(val module: PairedModule) : LaserLink

    data class Connected(val module: PairedModule, val status: ModuleStatus?, val config: ModuleConfig?) : LaserLink

    /** For the status strip and the drive state. */
    val summary: ModuleLink
        get() = when (this) {
            Unpaired -> ModuleLink.NONE
            is Disconnected -> ModuleLink.DISCONNECTED
            is Connecting -> ModuleLink.CONNECTING
            is Connected -> ModuleLink.CONNECTED
        }
}

data class PairedModule(val address: String, val name: String)

/** A module seen while scanning; [rssi] in dBm. */
data class FoundModule(val address: String, val name: String, val rssi: Int)

/** Runtime permissions and adapter state for BLE (Android 12+ has its own permissions). */
object LaserPermissions {
    val required: Array<String>
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }

    fun granted(context: Context): Boolean = required.all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

    /** Android 14+ refuses a `connectedDevice` foreground service without BLUETOOTH_CONNECT. */
    fun canConnect(context: Context): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
        PackageManager.PERMISSION_GRANTED

    internal fun adapter(context: Context): BluetoothAdapter? =
        context.getSystemService(BluetoothManager::class.java)?.adapter

    fun bluetoothOn(context: Context): Boolean = adapter(context)?.isEnabled == true
}
