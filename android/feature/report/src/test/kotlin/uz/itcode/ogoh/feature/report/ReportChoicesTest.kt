package uz.itcode.ogoh.feature.report

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.feature.report.ReportChoices.Outcome

class ReportChoicesTest {
    @Test
    fun `main tiles send their type`() {
        assertEquals(Outcome.Send(CameraType.MOBILE_RADAR), ReportChoices.pick(ReportStep.MAIN, 0, 60.0))
        assertEquals(Outcome.Send(CameraType.SPEED_FIXED), ReportChoices.pick(ReportStep.MAIN, 1, 60.0))
        assertEquals(Outcome.Send(CameraType.POLICE_POST), ReportChoices.pick(ReportStep.MAIN, 2, 60.0))
    }

    @Test
    fun `other camera opens subtypes only when stopped`() {
        assertEquals(Outcome.OpenOther, ReportChoices.pick(ReportStep.MAIN, 3, 0.0))
        assertEquals(Outcome.Send(CameraType.SPEED_FIXED), ReportChoices.pick(ReportStep.MAIN, 3, 40.0))
        assertEquals(Outcome.Send(CameraType.STOP_LINE), ReportChoices.pick(ReportStep.OTHER, 2, 0.0))
    }

    @Test
    fun `timeout sends a mobile radar, or a fixed camera from the subtype step`() {
        assertEquals(CameraType.MOBILE_RADAR, ReportChoices.timeout(ReportStep.MAIN))
        assertEquals(CameraType.SPEED_FIXED, ReportChoices.timeout(ReportStep.OTHER))
    }
}
