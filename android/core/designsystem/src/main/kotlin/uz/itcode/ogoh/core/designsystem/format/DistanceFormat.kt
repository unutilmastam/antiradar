package uz.itcode.ogoh.core.designsystem.format

import kotlin.math.roundToInt

enum class DistanceUnit { Meters, Kilometers }

data class FormattedDistance(val value: String, val unit: DistanceUnit)

private const val KM = 1000
private const val SHORT_RANGE_M = 100
private const val SHORT_STEP_M = 5
private const val STEP_M = 10
private const val KM_DECIMALS_FACTOR = 10.0

/**
 * Distance text for AlertCard and lists (07 §1.3): meters rounded to 10 m (5 m below 100 m);
 * from 1000 m on, kilometers with one decimal ("1.2").
 */
fun formatDistance(meters: Int): FormattedDistance {
    val m = meters.coerceAtLeast(0)
    val step = if (m < SHORT_RANGE_M) SHORT_STEP_M else STEP_M
    val rounded = ((m.toDouble() / step).roundToInt()) * step
    if (rounded < KM) return FormattedDistance(rounded.toString(), DistanceUnit.Meters)
    val tenths = (m / (KM / KM_DECIMALS_FACTOR)).roundToInt()
    val text = "${tenths / 10}.${tenths % 10}"
    return FormattedDistance(text, DistanceUnit.Kilometers)
}

/** "—" when speed is unknown (no GPS fix, 07 §1.5). */
fun formatSpeed(kmh: Int?): String = kmh?.coerceAtLeast(0)?.toString() ?: "—"

/** Tone of the average-speed value (07 §2). */
enum class AverageSpeedLevel { Normal, Near, Over }

private const val NEAR_LIMIT_FRACTION = 0.95

fun averageSpeedLevel(averageKmh: Int, limitKmh: Int?): AverageSpeedLevel = when {
    limitKmh == null || limitKmh <= 0 -> AverageSpeedLevel.Normal
    averageKmh > limitKmh -> AverageSpeedLevel.Over
    averageKmh >= limitKmh * NEAR_LIMIT_FRACTION -> AverageSpeedLevel.Near
    else -> AverageSpeedLevel.Normal
}
