package uz.itcode.ogoh.service.drive

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import uz.itcode.ogoh.core.audio.AlertAudio
import uz.itcode.ogoh.core.audio.AudioCue
import uz.itcode.ogoh.core.audio.Phrase
import uz.itcode.ogoh.core.audio.Tone
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.core.model.ExternalSignal
import uz.itcode.ogoh.core.model.Fix
import uz.itcode.ogoh.core.model.LaserAlert
import uz.itcode.ogoh.core.model.ModuleLink
import uz.itcode.ogoh.data.reports.ReportRepository
import uz.itcode.ogoh.data.reports.ReportSource
import uz.itcode.ogoh.data.reports.TelemetryRepository
import uz.itcode.ogoh.engine.alert.LaserTracker
import uz.itcode.ogoh.hw.laser.LaserClient
import uz.itcode.ogoh.hw.laser.LaserLink

/**
 * The laser module during a drive (03 §6): its packets alert at once through [tracker], the
 * alarm runs until the alert ends, real hits are reported and learning packets are uploaded.
 * Main thread only, like the rest of the drive pipeline.
 */
internal class LaserDriver(
    private val client: LaserClient,
    private val tracker: LaserTracker,
    private val audio: AlertAudio,
    private val reports: ReportRepository,
    private val telemetry: TelemetryRepository,
    private val host: Host,
) {
    /** What the driver needs from the drive session. */
    interface Host {
        fun now(): Long

        fun fix(): Fix?

        fun simulating(): Boolean

        /** The alert or the module link changed: publish them. */
        fun onLaserChanged()
    }

    private val gate = LaserReportGate()
    private val announcer = ModuleAnnouncer()
    private var jobs: List<Job> = emptyList()
    private var expiry: Job? = null

    var module: ModuleLink = ModuleLink.NONE
        private set

    fun alert(): LaserAlert? = tracker.active(host.now())

    fun start(scope: CoroutineScope) {
        if (jobs.any { it.isActive }) return
        client.keepConnected(HOLDER)
        jobs = listOf(
            scope.launch { client.link.collect(::onLink) },
            scope.launch { client.events.collect { onSignal(it, scope) } },
            scope.launch { client.raw.collect { telemetry.recordLaserRaw(it.sensor.ordinal, it.ipiUs) } },
        )
    }

    fun stop() {
        jobs.forEach { it.cancel() }
        jobs = emptyList()
        expiry?.cancel()
        expiry = null
        client.stopKeeping(HOLDER)
        tracker.reset()
        audio.stopAlarm()
        gate.reset()
        announcer.reset()
        telemetry.flushLaserRaw()
    }

    private fun onLink(link: LaserLink) {
        module = link.summary
        announcer.onLink(module)?.let(audio::play)
        host.onLaserChanged()
    }

    private fun onSignal(signal: ExternalSignal, scope: CoroutineScope) {
        val nowMs = host.now()
        val update = tracker.onSignal(signal, nowMs)
        if (update == LaserTracker.Update.STARTED) audio.play(AudioCue.Alarm(listOf(Phrase.LASER), Tone.LASER))
        val fix = host.fix()
        if (fix != null && gate.accept(signal, fix, nowMs, host.simulating())) {
            scope.launch { reports.report(CameraType.MOBILE_RADAR, fix, ReportSource.LASER) }
        }
        if (update != LaserTracker.Update.IGNORED) {
            watchExpiry(scope)
            host.onLaserChanged()
        }
    }

    /** Stops the alarm once no packet has extended the alert for its hold time. */
    private fun watchExpiry(scope: CoroutineScope) {
        if (expiry?.isActive == true) return
        expiry = scope.launch {
            while (true) {
                val alert = tracker.active(host.now()) ?: break
                delay((alert.untilMs - host.now()).coerceAtLeast(MIN_WAIT_MS))
            }
            audio.stopAlarm()
            host.onLaserChanged()
        }
    }

    private companion object {
        const val HOLDER = "drive"
        const val MIN_WAIT_MS = 50L
    }
}
