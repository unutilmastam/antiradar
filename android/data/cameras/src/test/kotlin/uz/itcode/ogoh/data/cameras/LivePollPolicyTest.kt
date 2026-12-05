package uz.itcode.ogoh.data.cameras

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.core.model.GeoMath
import uz.itcode.ogoh.core.model.GeoPoint
import uz.itcode.ogoh.core.model.LiveEvent
import uz.itcode.ogoh.core.model.LiveSnapshot

class LivePollPolicyTest {
    private val start = GeoPoint(41.31, 69.24)

    @Test
    fun `polls at once, then every 60 s`() {
        val policy = LivePollPolicy()
        assertTrue(policy.due(0, start))
        policy.onAttempt(0, start)

        assertFalse(policy.due(59_999, start))
        assertTrue(policy.due(60_000, start))
    }

    @Test
    fun `driving far polls after 30 s but not sooner`() {
        val policy = LivePollPolicy()
        policy.onAttempt(0, start)
        val far = GeoMath.offset(start, 90.0, 12_000.0)

        assertFalse(policy.due(29_000, far))
        assertTrue(policy.due(30_000, far))
        assertFalse(policy.due(30_000, GeoMath.offset(start, 90.0, 5_000.0)))
    }

    @Test
    fun `rate limit waits for Retry-After`() {
        val policy = LivePollPolicy()
        policy.onAttempt(0, start)
        policy.onRateLimited(0, retryAfterS = 90)

        assertFalse(policy.due(60_000, start))
        assertTrue(policy.due(90_000, start))
    }

    @Test
    fun `expired events are dropped between polls`() {
        val radar = LiveEvent(1, CameraType.MOBILE_RADAR, start, null, 1, expiresAtS = 100)
        val post = LiveEvent(2, CameraType.POLICE_POST, start, null, 1, expiresAtS = 200)
        val live = LiveSnapshot(listOf(radar, post), emptyList(), setOf(5))

        assertTrue(live.withoutExpired(99) === live)
        assertEquals(listOf(post), live.withoutExpired(100).events)
        assertEquals(setOf(5), live.withoutExpired(100).verifyIds)
    }
}
