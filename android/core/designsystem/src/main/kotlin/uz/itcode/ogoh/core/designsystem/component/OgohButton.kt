package uz.itcode.ogoh.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import uz.itcode.ogoh.core.designsystem.icon.OgohIcon
import uz.itcode.ogoh.core.designsystem.icon.OgohIconImage
import uz.itcode.ogoh.core.designsystem.theme.OgohColors
import uz.itcode.ogoh.core.designsystem.theme.OgohIconSize
import uz.itcode.ogoh.core.designsystem.theme.OgohRadius
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme

/** Button variants (06 §5.1). */
enum class OgohButtonVariant { Primary, Secondary, Ghost, Danger }

/**
 * Button heights (06 §5.1). [Driver] is used by every control a driver touches,
 * on phones too (06 §5).
 */
enum class OgohButtonSize(val height: Dp, val horizontalPadding: Dp, val iconSize: Dp) {
    Small(44.dp, 16.dp, OgohIconSize.md),
    Standard(52.dp, 20.dp, OgohIconSize.md),
    Driver(72.dp, 24.dp, OgohIconSize.lg),

    /** Answer buttons inside the 120 dp overlay (07 §6). */
    Overlay(56.dp, 16.dp, OgohIconSize.lg),
}

internal data class ButtonColors(val background: Color, val pressed: Color, val content: Color, val border: Color?)

internal fun OgohColors.button(variant: OgohButtonVariant): ButtonColors = when (variant) {
    OgohButtonVariant.Primary -> ButtonColors(fillPrimary, fillPressed, textInverse, null)
    OgohButtonVariant.Secondary -> ButtonColors(bgRaised, bgOverlay, textPrimary, borderStrong)
    OgohButtonVariant.Ghost -> ButtonColors(Color.Transparent, bgOverlay, textPrimary, null)
    OgohButtonVariant.Danger -> ButtonColors(danger, danger.copy(alpha = 0.85f), onDanger, null)
}

@Composable
fun OgohButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: OgohButtonVariant = OgohButtonVariant.Primary,
    size: OgohButtonSize = OgohButtonSize.Standard,
    icon: OgohIcon? = null,
    enabled: Boolean = true,
    contentColor: Color? = null,
) {
    val colors = OgohTheme.colors.button(variant)
    val interaction = rememberInteractionSource()
    val background by rememberPressedColor(interaction, colors.background, colors.pressed)
    val shape = RoundedCornerShape(OgohRadius.sm)
    val fg = contentColor ?: colors.content
    Row(
        modifier = modifier
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .height(size.height)
            .defaultMinSize(minWidth = size.height)
            .background(background, shape)
            .then(if (colors.border != null) Modifier.border(BorderStroke(1.dp, colors.border), shape) else Modifier)
            .ogohClickable(interaction, enabled, Role.Button, onClick)
            .padding(horizontal = size.horizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            OgohIconImage(icon = icon, contentDescription = null, size = size.iconSize, tint = fg)
            Spacer(Modifier.width(8.dp))
        }
        BasicText(
            text = text,
            style = OgohTheme.type.label.copy(color = fg),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Square icon-only button; at least `touch.min` on each side (06 §5). */
@Composable
fun OgohIconButton(
    icon: OgohIcon,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: OgohButtonVariant = OgohButtonVariant.Ghost,
    size: Dp = OgohTheme.dimens.touchMin,
    iconSize: Dp = OgohIconSize.lg,
    enabled: Boolean = true,
    tint: Color? = null,
) {
    val colors = OgohTheme.colors.button(variant)
    val interaction = rememberInteractionSource()
    val background by rememberPressedColor(interaction, colors.background, colors.pressed)
    val shape = RoundedCornerShape(OgohRadius.sm)
    Row(
        modifier = modifier
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .height(size)
            .width(size)
            .background(background, shape)
            .then(if (colors.border != null) Modifier.border(BorderStroke(1.dp, colors.border), shape) else Modifier)
            .ogohClickable(interaction, enabled, Role.Button, onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        OgohIconImage(
            icon = icon,
            contentDescription = contentDescription,
            size = iconSize,
            tint =
            tint ?: colors.content,
        )
    }
}
