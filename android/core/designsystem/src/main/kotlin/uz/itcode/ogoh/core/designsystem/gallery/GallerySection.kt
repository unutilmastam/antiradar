package uz.itcode.ogoh.core.designsystem.gallery

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import uz.itcode.ogoh.core.designsystem.R
import uz.itcode.ogoh.core.designsystem.component.OgohSectionHeader
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme

/** One block of the component gallery; also the unit of the screenshot tests. */
class GallerySection(val id: String, @StringRes val title: Int, val content: @Composable () -> Unit)

/** Every component from 06 §9 in all its states. */
val gallerySections: List<GallerySection> = listOf(
    GallerySection("tokens", R.string.gallery_section_tokens) { TokensSection() },
    GallerySection("buttons", R.string.gallery_section_buttons) { ButtonsSection() },
    GallerySection("selection", R.string.gallery_section_selection) { SelectionSection() },
    GallerySection("list", R.string.gallery_section_list) { ListSection() },
    GallerySection("surfaces", R.string.gallery_section_surfaces) { SurfacesSection() },
    GallerySection("status", R.string.gallery_section_status) { StatusSection() },
    GallerySection("readouts", R.string.gallery_section_readouts) { ReadoutsSection() },
    GallerySection("icons", R.string.gallery_section_icons) { IconsSection() },
    GallerySection("alerts", R.string.gallery_section_alerts) { AlertsSection() },
    GallerySection("average", R.string.gallery_section_average) { AverageSection() },
    GallerySection("verify", R.string.gallery_section_verify) { VerifySection() },
    GallerySection("sheet", R.string.gallery_section_sheet) { SheetSection() },
    GallerySection("map", R.string.gallery_section_map) { MapSection() },
    GallerySection("overlay", R.string.gallery_section_overlay) { OverlaySection() },
)

/** Section title + content with screen-edge padding. */
@Composable
fun GallerySectionBlock(section: GallerySection, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        OgohSectionHeader(stringResource(section.title))
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = OgohTheme.dimens.screenEdge),
            verticalArrangement = Arrangement.spacedBy(OgohTheme.dimens.itemGap),
        ) {
            section.content()
        }
    }
}

/** Wrapping row of samples. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SampleRow(content: @Composable () -> Unit) {
    val gap = OgohTheme.dimens.itemGap
    FlowRow(horizontalArrangement = Arrangement.spacedBy(gap), verticalArrangement = Arrangement.spacedBy(gap)) {
        content()
    }
}

/** Small caption under a sample, e.g. a token name. */
@Composable
internal fun SampleCaption(text: String) {
    BasicText(text, style = OgohTheme.type.caption.copy(color = OgohTheme.colors.textTertiary))
}
