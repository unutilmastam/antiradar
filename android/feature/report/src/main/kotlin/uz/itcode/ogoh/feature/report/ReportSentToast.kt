package uz.itcode.ogoh.feature.report

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.delay
import uz.itcode.ogoh.core.designsystem.component.OgohToast
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme

/** How long "Yuborildi · Bekor qilish" stays (07 §5); the outbox waits this long before sending. */
const val UNDO_TOAST_MS = 5_000L

/** "Yuborildi" with "Bekor qilish" at the bottom for 5 s. `null` [reportId] = hidden. */
@Composable
fun ReportSentToast(reportId: String?, onUndo: (String) -> Unit, onTimeout: () -> Unit) {
    val timeout by rememberUpdatedState(onTimeout)
    LaunchedEffect(reportId) {
        if (reportId != null) {
            delay(UNDO_TOAST_MS)
            timeout()
        }
    }
    if (reportId == null) return
    Box(Modifier.fillMaxSize().padding(OgohTheme.dimens.screenEdge), contentAlignment = Alignment.BottomCenter) {
        OgohToast(
            message = stringResource(R.string.report_sent),
            actionLabel = stringResource(R.string.report_undo),
            onAction = { onUndo(reportId) },
        )
    }
}
