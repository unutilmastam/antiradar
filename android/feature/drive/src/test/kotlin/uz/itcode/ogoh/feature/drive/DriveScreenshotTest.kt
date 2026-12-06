package uz.itcode.ogoh.feature.drive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import uz.itcode.ogoh.core.designsystem.theme.DeviceProfile
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme

/**
 * Every drive-screen state (07 §1–2) on a phone in portrait (both themes) and on a 1024×600
 * head unit. Record: ./gradlew :feature:drive:recordRoborazziDebug.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class PhoneDriveScreenshotTest(private val state: String, private val dark: Boolean) {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun screen() = compose.capture("phone", state, dark, DeviceProfile.Phone)

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}-dark={1}")
        fun params(): List<Array<Any>> = DriveSamples.all.keys.flatMap {
            listOf(arrayOf<Any>(it, true), arrayOf(it, false))
        }
    }
}

@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w1024dp-h600dp-land-mdpi")
class HeadUnitDriveScreenshotTest(private val state: String) {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun screen() = compose.capture("headunit", state, true, DeviceProfile.HeadUnit)

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun params(): List<Array<Any>> = DriveSamples.all.keys.map { arrayOf(it) }
    }
}

private fun ComposeContentTestRule.capture(device: String, state: String, dark: Boolean, profile: DeviceProfile) {
    val ui = DriveUi.from(DriveSamples.all.getValue(state))
    setContent {
        OgohTheme(darkTheme = dark, profile = profile, reduceMotion = true) {
            // Captured by tag like the gallery: onRoot() came out as the bare window background.
            Box(Modifier.fillMaxSize().testTag(TAG)) {
                DriveScreen(ui, DriveActions())
            }
        }
    }
    onNodeWithTag(TAG).captureRoboImage("src/test/screenshots/$device/${state}_${if (dark) "dark" else "light"}.png")
}

private const val TAG = "drive"
