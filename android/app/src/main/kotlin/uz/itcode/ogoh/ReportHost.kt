package uz.itcode.ogoh

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import uz.itcode.ogoh.feature.report.ReportSentToast
import uz.itcode.ogoh.feature.report.ReportSheet
import uz.itcode.ogoh.service.drive.DriveSession

/** Report sheet and the "Yuborildi · Bekor qilish" toast over the drive screen. */
@Composable
fun ReportHost(state: ReportState, session: DriveSession) {
    val scope = rememberCoroutineScope()
    var sentId by remember { mutableStateOf<String?>(null) }
    ReportSheet(
        session = state.openedAt,
        speedKmh = state.fix?.speedKmh ?: 0.0,
        onSend = { type ->
            val fix = state.fix
            state.close()
            if (fix != null) scope.launch { sentId = session.report(type, fix) }
        },
        onDismiss = state::close,
    )
    ReportSentToast(
        reportId = sentId,
        onUndo = { id ->
            sentId = null
            scope.launch { session.undoReport(id) }
        },
        onTimeout = { sentId = null },
    )
}
