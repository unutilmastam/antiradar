package uz.itcode.ogoh.feature.onboarding

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import uz.itcode.ogoh.feature.onboarding.OnboardingStep.BACKGROUND_LOCATION
import uz.itcode.ogoh.feature.onboarding.OnboardingStep.BATTERY
import uz.itcode.ogoh.feature.onboarding.OnboardingStep.FINE_LOCATION
import uz.itcode.ogoh.feature.onboarding.OnboardingStep.NOTIFICATIONS
import uz.itcode.ogoh.feature.onboarding.OnboardingStep.OVERLAY

class OnboardingFlowTest {
    private val all = OnboardingFlow.steps(35)

    @Test
    fun `steps depend on the Android version`() {
        assertEquals(listOf(FINE_LOCATION, BACKGROUND_LOCATION, NOTIFICATIONS, OVERLAY, BATTERY), all)
        assertEquals(listOf(FINE_LOCATION, BACKGROUND_LOCATION, OVERLAY, BATTERY), OnboardingFlow.steps(29))
        assertEquals(listOf(FINE_LOCATION, OVERLAY, BATTERY), OnboardingFlow.steps(23))
    }

    @Test
    fun `fresh install starts at step one`() {
        assertEquals(0, OnboardingFlow.next(all, 0, emptySet()))
    }

    @Test
    fun `granted steps are skipped`() {
        val granted = setOf(FINE_LOCATION, BACKGROUND_LOCATION, NOTIFICATIONS)
        assertEquals(all.indexOf(OVERLAY), OnboardingFlow.next(all, 0, granted))
    }

    @Test
    fun `background location is skipped without fine location`() {
        assertEquals(all.indexOf(NOTIFICATIONS), OnboardingFlow.next(all, 1, emptySet()))
        assertEquals(all.indexOf(BACKGROUND_LOCATION), OnboardingFlow.next(all, 1, setOf(FINE_LOCATION)))
    }

    @Test
    fun `battery step is always shown and ends the flow`() {
        val everything = OnboardingStep.entries.toSet()
        assertEquals(all.indexOf(BATTERY), OnboardingFlow.next(all, 0, everything))
        assertNull(OnboardingFlow.next(all, all.size, everything))
    }
}
