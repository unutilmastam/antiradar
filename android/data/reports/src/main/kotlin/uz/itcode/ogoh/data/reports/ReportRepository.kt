package uz.itcode.ogoh.data.reports

import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import uz.itcode.ogoh.core.database.OutboxDao
import uz.itcode.ogoh.core.database.OutboxEntity
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.core.model.Fix
import uz.itcode.ogoh.core.model.GeoPoint
import uz.itcode.ogoh.core.network.ServerClock

/** Starts a send round after a delay; WorkManager in the app. */
fun interface OutboxScheduler {
    fun schedule(delayMs: Long)
}

/**
 * Queues reports and votes. Nothing here needs a network: entries wait in Room until
 * [OutboxWorker] delivers them, so a report made offline goes out when the internet returns.
 */
@Singleton
class ReportRepository @Inject constructor(
    private val outbox: OutboxDao,
    private val scheduler: OutboxScheduler,
    private val clock: ServerClock,
) {
    /**
     * Queues a report taken at [fix] (position, heading and speed at the moment of the tap).
     * It is sent after [UNDO_WINDOW_MS] unless [undo] removes it first.
     *
     * @return client id for [undo]
     */
    suspend fun report(type: CameraType, fix: Fix, source: ReportSource): String {
        val clientId = UUID.randomUUID().toString()
        val json = OutboxPayloads.report(clientId, type, fix, clock.nowSeconds(), source)
        outbox.insert(OutboxEntity(clientId, OutboxPayloads.KIND_REPORT, json, System.currentTimeMillis()))
        scheduler.schedule(UNDO_WINDOW_MS + UNDO_MARGIN_MS)
        return clientId
    }

    /** @return true if the report was still queued and is now cancelled. */
    suspend fun undo(clientId: String): Boolean = outbox.delete(clientId) > 0

    /** Queues a "Ha" ([yes]) or "Yo'q" vote cast at [at]. */
    suspend fun vote(target: VoteTarget, objectId: Int, yes: Boolean, at: GeoPoint) {
        val clientId = UUID.randomUUID().toString()
        val json = OutboxPayloads.vote(clientId, target, objectId, yes, at, clock.nowSeconds())
        outbox.insert(OutboxEntity(clientId, OutboxPayloads.KIND_VOTE, json, System.currentTimeMillis()))
        scheduler.schedule(0)
    }

    companion object {
        /** "Yuborildi · Bekor qilish" stays this long (07 §5). */
        const val UNDO_WINDOW_MS = 5_000L
        private const val UNDO_MARGIN_MS = 1_000L
    }
}
