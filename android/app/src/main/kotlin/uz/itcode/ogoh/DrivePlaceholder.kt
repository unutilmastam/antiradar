package uz.itcode.ogoh

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import kotlin.math.roundToInt
import uz.itcode.ogoh.core.designsystem.component.SpeedReadout
import uz.itcode.ogoh.core.designsystem.component.StatusStrip
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme
import uz.itcode.ogoh.core.designsystem.theme.OgohTone
import uz.itcode.ogoh.core.model.GpsStatus
import uz.itcode.ogoh.core.model.LocationState

/** Live GPS status, speed and camera database size until the Drive screen arrives (Phase 4). */
@Composable
internal fun DrivePlaceholder(state: LocationState, cameraCount: Int, dataVersion: Long) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OgohTheme.colors.bgBase)
            .safeDrawingPadding(),
    ) {
        StatusStrip(
            gpsTone = state.status.tone,
            gpsSatellites = state.satellitesUsed,
            modifier = Modifier.fillMaxWidth(),
        )
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val speed = state.fix?.takeIf { state.status == GpsStatus.OK || state.status == GpsStatus.PREDICTED }
            SpeedReadout(speedKmh = speed?.speedKmh?.roundToInt())
        }
        BasicText(
            text = stringResource(R.string.placeholder_database, cameraCount, dataVersion),
            style = OgohTheme.type.caption.copy(color = OgohTheme.colors.textTertiary),
            modifier = Modifier.padding(OgohTheme.dimens.screenEdge),
        )
    }
}

/** GPS dot colour (06 §4.1 status strip). */
internal val GpsStatus.tone: OgohTone
    get() = when (this) {
        GpsStatus.OK -> OgohTone.Ok
        GpsStatus.PREDICTED, GpsStatus.WEAK -> OgohTone.Caution
        GpsStatus.LOST -> OgohTone.Danger
        GpsStatus.SEARCHING -> OgohTone.Neutral
    }
