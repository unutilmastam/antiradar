package uz.itcode.ogoh.core.designsystem.theme

/** Device class from docs/06-design-system.md §2.2. */
enum class DeviceClass { Phone, HeadUnit }

/** User override from Settings → Ekran → Qurilma turi. */
enum class DeviceClassOverride { Auto, Phone, HeadUnit }

/**
 * @property compact M-ixcham (07 §0): head unit in landscape with height < 480 dp.
 *   All head-unit sizes are scaled by [scale]; touch targets never go below 56 dp.
 */
data class DeviceProfile(val deviceClass: DeviceClass, val compact: Boolean = false) {
    val isHeadUnit: Boolean get() = deviceClass == DeviceClass.HeadUnit
    val scale: Float get() = if (compact) COMPACT_SCALE else 1f

    companion object {
        const val COMPACT_SCALE = 0.8f
        val Phone = DeviceProfile(DeviceClass.Phone)
        val HeadUnit = DeviceProfile(DeviceClass.HeadUnit)
    }
}

/** Screen facts needed to classify a device; read from `Configuration`. */
data class ScreenInfo(val widthDp: Int, val heightDp: Int, val smallestWidthDp: Int, val isCarMode: Boolean)

private const val HEAD_UNIT_MAX_SMALLEST_WIDTH_DP = 600
private const val HEAD_UNIT_MIN_ASPECT = 1.6f
private const val COMPACT_MAX_HEIGHT_DP = 480

/**
 * Head unit = landscape and smallestWidth ≤ 600 dp and (car UI mode or override or aspect ≥ 1.6).
 * Phone in landscape stays [DeviceClass.Phone]: it uses the head-unit layout with the phone type scale (07 §1.2).
 */
fun resolveDeviceProfile(screen: ScreenInfo, override: DeviceClassOverride = DeviceClassOverride.Auto): DeviceProfile {
    val landscape = screen.widthDp > screen.heightDp
    val headUnit = when (override) {
        DeviceClassOverride.Phone -> false
        DeviceClassOverride.HeadUnit -> true
        DeviceClassOverride.Auto -> {
            val aspect = screen.widthDp.toFloat() / screen.heightDp.coerceAtLeast(1)
            landscape &&
                screen.smallestWidthDp <= HEAD_UNIT_MAX_SMALLEST_WIDTH_DP &&
                (screen.isCarMode || aspect >= HEAD_UNIT_MIN_ASPECT)
        }
    }
    if (!headUnit) return DeviceProfile.Phone
    val compact = landscape && screen.heightDp < COMPACT_MAX_HEIGHT_DP
    return DeviceProfile(DeviceClass.HeadUnit, compact)
}
