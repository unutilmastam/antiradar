package uz.itcode.ogoh.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import uz.itcode.ogoh.core.designsystem.component.OgohButton
import uz.itcode.ogoh.core.designsystem.component.OgohButtonSize
import uz.itcode.ogoh.core.designsystem.component.OgohButtonVariant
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
    val app: AppVersionRow = AppVersionRow("", AppUpdateUi.Unknown),
    /** "Sinov jurnali" (11 §5) and how many logs are on the device. */
    val fieldLog: Boolean = false,
    val fieldLogFiles: Int = 0,
)

/** "Ilova" section: installed version and the self-update (01 §2.6). */
data class AppVersionRow(val installed: String, val update: AppUpdateUi)

sealed interface AppUpdateUi {
    data object Unknown : AppUpdateUi

    data object Current : AppUpdateUi

    data class Available(val version: String) : AppUpdateUi

    data class Downloading(val percent: Int) : AppUpdateUi

    data object Installing : AppUpdateUi

    data object Failed : AppUpdateUi
}

data class SettingsActions(
    val onBack: () -> Unit,
    val onOpenPacks: () -> Unit,
    val onOpenModule: () -> Unit,
    val onTelemetry: (Boolean) -> Unit,
    val onVerifyPrompts: (Boolean) -> Unit,
    val onCheckUpdate: () -> Unit,
    val onInstallUpdate: () -> Unit,
    val onOpenPrivacy: () -> Unit,
    val onFieldLog: (Boolean) -> Unit,
    val onShareFieldLog: () -> Unit,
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
        SwitchRow(
            stringResource(R.string.settings_field_log),
            stringResource(R.string.settings_field_log_hint),
            ui.fieldLog,
            actions.onFieldLog,
        )
        if (ui.fieldLogFiles > 0) {
            OgohListItem(
                title = stringResource(R.string.settings_field_log_share),
                subtitle = stringResource(R.string.settings_field_log_files, ui.fieldLogFiles),
                onClick = actions.onShareFieldLog,
                trailing = { OgohListChevron() },
            )
        }
        OgohSectionHeader(stringResource(R.string.settings_section_app))
        AppVersionItem(ui.app, actions)
        OgohListItem(
            title = stringResource(R.string.settings_privacy),
            onClick = actions.onOpenPrivacy,
            trailing = { OgohListChevron() },
        )
    }
}

@Composable
private fun AppVersionItem(row: AppVersionRow, actions: SettingsActions) {
    val update = row.update
    val status = when (update) {
        AppUpdateUi.Unknown -> stringResource(R.string.settings_update_unknown)
        AppUpdateUi.Current -> stringResource(R.string.settings_update_current)
        is AppUpdateUi.Available -> stringResource(R.string.settings_update_available, update.version)
        is AppUpdateUi.Downloading -> stringResource(R.string.settings_update_downloading, update.percent)
        AppUpdateUi.Installing -> stringResource(R.string.settings_update_installing)
        AppUpdateUi.Failed -> stringResource(R.string.settings_update_failed)
    }
    val install = update is AppUpdateUi.Available || update == AppUpdateUi.Failed
    val busy = update is AppUpdateUi.Downloading || update == AppUpdateUi.Installing
    OgohListItem(
        title = stringResource(R.string.settings_version, row.installed),
        subtitle = status,
        trailing = {
            OgohButton(
                text = stringResource(
                    if (install) R.string.settings_update_install else R.string.settings_update_check,
                ),
                onClick = if (install) actions.onInstallUpdate else actions.onCheckUpdate,
                variant = if (install) OgohButtonVariant.Primary else OgohButtonVariant.Ghost,
                size = OgohButtonSize.Small,
                enabled = !busy,
            )
        },
    )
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
