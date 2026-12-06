package uz.itcode.ogoh.engine.alert

import kotlin.math.abs
import uz.itcode.ogoh.core.model.ActiveAlert
import uz.itcode.ogoh.core.model.AlertEvent
import uz.itcode.ogoh.core.model.AlertFrame
import uz.itcode.ogoh.core.model.AlertStage
import uz.itcode.ogoh.core.model.Camera
import uz.itcode.ogoh.core.model.Fix
import uz.itcode.ogoh.core.model.GeoMath
import uz.itcode.ogoh.core.model.GpsStatus
import uz.itcode.ogoh.core.model.LocationState

/**
 * Decides which cameras to warn about (docs/03-alert-engine.md §3–5). Pure Kotlin, not
 * thread-safe: call [update] from one thread for every `LocationState` (fixes and 1 s ticks).
 * Repeated states with the same fix time are ignored, so ticks do not count as fixes.
 */
class AlertEngine(private val config: AlertConfig = AlertConfig()) {
    private val matcher = Matcher(config)
    private val tracks = LinkedHashMap<Int, Track>()
    private val starter = Starter(config, matcher, tracks)
    private val suppressed = HashMap<Int, Suppression>()
    private val passed = ArrayList<PassedCard>()
    private val average = AverageSpeedTracker(config.average, config.toleranceKmh)
    private var lastFixMs: Long? = null
    private var frozenSinceMs: Long? = null
    private var lastBeepMs = Long.MIN_VALUE
    private var lastFrame = AlertFrame.Idle

    /** Laser module packets (03 §6): handled at once, independent of location updates. */
    val laser = LaserTracker()

    fun reset() {
        laser.reset()
        tracks.clear()
        starter.clear()
        suppressed.clear()
        passed.clear()
        average.reset()
        lastFixMs = null
        frozenSinceMs = null
        lastFrame = AlertFrame.Idle
    }

    fun update(state: LocationState, nowMs: Long, index: CameraIndex): AlertFrame {
        val fix = state.fix
        if (fix == null || state.status == GpsStatus.LOST || state.status == GpsStatus.SEARCHING) {
            return freeze(nowMs)
        }
        frozenSinceMs = null
        // A 1 s tick repeats the last fix: it must not count as another matching fix.
        return if (fix.timeMs == lastFixMs) lastFrame.copy(events = emptyList()) else onFix(fix, index)
    }

    private fun onFix(fix: Fix, index: CameraIndex): AlertFrame {
        lastFixMs = fix.timeMs
        val events = ArrayList<AlertEvent>()
        val heading = fix.headingDeg
        val moving = heading != null && fix.speedKmh >= config.minMovingKmh
        if (heading != null) updateTracks(fix, heading, moving, index, events)
        if (moving && heading != null) {
            starter.scan(fix, heading, index, { isSuppressed(it, heading, fix.timeMs) }, events)
        } else {
            starter.clear()
        }
        average.onFix(fix, events)
        overBeep(fix, events)
        passed.removeAll { fix.timeMs - it.atMs > config.passedVisibleMs }
        lastFrame = frame(frozen = !moving, events = events)
        return lastFrame
    }

    private fun freeze(nowMs: Long): AlertFrame {
        starter.clear()
        val since = frozenSinceMs ?: nowMs.also { frozenSinceMs = it }
        if (nowMs - since > config.frozenKeepMs) {
            tracks.clear()
            passed.clear()
        }
        lastFixMs = null
        lastFrame = frame(frozen = true, events = emptyList())
        return lastFrame
    }

    private fun updateTracks(
        fix: Fix,
        heading: Double,
        moving: Boolean,
        index: CameraIndex,
        events: MutableList<AlertEvent>,
    ) {
        val iterator = tracks.values.iterator()
        while (iterator.hasNext()) {
            val track = iterator.next()
            val rel = Relative.of(fix.point, heading, track.camera)
            track.along = rel.along
            // Stopped: the alert is frozen, misses are not counted (03 §7, traffic light).
            val keeps = matcher.keeps(rel)
            if (moving) track.misses = if (keeps) 0 else track.misses + 1
            val outcome = when {
                // Behind but off the road (turned before the camera) is not a pass: no passed tone.
                rel.along < -config.passedAfterM && keeps -> Outcome.PASSED
                track.misses >= config.cancelFixes -> Outcome.CANCELLED
                else -> Outcome.KEEP
            }
            when (outcome) {
                Outcome.PASSED -> {
                    iterator.remove()
                    onPassed(track, fix, heading, index, events)
                }
                Outcome.CANCELLED -> {
                    iterator.remove()
                    events += AlertEvent.Cancelled(track.camera.id)
                }
                Outcome.KEEP -> updateStage(track, fix, events)
            }
        }
    }

