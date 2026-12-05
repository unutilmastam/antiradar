package uz.itcode.ogoh.feature.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import uz.itcode.ogoh.core.designsystem.component.OgohButtonVariant
import uz.itcode.ogoh.core.designsystem.component.OgohIconButton
import uz.itcode.ogoh.core.designsystem.icon.OgohIcon
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme

/** Bottom-right group (07 §7): "Markazlash", plus +/− on head units (no pinch while driving). */
@Composable
internal fun MapControls(
    following: Boolean,
    onCenter: () -> Unit,
    onZoom: (Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dimens = OgohTheme.dimens
    val colors = OgohTheme.colors
    Column(modifier, verticalArrangement = Arrangement.spacedBy(dimens.touchGap)) {
        if (OgohTheme.profile.isHeadUnit) {
            Control(OgohIcon.Plus, stringResource(R.string.map_zoom_in)) { onZoom(1.0) }
            Control(OgohIcon.Minus, stringResource(R.string.map_zoom_out)) { onZoom(-1.0) }
        }
        OgohIconButton(
            icon = OgohIcon.LocateFixed,
            contentDescription = stringResource(R.string.map_center),
            onClick = onCenter,
            variant = OgohButtonVariant.Secondary,
            size = dimens.mapControl,
            tint = if (following) colors.fillPrimary else colors.textSecondary,
        )
    }
}

@Composable
private fun Control(icon: OgohIcon, description: String, onClick: () -> Unit) {
    OgohIconButton(
        icon,
        description,
        onClick,
        variant = OgohButtonVariant.Secondary,
        size = OgohTheme.dimens.mapControl,
    )
}
