package uz.itcode.ogoh.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Country name for a pack code; an unknown code (newer server) shows as is. */
@Composable
internal fun regionName(code: String): String = when (code) {
    "UZ" -> stringResource(R.string.region_uz)
    "RU" -> stringResource(R.string.region_ru)
    "KZ" -> stringResource(R.string.region_kz)
    "KG" -> stringResource(R.string.region_kg)
    "TJ" -> stringResource(R.string.region_tj)
    "TM" -> stringResource(R.string.region_tm)
    else -> code
}

/** "51 KB", "1,2 MB". */
@Composable
internal fun sizeText(bytes: Long): String {
    val locale = Locale.getDefault()
    return if (bytes < BYTES_PER_MB) {
        stringResource(R.string.size_kb, (bytes + BYTES_PER_KB - 1) / BYTES_PER_KB)
    } else {
        val format = DecimalFormat("0.0", DecimalFormatSymbols.getInstance(locale))
        stringResource(R.string.size_mb, format.format(bytes.toDouble() / BYTES_PER_MB))
    }
}

/** "4 120" with the locale's grouping. */
internal fun countText(count: Int): String = NumberFormat.getIntegerInstance(Locale.getDefault()).format(count)

/** "06.12 09:14" in the phone's time zone. */
internal fun syncedText(epochMs: Long): String = SimpleDateFormat("dd.MM HH:mm", Locale.ROOT).format(Date(epochMs))

private const val BYTES_PER_KB = 1024L
private const val BYTES_PER_MB = 1024L * 1024L
