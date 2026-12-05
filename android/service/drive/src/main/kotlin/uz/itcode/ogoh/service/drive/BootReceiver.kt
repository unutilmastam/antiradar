package uz.itcode.ogoh.service.drive

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import timber.log.Timber
import uz.itcode.ogoh.core.datastore.SettingsRepository

/** Starts [DriveService] when the head unit boots or the app is updated (01 §2.6). */
@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {
    @Inject lateinit var settings: SettingsRepository

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val current = settings.current()
                val start = AutoStartPolicy.shouldStart(
                    action = intent.action,
                    autostartEnabled = current.autostart,
                    onboardingDone = current.onboardingDone,
                    hasLocation = context.granted(Manifest.permission.ACCESS_FINE_LOCATION),
                    hasBackgroundLocation = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                        context.granted(Manifest.permission.ACCESS_BACKGROUND_LOCATION),
                )
                Timber.i("Boot broadcast %s: start=%s", intent.action, start)
                if (start) DriveService.start(context)
            } finally {
                pending.finish()
            }
        }
    }

    private fun Context.granted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
}
