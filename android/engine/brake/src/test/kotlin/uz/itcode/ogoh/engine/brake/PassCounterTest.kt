package uz.itcode.ogoh.engine.brake

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import uz.itcode.ogoh.core.model.Fix
import uz.itcode.ogoh.core.model.GeoMath
import uz.itcode.ogoh.core.model.GeoPoint

class PassCounterTest {
    @Test
    fun `geohash matches the server`() {
        assertEquals("u4pruyd", Geohash.encode(57.64911, 10.40744))
        assertEquals(listOf(0, 0, 1, 2, 7), listOf(350.0, 22.0, 23.0, 90.0, -30.0).map(Geohash::headingBucket))
    }

    @Test
    fun `each cell counts once per pass, standing still adds nothing`() {
        val counter = PassCounter()
        var point = GeoPoint(39.654, 66.959)
        var t = 0L
        fun fix(kmh: Double) {
            point = GeoMath.offset(point, 90.0, kmh / Fix.MPS_TO_KMH)
            t += 1_000
            counter.onFix(Fix(point, kmh / Fix.MPS_TO_KMH, 90.0, 5.0, t))
        }
        repeat(60) { fix(60.0) } // 1 km east
        repeat(120) { fix(0.0) } // a long red light
        val counts = counter.snapshot()

        assertTrue(counts.keys.all { it.endsWith(":2") }, "east is sector 2: $counts")
        assertTrue(counts.values.all { it == 1 })
        // 1 km crosses ~8–9 cells of ~120 m (geohash7 width at this latitude).
        assertTrue(counts.size in 7..10, "cells ${counts.size}")
        counter.clear()
        assertEquals(emptyMap<String, Int>(), counter.snapshot())
    }
}
