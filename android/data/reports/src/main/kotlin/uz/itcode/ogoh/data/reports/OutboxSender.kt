package uz.itcode.ogoh.data.reports

import java.io.IOException
import timber.log.Timber
import uz.itcode.ogoh.core.database.OutboxEntity
import uz.itcode.ogoh.core.network.ApiException
import uz.itcode.ogoh.core.network.SendResult

/** The queue as the sender sees it (Room in the app, a list in tests). */
interface OutboxStore {
    suspend fun oldest(kinds: List<String>, limit: Int): List<OutboxEntity>

    suspend fun delete(clientIds: List<String>): Int

    suspend fun countAttempt(clientIds: List<String>)

    suspend fun deleteOlderThan(before: Long): Int
}

fun interface OutboxTransport {
    suspend fun send(path: String, json: String): SendResult
}

/**
 * Sends queued entries oldest first (05 §2): reports, votes and pass counts one request each,
 * braking events as batches of up to 200 (one request, 04 §3.7). Stops at the first network
 * or server failure so the worker can back off; drops entries the server will never accept
 * (4xx other than 401/429) and entries older than 7 days.
 */
class OutboxSender(
    private val store: OutboxStore,
    private val transport: OutboxTransport,
    private val nowMs: () -> Long,
) {
    enum class Outcome { DONE, RETRY }

    suspend fun run(): Outcome {
        val expired = store.deleteOlderThan(nowMs() - MAX_AGE_MS)
        if (expired > 0) Timber.i("Outbox: dropped %d entries older than 7 days", expired)
        return if (drain(SINGLE_KINDS, BATCH) { it.map(::single) } &&
            drain(BRAKE_KINDS, OutboxPayloads.MAX_BRAKES) { listOf(brakes(it)) }
        ) {
            Outcome.DONE
        } else {
            Outcome.RETRY
        }
    }

    /** One request: its path, body and the entries it carries. */
    private class Request(val path: String, val json: String, val entries: List<OutboxEntity>)

    /** @return false when sending should stop for now. */
    private suspend fun drain(
        kinds: List<String>,
        limit: Int,
        requests: (List<OutboxEntity>) -> List<Request>,
    ): Boolean {
        var ok = true
        var more = true
        while (ok && more) {
            val batch = store.oldest(kinds, limit)
            // `all` stops at the first failed request: order is kept for the retry.
            ok = batch.isEmpty() || requests(batch).all { send(it) }
            more = batch.size == limit
        }
        return ok
    }

    // Only known kinds are fetched, so every entry has a path.
    private fun single(entry: OutboxEntity) =
        Request(checkNotNull(OutboxPayloads.path(entry.kind)), entry.payloadJson, listOf(entry))

    private fun brakes(entries: List<OutboxEntity>) = Request(
        OutboxPayloads.BRAKE_PATH,
        OutboxPayloads.brakeBatch(
            entries.map {
                it.clientId to it.payloadJson
            },
        ),
        entries,
    )

    private suspend fun send(request: Request): Boolean {
        val ids = request.entries.map { it.clientId }
        val kind = request.entries.first().kind
        return try {
            val result = transport.send(request.path, request.json)
            Timber.i("Outbox: %s ×%d %s", kind, ids.size, result.status)
            store.delete(ids)
            true
        } catch (e: IOException) {
            Timber.i(e, "Outbox: offline")
            store.countAttempt(ids)
            false
        } catch (e: ApiException) {
            if (e.isPermanent) {
                Timber.w(e, "Outbox: %s rejected, dropped", kind)
                store.delete(ids)
                true
            } else {
                Timber.w(e, "Outbox: %s failed, will retry", kind)
                store.countAttempt(ids)
                false
            }
        }
    }

    companion object {
        const val MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000
        private const val BATCH = 20
        private val SINGLE_KINDS =
            listOf(
                OutboxPayloads.KIND_REPORT,
                OutboxPayloads.KIND_VOTE,
                OutboxPayloads.KIND_PASSES,
                OutboxPayloads.KIND_LASER_RAW,
            )
        private val BRAKE_KINDS = listOf(OutboxPayloads.KIND_BRAKE)
    }
}
