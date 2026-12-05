package uz.itcode.ogoh.core.designsystem.theme

/**
 * Raw color tokens from docs/06-design-system.md §1 as ARGB values.
 * Kept free of Compose types so contrast rules can be unit-tested on the JVM.
 */
data class OgohPalette(
    val bgBase: Long,
    val bgRaised: Long,
    val bgOverlay: Long,
    val bgInset: Long,
    val bgScrim: Long,
    val borderSubtle: Long,
    val borderStrong: Long,
    val textPrimary: Long,
    val textSecondary: Long,
    val textTertiary: Long,
    val textInverse: Long,
    val fillPrimary: Long,
    val fillPressed: Long,
    val caution: Long,
    val cautionBg: Long,
    val danger: Long,
    val dangerBg: Long,
    val onDanger: Long,
    val ok: Long,
    val info: Long,
    val signRing: Long,
    val signFace: Long,
    val signText: Long,
) {
    companion object {
        val Dark = OgohPalette(
            bgBase = 0xFF0A0C0F,
            bgRaised = 0xFF12151A,
            bgOverlay = 0xFF181C22,
            bgInset = 0xFF07080A,
            bgScrim = 0x99000000,
            borderSubtle = 0xFF20252D,
            borderStrong = 0xFF2E353F,
            textPrimary = 0xFFEDF0F3,
            textSecondary = 0xFF98A1AC,
            textTertiary = 0xFF5D6672,
            textInverse = 0xFF0A0C0F,
            fillPrimary = 0xFFEDF0F3,
            fillPressed = 0xFFC9CED4,
            caution = 0xFFF2A93B,
            cautionBg = 0xFF2A2011,
            danger = 0xFFF04438,
            dangerBg = 0xFF2D1311,
            onDanger = 0xFFFFFFFF,
            ok = 0xFF3CCB7F,
            info = 0xFF5EA2F7,
            signRing = 0xFFE0322B,
            signFace = 0xFFFFFFFF,
            signText = 0xFF0A0C0F,
        )

        val Light = OgohPalette(
            bgBase = 0xFFF5F6F8,
            bgRaised = 0xFFFFFFFF,
            bgOverlay = 0xFFECEEF1,
            bgInset = 0xFFE6E8EC,
            bgScrim = 0x660E1116,
            borderSubtle = 0xFFE1E4E8,
            borderStrong = 0xFFC8CDD3,
            textPrimary = 0xFF0E1116,
            textSecondary = 0xFF5B6470,
            textTertiary = 0xFF9AA2AC,
            textInverse = 0xFFFFFFFF,
            fillPrimary = 0xFF0E1116,
            fillPressed = 0xFF2A3038,
            caution = 0xFFA86400,
            cautionBg = 0xFFFDF1DC,
            danger = 0xFFD92D20,
            dangerBg = 0xFFFDE7E5,
            onDanger = 0xFFFFFFFF,
            ok = 0xFF15803D,
            info = 0xFF2E6FD8,
            signRing = 0xFFE0322B,
            signFace = 0xFFFFFFFF,
            signText = 0xFF0A0C0F,
        )

        /** Night dimming (06 §1.4): only primary text and the sign face change. */
        fun OgohPalette.nightDimmed(): OgohPalette = copy(
            textPrimary = 0xFFC5CAD0,
            fillPrimary = 0xFFC5CAD0,
            signFace = 0xFFE6E6E6,
        )
    }
}
