package uz.itcode.ogoh.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import uz.itcode.ogoh.core.designsystem.R
import uz.itcode.ogoh.core.designsystem.icon.CameraTypeIcon
import uz.itcode.ogoh.core.designsystem.icon.OgohIcon
import uz.itcode.ogoh.core.designsystem.icon.OgohIconImage
import uz.itcode.ogoh.core.designsystem.icon.labelRes
import uz.itcode.ogoh.core.designsystem.theme.OgohColors
import uz.itcode.ogoh.core.designsystem.theme.OgohRadius
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme
import uz.itcode.ogoh.core.model.CameraType

internal fun OgohColors.alertColor(level: AlertLevel): Color = when (level) {
    AlertLevel.Approach, AlertLevel.Near -> caution
    AlertLevel.Over, AlertLevel.Laser -> danger
    AlertLevel.Passed -> borderSubtle
}

/**
 * Main alert card (07 §1.3): type icon + name + limit sign, distance, progress, optional tags.
 *
 * @param progress `1 − along / L`, 0..1.
 * @param live a live report (mobile radar): icon in `state.info`.
 */
@Composable
fun AlertCard(
    type: CameraType,
    distanceMeters: Int,
    speedLimitKmh: Int?,
    progress: Float,
    level: AlertLevel,
    modifier: Modifier = Modifier,
    live: Boolean = false,
    tags: List<String> = emptyList(),
) {
    val colors = OgohTheme.colors
    val dimens = OgohTheme.dimens
    val accent = colors.alertColor(level)
    OgohCard(
        modifier = modifier.fillMaxWidth(),
        borderColor = accent,
        borderWidth = dimens.strokeAlert,
        contentPadding = dimens.alertCardPadding,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(dimens.itemGap)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CameraTypeIcon(type, size = dimens.alertIcon, tint = if (live) colors.info else colors.textPrimary)
                Spacer(Modifier.width(12.dp))
                BasicText(
                    text = stringResource(type.labelRes),
                    style = OgohTheme.type.title.copy(color = colors.textPrimary),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(12.dp))
                SpeedLimitSign(speedLimitKmh, dimens.signCard)
            }
            val near = level == AlertLevel.Near && OgohTheme.profile.isHeadUnit
            DistanceReadout(distanceMeters, size = if (near) ReadoutSize.Hero else ReadoutSize.Large)
            OgohProgressLine(progress, if (level == AlertLevel.Passed) colors.borderStrong else accent)
            if (tags.isNotEmpty()) AlertTags(tags)
        }
    }
}

/** Laser alert (07 §3): always danger, solid, above every other card. */
@Composable
fun LaserAlertCard(rearSensor: Boolean, modifier: Modifier = Modifier) {
    val colors = OgohTheme.colors
    val dimens = OgohTheme.dimens
    OgohCard(
        modifier = modifier.fillMaxWidth(),
        borderColor = colors.danger,
        borderWidth = dimens.strokeAlert,
        contentPadding = dimens.alertCardPadding,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(dimens.itemGap)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OgohIconImage(OgohIcon.Laser, contentDescription = null, size = dimens.alertIcon, tint = colors.danger)
                Spacer(Modifier.width(12.dp))
                BasicText(
                    text = stringResource(R.string.ds_laser),
                    style = OgohTheme.type.title.copy(color = colors.textPrimary),
                    modifier = Modifier.weight(1f),
                )
                BasicText(
                    text = stringResource(if (rearSensor) R.string.ds_laser_rear else R.string.ds_laser_front),
                    style = OgohTheme.type.label.copy(color = colors.textSecondary),
                )
            }
            BasicText(
                text = stringResource(R.string.ds_laser_slow_down),
                style = OgohTheme.type.body.copy(color = colors.textPrimary),
            )
        }
    }
}

/** 4 dp progress line, radius 2, track `bg.inset` (07 §1.3). */
@Composable
fun OgohProgressLine(progress: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 4.dp) {
    val shape = RoundedCornerShape(height / 2)
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .background(OgohTheme.colors.bgInset, shape),
    ) {
        Box(
            Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(height)
                .background(color, shape),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlertTags(tags: List<String>) {
    val colors = OgohTheme.colors
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        tags.forEach { tag ->
            BasicText(
                text = tag,
                style = OgohTheme.type.caption.copy(color = colors.textSecondary),
                modifier = Modifier
                    .background(colors.bgOverlay, RoundedCornerShape(OgohRadius.xs))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}
