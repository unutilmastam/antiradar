package uz.itcode.ogoh.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import uz.itcode.ogoh.core.designsystem.R
import uz.itcode.ogoh.core.designsystem.format.DistanceUnit
import uz.itcode.ogoh.core.designsystem.format.formatDistance
import uz.itcode.ogoh.core.designsystem.format.formatSpeed
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme

@Composable
internal fun ReadoutSize.style(): TextStyle = when (this) {
    ReadoutSize.Hero -> OgohTheme.type.numHero
    ReadoutSize.Large -> OgohTheme.type.numLarge
    ReadoutSize.Medium -> OgohTheme.type.numMedium
    ReadoutSize.Small -> OgohTheme.type.numSmall
}

/**
 * Current speed: `num.hero` and "km/soat" below it (07 §1.1). `null` speed shows "—"
 * (no GPS). [color] turns `state.danger` when over the limit.
 */
@Composable
fun SpeedReadout(
    speedKmh: Int?,
    modifier: Modifier = Modifier,
    color: Color = OgohTheme.colors.textPrimary,
    size: ReadoutSize = ReadoutSize.Hero,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        BasicText(text = formatSpeed(speedKmh), style = size.style().copy(color = color), maxLines = 1)
        Spacer(Modifier.height(4.dp))
        BasicText(
            text = stringResource(R.string.ds_unit_kmh),
            style = OgohTheme.type.label.copy(color = OgohTheme.colors.textSecondary),
        )
    }
}

/** Distance number with its unit on the same baseline (07 §1.3). */
@Composable
fun DistanceReadout(
    meters: Int,
    modifier: Modifier = Modifier,
    size: ReadoutSize = ReadoutSize.Large,
    color: Color = OgohTheme.colors.textPrimary,
) {
    val formatted = formatDistance(meters)
    val unit = when (formatted.unit) {
        DistanceUnit.Meters -> stringResource(R.string.ds_unit_m)
        DistanceUnit.Kilometers -> stringResource(R.string.ds_unit_km)
    }
    ValueWithUnit(formatted.value, unit, size, modifier, color)
}

/** A number followed by its unit in `label` / `text.secondary`, aligned on the baseline. */
@Composable
fun ValueWithUnit(
    value: String,
    unit: String,
    size: ReadoutSize,
    modifier: Modifier = Modifier,
    color: Color = OgohTheme.colors.textPrimary,
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.Start) {
        BasicText(
            text = value,
            style = size.style().copy(color = color),
            maxLines = 1,
            modifier = Modifier.alignByBaseline(),
        )
        Spacer(Modifier.width(4.dp))
        BasicText(
            text = unit,
            style = OgohTheme.type.label.copy(color = OgohTheme.colors.textSecondary),
            maxLines = 1,
            modifier = Modifier.alignByBaseline(),
        )
    }
}
