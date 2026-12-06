package uz.itcode.ogoh.engine.brake

/** Thresholds of 02 §5.1. */
data class BrakeRules(
    val minEntryKmh: Double = 45.0,
    /** Entry speed is the median of this window. */
    val entryWindowMs: Long = 10_000,
    val minEntrySamples: Int = 6,
    /** A slowdown starts once the speed is this far below the entry speed. */
    val startDropKmh: Double = 3.0,
    val maxRatio: Double = 0.85,
    val minDropKmh: Double = 10.0,
    val maxDecelM: Double = 400.0,
    val minLowKmh: Double = 20.0,
    val recoverKmh: Double = 8.0,
    val maxRecoverM: Double = 600.0,
    val maxHeadingChangeDeg: Double = 20.0,
    val maxAccuracyM: Double = 15.0,
    /** No event near a known ACTIVE camera. */
    val knownCameraM: Double = 120.0,
)
