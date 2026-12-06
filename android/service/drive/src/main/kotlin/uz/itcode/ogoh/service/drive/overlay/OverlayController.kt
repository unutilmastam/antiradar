package uz.itcode.ogoh.service.drive.overlay

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import timber.log.Timber
import uz.itcode.ogoh.core.datastore.OverlayPosition
import uz.itcode.ogoh.core.datastore.SettingsRepository
import uz.itcode.ogoh.service.drive.DriveSession
import uz.itcode.ogoh.service.drive.R

/**
 * Panel over the navigator while drive mode runs (07 §4). Shown when the setting is on, the
 * permission is granted and no OGOH screen is open; a long press hides it until the next start.
 */
@Singleton
class OverlayController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val session: DriveSession,
    private val settings: SettingsRepository,
    private val visibility: AppVisibility,
) {
    private val hiddenByUser = MutableStateFlow(false)
    private var job: Job? = null
    private var window: OverlayWindow? = null

    fun start(scope: CoroutineScope) {
        if (job?.isActive == true) return
        hiddenByUser.value = false
        job = scope.launch {
            combine(settings.settings.map { it.overlay }, visibility.foreground, hiddenByUser) { enabled, app, hidden ->
                OverlayModel.visible(enabled, Settings.canDrawOverlays(context), app, hidden)
            }.distinctUntilChanged().collect { show -> if (show) attach(scope) else detach() }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        detach()
    }

    private fun attach(scope: CoroutineScope) {
        if (window != null) return
        val created = OverlayWindow(context)
        val actions = Actions(scope)
        if (created.show { setContent { OverlayHost(created, session.state, actions) } }) window = created
    }

    private fun detach() {
        window?.hide()
        window = null
    }

    private inner class Actions(private val scope: CoroutineScope) : OverlayActions {
        override fun onOpenApp() {
            val intent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            try {
                context.startActivity(intent)
            } catch (e: IllegalStateException) {
                Timber.w(e, "Overlay: cannot open the app")
            }
        }

        override fun onHide() {
            hiddenByUser.value = true
            Toast.makeText(context, R.string.drive_overlay_hidden, Toast.LENGTH_SHORT).show()
        }

        override fun onVerify(yes: Boolean) = session.answerVerify(yes)

        override suspend fun load(landscape: Boolean): OverlayPosition = settings.overlayPosition(landscape)

        override suspend fun save(landscape: Boolean, position: OverlayPosition) {
            settings.setOverlayPosition(landscape, position)
        }
    }
}
