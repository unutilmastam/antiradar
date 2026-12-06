package uz.itcode.ogoh.feature.module

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import uz.itcode.ogoh.core.designsystem.component.OgohButton
import uz.itcode.ogoh.core.designsystem.component.OgohButtonSize
import uz.itcode.ogoh.core.designsystem.component.OgohIconButton
import uz.itcode.ogoh.core.designsystem.component.OgohListItem
import uz.itcode.ogoh.core.designsystem.icon.OgohIcon
import uz.itcode.ogoh.core.designsystem.icon.OgohIconImage
import uz.itcode.ogoh.core.designsystem.theme.OgohIconSize
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme

/** "Laser modul" (07 §9): find, pair, configure, test and update the module. */
@Composable
fun ModuleScreen(ui: ModuleUi, actions: ModuleActions) {
    val dimens = OgohTheme.dimens
    Column(Modifier.fillMaxSize().background(OgohTheme.colors.bgBase)) {
        Row(
            modifier = Modifier.fillMaxWidth().height(dimens.actionBarHeight).padding(horizontal = dimens.screenEdge),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OgohIconButton(OgohIcon.ChevronLeft, stringResource(R.string.module_back), actions.onBack)
            Spacer(Modifier.width(dimens.itemGap))
            BasicText(
                stringResource(R.string.module_title),
                style = OgohTheme.type.title.copy(color = OgohTheme.colors.textPrimary),
                maxLines = 1,
            )
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            when (ui) {
                is ModuleUi.Unpaired -> Unpaired(ui, actions)
                is ModuleUi.Searching -> Searching(ui, actions)
                is ModuleUi.Paired -> PairedContent(ui, actions)
            }
        }
    }
}

@Composable
private fun ColumnScope.Unpaired(ui: ModuleUi.Unpaired, actions: ModuleActions) {
    val colors = OgohTheme.colors
    Column(
        Modifier.fillMaxWidth().padding(OgohTheme.dimens.screenEdge),
        verticalArrangement = Arrangement.spacedBy(OgohTheme.dimens.itemGap),
    ) {
        OgohIconImage(OgohIcon.Bluetooth, contentDescription = null, size = OgohIconSize.xl, tint = colors.textPrimary)
        BasicText(stringResource(R.string.module_name), style = OgohTheme.type.title.copy(color = colors.textPrimary))
        BasicText(stringResource(R.string.module_intro), style = OgohTheme.type.body.copy(color = colors.textSecondary))
        ProblemOrButton(ui.problem, actions) {
            OgohButton(stringResource(R.string.module_search), actions.onSearch, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun ColumnScope.Searching(ui: ModuleUi.Searching, actions: ModuleActions) {
    val note = Modifier.fillMaxWidth().padding(OgohTheme.dimens.screenEdge)
    if (ui.problem != null) {
        Column(note) { ProblemOrButton(ui.problem, actions) {} }
        return
    }
    Caption(stringResource(R.string.module_searching), note)
    ui.found.forEach { row ->
        OgohListItem(
            title = row.name,
            subtitle = stringResource(R.string.module_signal, row.rssi),
            leadingIcon = OgohIcon.Bluetooth,
            onClick = { actions.onPair(row) },
        )
    }
    Caption(stringResource(R.string.module_searching_hint), note)
}

/** Missing permission or Bluetooth off replace the action with the reason. */
@Composable
internal fun ProblemOrButton(problem: ModuleProblem?, actions: ModuleActions, action: @Composable () -> Unit) {
    when (problem) {
        null -> action()
        ModuleProblem.NO_PERMISSION -> {
            Caption(stringResource(R.string.module_no_permission), Modifier)
            OgohButton(stringResource(R.string.module_grant), actions.onGrant, size = OgohButtonSize.Small)
        }
        ModuleProblem.BLUETOOTH_OFF -> Caption(stringResource(R.string.module_bluetooth_off), Modifier)
    }
}

@Composable
internal fun Caption(text: String, modifier: Modifier) {
    BasicText(text, modifier, style = OgohTheme.type.caption.copy(color = OgohTheme.colors.textSecondary))
}
