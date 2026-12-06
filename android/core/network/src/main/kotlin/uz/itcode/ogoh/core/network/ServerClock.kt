package uz.itcode.ogoh.core.network

import java.util.concurrent.atomic.AtomicLong

/**
 * Server time from the `Date` header of every response (04 §2.2), so signatures work on head
 * units whose clock is wrong (no network time, dead RTC battery).
 */
class ServerClock(private val localMillis: () -> Long = System::currentTimeMillis) {
    private val offsetMs = AtomicLong(0)

    fun nowSeconds(): Long = (localMillis() + offsetMs.get()) / MILLIS

    fun onServerDate(serverMillis: Long) {
        offsetMs.set(serverMillis - localMillis())
    }

    private companion object {
        const val MILLIS = 1000L
    }
}
