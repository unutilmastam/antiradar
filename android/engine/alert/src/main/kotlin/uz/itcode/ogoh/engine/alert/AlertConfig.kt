package uz.itcode.ogoh.engine.alert

/**
 * Thresholds from docs/03-alert-engine.md §3–5. Defaults are the documented values; tests and
 * settings change only [toleranceKmh].
 */
@Suppress("MagicNumber") // Every number here is a documented threshold with its own name.
data class AlertConfig(
    /** Settings: 0, +5, +10 km/h above the limit before OVER (03 §4). */
    val toleranceKmh: Int = 0,
    /** L = clamp(v · 25 s, 300 m, 1200 m). */
    val lookAheadSeconds: Double = 25.0,
    val minLookAheadM: Double = 300.0,
    val maxLookAheadM: Double = 1_200.0,
    /** Matching starts one fix earlier than L, so the alert itself starts at L (03 §3.2 #1). */
    val matchLeadSeconds: Double = 1.0,
    /** AVG_START and POLICE_POST are announced earlier, MOBILE_RADAR a bit earlier. */
    val earlyExtraM: Double = 300.0,
    val mobileExtraM: Double = 200.0,
    val behindToleranceM: Double = 15.0,
    val crossCityM: Double = 35.0,
    val crossHighwayM: Double = 45.0,
    val highwayKmh: Double = 80.0,
    val cameraHeadingTolDeg: Double = 40.0,
    val bearingTolDeg: Double = 20.0,
    /** Below this distance only the cross distance is checked, the bearing jumps too much. */
    val bearingCheckFromM: Double = 120.0,
    val minMovingKmh: Double = 5.0,
    val startFixes: Int = 2,
    /** Relaxed conditions for an alert that already started. */
    val keepCrossM: Double = 55.0,
    val keepAngleDeg: Double = 60.0,
    val cancelFixes: Int = 3,
    val passedAfterM: Double = 30.0,
    val nearMinM: Double = 150.0,
    val nearSeconds: Double = 8.0,
    val overFixes: Int = 2,
    val overBeepMs: Long = 2_000,
    val overBeepNearMs: Long = 1_000,
    val passedVisibleMs: Long = 1_500,
    val repeatSuppressMs: Long = 10 * 60_000L,
    val uTurnDeg: Double = 150.0,
    val groupGapM: Double = 80.0,
    /** Alerts are kept frozen this long after GPS is lost (03 §1.3). */
    val frozenKeepMs: Long = 30_000,
    val average: AverageConfig = AverageConfig(),
)

@Suppress("MagicNumber")
data class AverageConfig(
    val maxAllowedKmh: Double = 150.0,
    /** Driven distance above length × this means the car left the section. */
    val leftSectionFactor: Double = 1.3,
    val maxDurationMs: Long = 60 * 60_000L,
    /** The average is not shown until this much time passed (one fix gives no average). */
    val minElapsedMs: Long = 5_000,
)
