package uz.itcode.ogoh.data.reports

import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import uz.itcode.ogoh.core.database.OutboxDao
import uz.itcode.ogoh.core.database.OutboxEntity
import uz.itcode.ogoh.core.network.ServerClock

/**
 * Anonymous braking telemetry (01 §5, 02 §5): events and pass counts go into the outbox and
 * leave with the next send round, never alone more than a few times an hour. Calls do not
 * block and outlive the drive service (the last counts are written while it stops).
 */
@Singleton
class TelemetryRepository @Inject constructor(
    private val outbox: OutboxDao,
    private val scheduler: OutboxScheduler,
    private val clock: ServerClock,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun recordBrake(sample: BrakeSample) {
        val json = OutboxPayloads.brake(sample, clock.nowSeconds())
        scope.launch {
            outbox.insert(OutboxEntity(UUID.randomUUID().toString(), OutboxPayloads.KIND_BRAKE, json, now()))
        }
    }

    /** Queues [cells] for today (UTC) and starts a send round: called when a trip ends. */
    fun recordPasses(cells: Map<String, Int>) {
        if (cells.isEmpty()) return
        val day = Instant.ofEpochSecond(clock.nowSeconds()).atOffset(ZoneOffset.UTC).toLocalDate().toString()
        val clientId = UUID.randomUUID().toString()
        val json = OutboxPayloads.passes(clientId, day, cells)
        scope.launch {
            outbox.insert(OutboxEntity(clientId, OutboxPayloads.KIND_PASSES, json, now()))
            scheduler.schedule(0)
        }
    }

    private fun now() = System.currentTimeMillis()
}
