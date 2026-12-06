package uz.itcode.ogoh.service.drive

import uz.itcode.ogoh.core.audio.AudioCue
import uz.itcode.ogoh.core.audio.CuePriority
import uz.itcode.ogoh.core.audio.Phrase
import uz.itcode.ogoh.core.model.ModuleLink

/**
 * "Lazer modul uzildi" / "Lazer modul ulandi" (03 §6, 09 §2): the loss of a connected module is
 * said once per trip, and its return only after that. Reconnect attempts stay quiet.
 */
class ModuleAnnouncer {
    private var connected = false
    private var lostSaid = false
    private var waitingForBack = false

    fun onLink(link: ModuleLink): AudioCue? = when (link) {
        ModuleLink.CONNECTED -> {
            val back = waitingForBack
            connected = true
            waitingForBack = false
            if (back) speak(Phrase.MODULE_BACK) else null
        }
        ModuleLink.DISCONNECTED -> {
            val announce = connected && !lostSaid
            connected = false
            if (announce) {
                lostSaid = true
                waitingForBack = true
                speak(Phrase.MODULE_LOST)
            } else {
                null
            }
        }
        ModuleLink.CONNECTING -> null
        ModuleLink.NONE -> {
            connected = false
            waitingForBack = false
            null
        }
    }

    fun reset() {
        connected = false
        lostSaid = false
        waitingForBack = false
    }

    private fun speak(phrase: Phrase) = AudioCue.Speak(listOf(phrase), CuePriority.SERVICE)
}
