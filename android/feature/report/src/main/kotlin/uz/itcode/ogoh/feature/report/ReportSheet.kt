package uz.itcode.ogoh.feature.report

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.delay
import uz.itcode.ogoh.core.designsystem.component.OgohSheet
import uz.itcode.ogoh.core.designsystem.component.ReportOption
import uz.itcode.ogoh.core.designsystem.component.ReportPanel
import uz.itcode.ogoh.core.designsystem.component.rememberCountdown
import uz.itcode.ogoh.core.designsystem.icon.labelRes
import uz.itcode.ogoh.core.model.CameraType

/**
 * "Nima ko'rdingiz?" (07 §5). [session] identifies one opening (e.g. the time of the tap): a
 * new value restarts at the main step with a fresh 8 s countdown; `null` hides the sheet.
 * Position, heading and speed were captured by the caller at the tap.
 */
@Composable
fun ReportSheet(session: Long?, speedKmh: Double, onSend: (CameraType) -> Unit, onDismiss: () -> Unit) {
    var step by remember(session) { mutableStateOf(ReportStep.MAIN) }
    val send by rememberUpdatedState(onSend)
    val remaining = rememberCountdown(session?.let { it to step }, ReportChoices.TIMEOUT_MS)
    LaunchedEffect(session, step) {
        if (session != null) {
            delay(ReportChoices.TIMEOUT_MS)
            send(ReportChoices.timeout(step))
        }
    }
    OgohSheet(visible = session != null, onDismissRequest = onDismiss) {
        val title = stringResource(if (step == ReportStep.MAIN) R.string.report_title else R.string.report_other_title)
        val options = when (step) {
            ReportStep.MAIN -> ReportChoices.Main.map { it.option() }
            ReportStep.OTHER -> ReportChoices.Other.map { ReportOption(it, stringResource(it.labelRes)) }
        }
        ReportPanel(title, remaining, options, onPick = { index ->
            when (val outcome = ReportChoices.pick(step, index, speedKmh)) {
                is ReportChoices.Outcome.Send -> send(outcome.type)
                ReportChoices.Outcome.OpenOther -> step = ReportStep.OTHER
            }
        })
    }
}

@Composable
private fun CameraType?.option(): ReportOption = when (this) {
    null -> ReportOption(CameraType.LANE, stringResource(R.string.report_other))
    CameraType.SPEED_FIXED -> ReportOption(this, stringResource(R.string.report_fixed))
    else -> ReportOption(this, stringResource(labelRes))
}
