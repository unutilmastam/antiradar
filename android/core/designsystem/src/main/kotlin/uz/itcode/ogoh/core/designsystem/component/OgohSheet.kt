package uz.itcode.ogoh.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import uz.itcode.ogoh.core.designsystem.theme.OgohRadius
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme

private val SlideOffset = 8.dp

/**
 * Modal sheet (07 §5): from the bottom on phones, from the right (440 dp, full height) on
 * head units. Scrim without blur. In the light theme the sheet gets the single allowed shadow.
 */
@Composable
fun OgohSheet(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = OgohTheme.colors
    val dimens = OgohTheme.dimens
    val motion = OgohTheme.motion
    val side = OgohTheme.profile.isHeadUnit
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(motion.base()),
        exit = fadeOut(motion.exit()),
    ) {
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(colors.bgScrim)
                    .clickable(
                        interactionSource = rememberInteractionSource(),
                        indication = null,
                        onClick = onDismissRequest,
                    ),
            )
            val shape = if (side) {
                RoundedCornerShape(topStart = OgohRadius.md, bottomStart = OgohRadius.md)
            } else {
                RoundedCornerShape(topStart = OgohRadius.md, topEnd = OgohRadius.md)
            }
            val slide = with(LocalDensity.current) { SlideOffset.roundToPx() }
            AnimatedVisibility(
                visible = true,
                enter = slideInVertically(motion.base()) { slide },
                exit = slideOutVertically(motion.exit()) { slide },
                modifier = Modifier.align(if (side) Alignment.CenterEnd else Alignment.BottomCenter),
            ) {
                Box(
                    modifier = modifier
                        .then(
                            if (side) {
                                Modifier.width(
                                    dimens.sheetSideWidth,
                                ).fillMaxHeight()
                            } else {
                                Modifier.fillMaxWidth()
                            },
                        )
                        .then(if (colors.isDark) Modifier else Modifier.shadow(8.dp, shape, spotColor = Color.Black))
                        .background(colors.bgRaised, shape)
                        .border(1.dp, colors.borderSubtle, shape)
                        .clickable(interactionSource = rememberInteractionSource(), indication = null) {}
                        .padding(dimens.cardPadding),
                    content = content,
                )
            }
        }
    }
}
