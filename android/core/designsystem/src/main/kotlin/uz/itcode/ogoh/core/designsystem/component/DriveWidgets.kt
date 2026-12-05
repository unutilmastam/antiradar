package uz.itcode.ogoh.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import uz.itcode.ogoh.core.designsystem.R
import uz.itcode.ogoh.core.designsystem.format.AverageSpeedLevel
import uz.itcode.ogoh.core.designsystem.format.DistanceUnit
import uz.itcode.ogoh.core.designsystem.format.averageSpeedLevel
import uz.itcode.ogoh.core.designsystem.format.formatDistance
import uz.itcode.ogoh.core.designsystem.format.formatSpeed
import uz.itcode.ogoh.core.designsystem.icon.CameraTypeIcon
import uz.itcode.ogoh.core.designsystem.icon.labelRes
import uz.itcode.ogoh.core.designsystem.theme.OgohIconSize
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme
import uz.itcode.ogoh.core.model.CameraType

/** Compact list of the next objects ahead. */
@Composable
fun UpcomingList(items: List<UpcomingItem>, modifier: Modifier = Modifier) {
    val colors = OgohTheme.colors
    val dimens = OgohTheme.dimens
    Column(modifier) {
        items.forEach { item ->
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = dimens.listRow),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CameraTypeIcon(
                    item.type,
                    size = OgohIconSize.lg,
                    tint = if (item.live) colors.info else colors.textSecondary,
                )
                Spacer(Modifier.width(12.dp))
                BasicText(
                    text = stringResource(item.type.labelRes),
                    style = OgohTheme.type.body.copy(color = colors.textPrimary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(12.dp))
                DistanceReadout(item.distanceMeters, size = ReadoutSize.Small)
                Spacer(Modifier.width(12.dp))
                SpeedLimitSign(item.speedLimitKmh, dimens.signList)
            }
        }
    }
}

/**
 * Average speed section panel (07 §2), shown instead of the AlertCard.
 *
 * @param averageKmh `null` in the first seconds of the section (shown as "—").
 * @param allowedKmh maximum speed for the rest of the section that keeps the average legal.
 */
@Composable
fun AverageSpeedPanel(
    speedLimitKmh: Int?,
    averageKmh: Int?,
    remainingMeters: Int,
    allowedKmh: Int?,
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val colors = OgohTheme.colors
    val dimens = OgohTheme.dimens
    val level = averageKmh?.let { averageSpeedLevel(it, speedLimitKmh) } ?: AverageSpeedLevel.Normal
    val averageColor = when (level) {
        AverageSpeedLevel.Normal -> colors.textPrimary
        AverageSpeedLevel.Near -> colors.caution
        AverageSpeedLevel.Over -> colors.danger
    }
    val border = if (level == AverageSpeedLevel.Over) colors.danger else colors.caution
    val kmh = stringResource(R.string.ds_unit_kmh)
    val remaining = formatDistance(remainingMeters)
    val remainingUnit = stringResource(
        if (remaining.unit == DistanceUnit.Meters) R.string.ds_unit_m else R.string.ds_unit_km,
    )
    OgohCard(
        modifier = modifier.fillMaxWidth(),
        borderColor = border,
        borderWidth = dimens.strokeAlert,
        contentPadding = dimens.alertCardPadding,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(dimens.itemGap)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CameraTypeIcon(CameraType.AVG_START, size = dimens.alertIcon)
                Spacer(Modifier.width(12.dp))
                BasicText(
                    text = stringResource(CameraType.AVG_START.labelRes),
                    style = OgohTheme.type.title.copy(color = colors.textPrimary),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(12.dp))
                SpeedLimitSign(speedLimitKmh, dimens.signCard)
            }
            Row {
                AverageColumn(stringResource(R.string.ds_avg_average), formatSpeed(averageKmh), kmh, averageColor)
                AverageColumn(stringResource(R.string.ds_avg_remaining), remaining.value, remainingUnit)
                AverageColumn(stringResource(R.string.ds_avg_allowed), allowedKmh?.toString() ?: "—", kmh)
            }
            OgohProgressLine(progress, border)
        }
    }
}

@Composable
private fun RowScope.AverageColumn(
    label: String,
    value: String,
    unit: String,
    color: Color = OgohTheme.colors.textPrimary,
) {
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        BasicText(label, style = OgohTheme.type.caption.copy(color = OgohTheme.colors.textSecondary))
        ValueWithUnit(value, unit, ReadoutSize.Medium, color = color)
    }
}
