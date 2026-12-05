package uz.itcode.ogoh.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme

private val TrackHeight = 4.dp

/** Slider for a 0..1 value, e.g. volume (06 §5.2). */
@Composable
fun OgohSlider(value: Float, onValueChange: (Float) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val colors = OgohTheme.colors
    val thumb = OgohTheme.dimens.sliderThumb
    val current by rememberUpdatedState(onValueChange)
    val clamped = value.coerceIn(0f, 1f)
    Canvas(
        modifier = modifier
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .fillMaxWidth()
            .height(OgohTheme.dimens.touchMin)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(clamped, 0f..1f)
                if (enabled) {
                    setProgress { target ->
                        current(target.coerceIn(0f, 1f))
                        true
                    }
                }
            }
            .then(
                if (enabled) {
                    Modifier
                        .pointerInput(Unit) {
                            val inset = thumb.toPx() / 2
                            detectTapGestures { p -> current(fraction(p.x, inset, size.width - inset)) }
                        }
                        .pointerInput(Unit) {
                            val inset = thumb.toPx() / 2
                            detectHorizontalDragGestures { change, _ ->
                                current(fraction(change.position.x, inset, size.width - inset))
                            }
                        }
                } else {
                    Modifier
                },
            ),
    ) {
        val radius = thumb.toPx() / 2
        val y = size.height / 2
        val start = radius
        val end = size.width - radius
        val x = start + (end - start) * clamped
        val stroke = TrackHeight.toPx()
        drawLine(colors.borderStrong, Offset(start, y), Offset(end, y), stroke, StrokeCap.Round)
        drawLine(colors.fillPrimary, Offset(start, y), Offset(x, y), stroke, StrokeCap.Round)
        drawCircle(colors.fillPrimary, radius, Offset(x, y))
    }
}

private fun fraction(x: Float, start: Float, end: Float): Float =
    if (end <= start) 0f else ((x - start) / (end - start)).coerceIn(0f, 1f)
