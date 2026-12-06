package uz.itcode.ogoh.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import uz.itcode.ogoh.core.designsystem.icon.CameraTypeIcon
import uz.itcode.ogoh.core.designsystem.theme.OgohIconSize
import uz.itcode.ogoh.core.designsystem.theme.OgohRadius
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme

/**
 * Content of the report sheet (07 §5): 2 dp countdown line, title, 2×2 tiles. Put it inside
 * an [OgohSheet]; the caller owns the countdown and what a tile means.
 *
 * @param remaining countdown fraction, 1 → 0.
 * @param onPick index into [options].
 */
@Composable
fun ReportPanel(
    title: String,
    remaining: Float,
    options: List<ReportOption>,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = OgohTheme.colors
    val dimens = OgohTheme.dimens
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(dimens.itemGap)) {
        OgohProgressLine(remaining, colors.textTertiary, height = 2.dp)
        BasicText(title, style = OgohTheme.type.title.copy(color = colors.textPrimary))
        options.chunked(COLUMNS).forEachIndexed { row, pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(dimens.itemGap)) {
                pair.forEachIndexed { column, option ->
                    ReportTile(option, { onPick(row * COLUMNS + column) }, Modifier.weight(1f))
                }
                // An odd last tile keeps its half width.
                if (pair.size < COLUMNS) Box(Modifier.weight(1f))
            }
        }
    }
}

/** Secondary-style tile: icon 32 top-left, name bottom-left. */
@Composable
fun ReportTile(option: ReportOption, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = OgohTheme.colors.button(OgohButtonVariant.Secondary)
    val interaction = rememberInteractionSource()
    val background by rememberPressedColor(interaction, colors.background, colors.pressed)
    val shape = RoundedCornerShape(OgohRadius.sm)
    Column(
        modifier = modifier
            .height(OgohTheme.dimens.reportTile)
            .background(background, shape)
            .then(if (colors.border != null) Modifier.border(BorderStroke(1.dp, colors.border), shape) else Modifier)
            .ogohClickable(interaction, enabled = true, role = Role.Button, onClick = onClick)
            .padding(OgohTheme.dimens.cardPadding),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.Start,
    ) {
        CameraTypeIcon(option.icon, size = OgohIconSize.xl, tint = colors.content)
        BasicText(
            option.label,
            style = OgohTheme.type.bodyStrong.copy(color = colors.content),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private const val COLUMNS = 2
