package uz.itcode.ogoh.feature.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import uz.itcode.ogoh.core.designsystem.component.OgohButton
import uz.itcode.ogoh.core.designsystem.component.OgohButtonSize
import uz.itcode.ogoh.core.designsystem.component.OgohButtonVariant
import uz.itcode.ogoh.core.designsystem.component.OgohListItem
import uz.itcode.ogoh.core.designsystem.icon.OgohIcon
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme

/** "Kamera bazalari" (07 §8): country packs to download, update and delete. */
@Composable
fun PacksScreen(ui: PacksUi, actions: PacksActions) {
    val dimens = OgohTheme.dimens
    val note = Modifier.fillMaxWidth().padding(horizontal = dimens.screenEdge, vertical = dimens.itemGap)
    SettingsScaffold(stringResource(R.string.packs_title), actions.onBack) {
        Caption(stringResource(R.string.packs_hint), note)
        if (ui.offline) Caption(stringResource(R.string.packs_offline), note)
        if (ui.rows.isEmpty()) Caption(stringResource(R.string.packs_empty), note)
        ui.rows.forEach { PackItem(it, actions) }
        OgohButton(
            text = stringResource(R.string.packs_update_all),
            onClick = actions.onUpdateAll,
            modifier = note,
            variant = OgohButtonVariant.Secondary,
            icon = OgohIcon.RefreshCw,
            enabled = !ui.refreshing,
        )
    }
}

@Composable
private fun PackItem(row: PackRow, actions: PacksActions) {
    val status = when (row.state) {
        PackState.NOT_INSTALLED -> stringResource(R.string.packs_not_installed)
        PackState.DOWNLOADING -> stringResource(R.string.packs_downloading)
        PackState.WAITING -> stringResource(R.string.packs_waiting)
        PackState.INSTALLED -> row.syncedAtMs?.let { stringResource(R.string.packs_installed, syncedText(it)) }
            ?: stringResource(R.string.packs_installed_now)
    }
    val details = listOfNotNull(
        stringResource(R.string.packs_size, countText(row.cameras), sizeText(row.bytes)),
        status,
        stringResource(R.string.packs_here).takeIf { row.here },
    )
    OgohListItem(
        title = regionName(row.code),
        subtitle = details.joinToString(" · "),
        trailing = { PackButton(row, actions) },
    )
}

@Composable
private fun PackButton(row: PackRow, actions: PacksActions) {
    when {
        row.state == PackState.DOWNLOADING -> Unit
        !row.installed -> OgohButton(
            text = stringResource(R.string.packs_download),
            onClick = { actions.onDownload(row.code) },
            size = OgohButtonSize.Small,
        )
        else -> OgohButton(
            text = stringResource(if (row.removable) R.string.packs_remove else R.string.packs_last_one),
            onClick = { actions.onRemove(row.code) },
            variant = OgohButtonVariant.Ghost,
            size = OgohButtonSize.Small,
            enabled = row.removable,
        )
    }
}

@Composable
private fun Caption(text: String, modifier: Modifier) {
    BasicText(text, modifier, style = OgohTheme.type.caption.copy(color = OgohTheme.colors.textSecondary))
}
