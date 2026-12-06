package uz.itcode.ogoh

import uz.itcode.ogoh.feature.module.FoundRow
import uz.itcode.ogoh.feature.module.ModuleUi
import uz.itcode.ogoh.feature.module.PairedLink
import uz.itcode.ogoh.hw.laser.FoundModule
import uz.itcode.ogoh.hw.laser.LaserLink

/** What the module screen shows for [link] and the controller's own state. */
internal fun ModuleController.ui(link: LaserLink, found: List<FoundModule>): ModuleUi = when (link) {
    LaserLink.Unpaired -> if (searching) {
        ModuleUi.searching(found.map { FoundRow(it.address, it.name, it.rssi) }, problem)
    } else {
        ModuleUi.Unpaired(problem)
    }
    is LaserLink.Disconnected -> paired(link.module.name, PairedLink.DISCONNECTED, null)
    is LaserLink.Connecting -> paired(link.module.name, PairedLink.CONNECTING, null)
    is LaserLink.Connected -> paired(link.module.name, PairedLink.CONNECTED, link)
}

private fun ModuleController.paired(name: String, state: PairedLink, link: LaserLink.Connected?) = ModuleUi.Paired(
    name = name,
    link = state,
    sensitivity = link?.config?.sensitivity?.ordinal,
    vinMv = link?.status?.vinMv?.takeIf { it > 0 },
    firmware = link?.status?.firmware?.toString(),
    update = update,
    labUnlocked = labUnlocked,
    learning = link?.status?.learning == true,
)
