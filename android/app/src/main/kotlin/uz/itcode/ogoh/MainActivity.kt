package uz.itcode.ogoh

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch
import uz.itcode.ogoh.core.datastore.AppSettings
import uz.itcode.ogoh.core.datastore.SettingsRepository
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme
import uz.itcode.ogoh.core.location.LocationRepository
import uz.itcode.ogoh.data.cameras.CameraSyncWorker
import uz.itcode.ogoh.feature.drive.DriveActions
import uz.itcode.ogoh.feature.drive.DriveScreen
import uz.itcode.ogoh.feature.drive.DriveUi
import uz.itcode.ogoh.feature.onboarding.OnboardingScreen
import uz.itcode.ogoh.service.drive.DriveService
import uz.itcode.ogoh.service.drive.DriveSession

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var settings: SettingsRepository

    @Inject lateinit var location: LocationRepository

    @Inject lateinit var session: DriveSession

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
            else -> Drive()
        }
    }

    @Composable
    private fun Drive() {
        LaunchedEffect(Unit) { startDriveService() }
        KeepScreenOn()
        val state by session.state.collectAsState()
        val actions = remember {
            DriveActions(
                onToggleMute = session::toggleMute,
                onRetrySync = { CameraSyncWorker.schedule(applicationContext) },
            )
        }
        Box(Modifier.fillMaxSize().background(OgohTheme.colors.bgBase).safeDrawingPadding()) {
            DriveScreen(DriveUi.from(state), actions)
        }
    }

    /** The drive screen keeps the display on (07 §1.2); a setting for it comes in Phase 7. */
    @Composable
    private fun KeepScreenOn() {
        val view = LocalView.current
        DisposableEffect(view) {
            view.keepScreenOn = true
            onDispose { view.keepScreenOn = false }
        }
    }

    /** Opening the app starts drive mode (01 §2.5). Without location there is nothing to run. */
    private fun startDriveService() {
        if (location.hasPermission) DriveService.start(this)
    }
}
