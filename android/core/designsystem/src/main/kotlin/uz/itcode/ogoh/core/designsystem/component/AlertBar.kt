package uz.itcode.ogoh.core.designsystem.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import uz.itcode.ogoh.core.designsystem.theme.OgohMotion
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme

/**
 * 3 dp line under the status strip while an alert is active (07 §1). OVER pulses with
 * `motion.pulse` (1 Hz, alpha 1 ↔ 0.45); LASER stays solid; nothing is drawn otherwise.
 */
@Composable
fun AlertBar(level: AlertLevel?, modifier: Modifier = Modifier) {
    val colors = OgohTheme.colors
    val color = when (level) {
        AlertLevel.Approach, AlertLevel.Near -> colors.caution
        AlertLevel.Over, AlertLevel.Laser -> colors.danger
        AlertLevel.Passed, null -> return
    }
    val pulse = level == AlertLevel.Over && !OgohTheme.motion.reduced
    val alpha = if (pulse) pulseAlpha() else 1f
    Box(
        modifier
            .fillMaxWidth()
            .height(3.dp)
            .graphicsLayer { this.alpha = alpha }
            .background(color),
    )
}

@Composable
private fun pulseAlpha(): Float {
    val transition = rememberInfiniteTransition(label = "pulse")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(OgohMotion.PULSE_PERIOD_MS, easing = LinearEasing),
            RepeatMode.Restart,
        ),
        label = "phase",
    )
    // Sine-shaped 1.0 → 0.45 → 1.0 per period.
    val wave = (1 - cos(2 * PI * phase).toFloat()) / 2
    return 1f - (1f - OgohMotion.PULSE_MIN_ALPHA) * wave
}
