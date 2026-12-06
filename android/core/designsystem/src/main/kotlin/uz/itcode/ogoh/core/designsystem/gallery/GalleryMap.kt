package uz.itcode.ogoh.core.designsystem.gallery

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import uz.itcode.ogoh.core.designsystem.map.MapImages
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme

/** Map symbols (07 §7): markers per type, STALE and live variants, heading sector, user arrow. */
@Composable
internal fun MapSection() {
    val colors = OgohTheme.colors
    val density = LocalDensity.current
    val images = remember(colors, density) { MapImages.render(colors, density) }
    SampleRow {
        images.values.forEach { Image(it.asImageBitmap(), contentDescription = null) }
    }
}
