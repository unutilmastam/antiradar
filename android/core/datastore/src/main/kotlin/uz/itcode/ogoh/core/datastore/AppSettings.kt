package uz.itcode.ogoh.core.datastore

/** User settings that live on the device (01 §2.2, `:core:datastore`). Defaults: 07 §10, 01 §2.6. */
data class AppSettings(
    val onboardingDone: Boolean = false,
    /** Start the drive service when the head unit boots. */
    val autostart: Boolean = true,
    /** Anonymous braking telemetry (01 §5). Asked in onboarding, on by default. */
    val telemetry: Boolean = true,
    /** "3D xarita" (07 §7). */
    val map3d: Map3dSetting = Map3dSetting.AUTO,
    /** Panel over the navigator (07 §4, §8). */
    val overlay: Boolean = true,
    /** "Bu yerda kamera bormidi?" prompts after passing an unconfirmed object (02 §7). */
    val verifyPrompts: Boolean = true,
    /** "Sinov jurnali": field-test CSV log on the device (11 §5). Off by default. */
    val fieldLog: Boolean = false,
)

/**
 * Where the overlay sits (07 §4), one per screen orientation: the vertical edge it snapped to
 * and the top as a fraction of the free height, so it survives size changes.
 */
data class OverlayPosition(val rightEdge: Boolean = true, val topFraction: Float = DEFAULT_TOP) {
    companion object {
        const val DEFAULT_TOP = 0.25f
    }
}

/** Settings → "3D xarita": Avto / Yoqilgan / O'chirilgan (07 §7). */
enum class Map3dSetting { AUTO, ON, OFF }
