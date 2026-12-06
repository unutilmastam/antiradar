package uz.itcode.ogoh

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import uz.itcode.ogoh.feature.module.ModuleActions
import uz.itcode.ogoh.feature.module.ModuleScreen
import uz.itcode.ogoh.hw.laser.LaserClient
import uz.itcode.ogoh.hw.laser.LaserPermissions
import uz.itcode.ogoh.hw.laser.ModuleCommand

/** "Laser modul" (07 §9): the BLE permission request and the firmware file picker live here. */
@Composable
internal fun ModuleHost(controller: ModuleController, client: LaserClient, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    DisposableEffect(controller) {
        controller.open()
        onDispose { controller.close() }
    }
    val link by client.link.collectAsState()
    val found by client.scanner.found.collectAsState()
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        controller.refresh()
    }
    // ESP32 images have no registered MIME type; the file is checked after picking.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(controller::install)
    }
    ModuleScreen(
        controller.ui(link, found),
        ModuleActions(
            onBack = onBack,
            onGrant = { permissions.launch(LaserPermissions.required) },
            onSearch = controller::search,
            onPair = controller::pair,
            onSensitivity = controller::setSensitivity,
            onUpdate = { picker.launch(arrayOf("application/octet-stream", "*/*")) },
            onTest = { controller.command(ModuleCommand.TEST) },
            onForget = controller::forget,
            onVersionTap = controller::versionTap,
            onLearning = { controller.command(if (it) ModuleCommand.LEARN_ON else ModuleCommand.LEARN_OFF) },
        ),
    )
}
