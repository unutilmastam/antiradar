package uz.itcode.ogoh.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import uz.itcode.ogoh.core.designsystem.theme.OgohRadius
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme

/** Segmented control with 2–4 options (06 §5.2). */
@Composable
fun OgohSegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    require(options.size in 2..4) { "Segmented control takes 2..4 options" }
    val colors = OgohTheme.colors
    val shape = RoundedCornerShape(OgohRadius.sm)
    Row(
        modifier = modifier
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .height(OgohTheme.dimens.segmentedHeight)
            .background(colors.bgInset, shape)
            .padding(2.dp)
            .selectableGroup(),
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .then(
                        if (selected) {
                            Modifier
                                .background(colors.bgOverlay, shape)
                                .border(1.dp, colors.borderStrong, shape)
                        } else {
                            Modifier.background(Color.Transparent, shape)
                        },
                    )
                    .selectable(
                        selected = selected,
                        interactionSource = rememberInteractionSource(),
                        indication = null,
                        enabled = enabled,
                        role = Role.RadioButton,
                        onClick = { onSelect(index) },
                    )
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = label,
                    style = OgohTheme.type.label.copy(
                        color = if (selected) colors.textPrimary else colors.textSecondary,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
