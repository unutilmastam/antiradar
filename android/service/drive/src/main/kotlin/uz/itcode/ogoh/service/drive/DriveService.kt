package uz.itcode.ogoh.service.drive

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import timber.log.Timber
import uz.itcode.ogoh.core.location.LocationRepository
import uz.itcode.ogoh.hw.laser.LaserClient
import uz.itcode.ogoh.hw.laser.LaserLink
import uz.itcode.ogoh.hw.laser.LaserPermissions
import uz.itcode.ogoh.service.drive.overlay.OverlayController

/**
 * Drive mode foreground service (01 §2.5). Owns the GPS and the alert pipeline ([DriveSession]);
 * screens observe [DriveSession.state]. Type `location`, plus `connectedDevice` with a laser module.
 */
@AndroidEntryPoint
class DriveService : Service() {
    @Inject lateinit var location: LocationRepository

    @Inject lateinit var session: DriveSession

    @Inject lateinit var overlay: OverlayController

    @Inject lateinit var laserClient: LaserClient

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var notification: DriveNotification
    private var statusJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        notification = DriveNotification(this).also { it.createChannel() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val stopRequested = intent?.action == ACTION_STOP
        if (stopRequested) Timber.i("Drive service stopped by user")
        if (stopRequested || !enterForeground()) {
            stopEverything()
            return START_NOT_STICKY
        }
        location.start(scope)
        session.run(scope)
        overlay.start(scope)
        if (statusJob?.isActive != true) statusJob = scope.launch { updateStatusLoop() }
        return START_STICKY
    }

    private fun enterForeground(): Boolean {
        if (!location.hasPermission) {
            Timber.w("Drive service: no location permission")
            return false
        }
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION or bleType()
        } else {
            0
        }
        return try {
            ServiceCompat.startForeground(
                this,
                DriveNotification.NOTIFICATION_ID,
                notification.build(DriveStatusLine.from(session.state.value)),
                type,
            )
            true
        } catch (e: SecurityException) {
            // Android 14+: background start without background-location access.
            Timber.w(e, "Drive service: startForeground refused")
            false
        } catch (e: IllegalStateException) {
            // Android 12+: ForegroundServiceStartNotAllowedException.
            Timber.w(e, "Drive service: startForeground not allowed")
            false
        }
    }

    /** `connectedDevice` only with a paired module and BLE permission; Android 14 checks both. */
    private fun bleType(): Int {
        val paired = laserClient.link.value != LaserLink.Unpaired
        return if (paired &&
            LaserPermissions.canConnect(this)
        ) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
        } else {
            0
        }
    }

    /** Re-reads the state every 2 s, so the notification changes at most that often (07 §11). */
    private suspend fun updateStatusLoop() {
        var shown: DriveStatusLine? = null
        while (scope.isActive) {
            val line = DriveStatusLine.from(session.state.value)
            if (line != shown) {
                notification.update(line)
                shown = line
            }
            delay(NOTIFICATION_INTERVAL_MS)
        }
    }

    private fun stopEverything() {
        statusJob?.cancel()
        overlay.stop()
        session.stop()
        location.stop()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        overlay.stop()
        session.stop()
        location.stop()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_STOP = "uz.itcode.ogoh.action.STOP_DRIVE"
        private const val NOTIFICATION_INTERVAL_MS = 2_000L

        /** Callers check location permission first: a started service must enter the foreground. */
        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, DriveService::class.java))
            } catch (e: IllegalStateException) {
                Timber.w(e, "Drive service: start not allowed")
            }
        }
    }
}
