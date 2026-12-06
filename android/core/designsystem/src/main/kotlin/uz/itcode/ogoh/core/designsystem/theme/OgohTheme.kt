package uz.itcode.ogoh.core.designsystem.theme

import android.content.res.Configuration
import android.provider.Settings
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import uz.itcode.ogoh.core.designsystem.theme.OgohPalette.Companion.nightDimmed

private val LocalColors = staticCompositionLocalOf { OgohPalette.Dark.toColors(isDark = true) }
private val LocalTypography = staticCompositionLocalOf { OgohTypography.forProfile(DeviceProfile.Phone) }
private val LocalDimens = staticCompositionLocalOf { OgohDimens.Phone }
private val LocalProfile = staticCompositionLocalOf { DeviceProfile.Phone }
private val LocalMotion = staticCompositionLocalOf { OgohMotion(reduced = false) }

/**
 * Root of every OGOH screen. Dark is the default and is always used on head units (06 §1.1).
 *
 * @param nightDim 06 §1.4 night dimming; applies to the dark theme only.
 */
@Composable
fun OgohTheme(
    darkTheme: Boolean = true,
    profile: DeviceProfile = rememberDeviceProfile(),
    nightDim: Boolean = false,
    reduceMotion: Boolean = rememberReduceMotion(),
    content: @Composable () -> Unit,
) {
    val dark = darkTheme || profile.isHeadUnit
    val colors = remember(dark, nightDim) {
        val palette = if (dark) OgohPalette.Dark else OgohPalette.Light
        (if (dark && nightDim) palette.nightDimmed() else palette).toColors(isDark = dark)
    }
    val typography = remember(profile) { OgohTypography.forProfile(profile) }
    val dimens = remember(profile) { OgohDimens.forProfile(profile) }
    val selection = remember(colors) {
        TextSelectionColors(handleColor = colors.textPrimary, backgroundColor = colors.borderStrong)
    }
    CompositionLocalProvider(
        LocalColors provides colors,
        LocalTypography provides typography,
        LocalDimens provides dimens,
        LocalProfile provides profile,
        LocalMotion provides OgohMotion(reduceMotion),
        LocalTextSelectionColors provides selection,
        content = content,
    )
}

/** Token accessors: `OgohTheme.colors.bgBase`, `OgohTheme.type.title`, ... */
object OgohTheme {
    val colors: OgohColors
        @Composable @ReadOnlyComposable
        get() = LocalColors.current

    val type: OgohTypography
        @Composable @ReadOnlyComposable
        get() = LocalTypography.current

    val dimens: OgohDimens
        @Composable @ReadOnlyComposable
        get() = LocalDimens.current

    val profile: DeviceProfile
        @Composable @ReadOnlyComposable
        get() = LocalProfile.current

    val motion: OgohMotion
        @Composable @ReadOnlyComposable
        get() = LocalMotion.current
}

/** Classifies the current screen (06 §2.2). */
@Composable
fun rememberDeviceProfile(override: DeviceClassOverride = DeviceClassOverride.Auto): DeviceProfile {
    val configuration = LocalConfiguration.current
    return remember(configuration, override) {
        val carMode = configuration.uiMode and Configuration.UI_MODE_TYPE_MASK == Configuration.UI_MODE_TYPE_CAR
        resolveDeviceProfile(
            ScreenInfo(
                widthDp = configuration.screenWidthDp,
                heightDp = configuration.screenHeightDp,
                smallestWidthDp = configuration.smallestScreenWidthDp,
                isCarMode = carMode,
            ),
            override,
        )
    }
}

/** True when the system animator duration scale is 0 ("Remove animations"). */
@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}
