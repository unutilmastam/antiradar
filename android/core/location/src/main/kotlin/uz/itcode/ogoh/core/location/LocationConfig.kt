package uz.itcode.ogoh.core.location

import uz.itcode.ogoh.core.model.Fix

private const val MIN_HEADING_KMH = 8.0

/** Thresholds from docs/03-alert-engine.md §1.2–1.3.1. */
data class LocationConfig(
    val maxAccuracyM: Double = 30.0,
    val maxJumpSpeedMps: Double = 70.0,
    val maxFixAgeMs: Long = 3_000,
    val minHeadingSpeedMps: Double = MIN_HEADING_KMH / Fix.MPS_TO_KMH,
    val okWindowMs: Long = 2_000,
    val weakAfterMs: Long = 5_000,
    val predictUpToMs: Long = 10_000,
    /** Two-point speed is only trusted over short gaps. */
    val maxSpeedDerivationGapMs: Long = 5_000,
    /**
     * After this many consecutive "jump" rejections the reference point is assumed wrong
     * (e.g. the first fix after cold start was off) and the next good fix is accepted.
     */
    val maxConsecutiveJumps: Int = 3,
)

/** Why a raw location was dropped; exposed for tests and the debug log. */
enum class RejectReason { STALE, INACCURATE, JUMP, OUT_OF_ORDER }
