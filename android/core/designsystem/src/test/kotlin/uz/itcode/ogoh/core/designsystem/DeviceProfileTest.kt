package uz.itcode.ogoh.core.designsystem

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import uz.itcode.ogoh.core.designsystem.theme.DeviceClass
import uz.itcode.ogoh.core.designsystem.theme.DeviceClassOverride
import uz.itcode.ogoh.core.designsystem.theme.DeviceProfile
import uz.itcode.ogoh.core.designsystem.theme.OgohDimens
import uz.itcode.ogoh.core.designsystem.theme.ScreenInfo
import uz.itcode.ogoh.core.designsystem.theme.resolveDeviceProfile

class DeviceProfileTest {
    private fun screen(w: Int, h: Int, car: Boolean = false) = ScreenInfo(w, h, minOf(w, h), car)

    @Test
    fun `phone portrait is phone`() {
        assertEquals(DeviceProfile.Phone, resolveDeviceProfile(screen(411, 891)))
    }

    @Test
    fun `small tablet in landscape stays phone`() {
        // smallest width 640 > 600 dp
        assertEquals(DeviceClass.Phone, resolveDeviceProfile(screen(960, 640)).deviceClass)
    }

    @Test
    fun `1024x600 head unit is head unit standard`() {
        assertEquals(DeviceProfile(DeviceClass.HeadUnit, compact = false), resolveDeviceProfile(screen(1024, 600)))
    }

    @Test
    fun `1024x600 px at 240 dpi is compact head unit`() {
        assertEquals(DeviceProfile(DeviceClass.HeadUnit, compact = true), resolveDeviceProfile(screen(683, 400)))
    }

    @Test
    fun `car ui mode wins over aspect`() {
        assertEquals(DeviceClass.HeadUnit, resolveDeviceProfile(screen(800, 600, car = true)).deviceClass)
    }

    @Test
    fun `large tablet is never a head unit automatically`() {
        assertEquals(DeviceClass.Phone, resolveDeviceProfile(screen(1280, 800, car = true)).deviceClass)
    }

    @Test
    fun `user override wins`() {
        assertEquals(
            DeviceClass.HeadUnit,
            resolveDeviceProfile(screen(411, 891), DeviceClassOverride.HeadUnit).deviceClass,
        )
        assertEquals(DeviceClass.Phone, resolveDeviceProfile(screen(1024, 600), DeviceClassOverride.Phone).deviceClass)
    }

    @Test
    fun `compact scaling keeps touch targets at least 56 dp`() {
        val dimens = OgohDimens.forProfile(DeviceProfile(DeviceClass.HeadUnit, compact = true))
        assertTrue(dimens.touchMin.value >= 56f)
        assertTrue(dimens.touchPrimary.value >= 56f)
        assertEquals(24f * 0.8f, dimens.screenEdge.value, 0.001f)
    }
}
