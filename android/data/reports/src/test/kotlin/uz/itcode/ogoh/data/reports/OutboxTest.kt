package uz.itcode.ogoh.data.reports

import java.io.IOException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import uz.itcode.ogoh.core.database.OutboxEntity
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.core.model.Fix
import uz.itcode.ogoh.core.model.GeoPoint
import uz.itcode.ogoh.core.network.ApiException
import uz.itcode.ogoh.core.network.SendResult

class OutboxTest {
    private val now = 1_733_401_900_000L
    private val fix = Fix(GeoPoint(38.2812, 67.9021), speedMps = 17.8, headingDeg = 359.7, accuracyM = 6.4, timeMs = 0)

    @Test
    fun `report body follows the API`() {
        val body = Json.parseToJsonElement(
            OutboxPayloads.report("c1", CameraType.MOBILE_RADAR, fix, 1_733_401_900, ReportSource.BUTTON),
        ).jsonObject

        assertEquals("MOBILE_RADAR", body.getValue("type").jsonPrimitive.content)
        assertEquals("0", body.getValue("heading").jsonPrimitive.content, "359.7 rounds to 0, not 360")
        assertEquals("64", body.getValue("speed_kmh").jsonPrimitive.content)
        assertEquals("6", body.getValue("accuracy").jsonPrimitive.content)
        assertEquals("button", body.getValue("source").jsonPrimitive.content)
        assertEquals("38.2812", body.getValue("lat").jsonPrimitive.content)
    }

    @Test
    fun `report without heading leaves it out and fixed types are rejected`() {
        val body = OutboxPayloads.report(
            "c1",
            CameraType.POLICE_POST,
            fix.copy(headingDeg = null),
            1,
            ReportSource.LASER,
        )
        assertFalse(body.contains("heading"))
        assertThrows<IllegalArgumentException> {
            OutboxPayloads.report("c1", CameraType.DUMMY, fix, 1, ReportSource.BUTTON)
        }
    }

    @Test
    fun `vote body carries kind and value`() {
        val body = Json.parseToJsonElement(
            OutboxPayloads.vote("v1", VoteTarget.LIVE, 90012, yes = false, at = GeoPoint(1.0, 2.0), tsSeconds = 5),
        ).jsonObject
        assertEquals("live", body.getValue("kind").jsonPrimitive.content)
        assertEquals("-1", body.getValue("value").jsonPrimitive.content)
        assertEquals("90012", body.getValue("object_id").jsonPrimitive.content)
    }

    @Test
    fun `sends in order and empties the queue`() = runTest {
        val store = MemoryOutbox(entry("a", now - 2), entry("b", now - 1, OutboxPayloads.KIND_VOTE))
        val sent = mutableListOf<String>()
        val sender = OutboxSender(store, { path, json ->
            sent += "$path $json"
            SendResult("created", 1)
        }) { now }

        assertEquals(OutboxSender.Outcome.DONE, sender.run())
        assertEquals(listOf("v1/reports {a}", "v1/votes {b}"), sent)
        assertEquals(emptyList<OutboxEntity>(), store.entries)
    }

    @Test
    fun `offline keeps the entry and asks to retry`() = runTest {
        val store = MemoryOutbox(entry("a", now - 2), entry("b", now - 1))
        val sender = OutboxSender(store, { _, _ -> throw IOException("no route") }) { now }

        assertEquals(OutboxSender.Outcome.RETRY, sender.run())
        assertEquals(listOf("a" to 1, "b" to 0), store.entries.map { it.clientId to it.attempts })
    }

    @Test
    fun `rate limit and server errors retry but a bad request is dropped`() = runTest {
        val store = MemoryOutbox(entry("bad", now - 2), entry("limited", now - 1))
        val sender = OutboxSender(
            store,
            { _, json ->
                if (json == "{bad}") throw ApiException("HTTP 400", 400)
                throw ApiException("HTTP 429", 429, retryAfterS = 10)
            },
        ) { now }

        assertEquals(OutboxSender.Outcome.RETRY, sender.run())
        assertEquals(listOf("limited"), store.entries.map { it.clientId })
    }

