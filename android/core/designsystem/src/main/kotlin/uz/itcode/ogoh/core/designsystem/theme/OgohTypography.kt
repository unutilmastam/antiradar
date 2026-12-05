package uz.itcode.ogoh.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import uz.itcode.ogoh.core.designsystem.R

/** Inter is the only typeface (06 §2). */
val InterFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
)

/** Type scale (06 §2.1). `num*` styles use tabular figures so digits never shift width. */
@Immutable
data class OgohTypography(
    val numHero: TextStyle,
    val numLarge: TextStyle,
    val numMedium: TextStyle,
    val numSmall: TextStyle,
    val title: TextStyle,
    val body: TextStyle,
    val bodyStrong: TextStyle,
    val label: TextStyle,
    val caption: TextStyle,
    val overline: TextStyle,
) {
    companion object {
        fun forProfile(profile: DeviceProfile): OgohTypography {
            val head = profile.isHeadUnit
            val s = profile.scale
            fun size(phone: Int, headUnit: Int): Float = if (head) headUnit * s else phone.toFloat()
            return OgohTypography(
                numHero = style(size(96, 132), FontWeight.SemiBold, 1.0f, -0.03f, tabular = true),
                numLarge = style(size(56, 72), FontWeight.SemiBold, 1.0f, -0.02f, tabular = true),
                numMedium = style(size(32, 40), FontWeight.Medium, 1.1f, -0.01f, tabular = true),
                numSmall = style(size(20, 24), FontWeight.Medium, 1.2f, 0f, tabular = true),
                title = style(size(20, 24), FontWeight.SemiBold, 1.25f, -0.01f),
                body = style(size(16, 18), FontWeight.Normal, 1.45f, 0f),
                bodyStrong = style(size(16, 18), FontWeight.Medium, 1.45f, 0f),
                label = style(size(14, 16), FontWeight.Medium, 1.3f, 0.01f),
                caption = style(size(12, 14), FontWeight.Normal, 1.3f, 0.02f),
                overline = style(size(11, 12), FontWeight.Medium, 1.2f, 0.08f),
            )
        }

        private fun style(
            sizeSp: Float,
            weight: FontWeight,
            lineHeight: Float,
            letterSpacingEm: Float,
            tabular: Boolean = false,
        ) = TextStyle(
            fontFamily = InterFamily,
            fontWeight = weight,
            fontSize = sizeSp.sp,
            lineHeight = (sizeSp * lineHeight).sp,
            letterSpacing = letterSpacingEm.em,
            fontFeatureSettings = if (tabular) "tnum" else null,
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim = LineHeightStyle.Trim.None,
            ),
        )
    }
}
