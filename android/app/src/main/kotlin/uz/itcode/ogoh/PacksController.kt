package uz.itcode.ogoh

import android.content.Context
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import timber.log.Timber
import uz.itcode.ogoh.core.model.RegionInfo
import uz.itcode.ogoh.core.network.ApiException
import uz.itcode.ogoh.data.cameras.CameraRepository
import uz.itcode.ogoh.data.cameras.CameraSyncWorker

/**
 * The packs screen (07 §8): server list, downloads in progress and the offline note. Installed
 * packs come from [CameraRepository.packs]. A download that fails for lack of network stays
 * queued and the sync worker finishes it when the network is back.
 */
@Stable
class PacksController(
    private val context: Context,
    private val cameras: CameraRepository,
    private val scope: CoroutineScope,
) {
    var catalog by mutableStateOf<List<RegionInfo>>(emptyList())
        private set
    var busy by mutableStateOf<Set<String>>(emptySet())
        private set
    var refreshing by mutableStateOf(false)
        private set
    var offline by mutableStateOf(false)
        private set

    /** Shows the saved list at once, then asks the server. */
    fun open() {
        scope.launch {
            network { catalog = cameras.catalog(refresh = false) }
            network { catalog = cameras.catalog(refresh = true) }
        }
    }

    fun download(code: String) {
        if (code in busy) return
        busy = busy + code
        scope.launch {
            val ok = network { cameras.install(code) }
            if (!ok) CameraSyncWorker.schedule(context)
            busy = busy - code
        }
    }

    fun remove(code: String) {
        scope.launch { cameras.remove(code) }
    }

    fun updateAll() {
        if (refreshing) return
        refreshing = true
        scope.launch {
            network {
                cameras.sync()
                catalog = cameras.catalog(refresh = true)
            }
            refreshing = false
        }
    }

    /** @return false when the server could not be reached; the screen then says so. */
    private suspend fun network(block: suspend () -> Unit): Boolean = try {
        block()
        offline = false
        true
    } catch (e: IOException) {
        Timber.i(e, "Packs: offline")
        offline = true
        false
    } catch (e: ApiException) {
        Timber.w(e, "Packs: server error")
        offline = true
        false
    }
}
