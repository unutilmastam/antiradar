package uz.itcode.ogoh.feature.onboarding

/** Pure step logic of onboarding (07 §10). The screen only renders it. */
object OnboardingFlow {
    private const val SDK_BACKGROUND_LOCATION = 29
    private const val SDK_POST_NOTIFICATIONS = 33

    /** Steps that exist on this Android version. */
    fun steps(sdkInt: Int): List<OnboardingStep> = OnboardingStep.entries.filter {
        when (it) {
            OnboardingStep.BACKGROUND_LOCATION -> sdkInt >= SDK_BACKGROUND_LOCATION
            OnboardingStep.NOTIFICATIONS -> sdkInt >= SDK_POST_NOTIFICATIONS
            else -> true
        }
    }

    /**
     * Index of the first step at or after [from] that still needs the user, or `null` when
     * onboarding is finished. Granted steps are skipped. Background location is skipped while
     * fine location is missing: Android ignores that request then. [OnboardingStep.BATTERY] is
     * always shown, because it also carries the telemetry consent.
     */
    fun next(steps: List<OnboardingStep>, from: Int, granted: Set<OnboardingStep>): Int? {
        for (i in from until steps.size) {
            val step = steps[i]
            val skip = when (step) {
                OnboardingStep.BATTERY -> false
                OnboardingStep.BACKGROUND_LOCATION ->
                    step in granted || OnboardingStep.FINE_LOCATION !in granted
                else -> step in granted
            }
            if (!skip) return i
        }
        return null
    }
}
