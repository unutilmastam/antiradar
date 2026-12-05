package uz.itcode.ogoh.data.reports

import java.io.IOException
import timber.log.Timber
import uz.itcode.ogoh.core.database.OutboxEntity
import uz.itcode.ogoh.core.network.ApiException
import uz.itcode.ogoh.core.network.SendResult

/** The queue as the sender sees it (Room in the app, a list in tests). */
interface OutboxStore {
    suspend fun oldest(limit: Int): List<OutboxEntity>

    suspend fun delete(clientId: String): Int

    suspend fun countAttempt(clientId: String)

    suspend fun deleteOlderThan(before: Long): Int
}

fun interface OutboxTransport {
    suspend fun send(path: String, json: String): SendResult
}

/**
 * Sends queued reports and votes oldest first (05 §2). Stops at the first network or server
 * failure so order is kept and the worker can back off; drops entries the server will never
 * accept (4xx other than 401/429) and entries older than 7 days.
 */
class OutboxSender(
    private val store: OutboxStore,
    private val transport: OutboxTransport,
    private val nowMs: () -> Long,
) {
    enum class Outcome { DONE, RETRY }

    @Suppress("ReturnCount")
    suspend fun run(): Outcome {
        val expired = store.deleteOlderThan(nowMs() - MAX_AGE_MS)
        if (expired > 0) Timber.i("Outbox: dropped %d entries older than 7 days", expired)
        while (true) {
            val batch = store.oldest(BATCH)
            for (entry in batch) {
                if (!sendOne(entry)) return Outcome.RETRY
            }
            if (batch.size < BATCH) return Outcome.DONE
        }
    }

    /** @return false when sending should stop for now. */
    private suspend fun sendOne(entry: OutboxEntity): Boolean {
        val path = OutboxPayloads.path(entry.kind)
        if (path == null) {
            Timber.w("Outbox: unknown kind %s dropped", entry.kind)
            store.delete(entry.clientId)
            return true
        }
        return try {
            val result = transport.send(path, entry.payloadJson)
            Timber.i("Outbox: %s %s", entry.kind, result.status)
            store.delete(entry.clientId)
            true
        } catch (e: IOException) {
            Timber.i(e, "Outbox: offline")
            store.countAttempt(entry.clientId)
            false
        } catch (e: ApiException) {
            if (e.isPermanent) {
                Timber.w(e, "Outbox: %s rejected, dropped", entry.kind)
                store.delete(entry.clientId)
                true
            } else {
                Timber.w(e, "Outbox: %s failed, will retry", entry.kind)
                store.countAttempt(entry.clientId)
                false
            }
        }
    }

    companion object {
        const val MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000
        private const val BATCH = 20
    }
}
