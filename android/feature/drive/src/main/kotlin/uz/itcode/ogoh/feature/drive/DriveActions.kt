package uz.itcode.ogoh.feature.drive

/** Callbacks of the drive screen. Settings arrive in a later phase. */
data class DriveActions(
    val onToggleMute: () -> Unit = {},
    val onRetrySync: () -> Unit = {},
    val onOpenMap: () -> Unit = {},
    val onReport: () -> Unit = {},
    /** "Ha" (true) / "Yo'q" on the verification prompt. */
    val onVerify: (Boolean) -> Unit = {},
)
