package uz.itcode.ogoh

import android.os.SystemClock
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import uz.itcode.ogoh.core.model.Fix

/** The open report sheet: the fix taken at the tap (07 §5) and when it opened. */
@Stable
class ReportState {
    var fix by mutableStateOf<Fix?>(null)
        private set
    var openedAt by mutableStateOf<Long?>(null)
        private set

    fun open(fix: Fix) {
        this.fix = fix
        openedAt = SystemClock.elapsedRealtime()
    }

    fun close() {
        fix = null
        openedAt = null
    }
}
