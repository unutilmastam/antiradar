package uz.itcode.ogoh.engine.alert

import kotlin.math.abs
import uz.itcode.ogoh.core.model.AlertEvent
import uz.itcode.ogoh.core.model.AlertStage
import uz.itcode.ogoh.core.model.Camera
import uz.itcode.ogoh.core.model.Fix

/**
 * Finds new alerts (03 §3.2–3.4): a camera must match on [AlertConfig.startFixes] consecutive
 * fixes. Cameras less than 80 m apart start together as one group with one announcement; a
 * camera close to an alert that is already announced joins it silently.
 */
internal class Starter(
    private val config: AlertConfig,
    private val matcher: Matcher,
    private val tracks: MutableMap<Int, Track>,
) {
    private var pending = HashMap<Int, Int>()
    private var next = HashMap<Int, Int>()
    private val onRoad = ArrayList<Candidate>()

    fun clear() {
        pending.clear()
    }

    fun scan(
        fix: Fix,
        heading: Double,
        index: CameraIndex,
        suppressed: (Camera) -> Boolean,
        events: MutableList<AlertEvent>,
    ) {
        val speedKmh = fix.speedKmh
        val lookAhead = matcher.lookAhead(fix.speedMps)
        val lead = fix.speedMps * config.matchLeadSeconds
        val radius = matcher.searchRadius(lookAhead) + lead
        onRoad.clear()
        next.clear()
        index.forEachAround(fix.point, radius) { camera ->
            if (camera.id in tracks || suppressed(camera)) return@forEachAround
            val rel = Relative.of(fix.point, heading, camera)
            val reach = matcher.reach(camera.type, lookAhead) + lead
            if (rel.along > -config.behindToleranceM &&
                rel.along <= reach + config.groupGapM &&
                matcher.onRoad(rel, speedKmh)
            ) {
                onRoad += Candidate(camera, rel)
                if (rel.along <= reach) next[camera.id] = (pending[camera.id] ?: 0) + 1
            }
        }
        val swap = pending
        pending = next
        next = swap
        startReady(fix, events)
    }

    private fun startReady(fix: Fix, events: MutableList<AlertEvent>) {
        if (pending.values.none { it >= config.startFixes }) return
        onRoad.sortBy { it.rel.along }
        for (candidate in onRoad) {
            val id = candidate.camera.id
            if (id in tracks || (pending[id] ?: 0) < config.startFixes) continue
            val near = tracks.values.firstOrNull { abs(it.along - candidate.rel.along) < config.groupGapM }
            if (near != null) {
                add(candidate, near.leaderId, fix)
                events += AlertEvent.Joined(id, near.leaderId)
            } else {
                val group = groupFrom(candidate)
                group.forEach { add(it, id, fix) }
                events += AlertEvent.Started(
                    cameraId = id,
                    type = candidate.camera.type,
                    speedLimit = candidate.camera.speedLimit,
                    groupSize = group.size,
                    distanceM = candidate.rel.along,
                )
            }
        }
    }

    /** The candidate and the cameras that follow it with gaps below 80 m. */
    private fun groupFrom(first: Candidate): List<Candidate> {
        val group = arrayListOf(first)
        var lastAlong = first.rel.along
        for (other in onRoad) {
            val gap = other.rel.along - lastAlong
            val free = other !== first && other.camera.id !in tracks
            if (free && gap > 0 && gap < config.groupGapM) {
                group += other
                lastAlong = other.rel.along
            }
        }
        return group
    }

    private fun add(candidate: Candidate, leaderId: Int, fix: Fix) {
        val along = candidate.rel.along
        val stage = if (along <= matcher.nearAt(fix.speedMps)) AlertStage.NEAR else AlertStage.APPROACH
        tracks[candidate.camera.id] = Track(candidate.camera, leaderId, along, stage)
        pending.remove(candidate.camera.id)
    }

    class Candidate(val camera: Camera, val rel: Relative)
}
