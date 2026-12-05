package uz.itcode.ogoh.core.location

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import uz.itcode.ogoh.core.model.GeoMath
import uz.itcode.ogoh.core.model.GeoPoint
import uz.itcode.ogoh.core.model.GpsStatus

class LocationEngineTest {
    private val start = GeoPoint(41.30, 69.24)
    private val engine = LocationEngine()

    /** Straight drive along [bearing] at [speedMps], one fix per second starting at t = 1 s. */
    private fun drive(
        seconds: IntRange,
        speedMps: Double = 20.0,
        bearing: Double = 90.0,
        accuracy: Double = 5.0,
        doppler: Boolean = true,
    ) = seconds.map { s ->
        val p = GeoMath.offset(start, bearing, speedMps * s)
        RawLocation(
            lat = p.lat,
            lng = p.lng,
            accuracyM = accuracy,
            timeMs = s * 1000L,
            speedMps = if (doppler) speedMps else null,
            bearingDeg = if (doppler) bearing else null,
        )
    }

    private fun feed(fixes: List<RawLocation>) = fixes.map { engine.onLocation(it, it.timeMs + 100) }.last()

    @Test
    fun `searching until the first good fix`() {
        assertEquals(GpsStatus.SEARCHING, engine.onTick(1_000).status)
        val state = feed(drive(1..1))
        assertEquals(GpsStatus.OK, state.status)
        assertNotNull(state.fix)
    }

    @Test
    fun `inaccurate fixes are dropped`() {
        val state = feed(drive(1..3, accuracy = 45.0))
        assertEquals(RejectReason.INACCURATE, engine.lastReject)
        assertEquals(GpsStatus.SEARCHING, state.status)
    }

    @Test
    fun `stale fix older than 3 s is dropped`() {
        val raw = drive(1..1).single()
        val state = engine.onLocation(raw, nowMs = raw.timeMs + 3_500)
        assertEquals(RejectReason.STALE, engine.lastReject)
        assertNull(state.fix)
    }

    @Test
    fun `200 m jump is rejected and the track continues`() {
        feed(drive(1..10))
        val good = drive(11..11).single()
        val jumped = GeoMath.offset(GeoPoint(good.lat, good.lng), 0.0, 200.0)
        val state = engine.onLocation(good.copy(lat = jumped.lat, lng = jumped.lng), good.timeMs + 100)
        assertEquals(RejectReason.JUMP, engine.lastReject)
        val fix = assertNotNull(state.fix)
        // Still the last good point (10 s), no teleport.
        assertTrue(GeoMath.distanceM(fix.point, GeoMath.offset(start, 90.0, 200.0)) < 1.0)
        val next = feed(drive(12..12))
        assertEquals(GpsStatus.OK, next.status)
        assertNull(engine.lastReject)
    }

    @Test
    fun `wrong reference point is replaced after repeated jumps`() {
        // A single bad first fix 5 km away must not lock out the real track forever.
        val bad = GeoMath.offset(start, 0.0, 5_000.0)
        engine.onLocation(RawLocation(bad.lat, bad.lng, 5.0, 0), 100)
        val states = drive(1..5).map { engine.onLocation(it, it.timeMs + 100) }
        assertEquals(GpsStatus.OK, states.last().status)
        val fix = assertNotNull(states.last().fix)
        assertTrue(GeoMath.distanceM(fix.point, GeoMath.offset(start, 90.0, 100.0)) < 1.0)
    }

    @Test
    fun `speed and heading are derived from two points without doppler`() {
        val state = feed(drive(1..10, speedMps = 15.0, bearing = 45.0, doppler = false))
        val fix = assertNotNull(state.fix)
        assertEquals(15.0, fix.speedMps, 0.3)
        assertEquals(45.0, assertNotNull(fix.headingDeg), 1.0)
    }

    @Test
    fun `heading is kept below 8 kmh`() {
        feed(drive(1..5, speedMps = 20.0, bearing = 90.0))
        // Standing still at a traffic light with noisy bearing.
        val last = drive(5..5).single()
        val stopped = (6..10).map {
            RawLocation(last.lat, last.lng, 5.0, it * 1000L, speedMps = 0.3, bearingDeg = 271.0)
        }
        val fix = assertNotNull(feed(stopped).fix)
        assertEquals(90.0, assertNotNull(fix.headingDeg), 1e-6)
    }

    @Test
    fun `kalman smooths noisy doppler speed`() {
        val noisy = drive(1..30, speedMps = 20.0).mapIndexed { i, raw ->
            raw.copy(speedMps = if (i % 2 == 0) 23.0 else 17.0, speedAccuracyMps = 2.0)
        }
        val fix = assertNotNull(feed(noisy).fix)
        assertTrue(fix.speedMps in 18.5..21.5, "speed ${fix.speedMps}")
    }

    @Test
    fun `tunnel - dead reckoning for 10 s then lost`() {
        feed(drive(1..10, speedMps = 20.0, bearing = 90.0))
        val lastReal = GeoMath.offset(start, 90.0, 200.0)

        val at3s = engine.onTick(13_000)
        assertEquals(GpsStatus.PREDICTED, at3s.status)
        val predicted = assertNotNull(at3s.fix)
        assertTrue(predicted.isPredicted)
        assertEquals(60.0, GeoMath.distanceM(lastReal, predicted.point), 0.5)

        assertEquals(GpsStatus.PREDICTED, engine.onTick(20_000).status)
        val lost = engine.onTick(20_001)
        assertEquals(GpsStatus.LOST, lost.status)
        assertNull(lost.fix)

        // Exit after 8 s gap: real fixes take over again, no jump rejection.
        val exit = feed(drive(18..19, speedMps = 20.0, bearing = 90.0))
        assertEquals(GpsStatus.OK, exit.status)
        assertFalse(assertNotNull(exit.fix).isPredicted)
    }

    @Test
    fun `weak status after 5 s of inaccurate fixes`() {
        feed(drive(1..5))
        val bad = drive(6..11, accuracy = 60.0)
        val states = bad.map { engine.onLocation(it, it.timeMs + 100) }
        assertEquals(GpsStatus.PREDICTED, states[2].status) // 3 s without a good fix
        assertEquals(GpsStatus.WEAK, states.last().status) // 6 s
    }

    @Test
    fun `satellite count is reported`() {
        engine.onSatellites(12)
        assertEquals(12, engine.onTick(0).satellitesUsed)
    }
}
