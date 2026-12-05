package uz.itcode.ogoh.service.drive

import kotlin.math.roundToInt
import uz.itcode.ogoh.core.model.AlertStage
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.core.model.DriveState
import uz.itcode.ogoh.core.model.GpsStatus

/** What the foreground notification says (07 §11). */
sealed interface DriveStatusLine {
    /** "Oldinda: Tezlik kamerasi · 420 m"; [distanceM] already rounded like the card. */
    data class Ahead(val type: CameraType, val distanceM: Int) : DriveStatusLine

    data class Speed(val kmh: Int) : DriveStatusLine

    data object Searching : DriveStatusLine

    data object Weak : DriveStatusLine

    data object Lost : DriveStatusLine

    companion object {
        private const val ROUND_M = 10

        fun from(state: DriveState): DriveStatusLine {
            val alert = state.alerts.firstOrNull { it.stage != AlertStage.PASSED }
            if (alert != null) {
                val rounded = (alert.distanceM / ROUND_M).roundToInt().coerceAtLeast(0) * ROUND_M
                return Ahead(alert.type, rounded)
            }
            val fix = state.location.fix
            return when (state.location.status) {
                GpsStatus.SEARCHING -> Searching
                GpsStatus.LOST -> Lost
                GpsStatus.WEAK -> Weak
                GpsStatus.OK, GpsStatus.PREDICTED ->
                    if (fix == null) Searching else Speed(fix.speedKmh.roundToInt())
            }
        }
    }
}
