package uz.itcode.ogoh.feature.drive

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import uz.itcode.ogoh.core.designsystem.component.AlertLevel
import uz.itcode.ogoh.core.designsystem.theme.OgohTone
import uz.itcode.ogoh.core.model.ActiveAlert
import uz.itcode.ogoh.core.model.AlertStage
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.core.model.LaserAlert
import uz.itcode.ogoh.core.model.LaserSensor
import uz.itcode.ogoh.core.model.ModuleLink

class DriveUiTest {
    @Test
    fun `idle shows the speed and the database size`() {
        val ui = DriveUi.from(DriveSamples.idle)
        assertEquals(64, ui.speedKmh)
        assertEquals(DriveContent.Idle(4_812), ui.content)
        assertNull(ui.barLevel)
        assertEquals(OgohTone.Ok, ui.gpsTone)
    }

    @Test
    fun `stage and OVER map to card levels and the bar`() {
        assertEquals(AlertLevel.Approach, DriveUi.from(DriveSamples.approach).barLevel)
        assertEquals(AlertLevel.Near, (DriveUi.from(DriveSamples.near).content as DriveContent.Alert).level)
        val over = DriveUi.from(DriveSamples.over)
        assertEquals(AlertLevel.Over, over.barLevel)
        assertTrue(over.speedOver)
        val passed = DriveUi.from(DriveSamples.passed)
        assertEquals(AlertLevel.Passed, (passed.content as DriveContent.Alert).level)
        assertNull(passed.barLevel, "the bar disappears when passed")
    }

    @Test
    fun `next two alerts go to the upcoming list, live ones marked`() {
        val ui = DriveUi.from(DriveSamples.approach)
        assertEquals(listOf(2L, 3L), ui.upcoming.map { it.id })
        assertTrue(ui.upcoming.first().live)
        assertFalse(ui.upcoming.last().live)
        assertEquals(1_200, ui.upcoming.first().distanceMeters)
    }

    @Test
    fun `average panel replaces the card unless another camera is ahead`() {
        val ui = DriveUi.from(DriveSamples.average)
        val panel = ui.content as DriveContent.Average
        assertEquals(68, panel.averageKmh)
        assertEquals(74, panel.allowedKmh)
        assertFalse(ui.speedOver)
        val withCamera = DriveSamples.average.copy(
            alerts = listOf(ActiveAlert(5, CameraType.RED_LIGHT, 300.0, 60, AlertStage.APPROACH, false, 0.1f)),
        )
        assertTrue(DriveUi.from(withCamera).content is DriveContent.Alert)
    }

    @Test
    fun `no GPS hides the speed, an active alert still wins over the error`() {
        val ui = DriveUi.from(DriveSamples.noGps)
        assertNull(ui.speedKmh)
        assertEquals(DriveContent.NoGps, ui.content)
        assertEquals(OgohTone.Caution, ui.gpsTone)
        val frozen = DriveSamples.noGps.copy(alerts = DriveSamples.approach.alerts, frozen = true)
        assertTrue(DriveUi.from(frozen).content is DriveContent.Alert)
    }

    @Test
    fun `empty database`() {
        val ui = DriveUi.from(DriveSamples.noDatabase)
        assertEquals(DriveContent.NoDatabase, ui.content)
        assertTrue(ui.muted)
    }

    @Test
    fun `thousands are grouped`() {
        assertEquals("4 812", groupThousands(4_812))
        assertEquals("12 345 678", groupThousands(12_345_678))
        assertEquals("999", groupThousands(999))
    }

    @Test
    fun `a laser alert covers every camera card and turns the bar red`() {
        val state = DriveSamples.approach.copy(laser = LaserAlert(LaserSensor.REAR, 0, 6_000, test = false))
        val ui = DriveUi.from(state)
        assertEquals(DriveContent.Laser(rear = true), ui.content)
        assertEquals(AlertLevel.Laser, ui.barLevel)
        assertFalse(ui.speedOver)
    }

    @Test
    fun `module item appears only with a paired module`() {
        assertNull(DriveUi.from(DriveSamples.idle).moduleConnected)
        assertEquals(true, DriveUi.from(DriveSamples.idle.copy(module = ModuleLink.CONNECTED)).moduleConnected)
        assertEquals(false, DriveUi.from(DriveSamples.idle.copy(module = ModuleLink.CONNECTING)).moduleConnected)
    }
}
