package uz.itcode.ogoh.feature.onboarding

import android.content.ActivityNotFoundException
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext

/**
 * Permission onboarding (07 §10): one screen per step, no welcome screen. Calls [onFinished]
 * after the last step; "Keyinroq" moves on without the permission.
 */
@Composable
fun OnboardingScreen(
    telemetry: Boolean,
    onTelemetryChange: (Boolean) -> Unit,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val steps = remember { OnboardingFlow.steps(Build.VERSION.SDK_INT) }
    var index by rememberSaveable {
        mutableIntStateOf(OnboardingFlow.next(steps, 0, context.grantedSteps()) ?: steps.lastIndex)
    }

    fun advance() {
        val next = OnboardingFlow.next(steps, index + 1, context.grantedSteps())
        if (next == null) onFinished() else index = next
    }

    // Results are re-checked against the system, so "deny" and "allow" both just move on.
    val runtime = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        advance()
    }
    val screen = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        advance()
    }

    val step = steps[index]
    val granted = context.isGranted(step)
    OnboardingStepPage(
        step = step,
        position = index + 1,
        total = steps.size,
        granted = granted,
        telemetry = telemetry.takeIf { step == OnboardingStep.BATTERY },
        onTelemetryChange = onTelemetryChange,
        onAllow = {
            if (granted) {
                advance()
            } else {
                try {
                    when (val request = context.requestFor(step)) {
                        is StepRequest.Runtime -> runtime.launch(request.permissions)
                        is StepRequest.Screen -> screen.launch(request.intent)
                    }
                } catch (_: ActivityNotFoundException) {
                    // Some head units have no such settings screen.
                    advance()
                }
            }
        },
        onLater = ::advance,
        modifier = modifier,
    )
}
