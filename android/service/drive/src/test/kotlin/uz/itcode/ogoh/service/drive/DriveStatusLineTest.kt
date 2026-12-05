package uz.itcode.ogoh.service.drive

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import uz.itcode.ogoh.core.model.ActiveAlert
import uz.itcode.ogoh.core.model.AlertStage
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.core.model.DriveState
import uz.itcode.ogoh.core.model.Fix
import uz.itcode.ogoh.core.model.GeoPoint
import uz.itcode.ogoh.core.model.GpsStatus
import uz.itcode.ogoh.core.model.LocationState

class DriveStatusLineTest {
    private val fix = Fix(GeoPoint(41.3, 69.2), speedMps = 24.2, headingDeg = 90.0, accuracyM = 5.0, timeMs = 0)

    private fun line(location: LocationState, vararg alerts: ActiveAlert) =
        DriveStatusLine.from(DriveState(location = location, alerts = alerts.toList()))

    private fun alert(distance: Double, stage: AlertStage = AlertStage.APPROACH) =
        ActiveAlert(1, CameraType.SPEED_FIXED, distance, 70, stage, over = false, progress = 0.5f)

    @Test
    fun `ok and predicted show rounded speed`() {
        assertEquals(DriveStatusLine.Speed(87), line(LocationState(GpsStatus.OK, fix)))
        assertEquals(DriveStatusLine.Speed(87), line(LocationState(GpsStatus.PREDICTED, fix)))
    }

    @Test
    fun `other states map to their own line`() {
        assertEquals(DriveStatusLine.Searching, line(LocationState.Initial))
        assertEquals(DriveStatusLine.Weak, line(LocationState(GpsStatus.WEAK, fix)))
        assertEquals(DriveStatusLine.Lost, line(LocationState(GpsStatus.LOST, null)))
    }

    @Test
    fun `ok without a fix is still searching`() {
        assertEquals(DriveStatusLine.Searching, line(LocationState(GpsStatus.OK, null)))
    }

    @Test
    fun `an active alert replaces the speed, rounded to 10 m`() {
        assertEquals(
            DriveStatusLine.Ahead(CameraType.SPEED_FIXED, 420),
            line(LocationState(GpsStatus.OK, fix), alert(423.7)),
        )
        assertEquals(DriveStatusLine.Speed(87), line(LocationState(GpsStatus.OK, fix), alert(-40.0, AlertStage.PASSED)))
    }
}
