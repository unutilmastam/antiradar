package uz.itcode.ogoh.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import uz.itcode.ogoh.core.designsystem.theme.OgohRadius
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme

/** Card: `bg.raised`, 1 dp border, radius 12, no shadow (06 §0 rule 3, §4). */
@Composable
fun OgohCard(
    modifier: Modifier = Modifier,
    borderColor: Color = OgohTheme.colors.borderSubtle,
    borderWidth: Dp = OgohTheme.dimens.strokeHairline,
    contentPadding: Dp = OgohTheme.dimens.cardPadding,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(OgohRadius.md)
    Box(
        modifier = modifier
            .background(OgohTheme.colors.bgRaised, shape)
            .border(borderWidth, borderColor, shape)
            .padding(contentPadding),
        content = content,
    )
}

/** 1 dp separator in `border.subtle`. */
@Composable
fun OgohDivider(modifier: Modifier = Modifier, vertical: Boolean = false) {
    val color = OgohTheme.colors.borderSubtle
    Box(
        modifier = modifier
            .then(if (vertical) Modifier.fillMaxHeight().width(1.dp) else Modifier.fillMaxWidth().height(1.dp))
            .background(color),
    )
}

/** Settings section title: `overline`, upper case, `text.secondary` (06 §2.1). */
@Composable
fun OgohSectionHeader(text: String, modifier: Modifier = Modifier) {
    val dimens = OgohTheme.dimens
    BasicText(
        text = text.uppercase(),
        style = OgohTheme.type.overline.copy(color = OgohTheme.colors.textSecondary),
        modifier = modifier.padding(
            start = dimens.screenEdge,
            end = dimens.screenEdge,
            top = dimens.sectionGap,
            bottom = 8.dp,
        ),
    )
}
