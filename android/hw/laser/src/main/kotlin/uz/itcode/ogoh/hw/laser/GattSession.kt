package uz.itcode.ogoh.hw.laser

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Build
import java.util.UUID
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

/**
 * One GATT connection to a module. Android allows one outstanding GATT operation, so every
 * operation goes through [run]: start it, then wait for its callback (or a timeout).
 * Notifications go to [onNotify]; a dropped link calls [onClosed] once.
 */
// Permissions are checked by LaserClient before a session is created. The callback overrides
// are what makes the function count high.
@SuppressLint("MissingPermission")
@Suppress("TooManyFunctions")
internal class GattSession(
    private val device: BluetoothDevice,
    private val onNotify: (UUID, ByteArray) -> Unit,
    private val onClosed: () -> Unit,
) : BluetoothGattCallback() {
    private val lock = Mutex()

    @Volatile private var gatt: BluetoothGatt? = null

    @Volatile private var waiter: CompletableDeferred<ByteArray?>? = null

    @Volatile private var closed = false

    @Volatile var mtu: Int = DEFAULT_MTU
        private set

    val address: String get() = device.address

    /** Connects, raises the MTU, finds the service and enables its notifications. */
    suspend fun open(context: Context): Boolean {
        val connected = run(CONNECT_TIMEOUT_MS) {
            gatt = device.connectGatt(context, false, this, BluetoothDevice.TRANSPORT_LE)
            gatt != null
        } != null
        val ready = connected &&
            run { gatt?.requestMtu(WANTED_MTU) ?: false } != null &&
            run(DISCOVER_TIMEOUT_MS) { gatt?.discoverServices() ?: false } != null &&
            NOTIFIED.all { enableNotify(it) }
        if (!ready) close()
        return ready
    }

    suspend fun read(uuid: UUID): ByteArray? = run {
        characteristic(uuid)?.let { gatt?.readCharacteristic(it) } ?: false
    }

    suspend fun write(uuid: UUID, value: ByteArray, withResponse: Boolean = true): Boolean {
        val c = characteristic(uuid) ?: return false
        val type = if (withResponse) {
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        } else {
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        }
        return run { startWrite(c, value, type) } != null
    }

    fun close() {
        if (closed) return
        closed = true
        waiter?.complete(null)
        gatt?.close()
        gatt = null
        onClosed()
    }

    private suspend fun enableNotify(uuid: UUID): Boolean {
        val c = characteristic(uuid)
        val descriptor = c?.getDescriptor(LaserUuids.CCCD)
        val local = descriptor != null && gatt?.setCharacteristicNotification(c, true) == true
        return local && descriptor != null && run { startDescriptorWrite(descriptor) } != null
    }

    private fun characteristic(uuid: UUID): BluetoothGattCharacteristic? =
        gatt?.getService(LaserUuids.SERVICE)?.getCharacteristic(uuid)

    /** Runs one operation; null on failure, timeout or a closed link. */
    private suspend fun run(timeoutMs: Long = OP_TIMEOUT_MS, start: () -> Boolean): ByteArray? = lock.withLock {
        if (closed) return@withLock null
        val done = CompletableDeferred<ByteArray?>()
        waiter = done
        val result = if (start()) withTimeoutOrNull(timeoutMs) { done.await() } else null
        waiter = null
        result
    }

    private fun finish(value: ByteArray?) {
        waiter?.complete(value)
    }

    @Suppress("DEPRECATION") // the value/type setters are the only API before 33
    private fun startWrite(c: BluetoothGattCharacteristic, value: ByteArray, type: Int): Boolean {
        val g = gatt ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            g.writeCharacteristic(c, value, type) == SUCCESS
        } else {
            c.writeType = type
            c.value = value
            g.writeCharacteristic(c)
        }
    }

    @Suppress("DEPRECATION")
    private fun startDescriptorWrite(d: BluetoothGattDescriptor): Boolean {
        val g = gatt ?: return false
        val value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            g.writeDescriptor(d, value) == SUCCESS
        } else {
            d.value = value
            g.writeDescriptor(d)
        }
    }

    override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
        Timber.i("Laser: %s state %d status %d", device.address, newState, status)
        if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
            finish(EMPTY)
        } else {
            close()
        }
    }

    override fun onMtuChanged(g: BluetoothGatt, mtu: Int, status: Int) {
        if (status == BluetoothGatt.GATT_SUCCESS) this.mtu = mtu
        finish(EMPTY) // a refused MTU still leaves the default one usable
    }

    override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
        finish(if (status == BluetoothGatt.GATT_SUCCESS && g.getService(LaserUuids.SERVICE) != null) EMPTY else null)
    }

    override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) {
        finish(if (status == BluetoothGatt.GATT_SUCCESS) EMPTY else null)
    }

    override fun onCharacteristicWrite(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) {
        finish(if (status == BluetoothGatt.GATT_SUCCESS) EMPTY else null)
    }

    override fun onCharacteristicRead(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray, status: Int) {
        finish(if (status == BluetoothGatt.GATT_SUCCESS) value else null)
    }

    @Deprecated("Before Android 13")
    @Suppress("DEPRECATION")
    override fun onCharacteristicRead(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) {
        finish(if (status == BluetoothGatt.GATT_SUCCESS) c.value else null)
    }

    override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray) {
        onNotify(c.uuid, value)
    }

    @Deprecated("Before Android 13")
    @Suppress("DEPRECATION")
    override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
        c.value?.let { onNotify(c.uuid, it.copyOf()) }
    }

    companion object {
        const val DEFAULT_MTU = 23
        private const val WANTED_MTU = 247
        private const val SUCCESS = 0 // BluetoothStatusCodes.SUCCESS
        private const val OP_TIMEOUT_MS = 5_000L
        private const val CONNECT_TIMEOUT_MS = 15_000L
        private const val DISCOVER_TIMEOUT_MS = 10_000L
        private val EMPTY = ByteArray(0)
        private val NOTIFIED = listOf(LaserUuids.EVENT, LaserUuids.STATUS, LaserUuids.RAW, LaserUuids.OTA_CTRL)
    }
}
