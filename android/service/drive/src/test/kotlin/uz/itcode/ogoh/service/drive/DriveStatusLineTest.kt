package uz.itcode.ogoh.service.drive

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import uz.itcode.ogoh.core.model.Fix
import uz.itcode.ogoh.core.model.GeoPoint
import uz.itcode.ogoh.core.model.GpsStatus
import uz.itcode.ogoh.core.model.LocationState

class DriveStatusLineTest {
    private val fix = Fix(GeoPoint(41.3, 69.2), speedMps = 24.2, headingDeg = 90.0, accuracyM = 5.0, timeMs = 0)

    @Test
    fun `ok and predicted show rounded speed`() {
        assertEquals(DriveStatusLine.Speed(87), DriveStatusLine.from(LocationState(GpsStatus.OK, fix)))
        assertEquals(DriveStatusLine.Speed(87), DriveStatusLine.from(LocationState(GpsStatus.PREDICTED, fix)))
    }

    @Test
    fun `other states map to their own line`() {
        assertEquals(DriveStatusLine.Searching, DriveStatusLine.from(LocationState.Initial))
        assertEquals(DriveStatusLine.Weak, DriveStatusLine.from(LocationState(GpsStatus.WEAK, fix)))
        assertEquals(DriveStatusLine.Lost, DriveStatusLine.from(LocationState(GpsStatus.LOST, null)))
    }

    @Test
    fun `ok without a fix is still searching`() {
        assertEquals(DriveStatusLine.Searching, DriveStatusLine.from(LocationState(GpsStatus.OK, null)))
    }
}
