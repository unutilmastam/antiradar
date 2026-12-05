package uz.itcode.ogoh.engine.alert

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.engine.alert.Drive.Companion.ORIGIN
import uz.itcode.ogoh.engine.alert.Drive.Companion.ahead
import uz.itcode.ogoh.engine.alert.Drive.Companion.camera

class MatcherTest {
    private val matcher = Matcher(AlertConfig())

    @Test
    fun `look-ahead table from 03 §3·1`() {
        assertEquals(300.0, matcher.lookAhead(40 / 3.6), 0.5)
        assertEquals(417.0, matcher.lookAhead(60 / 3.6), 0.5)
        assertEquals(625.0, matcher.lookAhead(90 / 3.6), 0.5)
        assertEquals(833.0, matcher.lookAhead(120 / 3.6), 0.5)
        assertEquals(1_200.0, matcher.lookAhead(250 / 3.6), 0.5)
        assertEquals(600.0, matcher.reach(CameraType.AVG_START, 300.0))
        assertEquals(500.0, matcher.reach(CameraType.MOBILE_RADAR, 300.0))
    }

    @Test
    fun `geometry of a camera ahead and to the side`() {
        val rel = Relative.of(ORIGIN, 90.0, camera(1, ahead(400.0, side = 30.0)))
        assertEquals(400.0, rel.along, 1.0)
        assertEquals(30.0, rel.cross, 1.0)
        assertEquals(0.0, checkNotNull(rel.cameraDiff), 0.01)
    }

    @Test
    fun `cross distance limit depends on speed`() {
        val rel = Relative.of(ORIGIN, 90.0, camera(1, ahead(110.0, side = 40.0)))
        assertFalse(matcher.onRoad(rel, 60.0))
        assertTrue(matcher.onRoad(rel, 90.0))
    }

    @Test
    fun `bearing is only checked beyond 120 m`() {
        // 25 m to the side: |Δ| ≈ 14° at 100 m, ≈ 7° at 200 m; at 60 m |Δ| ≈ 23° but distance is short.
        assertTrue(matcher.onRoad(Relative.of(ORIGIN, 90.0, camera(1, ahead(60.0, side = 25.0))), 50.0))
        val far = Relative.of(ORIGIN, 90.0, camera(1, ahead(200.0, side = 80.0)))
        assertFalse(matcher.onRoad(far, 50.0))
    }

    @Test
    fun `camera heading ±40° to start, ±60° to keep`() {
        val oblique = Relative.of(ORIGIN, 90.0, camera(1, ahead(300.0), heading = 140))
        assertFalse(matcher.onRoad(oblique, 50.0))
        assertTrue(matcher.keeps(oblique))
        assertTrue(matcher.onRoad(Relative.of(ORIGIN, 90.0, camera(1, ahead(300.0), heading = 125)), 50.0))
        assertTrue(matcher.onRoad(Relative.of(ORIGIN, 90.0, camera(1, ahead(300.0), heading = null)), 50.0))
    }
}
