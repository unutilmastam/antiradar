package uz.itcode.ogoh.service.drive

import uz.itcode.ogoh.core.audio.AudioCue
import uz.itcode.ogoh.core.audio.PhraseComposer
import uz.itcode.ogoh.core.model.GpsStatus

/**
 * "GPS signali yo'qoldi" / "GPS tiklandi" (09 §2): said once when a working GPS becomes LOST and
 * once when it comes back. Nothing before the first fix, so app start stays quiet.
 */
class GpsAnnouncer {
    private var hadFix = false
    private var lost = false

    fun onStatus(status: GpsStatus): AudioCue? = when (status) {
        GpsStatus.OK -> {
            val back = lost
            hadFix = true
            lost = false
            if (back) PhraseComposer.gps(lost = false) else null
        }
        GpsStatus.LOST -> if (hadFix && !lost) {
            lost = true
            PhraseComposer.gps(lost = true)
        } else {
            null
        }
        GpsStatus.SEARCHING -> {
            hadFix = false
            lost = false
            null
        }
        GpsStatus.PREDICTED, GpsStatus.WEAK -> null
    }
}
