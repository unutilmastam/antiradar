package uz.itcode.ogoh

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import timber.log.Timber
import uz.itcode.ogoh.data.cameras.CameraRepository
import uz.itcode.ogoh.data.cameras.CameraSyncWorker
import uz.itcode.ogoh.data.reports.OutboxWorker

@HiltAndroidApp
class OgohApplication : Application() {
    @Inject lateinit var cameras: CameraRepository

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) Timber.plant(Timber.DebugTree())
        // Offline first: the index comes from Room before any network (05 §2).
        appScope.launch { cameras.restore() }
        CameraSyncWorker.schedule(this)
        // Reports and votes left unsent by an earlier run.
        OutboxWorker.schedule(this)
    }
}
