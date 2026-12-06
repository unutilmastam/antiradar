package uz.itcode.ogoh.feature.drive

/** Callbacks of the drive screen. */
data class DriveActions(
    val onToggleMute: () -> Unit = {},
    val onRetrySync: () -> Unit = {},
    val onOpenMap: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onReport: () -> Unit = {},
    /** "Ha" (true) / "Yo'q" on the verification prompt. */
    val onVerify: (Boolean) -> Unit = {},
)
