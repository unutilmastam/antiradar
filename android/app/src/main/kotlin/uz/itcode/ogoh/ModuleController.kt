package uz.itcode.ogoh

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import uz.itcode.ogoh.feature.module.FoundRow
import uz.itcode.ogoh.feature.module.ModuleProblem
import uz.itcode.ogoh.feature.module.TapUnlock
import uz.itcode.ogoh.feature.module.UpdateError
import uz.itcode.ogoh.feature.module.UpdateUi
import uz.itcode.ogoh.hw.laser.FoundModule
import uz.itcode.ogoh.hw.laser.LaserClient
import uz.itcode.ogoh.hw.laser.LaserLink
import uz.itcode.ogoh.hw.laser.LaserPermissions
import uz.itcode.ogoh.hw.laser.ModuleCommand
import uz.itcode.ogoh.hw.laser.OtaImage
import uz.itcode.ogoh.hw.laser.OtaResult
import uz.itcode.ogoh.hw.laser.Sensitivity

/**
 * The module screen (07 §9) over [LaserClient]: searching, pairing, settings, the test signal
 * and firmware updates from a file the driver picks. Main thread.
 */
@Stable
class ModuleController(
    private val context: Context,
    private val client: LaserClient,
    private val scope: CoroutineScope,
) {
    private val unlock = TapUnlock()

    var searching by mutableStateOf(false)
        private set
    var update by mutableStateOf<UpdateUi>(UpdateUi.Idle)
        private set
    var labUnlocked by mutableStateOf(false)
        private set
    var problem by mutableStateOf<ModuleProblem?>(null)
        private set

    fun open() {
        refresh()
        client.keepConnected(HOLDER)
    }

    fun close() {
        client.scanner.stop()
        searching = false
        client.stopKeeping(HOLDER)
    }

    /** After a permission answer or when the screen returns. */
    fun refresh() {
        problem = when {
            !LaserPermissions.granted(context) -> ModuleProblem.NO_PERMISSION
            !LaserPermissions.bluetoothOn(context) -> ModuleProblem.BLUETOOTH_OFF
            else -> null
        }
    }

    fun search() {
        refresh()
        searching = true
        if (problem == null && !client.scanner.start()) problem = ModuleProblem.BLUETOOTH_OFF
    }

    fun pair(row: FoundRow) {
        client.pair(FoundModule(row.address, row.name, row.rssi))
        searching = false
    }

    fun setSensitivity(index: Int) {
        val config = (client.link.value as? LaserLink.Connected)?.config ?: return
        val sensitivity = Sensitivity.entries.getOrNull(index) ?: return
        scope.launch { client.setConfig(config.copy(sensitivity = sensitivity)) }
    }

    /** "Sinov signali" and the learning switch. */
    fun command(command: ModuleCommand) {
        scope.launch { client.command(command) }
    }

    fun forget() {
        client.forget()
        update = UpdateUi.Idle
        labUnlocked = false
    }

    fun versionTap() {
        if (unlock.tap(SystemClock.elapsedRealtime())) labUnlocked = true
    }

    /** Reads the picked file, checks it and sends it to the module (08 §4.6). */
    fun install(uri: Uri) {
        if (update is UpdateUi.Running) return
        scope.launch {
            val bytes = withContext(Dispatchers.IO) { readFile(context, uri) }
            update = when (val check = bytes?.let(OtaImage::check) ?: OtaImage.Check.Empty) {
                OtaImage.Check.Empty -> UpdateUi.Failed(UpdateError.EMPTY)
                OtaImage.Check.TooLarge -> UpdateUi.Failed(UpdateError.TOO_LARGE)
                OtaImage.Check.NotFirmware -> UpdateUi.Failed(UpdateError.NOT_FIRMWARE)
                is OtaImage.Check.Ok -> {
                    update = UpdateUi.Running(0f)
                    val result = client.update(check.image) { progress ->
                        scope.launch { if (update is UpdateUi.Running) update = UpdateUi.Running(progress) }
                    }
                    result.toUi()
                }
            }
        }
    }

    private companion object {
        const val HOLDER = "module-screen"
    }
}

/** The picked firmware file, or null when it cannot be read. */
private fun readFile(context: Context, uri: Uri): ByteArray? = try {
    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
} catch (e: IOException) {
    Timber.w(e, "Module: firmware file unreadable")
    null
} catch (e: SecurityException) {
    Timber.w(e, "Module: firmware file not accessible")
    null
}

private fun OtaResult.toUi(): UpdateUi = when (this) {
    OtaResult.Success -> UpdateUi.Done
    OtaResult.NotConnected -> UpdateUi.Failed(UpdateError.NOT_CONNECTED)
    OtaResult.Timeout, OtaResult.WriteFailed -> UpdateUi.Failed(UpdateError.TRANSFER)
    is OtaResult.Refused -> UpdateUi.Failed(UpdateError.REJECTED)
}