    private fun onPassed(track: Track, fix: Fix, heading: Double, index: CameraIndex, events: MutableList<AlertEvent>) {
        events += AlertEvent.Passed(track.camera.id)
        suppressed[track.camera.id] = Suppression(fix.timeMs + config.repeatSuppressMs, heading)
        passed += PassedCard(track.toAlert(AlertStage.PASSED, groupSize = 0), fix.timeMs)
        average.onPassed(track.camera, fix, index.avgSections, events)
    }

    private fun updateStage(track: Track, fix: Fix, events: MutableList<AlertEvent>) {
        val limit = track.camera.speedLimit
        val above = limit != null && fix.speedKmh > limit + config.toleranceKmh
        track.overFixes = if (above) track.overFixes + 1 else 0
        if (!above) track.over = false
        if (!track.over && track.overFixes >= config.overFixes) {
            track.over = true
            events += AlertEvent.Over(track.camera.id)
            lastBeepMs = fix.timeMs
        }
        if (track.stage == AlertStage.APPROACH && track.along <= matcher.nearAt(fix.speedMps)) {
            track.stage = AlertStage.NEAR
            val leaderGone = track.leaderId != track.camera.id && track.leaderId !in tracks
            if (track.leaderId == track.camera.id || leaderGone) {
                events += AlertEvent.Near(track.camera.id, overLimit = above)
            }
        }
    }

    /** One beep stream for the nearest OVER alert: every 2 s, every 1 s when NEAR (03 §4). */
    private fun overBeep(fix: Fix, events: MutableList<AlertEvent>) {
        val track = tracks.values.filter { it.over }.minByOrNull { it.along } ?: return
        val near = track.stage == AlertStage.NEAR
        val interval = if (near) config.overBeepNearMs else config.overBeepMs
        if (fix.timeMs - lastBeepMs >= interval) {
            lastBeepMs = fix.timeMs
            events += AlertEvent.OverBeep(track.camera.id, near)
        }
    }

    private fun isSuppressed(camera: Camera, heading: Double, timeMs: Long): Boolean {
        val entry = suppressed[camera.id] ?: return false
        val expired = timeMs > entry.untilMs
        val uTurn = abs(GeoMath.angleDiff(entry.headingDeg, heading)) >= config.uTurnDeg
        if (expired || uTurn) suppressed.remove(camera.id)
        return !expired && !uTurn
    }

    private fun frame(frozen: Boolean, events: List<AlertEvent>): AlertFrame {
        val active = tracks.values.sortedBy { it.along }.map { track ->
            val size = if (track.leaderId ==
                track.camera.id
            ) {
                tracks.values.count { it.leaderId == track.camera.id }
            } else {
                0
            }
            track.toAlert(track.stage, size)
        }
        return AlertFrame(active + passed.map { it.alert }, average.state, frozen, events)
    }

    private enum class Outcome { KEEP, PASSED, CANCELLED }

    private class Suppression(val untilMs: Long, val headingDeg: Double)

    private class PassedCard(val alert: ActiveAlert, val atMs: Long)
}

/** A started alert. Members of a group point to the first camera with [leaderId]. */
internal class Track(val camera: Camera, val leaderId: Int, val startAlong: Double, stage: AlertStage) {
    var along = startAlong
    var stage = stage
    var over = false
    var overFixes = 0
    var misses = 0

    fun toAlert(stage: AlertStage, groupSize: Int) = ActiveAlert(
        cameraId = camera.id,
        type = camera.type,
        distanceM = along,
        speedLimit = camera.speedLimit,
        stage = stage,
        over = over && stage != AlertStage.PASSED,
        progress = if (startAlong <= 0) 1f else (1 - along / startAlong).coerceIn(0.0, 1.0).toFloat(),
        groupSize = groupSize,
    )
}
