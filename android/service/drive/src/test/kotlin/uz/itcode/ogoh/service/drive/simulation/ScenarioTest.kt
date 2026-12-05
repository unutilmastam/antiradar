package uz.itcode.ogoh.service.drive.simulation

import java.io.File
import kotlin.math.abs
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.TestFactory
import uz.itcode.ogoh.core.location.simulation.RouteReplay
import uz.itcode.ogoh.core.model.AlertEvent
import uz.itcode.ogoh.core.model.AlertFrame
import uz.itcode.ogoh.engine.alert.AlertEngine

/**
 * Plays every scenario in `tools/routes/` through the real GPS filter and alert engine and
 * compares the events with `expected.json` (docs/11-quality.md §2). Times may differ by ±2 s.
 */
class ScenarioTest {
    @TestFactory
    fun scenarios(): List<DynamicTest> {
        val files = routesDir().listFiles { f -> f.name.endsWith(".gpx") }.orEmpty().sortedBy { it.name }
        assertEquals(SCENARIO_COUNT, files.size, "S1–S12 must all exist")
        return files.map { gpx ->
            val name = gpx.name.removeSuffix(".gpx")
            DynamicTest.dynamicTest(name) { check(name) }
        }
    }

    private fun check(name: String) {
        val dir = routesDir()
        val scenario = Scenario.load(
            name,
            File(dir, "$name.gpx").inputStream(),
            File(dir, "$name.cameras.json").inputStream(),
        )
        val expected = Json.parseToJsonElement(File(dir, "$name.expected.json").readText()).jsonObject
        val run = Run.of(scenario)

        val wanted = expected["events"]?.jsonArray.orEmpty().map { e ->
            val o = e.jsonObject
            Recorded(
                o.str("event"),
                o.int("camera"),
                o["t"]?.jsonPrimitive?.double,
                o["group"]?.jsonPrimitive?.intOrNull,
            )
        }
        val actual = run.events
        val describe = "$name\nexpected: $wanted\nactual:   $actual"
        assertEquals(
            wanted.map {
                it.kind to it.camera
            }.sortedBy { it.toString() },
            actual.map { it.kind to it.camera }.sortedBy { it.toString() },
            describe,
        )
        for ((kind, camera) in wanted.map { it.kind to it.camera }.distinct()) {
            val w = wanted.filter { it.kind == kind && it.camera == camera }
            val a = actual.filter { it.kind == kind && it.camera == camera }
            w.zip(a).forEach { (exp, act) ->
                exp.t?.let {
                    assertTrue(
                        abs(it - checkNotNull(act.t)) <= TIME_SLACK_S,
                        "$kind #$camera at ${act.t}, expected $it\n$describe",
                    )
                }
                exp.group?.let { assertEquals(it, act.group, "$kind #$camera group") }
            }
        }
        expected["present"]?.jsonArray.orEmpty().forEach { p ->
            val o = p.jsonObject
            val frame = run.frameAt(o.double("t"))
            assertTrue(
                frame.alerts.any {
                    it.cameraId == o.int("camera")
                },
                "$name: camera ${o.int("camera")} shown at ${o.double("t")}",
            )
            assertTrue(frame.frozen, "$name: frozen while standing")
        }
        expected["average"]?.jsonArray.orEmpty().forEach { a -> checkAverage(name, a.jsonObject, run) }
        expected["minStartDistanceM"]?.jsonPrimitive?.double?.let { min ->
            val start = run.events.first { it.kind == "START" }
            val distance = run.frameAt(checkNotNull(start.t)).alerts.first { it.cameraId == start.camera }.distanceM
            assertTrue(distance >= min, "$name: started at $distance m")
        }
    }

    private fun checkAverage(name: String, o: JsonObject, run: Run) {
        val state = checkNotNull(run.frameAt(o.double("t")).average) { "$name: no average at ${o.double("t")}" }
        val tolerance = o.double("tolerance")
        assertEquals(o.double("averageKmh"), checkNotNull(state.averageKmh), tolerance, "$name average")
        assertEquals(o.double("allowedKmh"), checkNotNull(state.allowedKmh), tolerance, "$name allowed")
        assertEquals(o.double("remainingM"), state.remainingM, REMAINING_SLACK_M, "$name remaining")
    }

    private class Run(val events: List<Recorded>, val frames: List<Pair<Double, AlertFrame>>) {
        fun frameAt(t: Double): AlertFrame = frames.first { it.first >= t }.second

        companion object {
            fun of(scenario: Scenario): Run {
                val engine = AlertEngine()
                val events = ArrayList<Recorded>()
                val frames = ArrayList<Pair<Double, AlertFrame>>()
                RouteReplay(scenario.points).run { nowMs, state ->
                    val frame = engine.update(state, nowMs, scenario.index)
                    val t = (nowMs - RouteReplay.DEFAULT_START_MS) / MS_PER_S
                    frames += t to frame
                    frame.events.mapNotNullTo(events) { it.recorded(t) }
                }
                return Run(events, frames)
            }
        }
    }

    private data class Recorded(val kind: String, val camera: Int, val t: Double?, val group: Int? = null)

    private companion object {
        const val SCENARIO_COUNT = 12
        const val TIME_SLACK_S = 2.0
        const val REMAINING_SLACK_M = 50.0
        const val MS_PER_S = 1000.0

        fun JsonObject.str(key: String) = getValue(key).jsonPrimitive.content

        fun JsonObject.int(key: String) = getValue(key).jsonPrimitive.int

        fun JsonObject.double(key: String) = getValue(key).jsonPrimitive.double

        fun AlertEvent.recorded(t: Double): Recorded? = when (this) {
            is AlertEvent.Started -> Recorded("START", cameraId, t, groupSize)
            is AlertEvent.Joined -> Recorded("JOINED", cameraId, t)
            is AlertEvent.Near -> Recorded("NEAR", cameraId, t)
            is AlertEvent.Over -> Recorded("OVER", cameraId, t)
            is AlertEvent.Passed -> Recorded("PASSED", cameraId, t)
            is AlertEvent.Cancelled -> Recorded("CANCEL", cameraId, t)
            is AlertEvent.AverageStarted -> Recorded("AVG_START", cameraId, t)
            is AlertEvent.AverageOver -> Recorded("AVG_OVER", cameraId, t)
            is AlertEvent.AverageEnded -> Recorded("AVG_END", cameraId, t)
            is AlertEvent.OverBeep -> null
        }

        /** Gradle runs tests in the module directory; walk up to the repository root. */
        fun routesDir(): File {
            var dir: File? = File(System.getProperty("user.dir")).absoluteFile
            while (dir != null && !File(dir, "tools/routes").isDirectory) dir = dir.parentFile
            return File(checkNotNull(dir) { "tools/routes not found" }, "tools/routes")
        }
    }
}
