package uz.itcode.ogoh.service.drive

import uz.itcode.ogoh.core.model.CameraStatus
import uz.itcode.ogoh.core.model.CandidateObject
import uz.itcode.ogoh.core.model.Fix
import uz.itcode.ogoh.core.model.GeoMath
import uz.itcode.ogoh.core.model.LiveSnapshot
import uz.itcode.ogoh.core.model.VerifyRequest
import uz.itcode.ogoh.engine.alert.CameraIndex
import uz.itcode.ogoh.engine.alert.VerifyScout

/**
 * The verification prompt during a drive (02 §7, 07 §6): which objects are worth asking about
 * (live-layer candidates, stale cameras, server verification picks), when the prompt opens and
 * when it closes unanswered. One thread, like the alert engine.
 */
internal class VerifyDriver(private val scout: VerifyScout = VerifyScout()) {
    var current: VerifyRequest? = null
        private set

    fun onFix(fix: Fix?, nowMs: Long, index: CameraIndex, live: LiveSnapshot, enabled: Boolean): VerifyRequest? {
        current = current?.takeIf { enabled && nowMs - it.startedAtMs < VerifyRequest.TIMEOUT_MS }
        if (fix != null && enabled && current == null) {
            scout.update(fix, targets(fix, index, live))?.let { current = VerifyRequest(it, nowMs) }
        }
        return current
    }

    /** The driver answered or closed the prompt. @return what was asked, `null` if it already closed. */
    fun close(): VerifyRequest? = current.also { current = null }

    fun reset() {
        scout.reset()
        current = null
    }

    private fun targets(fix: Fix, index: CameraIndex, live: LiveSnapshot): List<CandidateObject> {
        val cameras = index.within(fix.point, RADIUS_M).mapNotNull { (camera, _) ->
            val worth = !camera.isLive && (camera.status == CameraStatus.STALE || camera.id in live.verifyIds)
            if (worth) CandidateObject(camera.id, camera.type, camera.point, camera.headingDeg) else null
        }
        val candidates = live.candidates.filter { GeoMath.distanceM(it.point, fix.point) <= RADIUS_M }
        return cameras + candidates
    }

    private companion object {
        /** Covers the 300 m approach plus the 80 m after passing. */
        const val RADIUS_M = 400.0
    }
}
