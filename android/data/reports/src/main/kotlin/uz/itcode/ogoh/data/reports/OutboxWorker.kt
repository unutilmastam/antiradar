package uz.itcode.ogoh.data.reports

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit

/** Sends the outbox when a network is available; exponential backoff from 30 s (05 §2; WorkManager caps it at 5 h). */
class OutboxWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun outboxSender(): OutboxSender
    }

    override suspend fun doWork(): Result {
        val sender = EntryPointAccessors.fromApplication(applicationContext, Dependencies::class.java).outboxSender()
        return when (sender.run()) {
            OutboxSender.Outcome.DONE -> Result.success()
            OutboxSender.Outcome.RETRY -> Result.retry()
        }
    }

    companion object {
        private const val NAME = "outbox"
        private const val BACKOFF_SECONDS = 30L

        /**
         * Runs a send round after [delayMs] (the undo window of a report), after any round
         * already queued. Also called at app start for entries left from an earlier run.
         */
        fun schedule(context: Context, delayMs: Long = 0) {
            val request = OneTimeWorkRequestBuilder<OutboxWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_SECONDS, TimeUnit.SECONDS)
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
        }
    }
}
