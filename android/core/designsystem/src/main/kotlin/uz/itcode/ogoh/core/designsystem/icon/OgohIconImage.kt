package uz.itcode.ogoh.core.designsystem.icon

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import uz.itcode.ogoh.core.designsystem.theme.OgohIconSize
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme

private const val GRID = 24f

/**
 * Builds an outline [ImageVector] for [icon]. The stroke is given in dp at the 24 dp grid size,
 * so a 48 dp icon drawn with a 2 dp stroke keeps the same visual weight as Lucide at 24 dp.
 */
fun OgohIcon.toImageVector(strokeWidth: Dp): ImageVector {
    val builder = ImageVector.Builder(
        name = name,
        defaultWidth = GRID.dp,
        defaultHeight = GRID.dp,
        viewportWidth = GRID,
        viewportHeight = GRID,
    )
    for (data in paths) {
        builder.addPath(
            pathData = PathParser().parsePathString(data).toNodes(),
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = strokeWidth.value,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }
    return builder.build()
}

/**
 * Draws an [OgohIcon]. Stroke width follows the device class (06 §6). Decorative icons pass
 * `contentDescription = null`; icons that carry meaning on their own must describe it.
 */
@Composable
fun OgohIconImage(
    icon: OgohIcon,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = OgohIconSize.lg,
    tint: Color = OgohTheme.colors.textPrimary,
) {
    val stroke = OgohTheme.dimens.iconStroke
    val vector = remember(icon, stroke) { icon.toImageVector(stroke) }
    Image(
        imageVector = vector,
        contentDescription = null,
        colorFilter = ColorFilter.tint(tint),
        modifier = modifier
            .size(size)
            .then(
                if (contentDescription != null) {
                    Modifier.semantics {
                        this.contentDescription = contentDescription
                        role = Role.Image
                    }
                } else {
                    Modifier
                },
            ),
    )
}
