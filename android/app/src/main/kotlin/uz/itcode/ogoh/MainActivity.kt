package uz.itcode.ogoh

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch
import uz.itcode.ogoh.core.datastore.AppSettings
import uz.itcode.ogoh.core.datastore.SettingsRepository
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme
import uz.itcode.ogoh.core.location.LocationRepository
import uz.itcode.ogoh.data.cameras.CameraRepository
import uz.itcode.ogoh.feature.onboarding.OnboardingScreen
import uz.itcode.ogoh.service.drive.DriveService

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var settings: SettingsRepository

    @Inject lateinit var location: LocationRepository

    @Inject lateinit var cameras: CameraRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            OgohTheme {
                AppContent()
            }
        }
    }

    @Composable
    private fun AppContent() {
        val current: AppSettings? by settings.settings.collectAsState(initial = null)
        val scope = rememberCoroutineScope()
        val loaded = current
        when {
            // Settings load in a few ms; an empty frame avoids flashing onboarding.
            loaded == null -> Box(Modifier.fillMaxSize().background(OgohTheme.colors.bgBase))
            !loaded.onboardingDone -> OnboardingScreen(
                telemetry = loaded.telemetry,
                onTelemetryChange = { scope.launch { settings.setTelemetry(it) } },
                onFinished = { scope.launch { settings.setOnboardingDone(true) } },
            )
            else -> {
                LaunchedEffect(Unit) { startDriveService() }
                val state by location.state.collectAsState()
                val index by cameras.index.collectAsState()
                DrivePlaceholder(state, cameraCount = index.size, dataVersion = index.version)
            }
        }
    }

    /** Opening the app starts drive mode (01 §2.5). Without location there is nothing to run. */
    private fun startDriveService() {
        if (location.hasPermission) DriveService.start(this)
    }
}
