package uz.itcode.ogoh.data.cameras

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.io.IOException
import java.util.concurrent.TimeUnit
import timber.log.Timber
import uz.itcode.ogoh.core.network.ApiException

/** Camera sync in the background: on app start and every 6 hours (01 §2.5 p.6). */
class CameraSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun cameraRepository(): CameraRepository
    }

    override suspend fun doWork(): Result {
        val repository = EntryPointAccessors.fromApplication(applicationContext, Dependencies::class.java)
            .cameraRepository()
        return try {
            repository.sync()
            Result.success()
        } catch (e: IOException) {
            Timber.i(e, "Camera sync: network unavailable")
            Result.retry()
        } catch (e: ApiException) {
            Timber.w(e, "Camera sync failed")
            if (e.status in SERVER_ERRORS || e.status == 0) Result.retry() else Result.failure()
        }
    }

    companion object {
        private const val PERIODIC = "camera-sync"
        private const val NOW = "camera-sync-now"
        private const val PERIOD_HOURS = 6L
        private const val BACKOFF_SECONDS = 30L
        private val SERVER_ERRORS = 500..599

        /** Sync now (app opened) and keep the 6-hour schedule. */
        fun schedule(context: Context) {
            val network = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            val workManager = WorkManager.getInstance(context)
            workManager.enqueueUniqueWork(
                NOW,
                ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<CameraSyncWorker>()
                    .setConstraints(network)
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_SECONDS, TimeUnit.SECONDS)
                    .build(),
            )
            workManager.enqueueUniquePeriodicWork(
                PERIODIC,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<CameraSyncWorker>(PERIOD_HOURS, TimeUnit.HOURS)
                    .setConstraints(network)
                    .build(),
            )
        }
    }
}
