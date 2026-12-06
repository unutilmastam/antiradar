package uz.itcode.ogoh.service.drive.overlay

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import uz.itcode.ogoh.core.datastore.OverlayPosition
import uz.itcode.ogoh.core.designsystem.component.AlertLevel
import uz.itcode.ogoh.core.designsystem.component.OverlayContent
import uz.itcode.ogoh.core.designsystem.theme.OgohTone
import uz.itcode.ogoh.core.model.ActiveAlert
import uz.itcode.ogoh.core.model.AlertStage
import uz.itcode.ogoh.core.model.AverageSpeedState
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.core.model.DriveState
import uz.itcode.ogoh.core.model.Fix
import uz.itcode.ogoh.core.model.GeoPoint
import uz.itcode.ogoh.core.model.GpsStatus
import uz.itcode.ogoh.core.model.LocationState

class OverlayModelTest {
    private val ok = LocationState(GpsStatus.OK, Fix(GeoPoint(41.3, 69.2), 17.5, 90.0, 5.0, 0))

    private fun alert(
        type: CameraType = CameraType.SPEED_FIXED,
        stage: AlertStage = AlertStage.APPROACH,
        over: Boolean = false,
        distance: Double = 420.4,
    ) = ActiveAlert(1, type, distance, 70, stage, over, 0.3f)

    private val average = AverageSpeedState(5, 70, 68.4, 3_000.0, 74.2, exceeded = false, progress = 0.4f)

    @Test
    fun `idle shows the speed, no speed without GPS`() {
        assertEquals(OverlayContent.Idle(63, OgohTone.Ok), OverlayModel.content(DriveState(location = ok)))
        val lost = LocationState(GpsStatus.LOST, ok.fix)
        assertEquals(OverlayContent.Idle(null, OgohTone.Caution), OverlayModel.content(DriveState(location = lost)))
    }

    @Test
    fun `alert levels, passed cards are not shown`() {
        val content = OverlayModel.content(DriveState(location = ok, alerts = listOf(alert())))
        assertEquals(OverlayContent.Alert(CameraType.SPEED_FIXED, 420, 70, AlertLevel.Approach), content)
        val near = OverlayModel.content(DriveState(alerts = listOf(alert(stage = AlertStage.NEAR))))
        assertEquals(AlertLevel.Near, (near as OverlayContent.Alert).level)
        val over = OverlayModel.content(DriveState(alerts = listOf(alert(stage = AlertStage.NEAR, over = true))))
        assertEquals(AlertLevel.Over, (over as OverlayContent.Alert).level)
        val passed = OverlayModel.content(DriveState(location = ok, alerts = listOf(alert(stage = AlertStage.PASSED))))
        assertTrue(passed is OverlayContent.Idle)
    }

    @Test
    fun `average section wins unless another camera is ahead`() {
        assertEquals(
            OverlayContent.Average(68, 74, 70, over = false),
            OverlayModel.content(DriveState(average = average)),
        )
        val other = OverlayModel.content(DriveState(alerts = listOf(alert(CameraType.RED_LIGHT)), average = average))
        assertTrue(other is OverlayContent.Alert)
        val exceeded = OverlayModel.content(DriveState(average = average.copy(allowedKmh = null, exceeded = true)))
        assertTrue((exceeded as OverlayContent.Average).over)
    }

    @Test
    fun `hidden while the app is open, disabled, not permitted or hidden by a long press`() {
        assertTrue(
            OverlayModel.visible(enabled = true, permitted = true, appInForeground = false, hiddenByUser = false),
        )
        assertFalse(
            OverlayModel.visible(enabled = true, permitted = true, appInForeground = true, hiddenByUser = false),
        )
        assertFalse(
            OverlayModel.visible(enabled = false, permitted = true, appInForeground = false, hiddenByUser = false),
        )
        assertFalse(
            OverlayModel.visible(enabled = true, permitted = false, appInForeground = false, hiddenByUser = false),
        )
        assertFalse(
            OverlayModel.visible(enabled = true, permitted = true, appInForeground = false, hiddenByUser = true),
        )
    }

    @Test
    fun `snaps to the nearest vertical edge and keeps the height fraction`() {
        val g = OverlayGeometry(screenW = 1000, screenH = 600, panelW = 200, panelH = 100, margin = 20)
        assertEquals(OverlayPosition(rightEdge = false, topFraction = 0f), g.snap(left = 250, top = 5))
        val right = g.snap(left = 420, top = 250)
        assertTrue(right.rightEdge)
        assertEquals(0.5f, right.topFraction, 0.001f)
        assertEquals(780, g.left(right))
        assertEquals(250, g.top(right))
        assertEquals(20, g.left(OverlayPosition(rightEdge = false)))
        assertEquals(480, g.top(OverlayPosition(topFraction = 1.5f)))
    }

    @Test
    fun `a wider panel stays on its edge`() {
        val position = OverlayPosition(rightEdge = true, topFraction = 0.25f)
        val idle = OverlayGeometry(1000, 600, 72, 72, 12)
        val alert = idle.copy(panelW = 320, panelH = 96)
        assertEquals(1000 - 72 - 12, idle.left(position))
        assertEquals(1000 - 320 - 12, alert.left(position))
    }
}
