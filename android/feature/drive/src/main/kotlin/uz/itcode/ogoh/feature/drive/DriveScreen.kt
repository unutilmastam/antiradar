package uz.itcode.ogoh.feature.drive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import uz.itcode.ogoh.core.designsystem.component.AlertBar
import uz.itcode.ogoh.core.designsystem.component.OgohDivider
import uz.itcode.ogoh.core.designsystem.component.SpeedReadout
import uz.itcode.ogoh.core.designsystem.component.StatusStrip
import uz.itcode.ogoh.core.designsystem.component.UpcomingList
import uz.itcode.ogoh.core.designsystem.component.VerifyPrompt
import uz.itcode.ogoh.core.designsystem.component.rememberCountdown
import uz.itcode.ogoh.core.designsystem.theme.OgohDriveLayout
import uz.itcode.ogoh.core.designsystem.theme.OgohSpace
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme
import uz.itcode.ogoh.core.model.VerifyRequest

/**
 * Main screen (docs/07-screens.md §1). Head units and phones in landscape use two columns
 * (§1.1); phones in portrait stack speed, card and list (§1.2).
 */
@Composable
fun DriveScreen(ui: DriveUi, actions: DriveActions, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxSize().background(OgohTheme.colors.bgBase)) {
        if (OgohTheme.profile.isHeadUnit || maxWidth > maxHeight) {
            WideLayout(ui, actions, maxWidth)
        } else {
            PortraitLayout(ui, actions)
        }
    }
}

@Composable
private fun WideLayout(ui: DriveUi, actions: DriveActions, width: Dp) {
    val dimens = OgohTheme.dimens
    Column(Modifier.fillMaxSize()) {
        Strip(ui)
        AlertBar(ui.barLevel)
        Row(Modifier.weight(1f).fillMaxWidth().padding(horizontal = dimens.screenEdge, vertical = OgohSpace.s4)) {
            val speedWidth = (width * OgohDriveLayout.SPEED_COLUMN_FRACTION)
                .coerceIn(OgohDriveLayout.speedColumnMin, OgohDriveLayout.speedColumnMax)
            Speed(ui, Modifier.width(speedWidth).fillMaxHeight())
            OgohDivider(Modifier.padding(vertical = OgohSpace.s4), vertical = true)
            Column(
                Modifier.weight(1f).fillMaxHeight().padding(start = OgohSpace.s6),
                verticalArrangement = Arrangement.spacedBy(dimens.itemGap),
            ) {
                DriveContentBlock(ui.content, actions, if (ui.content.centered) Modifier.weight(1f) else Modifier)
                if (ui.upcoming.isNotEmpty()) UpcomingList(ui.upcoming)
            }
        }
        Verify(ui, actions)
        DriveActionBar(ui.muted, ui.canReport, actions, wide = true)
    }
}

@Composable
private fun PortraitLayout(ui: DriveUi, actions: DriveActions) {
    val dimens = OgohTheme.dimens
    Column(Modifier.fillMaxSize()) {
        Strip(ui)
        AlertBar(ui.barLevel)
        Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = dimens.screenEdge)) {
            Speed(ui, Modifier.fillMaxWidth().fillMaxHeight(OgohDriveLayout.PHONE_SPEED_FRACTION))
            if (ui.content.centered) {
                DriveContentBlock(ui.content, actions, Modifier.weight(1f))
            } else {
                DriveContentBlock(ui.content, actions)
                if (ui.upcoming.isNotEmpty()) {
                    Spacer(Modifier.height(dimens.itemGap))
                    UpcomingList(ui.upcoming.take(1))
                }
                Spacer(Modifier.weight(1f))
            }
        }
        Verify(ui, actions)
        DriveActionBar(ui.muted, ui.canReport, actions, wide = false)
    }
}

/** "Bu yerda kamera bormidi?" above the action bar (07 §6); the session closes it after 8 s. */
@Composable
private fun Verify(ui: DriveUi, actions: DriveActions) {
    val remaining = rememberCountdown(ui.verify?.startedAtMs, VerifyRequest.TIMEOUT_MS)
    val request = ui.verify ?: return
    VerifyPrompt(
        type = request.target.type,
        remaining = remaining,
        onYes = { actions.onVerify(true) },
        onNo = { actions.onVerify(false) },
    )
}

@Composable
private fun Strip(ui: DriveUi) {
    StatusStrip(
        gpsTone = ui.gpsTone,
        modifier = Modifier.padding(horizontal = OgohTheme.dimens.screenEdge),
        gpsSatellites = ui.satellites,
        moduleConnected = ui.moduleConnected,
        muted = ui.muted,
    )
}

@Composable
private fun Speed(ui: DriveUi, modifier: Modifier) {
    val colors = OgohTheme.colors
    Box(modifier, contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            SpeedReadout(ui.speedKmh, color = if (ui.speedOver) colors.danger else colors.textPrimary)
            if (ui.simulation) {
                Spacer(Modifier.height(OgohSpace.s2))
                BasicText(
                    stringResource(R.string.drive_simulation),
                    style = OgohTheme.type.caption.copy(color = colors.info),
                )
            }
        }
    }
}
