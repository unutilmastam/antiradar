package uz.itcode.ogoh.service.drive

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.util.Locale
import uz.itcode.ogoh.core.audio.PhraseComposer
import uz.itcode.ogoh.core.audio.text

/** Foreground notification (07 §11): silent channel, status text, "To'xtatish" action. */
internal class DriveNotification(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.drive_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }
        manager?.createNotificationChannel(channel)
    }

    fun build(line: DriveStatusLine): Notification {
        val stop = PendingIntent.getService(
            context,
            REQUEST_STOP,
            Intent(context, DriveService::class.java).setAction(DriveService.ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
            PendingIntent.getActivity(
                context,
                REQUEST_OPEN,
                it,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_ogoh)
            .setContentTitle(context.getString(R.string.drive_notification_title))
            .setContentText(text(line))
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, context.getString(R.string.drive_action_stop), stop)
            .build()
    }

    fun update(line: DriveStatusLine) {
        // Without the permission (Android 13+) the service keeps running; only the text is not updated.
        val allowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (allowed) manager?.notify(NOTIFICATION_ID, build(line))
    }

    private fun text(line: DriveStatusLine): String = when (line) {
        is DriveStatusLine.Ahead -> context.getString(
            R.string.drive_status_ahead,
            PhraseComposer.typePhrase(line.type).text(context).orEmpty(),
            distance(line.distanceM),
        )
        is DriveStatusLine.Speed -> context.getString(R.string.drive_status_speed, line.kmh)
        DriveStatusLine.Searching -> context.getString(R.string.drive_status_searching)
        DriveStatusLine.Weak -> context.getString(R.string.drive_status_weak)
        DriveStatusLine.Lost -> context.getString(R.string.drive_status_lost)
    }

    companion object {
        const val CHANNEL_ID = "drive"
        const val NOTIFICATION_ID = 1
        private const val REQUEST_STOP = 1
        private const val REQUEST_OPEN = 2
        private const val METERS_PER_KM = 1000
    }

    /** "420 m" below 1 km, "1.2 km" above (07 §1.3). */
    private fun distance(meters: Int): String = if (meters < METERS_PER_KM) {
        context.getString(R.string.drive_distance_m, meters)
    } else {
        context.getString(
            R.string.drive_distance_km,
            String.format(Locale.US, "%.1f", meters / METERS_PER_KM.toDouble()),
        )
    }
}
