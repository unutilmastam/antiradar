package uz.itcode.ogoh.service.drive.overlay

import uz.itcode.ogoh.core.datastore.OverlayPosition

/** Callbacks of the overlay window; positions are per screen orientation (07 §4). */
internal interface OverlayActions {
    fun onOpenApp()

    fun onHide()

    /** "Ha" ([yes]) or "Yo'q" on the verification variant. */
    fun onVerify(yes: Boolean)

    suspend fun load(landscape: Boolean): OverlayPosition

    suspend fun save(landscape: Boolean, position: OverlayPosition)
}
