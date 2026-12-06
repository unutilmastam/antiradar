package uz.itcode.ogoh

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import timber.log.Timber

/** Opens the Android share sheet with the field-test logs (11 §5), e.g. to send them to Telegram. */
internal fun shareFieldLogs(context: Context, files: List<File>) {
    if (files.isEmpty()) return
    val authority = context.packageName + ".files"
    val uris = ArrayList<Uri>(files.map { FileProvider.getUriForFile(context, authority, it) })
    val send = Intent(Intent.ACTION_SEND_MULTIPLE)
        .setType("text/csv")
        .putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
        context.startActivity(Intent.createChooser(send, null))
    } catch (e: ActivityNotFoundException) {
        Timber.w(e, "No app to share field logs")
    }
}
