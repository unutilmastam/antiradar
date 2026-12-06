package uz.itcode.ogoh.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import uz.itcode.ogoh.core.designsystem.component.OgohListChevron
import uz.itcode.ogoh.core.designsystem.component.OgohListItem
import uz.itcode.ogoh.core.designsystem.component.OgohSectionHeader
import uz.itcode.ogoh.core.designsystem.component.OgohSwitch

/** What the settings list shows (07 §8). Other sections arrive with their features. */
data class SettingsUi(
    /** Installed country packs, e.g. ["UZ", "RU"]. */
    val packs: List<String>,
    val telemetry: Boolean,
    val verifyPrompts: Boolean,
)

data class SettingsActions(
    val onBack: () -> Unit,
    val onOpenPacks: () -> Unit,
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
