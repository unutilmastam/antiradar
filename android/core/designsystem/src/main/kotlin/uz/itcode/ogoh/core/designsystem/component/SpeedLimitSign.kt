package uz.itcode.ogoh.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import uz.itcode.ogoh.core.designsystem.R
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme

private const val RING_FRACTION = 0.11f
private const val DIGITS_FRACTION = 0.42f
private const val THREE_DIGIT_SHRINK = 0.82f

/**
 * Round speed limit sign, road sign 3.24 shape (06 §7). `null` limit = unknown:
 * neutral ring, raised face and a dash.
 */
@Composable
fun SpeedLimitSign(limitKmh: Int?, diameter: Dp, modifier: Modifier = Modifier) {
    val colors = OgohTheme.colors
    val known = limitKmh != null
    val ring = if (known) colors.signRing else colors.borderStrong
    val face = if (known) colors.signFace else colors.bgRaised
    val textColor = if (known) colors.signText else colors.textSecondary
    val description = if (limitKmh != null) {
        stringResource(R.string.ds_limit_cd, limitKmh)
    } else {
        stringResource(R.string.ds_limit_unknown_cd)
    }
    val density = LocalDensity.current
    val text = limitKmh?.toString() ?: "–"
    val shrink = if (text.length >= 3) THREE_DIGIT_SHRINK else 1f
    // Size follows the sign, not the user's font scale, so digits always fit in the ring.
    val fontSize = (diameter.value * DIGITS_FRACTION * shrink / density.fontScale).sp
    Box(
        modifier = modifier
            .size(diameter)
            .clearAndSetSemantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val ringWidth = size.minDimension * RING_FRACTION
            drawCircle(face)
            drawCircle(ring, radius = (size.minDimension - ringWidth) / 2, style = Stroke(ringWidth))
        }
        BasicText(
            text = text,
            style = OgohTheme.type.numMedium.copy(
                color = textColor,
                fontSize = fontSize,
                lineHeight = fontSize,
                fontWeight = FontWeight.SemiBold,
            ),
            maxLines = 1,
        )
    }
}
