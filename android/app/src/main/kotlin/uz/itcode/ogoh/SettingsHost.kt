package uz.itcode.ogoh

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import uz.itcode.ogoh.core.datastore.AppSettings
import uz.itcode.ogoh.core.datastore.SettingsRepository
import uz.itcode.ogoh.core.model.GeoPoint
import uz.itcode.ogoh.data.cameras.CameraRepository
import uz.itcode.ogoh.feature.settings.PacksActions
import uz.itcode.ogoh.feature.settings.PacksScreen
import uz.itcode.ogoh.feature.settings.PacksUi
import uz.itcode.ogoh.feature.settings.SettingsActions
import uz.itcode.ogoh.feature.settings.SettingsScreen
import uz.itcode.ogoh.feature.settings.SettingsUi

@Composable
internal fun SettingsHost(
    screen: Screen,
    navigate: (Screen) -> Unit,
    settings: AppSettings,
    store: SettingsRepository,
    cameras: CameraRepository,
    packs: PacksController,
    position: GeoPoint?,
    moduleConnected: Boolean?,
) {
    val installed by cameras.packs.collectAsState()
    val scope = rememberCoroutineScope()
    when (screen) {
        Screen.SETTINGS -> {
            BackHandler { navigate(Screen.DRIVE) }
            SettingsScreen(
                SettingsUi(installed.map { it.code }, settings.telemetry, settings.verifyPrompts, moduleConnected),
                SettingsActions(
                    onBack = { navigate(Screen.DRIVE) },
                    onOpenPacks = { navigate(Screen.PACKS) },
                    onOpenModule = { navigate(Screen.MODULE) },
                    onTelemetry = { scope.launch { store.setTelemetry(it) } },
                    onVerifyPrompts = { scope.launch { store.setVerifyPrompts(it) } },
                ),
            )
        }
        Screen.PACKS -> {
            BackHandler { navigate(Screen.SETTINGS) }
            LaunchedEffect(Unit) { packs.open() }
            val rows = PacksUi.from(packs.catalog, installed, packs.busy, position)
            PacksScreen(
                PacksUi(rows, refreshing = packs.refreshing, offline = packs.offline),
                PacksActions(
                    onBack = { navigate(Screen.SETTINGS) },
                    onDownload = packs::download,
                    onRemove = packs::remove,
                    onUpdateAll = packs::updateAll,
                ),
            )
        }
        Screen.DRIVE, Screen.MAP, Screen.MODULE -> Unit
    }
}
