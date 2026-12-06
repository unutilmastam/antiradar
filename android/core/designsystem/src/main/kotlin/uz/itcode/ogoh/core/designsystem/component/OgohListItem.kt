package uz.itcode.ogoh.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import uz.itcode.ogoh.core.designsystem.icon.OgohIcon
import uz.itcode.ogoh.core.designsystem.icon.OgohIconImage
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme

/**
 * List row, 56 dp (phone) / 72 dp (head unit) high (06 §3). [trailing] holds a switch,
 * a value or a chevron. Clickable rows show `bg.overlay` while pressed.
 */
@Composable
fun OgohListItem(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: OgohIcon? = null,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = OgohTheme.colors
    val dimens = OgohTheme.dimens
    val interaction = rememberInteractionSource()
    val background by rememberPressedColor(interaction, Color.Transparent, colors.bgOverlay)
    Row(
        modifier = modifier
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .fillMaxWidth()
            .heightIn(min = dimens.listRow)
            .background(background)
            .then(
                if (onClick != null) Modifier.ogohClickable(interaction, enabled, Role.Button, onClick) else Modifier,
            )
            .padding(horizontal = dimens.screenEdge, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            OgohIconImage(icon = leadingIcon, contentDescription = null, tint = colors.textSecondary)
            Spacer(Modifier.width(16.dp))
        }
        Column(Modifier.weight(1f)) {
            BasicText(
                text = title,
                style = OgohTheme.type.bodyStrong.copy(color = colors.textPrimary),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                BasicText(
                    text = subtitle,
                    style = OgohTheme.type.caption.copy(color = colors.textSecondary),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(dimens.itemGap))
            trailing()
        }
    }
}

/** Value text for the trailing slot of [OgohListItem], e.g. "v18342". */
@Composable
fun OgohListValue(text: String) {
    BasicText(text = text, style = OgohTheme.type.body.copy(color = OgohTheme.colors.textSecondary), maxLines = 1)
}

/** Chevron for rows that open another screen. */
@Composable
fun OgohListChevron() {
    OgohIconImage(icon = OgohIcon.ChevronRight, contentDescription = null, tint = OgohTheme.colors.textTertiary)
}
