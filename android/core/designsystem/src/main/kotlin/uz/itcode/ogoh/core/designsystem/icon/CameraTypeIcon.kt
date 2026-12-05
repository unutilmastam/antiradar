package uz.itcode.ogoh.core.designsystem.icon

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import uz.itcode.ogoh.core.designsystem.R
import uz.itcode.ogoh.core.designsystem.theme.OgohIconSize
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme
import uz.itcode.ogoh.core.model.CameraType

/** Custom camera icon for each object type (06 §6.1). */
val CameraType.icon: OgohIcon
    get() = when (this) {
        CameraType.SPEED_FIXED -> OgohIcon.CamSpeed
        CameraType.AVG_START, CameraType.AVG_END -> OgohIcon.CamAverage
        CameraType.RED_LIGHT -> OgohIcon.CamRedlight
        CameraType.LANE -> OgohIcon.CamLane
        CameraType.STOP_LINE -> OgohIcon.CamStopline
        CameraType.POLICE_POST -> OgohIcon.PolicePost
        CameraType.DUMMY -> OgohIcon.CamDummy
        CameraType.MOBILE_RADAR -> OgohIcon.RadarMobile
    }

/** Human name of the type, e.g. "Tezlik kamerasi". */
@get:StringRes
val CameraType.labelRes: Int
    get() = when (this) {
        CameraType.SPEED_FIXED -> R.string.ds_type_speed_fixed
        CameraType.AVG_START -> R.string.ds_type_avg_start
        CameraType.AVG_END -> R.string.ds_type_avg_end
        CameraType.RED_LIGHT -> R.string.ds_type_red_light
        CameraType.LANE -> R.string.ds_type_lane
        CameraType.STOP_LINE -> R.string.ds_type_stop_line
        CameraType.POLICE_POST -> R.string.ds_type_police_post
        CameraType.DUMMY -> R.string.ds_type_dummy
        CameraType.MOBILE_RADAR -> R.string.ds_type_mobile_radar
    }

/**
 * Camera type icon. Color stays neutral unless it carries state, e.g. [OgohTheme.colors.info]
 * for live reports (07 §1.3).
 */
@Composable
fun CameraTypeIcon(
    type: CameraType,
    modifier: Modifier = Modifier,
    size: Dp = OgohIconSize.lg,
    tint: Color = OgohTheme.colors.textPrimary,
    describe: Boolean = false,
) {
    OgohIconImage(
        icon = type.icon,
        contentDescription = if (describe) stringResource(type.labelRes) else null,
        modifier = modifier,
        size = size,
        tint = tint,
    )
}
