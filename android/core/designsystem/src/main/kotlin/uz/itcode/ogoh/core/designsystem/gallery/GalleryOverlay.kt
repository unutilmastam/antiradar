package uz.itcode.ogoh.core.designsystem.gallery

import androidx.compose.runtime.Composable
import uz.itcode.ogoh.core.designsystem.component.AlertLevel
import uz.itcode.ogoh.core.designsystem.component.OverlayContent
import uz.itcode.ogoh.core.designsystem.component.OverlayPanel
import uz.itcode.ogoh.core.designsystem.theme.OgohTone
import uz.itcode.ogoh.core.model.CameraType

/** Overlay over the navigator (07 §4, §6): every state. */
@Composable
internal fun OverlaySection() {
    SampleRow {
        OverlayPanel(OverlayContent.Idle(speedKmh = 64, gps = OgohTone.Ok))
        OverlayPanel(OverlayContent.Idle(speedKmh = null, gps = OgohTone.Caution))
    }
    OverlayPanel(OverlayContent.Alert(CameraType.SPEED_FIXED, 420, 70, AlertLevel.Approach))
    OverlayPanel(OverlayContent.Alert(CameraType.RED_LIGHT, 1_300, 60, AlertLevel.Over))
    OverlayPanel(OverlayContent.Average(averageKmh = 68, allowedKmh = 74, speedLimit = 70, over = false))
    OverlayPanel(OverlayContent.Verify(CameraType.MOBILE_RADAR, remaining = 0.6f))
}
