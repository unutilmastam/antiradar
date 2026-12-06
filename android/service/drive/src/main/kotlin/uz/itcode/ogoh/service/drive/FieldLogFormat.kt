package uz.itcode.ogoh.service.drive

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import uz.itcode.ogoh.core.model.AlertEvent
import uz.itcode.ogoh.core.model.Fix

/**
 * CSV rows of the field-test log (11 §5). One row per GPS second, alert event or vote:
 * `time_ms,kind,lat,lng,speed_kmh,accuracy_m,camera_id,detail`. Kept plain so a report can be
 * built from it with any spreadsheet.
 */
internal object FieldLogFormat {
    const val HEADER = "time_ms,kind,lat,lng,speed_kmh,accuracy_m,camera_id,detail"

    fun fileName(nowMs: Long, zone: TimeZone = TimeZone.getDefault()): String {
        val format = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).apply { timeZone = zone }
        return format.format(Date(nowMs)) + ".csv"
    }

    fun fix(fix: Fix): String =
        row(fix.timeMs, if (fix.isPredicted) "predicted" else "fix", fix, accuracy = true, cameraId = null, detail = "")

    fun event(nowMs: Long, fix: Fix?, event: AlertEvent): String {
        val (kind, detail) = when (event) {
            is AlertEvent.Started ->
                "started" to "type=${event.type.name} limit=${event.speedLimit ?: ""} group=${event.groupSize} " +
                    "distance=${event.distanceM.toInt()}"
            is AlertEvent.Joined -> "joined" to "leader=${event.leaderId}"
            is AlertEvent.Near -> "near" to "over=${event.overLimit}"
            is AlertEvent.Over -> "over" to ""
            is AlertEvent.OverBeep -> "over_beep" to ""
            is AlertEvent.Passed -> "passed" to ""
            is AlertEvent.Cancelled -> "cancelled" to ""
            is AlertEvent.AverageStarted -> "average_started" to "section=${event.sectionId}"
            is AlertEvent.AverageOver -> "average_over" to "section=${event.sectionId}"
            is AlertEvent.AverageEnded -> "average_ended" to "section=${event.sectionId}"
        }
        return row(nowMs, kind, fix, accuracy = false, cameraId = event.cameraId, detail = detail)
    }

    /** "Ha" / "Yo'q" on a prompt or a marker; [target] is `camera` or `live`. */
    fun vote(nowMs: Long, fix: Fix?, target: String, id: Int, yes: Boolean): String =
        row(nowMs, "vote", fix, accuracy = false, cameraId = id, detail = "$target ${if (yes) "yes" else "no"}")

    private fun row(timeMs: Long, kind: String, fix: Fix?, accuracy: Boolean, cameraId: Int?, detail: String) = listOf(
        timeMs.toString(),
        kind,
        fix?.let { "%.6f".format(Locale.US, it.point.lat) }.orEmpty(),
        fix?.let { "%.6f".format(Locale.US, it.point.lng) }.orEmpty(),
        fix?.let { "%.1f".format(Locale.US, it.speedKmh) }.orEmpty(),
        fix?.takeIf { accuracy }?.let { "%.0f".format(Locale.US, it.accuracyM) }.orEmpty(),
        cameraId?.toString().orEmpty(),
        detail,
    ).joinToString(",")
}
