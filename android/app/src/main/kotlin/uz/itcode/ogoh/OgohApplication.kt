package uz.itcode.ogoh

import android.app.Application
import android.content.Context
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.acra.ACRA
import org.acra.ReportField
import org.acra.config.httpSender
import org.acra.data.StringFormat
import org.acra.ktx.initAcra
import org.acra.sender.HttpSender
import timber.log.Timber
import uz.itcode.ogoh.data.cameras.CameraRepository
import uz.itcode.ogoh.data.cameras.CameraSyncWorker
import uz.itcode.ogoh.data.reports.OutboxWorker

@HiltAndroidApp
class OgohApplication : Application() {
    @Inject lateinit var cameras: CameraRepository

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Crash reports to our own server (01 §2.4, 04 §3.9): only the fields the privacy page lists. */
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        initAcra {
            buildConfigClass = BuildConfig::class.java
            reportFormat = StringFormat.JSON
            reportContent = listOf(
                ReportField.REPORT_ID,
                ReportField.APP_VERSION_CODE,
                ReportField.APP_VERSION_NAME,
                ReportField.ANDROID_VERSION,
                ReportField.BRAND,
                ReportField.PHONE_MODEL,
                ReportField.STACK_TRACE,
                ReportField.USER_CRASH_DATE,
            )
            httpSender {
                uri = BuildConfig.API_BASE_URL + "v1/crash"
                httpMethod = HttpSender.Method.POST
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        // ACRA sends from its own process: nothing of the app runs there.
        if (ACRA.isACRASenderServiceProcess()) return
        if (BuildConfig.DEBUG) Timber.plant(Timber.DebugTree())
        // Offline first: the index comes from Room before any network (05 §2).
        appScope.launch { cameras.restore() }
        CameraSyncWorker.schedule(this)
        // Reports and votes left unsent by an earlier run.
        OutboxWorker.schedule(this)
    }
}
