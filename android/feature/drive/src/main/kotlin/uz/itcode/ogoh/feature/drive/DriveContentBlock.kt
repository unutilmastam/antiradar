package uz.itcode.ogoh.feature.drive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import uz.itcode.ogoh.core.designsystem.component.AlertCard
import uz.itcode.ogoh.core.designsystem.component.AverageSpeedPanel
import uz.itcode.ogoh.core.designsystem.component.LaserAlertCard
import uz.itcode.ogoh.core.designsystem.component.OgohButton
import uz.itcode.ogoh.core.designsystem.component.OgohButtonVariant
import uz.itcode.ogoh.core.designsystem.theme.OgohSpace
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme

/** Text states are centred vertically (07 §1.4); cards sit at the top. */
internal val DriveContent.centered: Boolean
    get() = this is DriveContent.Idle || this is DriveContent.NoGps || this is DriveContent.NoDatabase

/** The alert card, average panel, or idle and error texts (07 §1.3–1.5, §2). */
@Composable
internal fun DriveContentBlock(content: DriveContent, actions: DriveActions, modifier: Modifier = Modifier) {
    val arrangement = if (content.centered) Arrangement.Center else Arrangement.Top
    Column(modifier.fillMaxWidth(), verticalArrangement = arrangement) {
        when (content) {
            is DriveContent.Laser -> LaserAlertCard(rearSensor = content.rear)
            is DriveContent.Alert -> AlertCard(
                type = content.type,
                distanceMeters = content.distanceMeters,
                speedLimitKmh = content.speedLimit,
                progress = content.progress,
                level = content.level,
                live = content.live,
                tags = if (content.groupSize >= 2) {
                    listOf(stringResource(R.string.drive_group, content.groupSize))
                } else {
                    emptyList()
                },
            )
            is DriveContent.Average -> AverageSpeedPanel(
                speedLimitKmh = content.speedLimit,
                averageKmh = content.averageKmh,
                remainingMeters = content.remainingMeters,
                allowedKmh = content.allowedKmh,
                progress = content.progress,
            )
            is DriveContent.Idle -> IdleText(content.cameraCount)
            DriveContent.NoGps -> Message(stringResource(R.string.drive_no_gps))
            DriveContent.NoDatabase -> NoDatabase(actions.onRetrySync)
        }
    }
}

@Composable
private fun IdleText(count: Int) {
    val colors = OgohTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(OgohSpace.s1)) {
        BasicText(
            stringResource(R.string.drive_idle_title),
            style = OgohTheme.type.body.copy(color = colors.textSecondary),
        )
        BasicText(
            stringResource(R.string.drive_idle_count, groupThousands(count)),
            style = OgohTheme.type.caption.copy(color = colors.textTertiary),
        )
    }
}

@Composable
private fun Message(text: String) {
    BasicText(text, style = OgohTheme.type.body.copy(color = OgohTheme.colors.textSecondary))
}

@Composable
private fun NoDatabase(onRetry: () -> Unit) {
    val colors = OgohTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(OgohTheme.dimens.itemGap)) {
        BasicText(
            stringResource(R.string.drive_no_database),
            style = OgohTheme.type.title.copy(color = colors.textPrimary),
        )
        BasicText(
            stringResource(R.string.drive_no_database_hint),
            style = OgohTheme.type.body.copy(color = colors.textSecondary),
        )
        OgohButton(stringResource(R.string.drive_retry), onRetry, variant = OgohButtonVariant.Primary)
    }
}

/** "4 812": thin groups of three digits, as in 07 §1.4. */
internal fun groupThousands(value: Int): String =
    value.toString().reversed().chunked(DIGIT_GROUP).joinToString(" ").reversed()

private const val DIGIT_GROUP = 3
