package uz.itcode.ogoh.service.drive

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AutoStartPolicyTest {
    private fun start(
        action: String? = AutoStartPolicy.ACTION_BOOT_COMPLETED,
        autostart: Boolean = true,
        onboarding: Boolean = true,
        location: Boolean = true,
        background: Boolean = true,
    ) = AutoStartPolicy.shouldStart(action, autostart, onboarding, location, background)

    @Test
    fun `starts on every boot variant and on app update`() {
        (AutoStartPolicy.bootActions + AutoStartPolicy.ACTION_PACKAGE_REPLACED).forEach {
            assertTrue(start(action = it), it)
        }
    }

    @Test
    fun `ignores unknown or missing actions`() {
        assertFalse(start(action = "android.intent.action.SCREEN_ON"))
        assertFalse(start(action = null))
    }

    @Test
    fun `respects the autostart setting`() {
        assertFalse(start(autostart = false))
    }

    @Test
    fun `waits for onboarding`() {
        assertFalse(start(onboarding = false))
    }

    @Test
    fun `needs location and background location`() {
        assertFalse(start(location = false))
        assertFalse(start(background = false))
    }
}
