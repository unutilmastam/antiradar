package uz.itcode.ogoh.core.designsystem.screenshot

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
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
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun section() = compose.capture("phone", sectionId, dark, DeviceProfile.Phone)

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
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun section() = compose.capture("headunit", sectionId, true, DeviceProfile.HeadUnit)

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun params(): List<Array<Any>> = gallerySections.map { arrayOf(it.id) }
    }
}

// Window widths are the real ones (phone 411 dp, head unit 1024 dp). The height is large so long
// sections are laid out completely; only the section node itself is captured. The profile is
// passed explicitly, so the tall window does not change the device class.
const val PHONE = "w411dp-h3000dp-xhdpi"
const val HEAD_UNIT = "w1024dp-h3000dp-mdpi"

private const val TAG = "section"

private fun ComposeContentTestRule.capture(device: String, sectionId: String, dark: Boolean, profile: DeviceProfile) {
    val section = gallerySections.first { it.id == sectionId }
    val theme = if (dark) "dark" else "light"
    setContent {
        OgohTheme(darkTheme = dark, profile = profile, reduceMotion = true) {
            Box(
                Modifier
                    .testTag(TAG)
                    .background(OgohTheme.colors.bgBase)
                    .padding(bottom = OgohTheme.dimens.sectionGap),
            ) {
                GallerySectionBlock(section)
            }
        }
    }
    onNodeWithTag(TAG).captureRoboImage("src/test/screenshots/$device/${sectionId}_$theme.png")
}
