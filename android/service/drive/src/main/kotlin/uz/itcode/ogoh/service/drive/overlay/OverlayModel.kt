package uz.itcode.ogoh.service.drive.overlay

import kotlin.math.roundToInt
import uz.itcode.ogoh.core.datastore.OverlayPosition
import uz.itcode.ogoh.core.designsystem.component.AlertLevel
import uz.itcode.ogoh.core.designsystem.component.OverlayContent
import uz.itcode.ogoh.core.designsystem.theme.OgohTone
import uz.itcode.ogoh.core.model.ActiveAlert
import uz.itcode.ogoh.core.model.AlertStage
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.core.model.DriveState
import uz.itcode.ogoh.core.model.GpsStatus

/** What the overlay shows for a drive state (07 §4): the same priorities as the drive screen. */
object OverlayModel {
    private val AVERAGE_TYPES = setOf(CameraType.AVG_START, CameraType.AVG_END)

    /**
     * Priority: a camera ahead, then the verification prompt, then the average-speed section.
     * A Verify content carries `remaining = 1`; the host animates the countdown.
     */
    fun content(state: DriveState): OverlayContent {
        val primary = state.alerts.firstOrNull { it.stage != AlertStage.PASSED }
        val average = state.average?.takeIf { primary == null || primary.type in AVERAGE_TYPES }
        val verify = state.verify?.takeIf { primary == null }
        return when {
            verify != null -> OverlayContent.Verify(verify.target.type, remaining = 1f)
            average != null -> OverlayContent.Average(
                averageKmh = average.averageKmh?.roundToInt(),
                allowedKmh = average.allowedKmh?.roundToInt(),
                speedLimit = average.speedLimit,
                over = average.exceeded || (average.averageKmh ?: 0.0) > average.speedLimit,
            )
            primary != null -> OverlayContent.Alert(
                type = primary.type,
                distanceMeters = primary.distanceM.roundToInt().coerceAtLeast(0),
                speedLimit = primary.speedLimit,
                level = primary.level(),
            )
            else -> {
                val ok = state.location.status == GpsStatus.OK
                OverlayContent.Idle(
                    speedKmh = if (ok) state.location.fix?.speedKmh?.roundToInt() else null,
                    gps = if (ok) OgohTone.Ok else OgohTone.Caution,
                )
            }
        }
    }

    /** Shown only when wanted, allowed and the app itself is not on screen (07 §4). */
    fun visible(enabled: Boolean, permitted: Boolean, appInForeground: Boolean, hiddenByUser: Boolean): Boolean =
        enabled && permitted && !appInForeground && !hiddenByUser

    private fun ActiveAlert.level(): AlertLevel = when {
        over -> AlertLevel.Over
        stage == AlertStage.NEAR -> AlertLevel.Near
        else -> AlertLevel.Approach
    }
}

/**
 * Snapping to the nearest vertical edge (07 §4), in pixels. The panel is placed by
 * [OverlayPosition]: an edge plus the top as a fraction of the free height.
 */
data class OverlayGeometry(val screenW: Int, val screenH: Int, val panelW: Int, val panelH: Int, val margin: Int) {
    private val freeH: Int get() = (screenH - panelH - 2 * margin).coerceAtLeast(0)

    /** Released at [left], [top] (pixels from the screen's top-left corner). */
    fun snap(left: Int, top: Int): OverlayPosition {
        val right = left + panelW / 2 > screenW / 2
        val fraction = if (freeH == 0) 0f else ((top - margin).toFloat() / freeH).coerceIn(0f, 1f)
        return OverlayPosition(rightEdge = right, topFraction = fraction)
    }

    fun left(position: OverlayPosition): Int =
        if (position.rightEdge) (screenW - panelW - margin).coerceAtLeast(0) else margin

    fun top(position: OverlayPosition): Int = margin + (freeH * position.topFraction.coerceIn(0f, 1f)).roundToInt()
}
