package uz.itcode.ogoh.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** Compose view of the color tokens. Read via `OgohTheme.colors`. */
@Immutable
data class OgohColors(
    val isDark: Boolean,
    val bgBase: Color,
    val bgRaised: Color,
    val bgOverlay: Color,
    val bgInset: Color,
    val bgScrim: Color,
    val borderSubtle: Color,
    val borderStrong: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val textInverse: Color,
    val fillPrimary: Color,
    val fillPressed: Color,
    val caution: Color,
    val cautionBg: Color,
    val danger: Color,
    val dangerBg: Color,
    val onDanger: Color,
    val ok: Color,
    val info: Color,
    val signRing: Color,
    val signFace: Color,
    val signText: Color,
) {
    /** Foreground color for a semantic tone. */
    fun tone(tone: OgohTone): Color = when (tone) {
        OgohTone.Neutral -> textPrimary
        OgohTone.Caution -> caution
        OgohTone.Danger -> danger
        OgohTone.Ok -> ok
        OgohTone.Info -> info
    }
}

/** Semantic meaning of a color (06 §0 rule 1: color = meaning). */
enum class OgohTone { Neutral, Caution, Danger, Ok, Info }

fun OgohPalette.toColors(isDark: Boolean): OgohColors = OgohColors(
    isDark = isDark,
    bgBase = Color(bgBase),
    bgRaised = Color(bgRaised),
    bgOverlay = Color(bgOverlay),
    bgInset = Color(bgInset),
    bgScrim = Color(bgScrim),
    borderSubtle = Color(borderSubtle),
    borderStrong = Color(borderStrong),
    textPrimary = Color(textPrimary),
    textSecondary = Color(textSecondary),
    textTertiary = Color(textTertiary),
    textInverse = Color(textInverse),
    fillPrimary = Color(fillPrimary),
    fillPressed = Color(fillPressed),
    caution = Color(caution),
    cautionBg = Color(cautionBg),
    danger = Color(danger),
    dangerBg = Color(dangerBg),
    onDanger = Color(onDanger),
    ok = Color(ok),
    info = Color(info),
    signRing = Color(signRing),
    signFace = Color(signFace),
    signText = Color(signText),
)
