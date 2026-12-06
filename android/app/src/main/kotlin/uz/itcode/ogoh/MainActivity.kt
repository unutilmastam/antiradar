package uz.itcode.ogoh

import android.app.ActivityManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch
import uz.itcode.ogoh.core.datastore.AppSettings
import uz.itcode.ogoh.core.datastore.SettingsRepository
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme
import uz.itcode.ogoh.core.location.LocationRepository
import uz.itcode.ogoh.core.model.DriveState
import uz.itcode.ogoh.data.cameras.CameraRepository
import uz.itcode.ogoh.data.cameras.CameraSyncWorker
import uz.itcode.ogoh.feature.drive.DriveActions
import uz.itcode.ogoh.feature.drive.DriveScreen
import uz.itcode.ogoh.feature.drive.DriveUi
import uz.itcode.ogoh.feature.map.Map3dPolicy
import uz.itcode.ogoh.feature.map.MapScreen
import uz.itcode.ogoh.feature.map.MapUi
import uz.itcode.ogoh.feature.onboarding.OnboardingScreen
import uz.itcode.ogoh.hw.laser.LaserClient
import uz.itcode.ogoh.service.drive.DriveService
import uz.itcode.ogoh.service.drive.DriveSession
import uz.itcode.ogoh.service.drive.FieldLog
import uz.itcode.ogoh.service.drive.overlay.AppVisibility

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var settings: SettingsRepository

    @Inject lateinit var location: LocationRepository

    @Inject lateinit var session: DriveSession

    @Inject lateinit var cameras: CameraRepository

    @Inject lateinit var appVisibility: AppVisibility

    @Inject lateinit var laserClient: LaserClient

    @Inject lateinit var updater: AppUpdater

    @Inject lateinit var fieldLog: FieldLog

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            OgohTheme {
                AppContent()
            }
        }
    }

    /** The overlay hides while an OGOH screen is visible (07 §4). */
    override fun onStart() {
        super.onStart()
        appVisibility.set(true)
    }

    override fun onStop() {
        appVisibility.set(false)
        super.onStop()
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
            else -> Drive(loaded)
        }
    }

    @Composable
    private fun Drive(settings: AppSettings) {
        LaunchedEffect(Unit) {
            startDriveService()
            // Head units without Play learn about updates here; the driver installs from Settings.
            updater.check()
        }
        KeepScreenOn()
        val state by session.state.collectAsState()
        var screen by rememberSaveable { mutableStateOf(Screen.DRIVE) }
        val report = remember { ReportState() }
        val scope = rememberCoroutineScope()
        val packs = remember { PacksController(applicationContext, cameras, scope) }
        val module = remember { ModuleController(applicationContext, laserClient, scope) }
        val actions = remember {
            DriveActions(
                onToggleMute = session::toggleMute,
                onRetrySync = { CameraSyncWorker.schedule(applicationContext) },
                onOpenMap = { screen = Screen.MAP },
                onOpenSettings = { screen = Screen.SETTINGS },
                // Position, heading and speed are taken at the tap, not when a tile is chosen.
                onReport = { session.state.value.location.fix?.let(report::open) },
                onVerify = session::answerVerify,
            )
        }
        Box(Modifier.fillMaxSize().background(OgohTheme.colors.bgBase).safeDrawingPadding()) {
            when (screen) {
                Screen.DRIVE -> {
                    DriveScreen(DriveUi.from(state), actions)
                    ReportHost(report, session)
                }
                Screen.MAP -> {
                    BackHandler { screen = Screen.DRIVE }
                    DriveMap(state, settings) { screen = Screen.DRIVE }
                }
                Screen.MODULE -> ModuleHost(module, laserClient) { screen = Screen.SETTINGS }
                else -> SettingsHost(
                    screen = screen,
                    navigate = { screen = it },
                    settings = settings,
                    store = this@MainActivity.settings,
                    cameras = cameras,
                    packs = packs,
                    position = state.location.fix?.point,
                    moduleConnected = DriveUi.from(state).moduleConnected,
                    updater = updater,
                    fieldLog = fieldLog,
                )
            }
        }
    }

    @Composable
    private fun DriveMap(state: DriveState, settings: AppSettings, onBack: () -> Unit) {
        val index by cameras.index.collectAsState()
        val headUnit = OgohTheme.profile.isHeadUnit
        val threeD = remember(settings.map3d, headUnit) {
            val memory = getSystemService(ActivityManager::class.java)
            Map3dPolicy.enabled(
                setting = settings.map3d,
                isHeadUnit = headUnit,
                is64Bit = Build.SUPPORTED_64_BIT_ABIS.isNotEmpty(),
                isLowRam = memory?.isLowRamDevice ?: false,
            )
        }
        val fix = state.location.fix
        val ui = MapUi(
            cameras = index.all,
            camerasVersion = index.version,
            position = fix?.point,
            headingDeg = fix?.headingDeg,
            speedKmh = fix?.speedKmh ?: 0.0,
        )
        MapScreen(ui, threeD, onBack, onVote = session::voteOnObject)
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
