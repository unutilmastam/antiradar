package uz.itcode.ogoh.core.designsystem.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import uz.itcode.ogoh.core.designsystem.R
import uz.itcode.ogoh.core.designsystem.component.OgohButton
import uz.itcode.ogoh.core.designsystem.component.OgohButtonSize
import uz.itcode.ogoh.core.designsystem.component.OgohButtonVariant
import uz.itcode.ogoh.core.designsystem.component.OgohIconButton
import uz.itcode.ogoh.core.designsystem.component.OgohSegmented
import uz.itcode.ogoh.core.designsystem.component.OgohSlider
import uz.itcode.ogoh.core.designsystem.component.OgohSwitch
import uz.itcode.ogoh.core.designsystem.icon.OgohIcon
import uz.itcode.ogoh.core.designsystem.theme.OgohRadius
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme

@Composable
internal fun TokensSection() {
    val c = OgohTheme.colors
    val swatches = listOf(
        "bg.base" to c.bgBase, "bg.raised" to c.bgRaised, "bg.overlay" to c.bgOverlay, "bg.inset" to c.bgInset,
        "border.subtle" to c.borderSubtle, "border.strong" to c.borderStrong, "text.primary" to c.textPrimary,
        "text.secondary" to c.textSecondary, "text.tertiary" to c.textTertiary, "fill.primary" to c.fillPrimary,
        "state.caution" to c.caution, "state.danger" to c.danger, "state.ok" to c.ok, "state.info" to c.info,
        "sign.ring" to c.signRing,
    )
    SampleRow {
        swatches.forEach { (name, color) -> Swatch(name, color) }
    }
    val t = OgohTheme.type
    val styles = listOf(
        "num.hero" to t.numHero, "num.large" to t.numLarge, "num.medium" to t.numMedium, "num.small" to t.numSmall,
        "title" to t.title, "body" to t.body, "body.strong" to t.bodyStrong, "label" to t.label,
        "caption" to t.caption, "overline" to t.overline,
    )
    Column {
        styles.forEach { (name, style) ->
            val sample = if (name.startsWith("num")) "1234567890" else stringResource(R.string.gallery_sample_report)
            BasicText(sample, style = style.copy(color = c.textPrimary), maxLines = 1)
            SampleCaption(name)
        }
    }
}

@Composable
private fun Swatch(name: String, color: Color) {
    val shape = RoundedCornerShape(OgohRadius.sm)
    Column {
        Box(
            Modifier
                .size(width = 96.dp, height = 40.dp)
                .background(color, shape)
                .border(1.dp, OgohTheme.colors.borderSubtle, shape),
        )
        SampleCaption(name)
    }
}

@Composable
internal fun ButtonsSection() {
    val report = stringResource(R.string.gallery_sample_report)
    SampleRow {
        OgohButton(report, {}, variant = OgohButtonVariant.Primary, icon = OgohIcon.Plus)
        OgohButton(stringResource(R.string.gallery_sample_retry), {}, variant = OgohButtonVariant.Secondary)
        OgohButton(stringResource(R.string.gallery_sample_later), {}, variant = OgohButtonVariant.Ghost)
        OgohButton(stringResource(R.string.gallery_sample_forget), {}, variant = OgohButtonVariant.Danger)
    }
    SampleRow {
        OgohButton(report, {}, size = OgohButtonSize.Small)
        OgohButton(report, {}, size = OgohButtonSize.Standard)
        OgohButton(report, {}, size = OgohButtonSize.Driver, icon = OgohIcon.Plus)
    }
    SampleRow {
        OgohButton(stringResource(R.string.gallery_sample_map), {
        }, Modifier, OgohButtonVariant.Secondary, OgohButtonSize.Driver, OgohIcon.Map)
        OgohButton(stringResource(R.string.gallery_sample_disabled), {}, enabled = false)
        OgohButton(stringResource(R.string.gallery_sample_disabled), {
        }, variant = OgohButtonVariant.Secondary, enabled = false)
    }
    val close = stringResource(R.string.gallery_sample_close)
    SampleRow {
        OgohIconButton(OgohIcon.X, close, {})
        OgohIconButton(OgohIcon.Settings2, stringResource(R.string.gallery_sample_settings), {
        }, variant = OgohButtonVariant.Secondary)
        OgohIconButton(OgohIcon.VolumeX, stringResource(R.string.gallery_sample_sound), {
        }, variant = OgohButtonVariant.Secondary, size = 72.dp)
        OgohIconButton(OgohIcon.X, close, {}, enabled = false)
    }
}

@Composable
internal fun SelectionSection() {
    var on by remember { mutableStateOf(true) }
    var off by remember { mutableStateOf(false) }
    SampleRow {
        OgohSwitch(on, { on = it })
        OgohSwitch(off, { off = it })
        OgohSwitch(checked = true, onCheckedChange = {}, enabled = false)
    }
    var tolerance by remember { mutableIntStateOf(1) }
    OgohSegmented(listOf("0", "+5", "+10"), tolerance, { tolerance = it }, Modifier.fillMaxWidth())
    var mode by remember { mutableIntStateOf(0) }
    OgohSegmented(
        listOf(
            stringResource(R.string.gallery_sample_voice_mode_voice),
            stringResource(R.string.gallery_sample_voice_mode_beep),
        ),
        mode,
        { mode = it },
        Modifier.fillMaxWidth(),
    )
    var volume by remember { mutableFloatStateOf(0.6f) }
    OgohSlider(volume, { volume = it })
    OgohSlider(value = 0.3f, onValueChange = {}, enabled = false)
}
