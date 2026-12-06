package uz.itcode.ogoh.core.designsystem.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Immutable

/**
 * Motion tokens (06 §8). With [reduced] (system "remove animations") every duration is 0
 * and pulsing elements stay solid.
 */
@Immutable
data class OgohMotion(val reduced: Boolean) {
    val standardEasing: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val exitEasing: Easing = CubicBezierEasing(0.3f, 0f, 1f, 1f)

    fun <T> fast(): FiniteAnimationSpec<T> = tween(duration(FAST_MS), easing = standardEasing)

    fun <T> base(): FiniteAnimationSpec<T> = tween(duration(BASE_MS), easing = standardEasing)

    fun <T> exit(): FiniteAnimationSpec<T> = tween(duration(EXIT_MS), easing = exitEasing)

    /** Background change of a pressed control (06 §5.1). */
    fun <T> press(): FiniteAnimationSpec<T> = tween(duration(PRESS_MS), easing = standardEasing)

    private fun duration(ms: Int): Int = if (reduced) 0 else ms

    companion object {
        const val FAST_MS = 120
        const val BASE_MS = 200
        const val EXIT_MS = 150
        const val PRESS_MS = 80
        const val PULSE_PERIOD_MS = 1000
        const val PULSE_MIN_ALPHA = 0.45f
    }
}
