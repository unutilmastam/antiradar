package uz.itcode.ogoh.feature.onboarding

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat

/** What the system says is granted right now. */
internal fun Context.grantedSteps(): Set<OnboardingStep> = OnboardingStep.entries.filterTo(mutableSetOf()) {
    isGranted(it)
}

internal fun Context.isGranted(step: OnboardingStep): Boolean = when (step) {
    OnboardingStep.FINE_LOCATION -> has(Manifest.permission.ACCESS_FINE_LOCATION)
    OnboardingStep.BACKGROUND_LOCATION ->
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && has(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
    OnboardingStep.NOTIFICATIONS ->
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && has(Manifest.permission.POST_NOTIFICATIONS)
    OnboardingStep.OVERLAY -> Settings.canDrawOverlays(this)
    OnboardingStep.BATTERY ->
        getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(packageName) == true
}

private fun Context.has(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

/** How a step is asked: a runtime permission dialog or a system settings screen. */
internal sealed interface StepRequest {
    data class Runtime(val permissions: Array<String>) : StepRequest {
        override fun equals(other: Any?): Boolean = other is Runtime && permissions.contentEquals(other.permissions)

        override fun hashCode(): Int = permissions.contentHashCode()
    }

    data class Screen(val intent: Intent) : StepRequest
}

// BatteryLife: needed on head units whose vendor kills background apps (01 §2.6); not a Play app.
@SuppressLint("BatteryLife")
internal fun Context.requestFor(step: OnboardingStep): StepRequest {
    val pkg = Uri.parse("package:$packageName")
    return when (step) {
        OnboardingStep.FINE_LOCATION -> StepRequest.Runtime(
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
        )
        OnboardingStep.BACKGROUND_LOCATION -> StepRequest.Runtime(
            arrayOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION),
        )
        OnboardingStep.NOTIFICATIONS -> StepRequest.Runtime(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
        OnboardingStep.OVERLAY -> StepRequest.Screen(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkg))
        OnboardingStep.BATTERY -> StepRequest.Screen(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg))
    }
}
