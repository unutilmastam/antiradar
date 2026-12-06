package uz.itcode.ogoh.core.designsystem.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import uz.itcode.ogoh.core.designsystem.R
import uz.itcode.ogoh.core.designsystem.component.AlertBar
import uz.itcode.ogoh.core.designsystem.component.AlertCard
import uz.itcode.ogoh.core.designsystem.component.AlertLevel
import uz.itcode.ogoh.core.designsystem.component.AverageSpeedPanel
import uz.itcode.ogoh.core.designsystem.component.LaserAlertCard
import uz.itcode.ogoh.core.designsystem.component.OgohSheet
import uz.itcode.ogoh.core.designsystem.component.ReportOption
import uz.itcode.ogoh.core.designsystem.component.ReportPanel
import uz.itcode.ogoh.core.designsystem.component.UpcomingItem
import uz.itcode.ogoh.core.designsystem.component.UpcomingList
import uz.itcode.ogoh.core.designsystem.component.VerifyPrompt
import uz.itcode.ogoh.core.designsystem.icon.labelRes
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme
import uz.itcode.ogoh.core.model.CameraType

@Composable
internal fun AlertsSection() {
    AlertLevel.entries.forEach { level ->
        Column {
            AlertBar(level)
            SampleCaption("AlertBar · ${level.name}")
        }
    }
    AlertCard(CameraType.SPEED_FIXED, 420, 70, 0.62f, AlertLevel.Approach)
    AlertCard(CameraType.SPEED_FIXED, 85, 70, 0.9f, AlertLevel.Near)
    AlertCard(CameraType.RED_LIGHT, 230, 60, 0.7f, AlertLevel.Over)
    AlertCard(CameraType.LANE, 0, null, 1f, AlertLevel.Passed)
    AlertCard(
        type = CameraType.MOBILE_RADAR,
        distanceMeters = 1240,
        speedLimitKmh = 60,
        progress = 0.2f,
        level = AlertLevel.Approach,
        live = true,
        tags = listOf(
            stringResource(R.string.gallery_sample_tag_unconfirmed),
            stringResource(R.string.gallery_sample_tag_reports),
        ),
    )
    LaserAlertCard(rearSensor = false)
    UpcomingList(
        listOf(
            UpcomingItem(1, CameraType.MOBILE_RADAR, 1200, 60, live = true),
            UpcomingItem(2, CameraType.RED_LIGHT, 1900, 70),
            UpcomingItem(3, CameraType.POLICE_POST, 4300, null),
        ),
    )
}

@Composable
internal fun AverageSection() {
    AverageSpeedPanel(70, averageKmh = 64, remainingMeters = 3100, allowedKmh = 78, progress = 0.4f)
    AverageSpeedPanel(70, averageKmh = 68, remainingMeters = 3100, allowedKmh = 74, progress = 0.4f)
    AverageSpeedPanel(70, averageKmh = 75, remainingMeters = 800, allowedKmh = 52, progress = 0.85f)
}

@Composable
internal fun VerifySection() {
    VerifyPrompt(CameraType.MOBILE_RADAR, remaining = 0.6f, onYes = {}, onNo = {})
}

private val SheetDemoHeight = 440.dp

@Composable
internal fun SheetSection() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(SheetDemoHeight)
            .background(OgohTheme.colors.bgBase),
    ) {
        OgohSheet(visible = true, onDismissRequest = {}) {
            val options = listOf(
                CameraType.MOBILE_RADAR,
                CameraType.SPEED_FIXED,
                CameraType.POLICE_POST,
                CameraType.LANE,
            )
                .map { ReportOption(it, stringResource(it.labelRes)) }
            ReportPanel(stringResource(R.string.gallery_sample_sheet_title), remaining = 0.7f, options, onPick = {})
        }
    }
}
