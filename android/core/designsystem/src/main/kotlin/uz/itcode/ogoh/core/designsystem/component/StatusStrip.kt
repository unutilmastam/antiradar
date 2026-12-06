package uz.itcode.ogoh.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import uz.itcode.ogoh.core.designsystem.R
import uz.itcode.ogoh.core.designsystem.icon.OgohIcon
import uz.itcode.ogoh.core.designsystem.icon.OgohIconImage
import uz.itcode.ogoh.core.designsystem.theme.OgohIconSize
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme
import uz.itcode.ogoh.core.designsystem.theme.OgohTone

/**
 * Small state dot. [OgohTone.Neutral] is drawn hollow ("not connected"). Color is never the
 * only signal: a dot always sits next to a text label (06 §1.3).
 */
@Composable
fun StatusDot(tone: OgohTone, modifier: Modifier = Modifier, size: Dp = 8.dp) {
    val colors = OgohTheme.colors
    if (tone == OgohTone.Neutral) {
        Box(modifier.size(size).border(1.5.dp, colors.textTertiary, CircleShape))
    } else {
        Box(modifier.size(size).background(colors.tone(tone), CircleShape))
    }
}

/**
 * Top status line of the Drive screen (07 §1).
 *
 * @param gpsSatellites satellites used in fix; null hides the count.
 * @param moduleConnected null when no laser module is paired (item hidden).
 * @param syncText e.g. "Bugun 09:14"; null hides the item.
 */
@Composable
fun StatusStrip(
    gpsTone: OgohTone,
    modifier: Modifier = Modifier,
    gpsSatellites: Int? = null,
    moduleConnected: Boolean? = null,
    syncText: String? = null,
    muted: Boolean = false,
) {
    val colors = OgohTheme.colors
    val dimens = OgohTheme.dimens
    val style = OgohTheme.type.caption.copy(color = colors.textSecondary)
    val itemGap = 24.dp
    Row(
        modifier = modifier.fillMaxWidth().height(dimens.statusStripHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusDot(gpsTone)
        Spacer(Modifier.width(8.dp))
        val gps = if (gpsSatellites != null) {
            stringResource(R.string.ds_status_gps_count, gpsSatellites)
        } else {
            stringResource(R.string.ds_status_gps)
        }
        BasicText(gps, style = style)
        if (moduleConnected != null) {
            Spacer(Modifier.width(itemGap))
            StatusDot(if (moduleConnected) OgohTone.Ok else OgohTone.Neutral)
            Spacer(Modifier.width(8.dp))
            BasicText(stringResource(R.string.ds_status_module), style = style)
        }
        if (syncText != null) {
            Spacer(Modifier.width(itemGap))
            OgohIconImage(
                OgohIcon.RefreshCw,
                contentDescription = null,
                size = OgohIconSize.sm,
                tint = colors.textSecondary,
            )
            Spacer(Modifier.width(8.dp))
            BasicText(syncText, style = style)
        }
        Spacer(Modifier.weight(1f))
        if (muted) {
            OgohIconImage(
                OgohIcon.VolumeX,
                contentDescription = stringResource(R.string.ds_status_muted_cd),
                size = OgohIconSize.md,
                tint = colors.textSecondary,
            )
        }
    }
}
