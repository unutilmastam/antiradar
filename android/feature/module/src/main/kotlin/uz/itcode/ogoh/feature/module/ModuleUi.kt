package uz.itcode.ogoh.feature.module

import java.util.Locale

/** A module seen while searching; [rssi] in dBm. */
data class FoundRow(val address: String, val name: String, val rssi: Int)

/** Why the screen cannot talk to Bluetooth right now. */
enum class ModuleProblem { NO_PERMISSION, BLUETOOTH_OFF }

enum class PairedLink { CONNECTED, CONNECTING, DISCONNECTED }

/** The firmware update row (08 §4.6). */
sealed interface UpdateUi {
    data object Idle : UpdateUi

    data class Running(val progress: Float) : UpdateUi

    data object Done : UpdateUi

    data class Failed(val error: UpdateError) : UpdateUi
}

enum class UpdateError { EMPTY, TOO_LARGE, NOT_FIRMWARE, NOT_CONNECTED, TRANSFER, REJECTED }

/** The three states of the module screen (07 §9). */
sealed interface ModuleUi {
    data class Unpaired(val problem: ModuleProblem?) : ModuleUi

    data class Searching(val found: List<FoundRow>, val problem: ModuleProblem?) : ModuleUi

    data class Paired(
        val name: String,
        val link: PairedLink,
        /** 0 low, 1 medium, 2 high; null until the module answered. */
        val sensitivity: Int?,
        /** Supply voltage; null when the board does not measure it. */
        val vinMv: Int?,
        val firmware: String?,
        val update: UpdateUi = UpdateUi.Idle,
        /** Learning mode switch, shown after 7 taps on the version (08 §3.5). */
        val labUnlocked: Boolean = false,
        val learning: Boolean = false,
    ) : ModuleUi {
        val connected: Boolean get() = link == PairedLink.CONNECTED
        val updating: Boolean get() = update is UpdateUi.Running
    }

    companion object {
        /** Strongest signal first, so the module in the car is on top. */
        fun searching(found: List<FoundRow>, problem: ModuleProblem?) =
            Searching(found.sortedByDescending { it.rssi }, problem)

        /** "12.4 V". */
        fun voltageText(mv: Int): String = String.format(Locale.ROOT, "%.1f V", mv / MV_PER_V)

        private const val MV_PER_V = 1000.0
    }
}

data class ModuleActions(
    val onBack: () -> Unit,
    val onGrant: () -> Unit,
    val onSearch: () -> Unit,
    val onPair: (FoundRow) -> Unit,
    val onSensitivity: (Int) -> Unit,
    val onUpdate: () -> Unit,
    val onTest: () -> Unit,
    val onForget: () -> Unit,
    val onVersionTap: () -> Unit,
    val onLearning: (Boolean) -> Unit,
)

/** Hidden switch (08 §3.5): [taps] taps, each within [gapMs] of the previous one. */
class TapUnlock(private val taps: Int = TAPS, private val gapMs: Long = GAP_MS) {
    private var count = 0
    private var lastMs = Long.MIN_VALUE

    /** True on the tap that completes the series. */
    fun tap(nowMs: Long): Boolean {
        count = if (lastMs != Long.MIN_VALUE && nowMs - lastMs <= gapMs) count + 1 else 1
        lastMs = nowMs
        val done = count >= taps
        if (done) count = 0
        return done
    }

    private companion object {
        const val TAPS = 7
        const val GAP_MS = 600L
    }
}
