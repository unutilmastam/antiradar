package uz.itcode.ogoh.feature.report

import uz.itcode.ogoh.core.model.CameraType

/** Steps of the report sheet (07 §5): the 2×2 main tiles, then "Boshqa kamera" subtypes. */
enum class ReportStep { MAIN, OTHER }

/** What a tap or the timeout means. Pure, so the rules are tested without UI. */
object ReportChoices {
    const val TIMEOUT_MS = 8_000L

    /** Below this the driver is stopped and can read a second step (07 §5). */
    const val OTHER_STEP_MAX_KMH = 5.0

    /** `null` = "Boshqa kamera". */
    val Main: List<CameraType?> = listOf(CameraType.MOBILE_RADAR, CameraType.SPEED_FIXED, CameraType.POLICE_POST, null)

    val Other: List<CameraType> =
        listOf(CameraType.RED_LIGHT, CameraType.LANE, CameraType.STOP_LINE, CameraType.AVG_START)

    sealed interface Outcome {
        data class Send(val type: CameraType) : Outcome

        data object OpenOther : Outcome
    }

    fun pick(step: ReportStep, index: Int, speedKmh: Double): Outcome = when (step) {
        ReportStep.MAIN -> Main[index]?.let { Outcome.Send(it) }
            ?: if (speedKmh < OTHER_STEP_MAX_KMH) Outcome.OpenOther else Outcome.Send(CameraType.SPEED_FIXED)
        ReportStep.OTHER -> Outcome.Send(Other[index])
    }

    /**
     * No choice in 8 s. Main step: a mobile radar, the type most needed while moving and
     * harmless if wrong (temporary). Subtype step: the driver already said "a fixed camera".
     */
    fun timeout(step: ReportStep): CameraType = when (step) {
        ReportStep.MAIN -> CameraType.MOBILE_RADAR
        ReportStep.OTHER -> CameraType.SPEED_FIXED
    }
}
