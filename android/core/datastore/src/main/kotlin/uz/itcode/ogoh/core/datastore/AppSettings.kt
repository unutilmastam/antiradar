package uz.itcode.ogoh.core.datastore

/** User settings that live on the device (01 §2.2, `:core:datastore`). Defaults: 07 §10, 01 §2.6. */
data class AppSettings(
    val onboardingDone: Boolean = false,
    /** Start the drive service when the head unit boots. */
    val autostart: Boolean = true,
    /** Anonymous braking telemetry (01 §5). Asked in onboarding, on by default. */
    val telemetry: Boolean = true,
)
