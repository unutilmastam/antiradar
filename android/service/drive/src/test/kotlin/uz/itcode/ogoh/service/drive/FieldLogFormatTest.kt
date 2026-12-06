package uz.itcode.ogoh.service.drive

import java.util.TimeZone
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import uz.itcode.ogoh.core.model.AlertEvent
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.core.model.Fix
import uz.itcode.ogoh.core.model.GeoPoint

class FieldLogFormatTest {
    private val fix =
        Fix(GeoPoint(41.311081, 69.240562), speedMps = 25.0, headingDeg = 90.0, accuracyM = 4.4, timeMs = 1_000)

    @Test
    fun `file name is the local start time`() {
        val name = FieldLogFormat.fileName(1_733_402_100_000, TimeZone.getTimeZone("Asia/Tashkent"))
        assertEquals("20241205-173500.csv", name)
    }

    @Test
    fun `fix rows carry position speed and accuracy`() {
        assertEquals("1000,fix,41.311081,69.240562,90.0,4,,", FieldLogFormat.fix(fix))
        assertEquals("1000,predicted,41.311081,69.240562,90.0,4,,", FieldLogFormat.fix(fix.copy(isPredicted = true)))
    }

    @Test
    fun `events and votes name the camera`() {
        val started = AlertEvent.Started(501, CameraType.SPEED_FIXED, 70, groupSize = 2, distanceM = 812.6)
        assertEquals(
            "2000,started,41.311081,69.240562,90.0,,501,type=SPEED_FIXED limit=70 group=2 distance=812",
            FieldLogFormat.event(2_000, fix, started),
        )
        assertEquals("2000,passed,,,,,501,", FieldLogFormat.event(2_000, null, AlertEvent.Passed(501)))
        assertEquals("3000,vote,,,,,77,live no", FieldLogFormat.vote(3_000, null, "live", 77, yes = false))
    }
}