    @Test
    fun `entries older than 7 days are dropped unsent`() = runTest {
        val store = MemoryOutbox(entry("old", now - OutboxSender.MAX_AGE_MS - 1))
        val sender = OutboxSender(store, { _, _ -> error("must not send") }) { now }

        assertEquals(OutboxSender.Outcome.DONE, sender.run())
        assertEquals(emptyList<OutboxEntity>(), store.entries)
    }

    @Test
    fun `braking events go out as one batch with a stable id`() = runTest {
        val sample = BrakeSample(39.654, 66.959, 90, 80, 60, 72, 5)
        val event = OutboxPayloads.brake(sample, tsSeconds = 1_733_403_599)
        val store = MemoryOutbox(
            OutboxEntity("e1", OutboxPayloads.KIND_BRAKE, event, now - 3),
            OutboxEntity("e2", OutboxPayloads.KIND_BRAKE, event, now - 2),
            entry("r1", now - 1),
        )
        val sent = mutableListOf<Pair<String, String>>()
        val sender = OutboxSender(store, { path, json ->
            sent += path to json
            SendResult("accepted", null)
        }) { now }

        assertEquals(OutboxSender.Outcome.DONE, sender.run())
        assertEquals(listOf("v1/reports", "v1/telemetry/brake"), sent.map { it.first })
        val batch = Json.parseToJsonElement(sent[1].second).jsonObject
        assertEquals(2, batch.getValue("events").jsonArray.size)
        assertEquals(
            "1733400000",
            batch.getValue("events").jsonArray[0].jsonObject.getValue("hour").jsonPrimitive.content,
        )
        assertEquals(OutboxPayloads.brakeBatch(listOf("e1" to event, "e2" to event)), sent[1].second)
        assertEquals(emptyList<OutboxEntity>(), store.entries)
    }

    @Test
    fun `laser learning packets go to their endpoint and a 403 drops them`() = runTest {
        val json = OutboxPayloads.laserRaw("l1", listOf(LaserSample(1_733_401_900, 1, listOf(400, 401, 399, 400))))
        val packet = Json.parseToJsonElement(json).jsonObject.getValue("packets").jsonArray[0].jsonObject
        assertEquals("1", packet.getValue("sensor").jsonPrimitive.content)
        assertEquals(4, packet.getValue("ipi_us").jsonArray.size)

        val store = MemoryOutbox(OutboxEntity("l1", OutboxPayloads.KIND_LASER_RAW, json, now))
        val paths = mutableListOf<String>()
        val sender = OutboxSender(store, { path, _ ->
            paths += path
            throw ApiException("HTTP 403", 403)
        }) { now }

        assertEquals(OutboxSender.Outcome.DONE, sender.run())
        assertEquals(listOf("v1/telemetry/laser-raw"), paths)
        assertEquals(emptyList<OutboxEntity>(), store.entries, "not a lab device: never retried")
    }

    private fun entry(id: String, createdAt: Long, kind: String = OutboxPayloads.KIND_REPORT) =
        OutboxEntity(id, kind, "{$id}", createdAt)

    private class MemoryOutbox(vararg initial: OutboxEntity) : OutboxStore {
        val entries = initial.toMutableList()

        override suspend fun oldest(kinds: List<String>, limit: Int) =
            entries.filter { it.kind in kinds }.sortedBy { it.createdAt }.take(limit)

        override suspend fun delete(clientIds: List<String>): Int {
            val size = entries.size
            entries.removeAll { it.clientId in clientIds }
            return size - entries.size
        }

        override suspend fun countAttempt(clientIds: List<String>) {
            entries.replaceAll { if (it.clientId in clientIds) it.copy(attempts = it.attempts + 1) else it }
        }

        override suspend fun deleteOlderThan(before: Long): Int {
            val size = entries.size
            entries.removeAll { it.createdAt < before }
            return size - entries.size
        }
    }
}
