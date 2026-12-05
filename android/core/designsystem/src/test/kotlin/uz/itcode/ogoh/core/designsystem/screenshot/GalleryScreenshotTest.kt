package uz.itcode.ogoh.core.designsystem.screenshot

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import uz.itcode.ogoh.core.designsystem.gallery.GallerySectionBlock
import uz.itcode.ogoh.core.designsystem.gallery.gallerySections
import uz.itcode.ogoh.core.designsystem.theme.DeviceProfile
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme

/**
 * Screenshot of every gallery section (06 §9) at phone size in both themes.
 * Record: ./gradlew :core:designsystem:recordRoborazziDebug — verify: verifyRoborazziDebug.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class PhoneScreenshotTest(private val sectionId: String, private val dark: Boolean) {
    @Test
    fun section() = capture("phone", sectionId, dark, DeviceProfile.Phone)

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}-dark={1}")
        fun params(): List<Array<Any>> = gallerySections.flatMap {
            listOf(arrayOf<Any>(it.id, true), arrayOf(it.id, false))
        }
    }
}

/** Head units are always dark (06 §1.1); standard 1024×600 dp. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = HEAD_UNIT)
class HeadUnitScreenshotTest(private val sectionId: String) {
    @Test
    fun section() = capture("headunit", sectionId, true, DeviceProfile.HeadUnit)

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun params(): List<Array<Any>> = gallerySections.map { arrayOf(it.id) }
    }
}

const val PHONE = "w411dp-h891dp-port-xhdpi"
const val HEAD_UNIT = "w1024dp-h600dp-land-mdpi"

private fun capture(device: String, sectionId: String, dark: Boolean, profile: DeviceProfile) {
    val section = gallerySections.first { it.id == sectionId }
    val theme = if (dark) "dark" else "light"
    captureRoboImage("src/test/screenshots/$device/${sectionId}_$theme.png") {
        OgohTheme(darkTheme = dark, profile = profile, reduceMotion = true) {
            Box(Modifier.background(OgohTheme.colors.bgBase).padding(bottom = OgohTheme.dimens.sectionGap)) {
                GallerySectionBlock(section)
            }
        }
    }
}
