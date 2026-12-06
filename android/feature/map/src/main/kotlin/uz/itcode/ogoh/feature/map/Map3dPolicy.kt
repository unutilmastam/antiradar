package uz.itcode.ogoh.feature.map

import uz.itcode.ogoh.core.datastore.Map3dSetting

/**
 * Whether 3D buildings and the 50° follow tilt are used (07 §7). `AUTO`: on for phones and 64-bit
 * head units; off for 32-bit (armeabi-v7a) or low-RAM head units, where Cortex-A7 class CPUs do
 * not keep 30 fps with extruded buildings.
 */
object Map3dPolicy {
    fun enabled(setting: Map3dSetting, isHeadUnit: Boolean, is64Bit: Boolean, isLowRam: Boolean): Boolean =
        when (setting) {
            Map3dSetting.ON -> true
            Map3dSetting.OFF -> false
            Map3dSetting.AUTO -> !isHeadUnit || (is64Bit && !isLowRam)
        }
}
