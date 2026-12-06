package uz.itcode.ogoh.service.drive

/** Decides whether a system broadcast should start [DriveService] (01 §2.6). Pure, unit-tested. */
object AutoStartPolicy {
    const val ACTION_BOOT_COMPLETED = "android.intent.action.BOOT_COMPLETED"
    const val ACTION_QUICKBOOT = "android.intent.action.QUICKBOOT_POWERON"
    const val ACTION_QUICKBOOT_HTC = "com.htc.intent.action.QUICKBOOT_POWERON"
    const val ACTION_PACKAGE_REPLACED = "android.intent.action.MY_PACKAGE_REPLACED"

    /** Boot-like broadcasts. Head units that resume from sleep often send only a QUICKBOOT variant. */
    val bootActions: Set<String> = setOf(
        ACTION_BOOT_COMPLETED,
        ACTION_QUICKBOOT,
        ACTION_QUICKBOOT_HTC,
    )

    /**
     * @param hasLocation fine location granted.
     * @param hasBackgroundLocation background location granted, or not needed (API < 29). A location
     *   foreground service started from a broadcast has no "while in use" access on Android 10+.
     */
    fun shouldStart(
        action: String?,
        autostartEnabled: Boolean,
        onboardingDone: Boolean,
        hasLocation: Boolean,
        hasBackgroundLocation: Boolean,
    ): Boolean {
        val known = action in bootActions || action == ACTION_PACKAGE_REPLACED
        return known && autostartEnabled && onboardingDone && hasLocation && hasBackgroundLocation
    }
}
