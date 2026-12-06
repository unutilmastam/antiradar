package uz.itcode.ogoh.feature.drive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import uz.itcode.ogoh.core.designsystem.component.OgohButton
import uz.itcode.ogoh.core.designsystem.component.OgohButtonSize
import uz.itcode.ogoh.core.designsystem.component.OgohButtonVariant
import uz.itcode.ogoh.core.designsystem.component.OgohIconButton
import uz.itcode.ogoh.core.designsystem.icon.OgohIcon
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme

/**
 * Bottom bar (07 §1.1–1.2): map, report (primary, double width), sound, settings. Report
 * needs a position.
 */
@Composable
internal fun DriveActionBar(muted: Boolean, canReport: Boolean, actions: DriveActions, wide: Boolean) {
    val dimens = OgohTheme.dimens
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(dimens.actionBarHeight)
            .padding(horizontal = dimens.screenEdge),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dimens.touchGap),
    ) {
        val soundIcon = if (muted) OgohIcon.VolumeX else OgohIcon.Volume2
        val soundLabel = stringResource(if (muted) R.string.drive_action_unmute else R.string.drive_action_mute)
        val square = OgohButtonSize.Driver.height
        if (wide) {
            Secondary(stringResource(R.string.drive_action_map), OgohIcon.Map, actions.onOpenMap, Modifier.weight(1f))
            Report(stringResource(R.string.drive_action_report), canReport, actions.onReport, Modifier.weight(2f))
            Secondary(stringResource(R.string.drive_action_sound), soundIcon, actions.onToggleMute, Modifier.weight(1f))
            Secondary(
                stringResource(R.string.drive_action_settings),
                OgohIcon.Settings2,
                actions.onOpenSettings,
                Modifier.weight(1f),
            )
        } else {
            Square(OgohIcon.Map, stringResource(R.string.drive_action_map), actions.onOpenMap, square)
            Report(stringResource(R.string.drive_action_report_short), canReport, actions.onReport, Modifier.weight(1f))
            Square(soundIcon, soundLabel, actions.onToggleMute, square)
            Square(OgohIcon.Settings2, stringResource(R.string.drive_action_settings), actions.onOpenSettings, square)
        }
    }
}

@Composable
private fun Report(text: String, enabled: Boolean, onClick: () -> Unit, modifier: Modifier) {
    OgohButton(
        text,
        onClick,
        modifier,
        OgohButtonVariant.Primary,
        OgohButtonSize.Driver,
        OgohIcon.Plus,
        enabled = enabled,
    )
}

/** `onClick == null`: the feature is not built yet, the button is disabled. */
@Composable
private fun Secondary(text: String, icon: OgohIcon, onClick: (() -> Unit)?, modifier: Modifier) {
    OgohButton(
        text = text,
        onClick = onClick ?: {},
        modifier = modifier,
        variant = OgohButtonVariant.Secondary,
        size = OgohButtonSize.Driver,
        icon = icon,
        enabled = onClick != null,
    )
}

@Composable
private fun Square(icon: OgohIcon, description: String, onClick: (() -> Unit)?, size: Dp) {
    OgohIconButton(
        icon = icon,
        contentDescription = description,
        onClick = onClick ?: {},
        variant = OgohButtonVariant.Secondary,
        size = size,
        enabled = onClick != null,
    )
}
