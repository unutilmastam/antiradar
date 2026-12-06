package uz.itcode.ogoh.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme

private val TrackWidth = 52.dp
private val TrackHeight = 32.dp
private val Thumb = 24.dp
private val ThumbInset = 4.dp

/** 52×32 switch (06 §5.2). Not the Material switch. */
@Composable
fun OgohSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = OgohTheme.colors
    val motion = OgohTheme.motion
    val track by animateColorAsState(if (checked) colors.fillPrimary else colors.bgInset, motion.fast(), "track")
    val border by animateColorAsState(if (checked) Color.Transparent else colors.borderStrong, motion.fast(), "border")
    val thumb by animateColorAsState(if (checked) colors.bgBase else colors.textSecondary, motion.fast(), "thumb")
    val offset by animateDpAsState(
        if (checked) TrackWidth - Thumb - ThumbInset else ThumbInset,
        motion.fast(),
        label = "offset",
    )
    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .toggleable(
                value = checked,
                interactionSource = rememberInteractionSource(),
                indication = null,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .size(TrackWidth, TrackHeight)
            .background(track, CircleShape)
            .border(1.dp, border, CircleShape),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .offset(x = offset)
                .size(Thumb)
                .background(thumb, CircleShape),
        )
    }
}
