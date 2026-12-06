package uz.itcode.ogoh.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme

/** Alpha of disabled controls (06 §5.1). */
internal const val DISABLED_ALPHA = 0.38f

/** Ripple is disabled everywhere (06 §5.1); pressed state is shown by a background change. */
internal fun Modifier.ogohClickable(
    interactionSource: MutableInteractionSource,
    enabled: Boolean,
    role: Role,
    onClick: () -> Unit,
): Modifier = clickable(
    interactionSource = interactionSource,
    indication = null,
    enabled = enabled,
    role = role,
    onClick = onClick,
)

@Composable
internal fun rememberPressedColor(
    interactionSource: MutableInteractionSource,
    normal: Color,
    pressed: Color,
): State<Color> {
    val isPressed = interactionSource.collectIsPressedAsState()
    return animateColorAsState(
        targetValue = if (isPressed.value) pressed else normal,
        animationSpec = OgohTheme.motion.press(),
        label = "pressed",
    )
}

@Composable
internal fun rememberInteractionSource(): MutableInteractionSource = remember { MutableInteractionSource() }
