package uz.itcode.ogoh.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember

/**
 * Countdown fraction 1 → 0 over [totalMs] for progress lines (report sheet, verification
 * prompt). Restarts whenever [key] changes; `null` key = no countdown, stays at 1.
 * Linear on purpose: it shows time, not motion.
 */
@Composable
fun rememberCountdown(key: Any?, totalMs: Long): Float {
    val fraction = remember(key) { Animatable(1f) }
    LaunchedEffect(key) {
        if (key != null) fraction.animateTo(0f, tween(totalMs.toInt(), easing = LinearEasing))
    }
    return fraction.value
}
