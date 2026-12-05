package uz.itcode.ogoh.feature.drive

/** Callbacks of the drive screen. Report and settings arrive in later phases. */
data class DriveActions(
    val onToggleMute: () -> Unit = {},
    val onRetrySync: () -> Unit = {},
    val onOpenMap: () -> Unit = {},
)
