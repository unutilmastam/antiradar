package uz.itcode.ogoh.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import uz.itcode.ogoh.core.designsystem.theme.OgohRadius
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme

private val ToastMaxWidth = 480.dp

/** Short message at the bottom of the screen, optionally with one Ghost action ("Bekor qilish"). */
@Composable
fun OgohToast(
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = OgohTheme.colors
    val shape = RoundedCornerShape(OgohRadius.md)
    Row(
        modifier = modifier
            .widthIn(max = ToastMaxWidth)
            .background(colors.bgOverlay, shape)
            .border(1.dp, colors.borderStrong, shape)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(start = 16.dp, end = if (actionLabel != null) 4.dp else 16.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = message,
            style = OgohTheme.type.body.copy(color = colors.textPrimary),
            modifier = Modifier.weight(1f, fill = false).padding(vertical = 12.dp),
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.width(8.dp))
            OgohButton(
                text = actionLabel,
                onClick = onAction,
                variant = OgohButtonVariant.Ghost,
                size = OgohButtonSize.Small,
            )
        }
    }
}
