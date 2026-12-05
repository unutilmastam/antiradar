package uz.itcode.ogoh.service.drive

import kotlin.math.roundToInt
import uz.itcode.ogoh.core.model.GpsStatus
import uz.itcode.ogoh.core.model.LocationState

/** What the foreground notification says (07 §11). Alerts are added in Phase 4. */
sealed interface DriveStatusLine {
    data class Speed(val kmh: Int) : DriveStatusLine

    data object Searching : DriveStatusLine

    data object Weak : DriveStatusLine

    data object Lost : DriveStatusLine

    companion object {
        fun from(state: LocationState): DriveStatusLine {
            val fix = state.fix
            return when (state.status) {
                GpsStatus.SEARCHING -> Searching
                GpsStatus.LOST -> Lost
                GpsStatus.WEAK -> Weak
                GpsStatus.OK, GpsStatus.PREDICTED ->
                    if (fix == null) Searching else Speed(fix.speedKmh.roundToInt())
            }
        }
    }
}
