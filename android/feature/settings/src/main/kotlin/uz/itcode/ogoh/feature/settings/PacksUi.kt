package uz.itcode.ogoh.feature.settings

import uz.itcode.ogoh.core.model.GeoPoint
import uz.itcode.ogoh.core.model.InstalledPack
import uz.itcode.ogoh.core.model.RegionInfo

/** One country on the packs screen (07 §8). */
data class PackRow(
    val code: String,
    val cameras: Int,
    val bytes: Long,
    val state: PackState,
    /** On the phone, downloaded or waiting for network. */
    val installed: Boolean,
    val here: Boolean,
    /** Wall clock of the last successful sync, epoch ms. */
    val syncedAtMs: Long?,
    val removable: Boolean,
)

data class PacksActions(
    val onBack: () -> Unit,
    val onDownload: (String) -> Unit,
    val onRemove: (String) -> Unit,
    val onUpdateAll: () -> Unit,
)

enum class PackState { NOT_INSTALLED, DOWNLOADING, WAITING, INSTALLED }

data class PacksUi(val rows: List<PackRow>, val refreshing: Boolean = false, val offline: Boolean = false) {
    companion object {
        /**
         * Server list plus installed packs (an installed pack the server no longer lists still
         * shows, so it can be removed). The country the driver is in first, then installed packs,
         * then the rest by size; a pack does not move while it downloads.
         */
        fun from(
            catalog: List<RegionInfo>,
            installed: List<InstalledPack>,
            busy: Set<String>,
            position: GeoPoint?,
        ): List<PackRow> {
            val here = RegionInfo.here(catalog, position)
            val byCode = installed.associateBy { it.code }
            val codes = (catalog.map { it.code } + installed.map { it.code }).distinct()
            return codes.map { code ->
                val info = catalog.firstOrNull { it.code == code }
                val pack = byCode[code]
                PackRow(
                    code = code,
                    cameras = pack?.takeIf { it.version != null }?.cameras ?: info?.cameras ?: 0,
                    bytes = info?.bytes ?: 0,
                    state = state(code in busy, pack),
                    installed = pack != null,
                    here = code == here,
                    syncedAtMs = pack?.syncedAtMs,
                    removable = pack != null && installed.size > 1,
                )
            }.sortedWith(
                compareByDescending<PackRow> { it.here }
                    .thenByDescending { it.installed }
                    .thenByDescending { it.cameras },
            )
        }

        private fun state(busy: Boolean, pack: InstalledPack?): PackState = when {
            busy -> PackState.DOWNLOADING
            pack == null -> PackState.NOT_INSTALLED
            pack.version == null -> PackState.WAITING
            else -> PackState.INSTALLED
        }
    }
}
