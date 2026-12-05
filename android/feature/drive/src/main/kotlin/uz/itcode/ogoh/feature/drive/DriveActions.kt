package uz.itcode.ogoh.feature.drive

/** Callbacks of the drive screen. Map, report and settings arrive in later phases. */
data class DriveActions(val onToggleMute: () -> Unit = {}, val onRetrySync: () -> Unit = {})
