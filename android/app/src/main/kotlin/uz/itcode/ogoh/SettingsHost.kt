package uz.itcode.ogoh

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import uz.itcode.ogoh.core.datastore.AppSettings
import uz.itcode.ogoh.core.datastore.SettingsRepository
import uz.itcode.ogoh.core.model.GeoPoint
import uz.itcode.ogoh.data.cameras.CameraRepository
import uz.itcode.ogoh.feature.settings.AppUpdateUi
import uz.itcode.ogoh.feature.settings.AppVersionRow
import uz.itcode.ogoh.feature.settings.PacksActions
import uz.itcode.ogoh.feature.settings.PacksScreen
import uz.itcode.ogoh.feature.settings.PacksUi
import uz.itcode.ogoh.feature.settings.SettingsActions
import uz.itcode.ogoh.feature.settings.SettingsScreen
import uz.itcode.ogoh.feature.settings.SettingsUi
import uz.itcode.ogoh.service.drive.FieldLog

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
    updater: AppUpdater,
    fieldLog: FieldLog,
) {
    val installed by cameras.packs.collectAsState()
    val update by updater.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    when (screen) {
        Screen.SETTINGS -> {
            BackHandler { navigate(Screen.DRIVE) }
            // Re-read on each visit and when logging is switched: a drive may have added a file.
            val logFiles = remember(settings.fieldLog) { fieldLog.files().size }
            SettingsScreen(
                SettingsUi(
                    packs = installed.map { it.code },
                    telemetry = settings.telemetry,
                    verifyPrompts = settings.verifyPrompts,
                    moduleConnected = moduleConnected,
                    app = AppVersionRow(BuildConfig.VERSION_NAME, update.toUi()),
                    fieldLog = settings.fieldLog,
                    fieldLogFiles = logFiles,
                ),
                SettingsActions(
                    onBack = { navigate(Screen.DRIVE) },
                    onOpenPacks = { navigate(Screen.PACKS) },
                    onOpenModule = { navigate(Screen.MODULE) },
                    onTelemetry = { scope.launch { store.setTelemetry(it) } },
                    onVerifyPrompts = { scope.launch { store.setVerifyPrompts(it) } },
                    onCheckUpdate = { scope.launch { updater.check() } },
                    onInstallUpdate = {
                        val release = when (val state = update) {
                            is UpdateState.Available -> state.release
                            is UpdateState.Failed -> state.release
                            else -> null
                        }
                        release?.let { scope.launch { updater.install(it) } }
                    },
                    onOpenPrivacy = {
                        val uri = Uri.parse(BuildConfig.API_BASE_URL + "privacy")
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                    },
                    onFieldLog = { scope.launch { store.setFieldLog(it) } },
                    onShareFieldLog = { shareFieldLogs(context, fieldLog.files()) },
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

private fun UpdateState.toUi(): AppUpdateUi = when (this) {
    UpdateState.Unknown -> AppUpdateUi.Unknown
    UpdateState.Current -> AppUpdateUi.Current
    is UpdateState.Available -> AppUpdateUi.Available(release.versionName)
    is UpdateState.Downloading -> AppUpdateUi.Downloading((progress * PERCENT).roundToInt())
    UpdateState.Installing -> AppUpdateUi.Installing
    is UpdateState.Failed -> AppUpdateUi.Failed
}

private const val PERCENT = 100
