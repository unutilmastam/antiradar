package uz.itcode.ogoh.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import uz.itcode.ogoh.core.designsystem.R
import uz.itcode.ogoh.core.designsystem.format.formatSpeed
import uz.itcode.ogoh.core.designsystem.icon.CameraTypeIcon
import uz.itcode.ogoh.core.designsystem.theme.OgohIconSize
import uz.itcode.ogoh.core.designsystem.theme.OgohRadius
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme
import uz.itcode.ogoh.core.designsystem.theme.OgohTone
import uz.itcode.ogoh.core.model.CameraType

/** What the panel over the navigator shows (07 §4, §6). */
sealed interface OverlayContent {
    data class Idle(val speedKmh: Int?, val gps: OgohTone) : OverlayContent

    data class Alert(val type: CameraType, val distanceMeters: Int, val speedLimit: Int?, val level: AlertLevel) :
        OverlayContent

    data class Average(val averageKmh: Int?, val allowedKmh: Int?, val speedLimit: Int, val over: Boolean) :
        OverlayContent

    data class Verify(val type: CameraType, val remaining: Float) : OverlayContent
}

/** Overlay sizes, head unit / phone (07 §4). */
object OgohOverlay {
    const val BACKGROUND_ALPHA = 0.96f
    val edgeMargin = 12.dp
    private val idleHeadUnit = DpSize(72.dp, 72.dp)
    private val idlePhone = DpSize(64.dp, 64.dp)
    private val wideHeadUnit = DpSize(320.dp, 96.dp)
    private val widePhone = DpSize(280.dp, 88.dp)
    private val verify = DpSize(320.dp, 120.dp)
    internal val signHeadUnit = 64.dp
    internal val signPhone = 56.dp

    fun size(content: OverlayContent, headUnit: Boolean): DpSize = when (content) {
        is OverlayContent.Idle -> if (headUnit) idleHeadUnit else idlePhone
        is OverlayContent.Verify -> verify
        else -> if (headUnit) wideHeadUnit else widePhone
    }
}

/**
 * The small panel drawn over the navigator. Stateless: dragging, snapping and visibility belong
 * to the service. The border takes the alert colour (2 dp) while warning.
 */
@Composable
fun OverlayPanel(content: OverlayContent, modifier: Modifier = Modifier, onVerify: (Boolean) -> Unit = {}) {
    val colors = OgohTheme.colors
    val headUnit = OgohTheme.profile.isHeadUnit
    val shape = RoundedCornerShape(OgohRadius.md)
    val (borderWidth, borderColor) = when (content) {
        is OverlayContent.Alert -> 2.dp to colors.alertColor(content.level)
        is OverlayContent.Average -> 2.dp to if (content.over) colors.danger else colors.caution
        else -> 1.dp to colors.borderSubtle
    }
    Box(
        modifier
            .size(OgohOverlay.size(content, headUnit))
            .clip(shape)
            .background(colors.bgOverlay.copy(alpha = OgohOverlay.BACKGROUND_ALPHA))
            .border(borderWidth, borderColor, shape),
        contentAlignment = Alignment.Center,
    ) {
        when (content) {
            is OverlayContent.Idle -> Idle(content)
            is OverlayContent.Alert -> Alert(content, headUnit)
            is OverlayContent.Average -> Average(content, headUnit)
            is OverlayContent.Verify -> Verify(content, onVerify)
        }
    }
}

@Composable
private fun Idle(content: OverlayContent.Idle) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        BasicText(
            formatSpeed(content.speedKmh),
            style = OgohTheme.type.numSmall.copy(color = OgohTheme.colors.textPrimary),
            maxLines = 1,
        )
        Spacer(Modifier.size(4.dp))
        StatusDot(content.gps, size = 6.dp)
    }
}

@Composable
private fun Alert(content: OverlayContent.Alert, headUnit: Boolean) {
    WideRow(content.speedLimit, headUnit) {
        CameraTypeIcon(content.type, size = OgohIconSize.xl, describe = true)
        Spacer(Modifier.width(12.dp))
        DistanceReadout(content.distanceMeters, size = ReadoutSize.Medium)
    }
}

@Composable
private fun Average(content: OverlayContent.Average, headUnit: Boolean) {
    val colors = OgohTheme.colors
    WideRow(content.speedLimit, headUnit) {
        Column {
            BasicText(
                stringResource(R.string.ds_overlay_average) + " " + formatSpeed(content.averageKmh),
                style = OgohTheme.type.numMedium.copy(color = if (content.over) colors.danger else colors.textPrimary),
                maxLines = 1,
            )
            BasicText(
                stringResource(R.string.ds_overlay_allowed, formatSpeed(content.allowedKmh)),
                style = OgohTheme.type.caption.copy(color = colors.textSecondary),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun WideRow(limit: Int?, headUnit: Boolean, start: @Composable () -> Unit) {
    Row(
        Modifier.padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) { start() }
        SpeedLimitSign(limit, if (headUnit) OgohOverlay.signHeadUnit else OgohOverlay.signPhone)
    }
}

@Composable
private fun Verify(content: OverlayContent.Verify, onVerify: (Boolean) -> Unit) {
    val colors = OgohTheme.colors
    Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OgohProgressLine(content.remaining, colors.textTertiary, height = 2.dp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            CameraTypeIcon(content.type, size = OgohIconSize.lg)
            Spacer(Modifier.width(8.dp))
            BasicText(
                stringResource(R.string.ds_verify_question),
                style = OgohTheme.type.bodyStrong.copy(color = colors.textPrimary),
                maxLines = 1,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val size = OgohButtonSize.Overlay
            OgohButton(stringResource(R.string.ds_no), {
                onVerify(false)
            }, Modifier.weight(1f), OgohButtonVariant.Secondary, size)
            OgohButton(stringResource(R.string.ds_yes), {
                onVerify(true)
            }, Modifier.weight(1f), OgohButtonVariant.Primary, size)
        }
    }
}
