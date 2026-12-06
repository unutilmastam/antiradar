package uz.itcode.ogoh.engine.alert

import uz.itcode.ogoh.core.model.CandidateObject
import uz.itcode.ogoh.core.model.Fix

/** Limits of the verification prompt (02 §7). */
data class VerifyRules(
    /** Asked 30–80 m after passing the object. */
    val askFromM: Double = 30.0,
    val askUntilM: Double = 80.0,
    /** Seen ahead on this road within this distance before it counts as approached. */
    val approachM: Double = 300.0,
    val maxSpeedKmh: Double = 110.0,
    val maxPerTrip: Int = 3,
    val minGapMs: Long = 180_000L,
)

/**
 * Picks the moment to ask "Bu yerda kamera bormidi?" (02 §7): the driver approached an object
 * on their road (a candidate, a stale camera or a server verification pick) and is now
 * 30–80 m past it, slower than 110 km/h. At most 3 prompts a trip, 3 minutes apart, each object
 * once. Pure Kotlin, one thread; [reset] at the end of a trip.
 */
class VerifyScout(config: AlertConfig = AlertConfig(), private val rules: VerifyRules = VerifyRules()) {
    private val matcher = Matcher(config)
    private val approached = HashSet<Int>()
    private val asked = HashSet<Int>()
    private var lastAskMs: Long? = null

    fun reset() {
        approached.clear()
        asked.clear()
        lastAskMs = null
    }

    /** @return the object to ask about now, or `null`. [targets] are the objects near [fix]. */
    fun update(fix: Fix, targets: List<CandidateObject>): CandidateObject? {
        val heading = fix.headingDeg?.takeIf { fix.speedKmh >= MIN_MOVING_KMH }
        val chosen = heading?.let { passed(fix, it, targets) }?.takeIf { allowed(fix) } ?: return null
        approached -= chosen.id
        asked += chosen.id
        lastAskMs = fix.timeMs
        return chosen
    }

    /** Tracks approaches; returns the first approached object now 30–80 m behind. */
    private fun passed(fix: Fix, heading: Double, targets: List<CandidateObject>): CandidateObject? {
        var ask: CandidateObject? = null
        for (target in targets) {
            if (target.id in asked) continue
            val rel = Relative.of(fix.point, heading, target.point, target.headingDeg)
            when {
                rel.along in 0.0..rules.approachM && matcher.onRoad(rel, fix.speedKmh) -> approached += target.id
                target.id in approached && -rel.along in rules.askFromM..rules.askUntilM && matcher.keeps(rel) ->
                    if (ask == null) ask = target
                -rel.along > rules.askUntilM -> approached -= target.id
            }
        }
        return ask
    }

    private fun allowed(fix: Fix): Boolean {
        val gapOk = lastAskMs?.let { fix.timeMs - it >= rules.minGapMs } ?: true
        return fix.speedKmh <= rules.maxSpeedKmh && asked.size < rules.maxPerTrip && gapOk
    }

    private companion object {
        const val MIN_MOVING_KMH = 5.0
    }
}
