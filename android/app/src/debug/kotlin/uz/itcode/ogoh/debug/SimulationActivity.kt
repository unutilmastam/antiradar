package uz.itcode.ogoh.debug

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import uz.itcode.ogoh.MainActivity
import uz.itcode.ogoh.R
import uz.itcode.ogoh.core.designsystem.component.OgohButton
import uz.itcode.ogoh.core.designsystem.component.OgohButtonSize
import uz.itcode.ogoh.core.designsystem.component.OgohButtonVariant
import uz.itcode.ogoh.core.designsystem.component.OgohSectionHeader
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme
import uz.itcode.ogoh.core.location.LocationRepository
import uz.itcode.ogoh.service.drive.DriveService
import uz.itcode.ogoh.service.drive.DriveSession
import uz.itcode.ogoh.service.drive.simulation.Scenario

/**
 * Debug builds only: plays the GPX routes of `tools/routes` (bundled as assets) at 1× or 4× through the real
 * pipeline, with each route's own cameras (docs/11-quality.md §2), then opens the drive screen.
 */
@AndroidEntryPoint
class SimulationActivity : ComponentActivity() {
    @Inject lateinit var session: DriveSession

    @Inject lateinit var location: LocationRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val routes = assets.list("").orEmpty().filter { it.endsWith(".gpx") }.map { it.removeSuffix(".gpx") }.sorted()
        setContent {
            OgohTheme { SimulationScreen(routes) }
        }
    }

    @Composable
    private fun SimulationScreen(routes: List<String>) {
        val scope = rememberCoroutineScope()
        var message by remember { mutableStateOf<String?>(null) }
        val notRunning = stringResource(R.string.debug_sim_not_running)
        val noPermission = stringResource(R.string.debug_sim_no_permission)
        val dimens = OgohTheme.dimens
        Column(
            Modifier
                .fillMaxSize()
                .background(OgohTheme.colors.bgBase)
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(dimens.screenEdge),
            verticalArrangement = Arrangement.spacedBy(dimens.itemGap),
        ) {
            OgohSectionHeader(stringResource(R.string.debug_simulation_label))
            message?.let {
                BasicText(it, style = OgohTheme.type.body.copy(color = OgohTheme.colors.caution))
            }
            routes.forEach { name ->
                RouteRow(name) { factor ->
                    if (!location.hasPermission) {
                        message = noPermission
                    } else {
                        scope.launch { message = if (play(name, factor)) null else notRunning }
                    }
                }
            }
            OgohButton(
                stringResource(R.string.debug_sim_stop),
                onClick = session::stopSimulation,
                variant = OgohButtonVariant.Secondary,
            )
        }
    }

    @Composable
    private fun RouteRow(name: String, onPlay: (Int) -> Unit) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OgohTheme.dimens.touchGap),
        ) {
            BasicText(
                name,
                style = OgohTheme.type.body.copy(color = OgohTheme.colors.textPrimary),
                modifier = Modifier.weight(1f),
            )
            SPEEDS.forEach { factor ->
                OgohButton(
                    stringResource(R.string.debug_sim_speed, factor),
                    onClick = { onPlay(factor) },
                    variant = OgohButtonVariant.Secondary,
                    size = OgohButtonSize.Small,
                )
            }
        }
    }

    /** Starts drive mode if needed, waits for its pipeline, then starts the replay. */
    private suspend fun play(name: String, factor: Int): Boolean {
        val scenario = Scenario.load(name, assets.open("$name.gpx"), assets.open("$name.cameras.json"))
        DriveService.start(this)
        repeat(START_ATTEMPTS) {
            if (session.simulate(scenario, factor)) {
                startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return true
            }
            delay(START_POLL_MS)
        }
        return false
    }

    private companion object {
        val SPEEDS = listOf(1, 4)
        const val START_ATTEMPTS = 30
        const val START_POLL_MS = 100L
    }
}
