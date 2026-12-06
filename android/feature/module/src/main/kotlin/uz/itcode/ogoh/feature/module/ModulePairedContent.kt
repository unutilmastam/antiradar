package uz.itcode.ogoh.feature.module

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import kotlin.math.roundToInt
import uz.itcode.ogoh.core.designsystem.component.OgohButton
import uz.itcode.ogoh.core.designsystem.component.OgohButtonSize
import uz.itcode.ogoh.core.designsystem.component.OgohButtonVariant
import uz.itcode.ogoh.core.designsystem.component.OgohListItem
import uz.itcode.ogoh.core.designsystem.component.OgohSegmented
import uz.itcode.ogoh.core.designsystem.component.OgohSwitch
import uz.itcode.ogoh.core.designsystem.component.StatusDot
import uz.itcode.ogoh.core.designsystem.theme.OgohSpace
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme
import uz.itcode.ogoh.core.designsystem.theme.OgohTone

/** A paired module (07 §9): status rows, settings and the actions under them. */
@Composable
internal fun PairedContent(ui: ModuleUi.Paired, actions: ModuleActions) {
    val dimens = OgohTheme.dimens
    val edge = Modifier.fillMaxWidth().padding(horizontal = dimens.screenEdge, vertical = dimens.itemGap)
    OgohListItem(
        title = stringResource(R.string.module_status),
        subtitle = ui.name,
        trailing = { LinkState(ui.link) },
    )
    Column(edge, verticalArrangement = Arrangement.spacedBy(dimens.itemGap)) {
        Caption(stringResource(R.string.module_sensitivity), Modifier)
        OgohSegmented(
            options = listOf(
                stringResource(R.string.module_sensitivity_low),
                stringResource(R.string.module_sensitivity_medium),
                stringResource(R.string.module_sensitivity_high),
            ),
            selectedIndex = ui.sensitivity ?: 1,
            onSelect = actions.onSensitivity,
            enabled = ui.connected && ui.sensitivity != null && !ui.updating,
        )
    }
    OgohListItem(
        title = stringResource(R.string.module_voltage),
        subtitle = ui.vinMv?.let(ModuleUi::voltageText) ?: stringResource(R.string.module_unknown),
    )
    OgohListItem(
        title = stringResource(R.string.module_firmware),
        subtitle = listOfNotNull(ui.firmware ?: stringResource(R.string.module_unknown), updateText(ui.update))
            .joinToString(" · "),
        onClick = actions.onVersionTap,
        trailing = {
            OgohButton(
                text = stringResource(R.string.module_update),
                onClick = actions.onUpdate,
                variant = OgohButtonVariant.Ghost,
                size = OgohButtonSize.Small,
                enabled = ui.connected && !ui.updating,
            )
        },
    )
    if (ui.labUnlocked) {
        OgohListItem(
            title = stringResource(R.string.module_learning),
            subtitle = stringResource(R.string.module_learning_hint),
            onClick = { actions.onLearning(!ui.learning) },
            enabled = ui.connected,
            trailing = { OgohSwitch(ui.learning, actions.onLearning) },
        )
    }
    Column(edge, verticalArrangement = Arrangement.spacedBy(dimens.itemGap)) {
        OgohButton(
            text = stringResource(R.string.module_test),
            onClick = actions.onTest,
            modifier = Modifier.fillMaxWidth(),
            variant = OgohButtonVariant.Secondary,
            enabled = ui.connected && !ui.updating,
        )
        OgohButton(
            text = stringResource(R.string.module_forget),
            onClick = actions.onForget,
            modifier = Modifier.fillMaxWidth(),
            variant = OgohButtonVariant.Ghost,
            enabled = !ui.updating,
            contentColor = OgohTheme.colors.danger,
        )
    }
}

@Composable
private fun LinkState(link: PairedLink) {
    val (tone, text) = when (link) {
        PairedLink.CONNECTED -> OgohTone.Ok to R.string.module_connected
        PairedLink.CONNECTING -> OgohTone.Caution to R.string.module_connecting
        PairedLink.DISCONNECTED -> OgohTone.Neutral to R.string.module_disconnected
    }
    Row(horizontalArrangement = Arrangement.spacedBy(OgohSpace.s1), verticalAlignment = Alignment.CenterVertically) {
        StatusDot(tone)
        Caption(stringResource(text), Modifier)
    }
}

@Composable
private fun updateText(update: UpdateUi): String? = when (update) {
    UpdateUi.Idle -> null
    is UpdateUi.Running -> stringResource(R.string.module_update_progress, (update.progress * PERCENT).roundToInt())
    UpdateUi.Done -> stringResource(R.string.module_update_done)
    is UpdateUi.Failed -> stringResource(
        when (update.error) {
            UpdateError.EMPTY -> R.string.module_update_empty
            UpdateError.TOO_LARGE -> R.string.module_update_too_large
            UpdateError.NOT_FIRMWARE -> R.string.module_update_not_firmware
            UpdateError.NOT_CONNECTED -> R.string.module_update_not_connected
            UpdateError.TRANSFER -> R.string.module_update_transfer
            UpdateError.REJECTED -> R.string.module_update_rejected
        },
    )
}

private const val PERCENT = 100
