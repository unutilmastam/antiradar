package uz.itcode.ogoh.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import uz.itcode.ogoh.core.designsystem.component.OgohListChevron
import uz.itcode.ogoh.core.designsystem.component.OgohListItem
import uz.itcode.ogoh.core.designsystem.component.OgohSectionHeader
import uz.itcode.ogoh.core.designsystem.component.OgohSwitch
import uz.itcode.ogoh.core.designsystem.component.StatusDot
import uz.itcode.ogoh.core.designsystem.theme.OgohSpace
import uz.itcode.ogoh.core.designsystem.theme.OgohTone

/** What the settings list shows (07 §8). Other sections arrive with their features. */
data class SettingsUi(
    /** Installed country packs, e.g. ["UZ", "RU"]. */
    val packs: List<String>,
    val telemetry: Boolean,
    val verifyPrompts: Boolean,
    /** Laser module: null when none is paired, else whether it is connected now. */
    val moduleConnected: Boolean? = null,
)

data class SettingsActions(
    val onBack: () -> Unit,
    val onOpenPacks: () -> Unit,
    val onOpenModule: () -> Unit,
    val onTelemetry: (Boolean) -> Unit,
    val onVerifyPrompts: (Boolean) -> Unit,
)

@Composable
fun SettingsScreen(ui: SettingsUi, actions: SettingsActions) {
    SettingsScaffold(stringResource(R.string.settings_title), actions.onBack) {
        OgohSectionHeader(stringResource(R.string.settings_section_cameras))
        OgohListItem(
            title = stringResource(R.string.settings_packs),
            subtitle = ui.packs.map { regionName(it) }.joinToString(", "),
            onClick = actions.onOpenPacks,
            trailing = { OgohListChevron() },
        )
        OgohSectionHeader(stringResource(R.string.settings_section_device))
        OgohListItem(
            title = stringResource(R.string.settings_module),
            subtitle = stringResource(
                when (ui.moduleConnected) {
                    null -> R.string.settings_module_none
                    true -> R.string.settings_module_connected
                    false -> R.string.settings_module_disconnected
                },
            ),
            onClick = actions.onOpenModule,
            trailing = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(OgohSpace.s2),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (ui.moduleConnected == true) StatusDot(OgohTone.Ok)
                    OgohListChevron()
                }
            },
        )
        OgohSectionHeader(stringResource(R.string.settings_section_data))
        SwitchRow(
            stringResource(R.string.settings_telemetry),
            stringResource(R.string.settings_telemetry_hint),
            ui.telemetry,
            actions.onTelemetry,
        )
        SwitchRow(
            stringResource(R.string.settings_verify),
            stringResource(R.string.settings_verify_hint),
            ui.verifyPrompts,
            actions.onVerifyPrompts,
        )
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    OgohListItem(
        title = title,
        subtitle = subtitle,
        onClick = { onChange(!checked) },
        trailing = { OgohSwitch(checked, onChange) },
    )
}
