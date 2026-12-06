package uz.itcode.ogoh.core.designsystem.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import uz.itcode.ogoh.core.designsystem.R
import uz.itcode.ogoh.core.designsystem.component.DistanceReadout
import uz.itcode.ogoh.core.designsystem.component.OgohCard
import uz.itcode.ogoh.core.designsystem.component.OgohDivider
import uz.itcode.ogoh.core.designsystem.component.OgohListChevron
import uz.itcode.ogoh.core.designsystem.component.OgohListItem
import uz.itcode.ogoh.core.designsystem.component.OgohListValue
import uz.itcode.ogoh.core.designsystem.component.OgohSwitch
import uz.itcode.ogoh.core.designsystem.component.OgohToast
import uz.itcode.ogoh.core.designsystem.component.ReadoutSize
import uz.itcode.ogoh.core.designsystem.component.SpeedLimitSign
import uz.itcode.ogoh.core.designsystem.component.SpeedReadout
import uz.itcode.ogoh.core.designsystem.component.StatusDot
import uz.itcode.ogoh.core.designsystem.component.StatusStrip
import uz.itcode.ogoh.core.designsystem.icon.CameraTypeIcon
import uz.itcode.ogoh.core.designsystem.icon.OgohIcon
import uz.itcode.ogoh.core.designsystem.icon.OgohIconImage
import uz.itcode.ogoh.core.designsystem.icon.labelRes
import uz.itcode.ogoh.core.designsystem.theme.OgohIconSize
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme
import uz.itcode.ogoh.core.designsystem.theme.OgohTone
import uz.itcode.ogoh.core.model.CameraType

@Composable
internal fun ListSection() {
    var autostart by remember { mutableStateOf(true) }
    Column {
        OgohListItem(
            title = stringResource(R.string.gallery_sample_autostart),
            subtitle = stringResource(R.string.gallery_sample_autostart_hint),
            onClick = { autostart = !autostart },
            trailing = { OgohSwitch(autostart, { autostart = it }) },
        )
        OgohDivider()
        OgohListItem(
            title = stringResource(R.string.gallery_sample_update_db),
            onClick = {},
            trailing = { OgohListValue(stringResource(R.string.gallery_sample_db_version)) },
        )
        OgohDivider()
        OgohListItem(
            title = stringResource(R.string.gallery_sample_module),
            leadingIcon = OgohIcon.Bluetooth,
            onClick = {},
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusDot(OgohTone.Ok)
                    Spacer(Modifier.width(8.dp))
                    OgohListValue(stringResource(R.string.gallery_sample_connected))
                    Spacer(Modifier.width(8.dp))
                    OgohListChevron()
                }
            },
        )
        OgohDivider()
        OgohListItem(title = stringResource(R.string.gallery_sample_disabled), enabled = false, onClick = {})
    }
}

@Composable
internal fun SurfacesSection() {
    OgohCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BasicText(
                stringResource(R.string.gallery_sample_card_title),
                style = OgohTheme.type.title.copy(color = OgohTheme.colors.textPrimary),
            )
            BasicText(
                stringResource(R.string.gallery_sample_card_body),
                style = OgohTheme.type.body.copy(color = OgohTheme.colors.textSecondary),
            )
        }
    }
    OgohToast(stringResource(R.string.gallery_sample_overlay_hidden))
    OgohToast(
        message = stringResource(R.string.gallery_sample_sent),
        actionLabel = stringResource(R.string.gallery_sample_undo),
        onAction = {},
    )
}

@Composable
internal fun StatusSection() {
    SampleRow {
        OgohTone.entries.forEach { tone ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusDot(tone)
                Spacer(Modifier.width(8.dp))
                SampleCaption(tone.name)
            }
        }
    }
    val sync = stringResource(R.string.gallery_sample_sync)
    StatusStrip(OgohTone.Ok, gpsSatellites = 12, moduleConnected = false, syncText = sync, muted = true)
    StatusStrip(OgohTone.Ok, gpsSatellites = 9, moduleConnected = true, syncText = sync)
    StatusStrip(OgohTone.Caution)
}

@Composable
internal fun ReadoutsSection() {
    val dimens = OgohTheme.dimens
    SampleRow {
        SpeedLimitSign(70, 48.dp)
        SpeedLimitSign(70, 72.dp)
        SpeedLimitSign(110, 104.dp)
        SpeedLimitSign(null, dimens.signCard)
    }
    SampleRow {
        SpeedReadout(87)
        SpeedReadout(112, color = OgohTheme.colors.danger)
        SpeedReadout(null)
    }
    SampleRow {
        DistanceReadout(420)
        DistanceReadout(85, size = ReadoutSize.Medium)
        DistanceReadout(1234, size = ReadoutSize.Small)
    }
}

@Composable
internal fun IconsSection() {
    SampleRow {
        OgohIcon.entries.forEach { icon ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                OgohIconImage(icon, contentDescription = null, size = OgohIconSize.xl)
                SampleCaption(icon.name)
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CameraType.entries.forEach { type ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                CameraTypeIcon(type, size = OgohIconSize.xxl)
                Spacer(Modifier.width(12.dp))
                BasicText(
                    stringResource(type.labelRes),
                    style = OgohTheme.type.body.copy(color = OgohTheme.colors.textPrimary),
                )
            }
        }
    }
}
