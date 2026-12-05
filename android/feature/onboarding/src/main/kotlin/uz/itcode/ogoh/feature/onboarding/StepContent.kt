package uz.itcode.ogoh.feature.onboarding

import androidx.annotation.StringRes
import uz.itcode.ogoh.core.designsystem.icon.OgohIcon

internal data class StepContent(val icon: OgohIcon, @StringRes val title: Int, @StringRes val body: Int)

internal val OnboardingStep.content: StepContent
    get() = when (this) {
        OnboardingStep.FINE_LOCATION ->
            StepContent(OgohIcon.MapPin, R.string.onb_location_title, R.string.onb_location_body)
        OnboardingStep.BACKGROUND_LOCATION ->
            StepContent(OgohIcon.LocateFixed, R.string.onb_background_title, R.string.onb_background_body)
        OnboardingStep.NOTIFICATIONS ->
            StepContent(OgohIcon.Bell, R.string.onb_notifications_title, R.string.onb_notifications_body)
        OnboardingStep.OVERLAY ->
            StepContent(OgohIcon.Layers, R.string.onb_overlay_title, R.string.onb_overlay_body)
        OnboardingStep.BATTERY ->
            StepContent(OgohIcon.Battery, R.string.onb_battery_title, R.string.onb_battery_body)
    }
