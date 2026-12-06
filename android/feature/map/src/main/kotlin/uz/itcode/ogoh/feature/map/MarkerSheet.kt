package uz.itcode.ogoh.feature.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import uz.itcode.ogoh.core.designsystem.component.OgohButton
import uz.itcode.ogoh.core.designsystem.component.OgohButtonSize
import uz.itcode.ogoh.core.designsystem.component.OgohButtonVariant
import uz.itcode.ogoh.core.designsystem.component.OgohIconButton
import uz.itcode.ogoh.core.designsystem.component.SpeedLimitSign
import uz.itcode.ogoh.core.designsystem.icon.CameraTypeIcon
import uz.itcode.ogoh.core.designsystem.icon.OgohIcon
import uz.itcode.ogoh.core.designsystem.icon.labelRes
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme

/**
 * Marker sheet body (07 §7): type, limit sign, confidence, source. "Bor" / "Yo'q" appear when the
 * car stands; [onVote] gets true for "Bor".
 */
@Composable
fun MarkerSheetContent(details: CameraDetails, canVerify: Boolean, onVote: (Boolean) -> Unit, onClose: () -> Unit) {
    val colors = OgohTheme.colors
    val dimens = OgohTheme.dimens
    val type = OgohTheme.type
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(dimens.itemGap)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(dimens.itemGap),
        ) {
            CameraTypeIcon(details.camera.type, size = dimens.alertIcon)
            BasicText(
                stringResource(details.camera.type.labelRes),
                modifier = Modifier.weight(1f),
                style = type.title.copy(color = colors.textPrimary),
            )
            OgohIconButton(OgohIcon.X, stringResource(R.string.map_close), onClose)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(dimens.itemGap),
        ) {
            SpeedLimitSign(details.camera.speedLimit, dimens.signList)
            Column {
                BasicText(
                    stringResource(details.confidence.labelRes),
                    style = type.body.copy(color = colors.textPrimary),
                )
                BasicText(
                    stringResource(if (details.fromOsm) R.string.map_source_osm else R.string.map_source_drivers),
                    style = type.caption.copy(color = colors.textSecondary),
                )
                if (details.stale) {
                    BasicText(
                        stringResource(R.string.map_stale),
                        style = type.caption.copy(color = colors.textTertiary),
                    )
                }
            }
        }
        if (canVerify) {
            Row(horizontalArrangement = Arrangement.spacedBy(dimens.touchGap)) {
                Vote(stringResource(R.string.map_verify_no), { onVote(false) }, Modifier.weight(1f))
                Vote(stringResource(R.string.map_verify_yes), { onVote(true) }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Vote(text: String, onClick: () -> Unit, modifier: Modifier) {
    OgohButton(text, onClick, modifier, OgohButtonVariant.Secondary, OgohButtonSize.Driver)
}

private val Confidence.labelRes: Int
    get() = when (this) {
        Confidence.HIGH -> R.string.map_confidence_high
        Confidence.MEDIUM -> R.string.map_confidence_medium
        Confidence.LOW -> R.string.map_confidence_low
    }
