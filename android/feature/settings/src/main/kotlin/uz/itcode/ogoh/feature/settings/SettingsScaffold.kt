package uz.itcode.ogoh.feature.settings

import androidx.compose.foundation.background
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
import uz.itcode.ogoh.core.designsystem.component.OgohIconButton
import uz.itcode.ogoh.core.designsystem.icon.OgohIcon
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme

/** Settings page frame (07 §8): back button and title, then a scrolling list. */
@Composable
internal fun SettingsScaffold(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val dimens = OgohTheme.dimens
    Column(Modifier.fillMaxSize().background(OgohTheme.colors.bgBase)) {
        Row(
            modifier = Modifier.fillMaxWidth().height(dimens.actionBarHeight).padding(horizontal = dimens.screenEdge),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OgohIconButton(OgohIcon.ChevronLeft, stringResource(R.string.settings_back), onBack)
            Spacer(Modifier.width(dimens.itemGap))
            BasicText(title, style = OgohTheme.type.title.copy(color = OgohTheme.colors.textPrimary), maxLines = 1)
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), content = content)
    }
}
