package uz.itcode.ogoh.core.designsystem.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import uz.itcode.ogoh.core.designsystem.R
import uz.itcode.ogoh.core.designsystem.component.OgohDivider
import uz.itcode.ogoh.core.designsystem.component.OgohSegmented
import uz.itcode.ogoh.core.designsystem.component.OgohSwitch
import uz.itcode.ogoh.core.designsystem.theme.DeviceProfile
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme
import uz.itcode.ogoh.core.designsystem.theme.rememberDeviceProfile

/**
 * Debug component gallery (06 §9): every component, every state, switchable between
 * dark/light, phone/head-unit sizes and night dimming.
 */
@Composable
fun ComponentGalleryScreen(modifier: Modifier = Modifier) {
    val detected = rememberDeviceProfile()
    var dark by rememberSaveable { mutableStateOf(true) }
    var headUnit by rememberSaveable { mutableStateOf(detected.isHeadUnit) }
    var nightDim by rememberSaveable { mutableStateOf(false) }
    val profile = if (headUnit) DeviceProfile.HeadUnit else DeviceProfile.Phone
    OgohTheme(darkTheme = dark, profile = profile, nightDim = nightDim) {
        Column(
            modifier
                .fillMaxSize()
                .background(OgohTheme.colors.bgBase)
                .safeDrawingPadding(),
        ) {
            GalleryControls(
                dark = dark,
                headUnit = headUnit,
                nightDim = nightDim,
                onDark = { dark = it },
                onHeadUnit = { headUnit = it },
                onNightDim = { nightDim = it },
            )
            OgohDivider()
            LazyColumn(Modifier.fillMaxSize()) {
                items(gallerySections, key = { it.id }) { section -> GallerySectionBlock(section) }
                item { Spacer(Modifier.height(OgohTheme.dimens.sectionGap)) }
            }
        }
    }
}

@Composable
private fun GalleryControls(
    dark: Boolean,
    headUnit: Boolean,
    nightDim: Boolean,
    onDark: (Boolean) -> Unit,
    onHeadUnit: (Boolean) -> Unit,
    onNightDim: (Boolean) -> Unit,
) {
    val dimens = OgohTheme.dimens
    Column(
        Modifier.fillMaxWidth().padding(dimens.screenEdge),
        verticalArrangement = Arrangement.spacedBy(dimens.itemGap),
    ) {
        BasicText(
            stringResource(R.string.gallery_title),
            style = OgohTheme.type.title.copy(color = OgohTheme.colors.textPrimary),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(dimens.itemGap)) {
            OgohSegmented(
                listOf(stringResource(R.string.gallery_theme_dark), stringResource(R.string.gallery_theme_light)),
                if (dark) 0 else 1,
                { onDark(it == 0) },
                Modifier.weight(1f),
                enabled = !headUnit,
            )
            OgohSegmented(
                listOf(
                    stringResource(R.string.gallery_device_phone),
                    stringResource(R.string.gallery_device_head_unit),
                ),
                if (headUnit) 1 else 0,
                { onHeadUnit(it == 1) },
                Modifier.weight(1f),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText(
                stringResource(R.string.gallery_night_dim),
                style = OgohTheme.type.body.copy(color = OgohTheme.colors.textPrimary),
                modifier = Modifier.weight(1f),
            )
            OgohSwitch(nightDim, onNightDim)
        }
    }
}
