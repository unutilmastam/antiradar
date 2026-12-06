package uz.itcode.ogoh.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max

/** Fixed 4 dp spacing scale (06 §3). Only these values are allowed. */
object OgohSpace {
    val s1 = 4.dp
    val s2 = 8.dp
    val s3 = 12.dp
    val s4 = 16.dp
    val s5 = 20.dp
    val s6 = 24.dp
    val s8 = 32.dp
    val s10 = 40.dp
    val s12 = 48.dp
    val s16 = 64.dp
}

/** Corner radii (06 §4). 12 dp is the maximum except circles. */
object OgohRadius {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
}

/** Icon sizes (06 §6). */
object OgohIconSize {
    val sm = 16.dp
    val md = 20.dp
    val lg = 24.dp
    val xl = 32.dp
    val xxl = 48.dp
}

/** Sizes that depend on the device class (06 §3–§7, 07). */
@Immutable
data class OgohDimens(
    val screenEdge: Dp,
    val cardPadding: Dp,
    val itemGap: Dp,
    val sectionGap: Dp,
    val listRow: Dp,
    val touchMin: Dp,
    val touchPrimary: Dp,
    val touchGap: Dp,
    val strokeHairline: Dp,
    val strokeFocus: Dp,
    val strokeAlert: Dp,
    val iconStroke: Dp,
    val segmentedHeight: Dp,
    val sliderThumb: Dp,
    val statusStripHeight: Dp,
    val alertCardPadding: Dp,
    val alertIcon: Dp,
    val signCard: Dp,
    val signList: Dp,
    val verifyHeight: Dp,
    val sheetSideWidth: Dp,
    /** Drive screen bottom bar (07 §1.1–1.2); its buttons are `OgohButtonSize.Driver`. */
    val actionBarHeight: Dp,
    /** Square map controls (07 §7): locate, and +/− on head units. */
    val mapControl: Dp,
    /** Report sheet tile height (07 §5); tiles are spaced by [itemGap]. */
    val reportTile: Dp,
) {
    companion object {
        private val MinCompactTouch = 56.dp

        val Phone = OgohDimens(
            screenEdge = 16.dp,
            cardPadding = 16.dp,
            itemGap = 12.dp,
            sectionGap = 24.dp,
            listRow = 56.dp,
            touchMin = 48.dp,
            touchPrimary = 52.dp,
            touchGap = 8.dp,
            strokeHairline = 1.dp,
            strokeFocus = 2.dp,
            strokeAlert = 2.dp,
            iconStroke = 1.75.dp,
            segmentedHeight = 44.dp,
            sliderThumb = 24.dp,
            statusStripHeight = 32.dp,
            alertCardPadding = 16.dp,
            alertIcon = 32.dp,
            signCard = 72.dp,
            signList = 48.dp,
            verifyHeight = 96.dp,
            sheetSideWidth = 440.dp,
            actionBarHeight = 88.dp,
            mapControl = 56.dp,
            reportTile = 112.dp,
        )

        val HeadUnit = OgohDimens(
            screenEdge = 24.dp,
            cardPadding = 20.dp,
            itemGap = 16.dp,
            sectionGap = 32.dp,
            listRow = 72.dp,
            touchMin = 64.dp,
            touchPrimary = 72.dp,
            touchGap = 16.dp,
            strokeHairline = 1.dp,
            strokeFocus = 2.dp,
            strokeAlert = 3.dp,
            iconStroke = 2.dp,
            segmentedHeight = 56.dp,
            sliderThumb = 32.dp,
            statusStripHeight = 40.dp,
            alertCardPadding = 20.dp,
            alertIcon = 48.dp,
            signCard = 104.dp,
            signList = 48.dp,
            verifyHeight = 104.dp,
            sheetSideWidth = 440.dp,
            actionBarHeight = 96.dp,
            mapControl = 72.dp,
            reportTile = 136.dp,
        )

        fun forProfile(profile: DeviceProfile): OgohDimens = when {
            !profile.isHeadUnit -> Phone
            !profile.compact -> HeadUnit
            else -> compact(profile.scale)
        }

        private fun compact(s: Float): OgohDimens = HeadUnit.run {
            copy(
                screenEdge = screenEdge * s,
                cardPadding = cardPadding * s,
                itemGap = itemGap * s,
                sectionGap = sectionGap * s,
                listRow = max(listRow * s, MinCompactTouch),
                touchMin = max(touchMin * s, MinCompactTouch),
                touchPrimary = max(touchPrimary * s, MinCompactTouch),
                touchGap = touchGap * s,
                segmentedHeight = max(segmentedHeight * s, MinCompactTouch),
                sliderThumb = sliderThumb * s,
                statusStripHeight = statusStripHeight * s,
                alertCardPadding = alertCardPadding * s,
                alertIcon = alertIcon * s,
                signCard = signCard * s,
                verifyHeight = verifyHeight * s,
                sheetSideWidth = sheetSideWidth * s,
                actionBarHeight = actionBarHeight * s,
                mapControl = max(mapControl * s, MinCompactTouch),
                reportTile = max(reportTile * s, MinCompactTouch),
            )
        }
    }
}

/** Drive screen proportions (07 §1.1–1.2). */
object OgohDriveLayout {
    /** Head unit: speed column is 38% of the width, 280..420 dp. */
    const val SPEED_COLUMN_FRACTION = 0.38f
    val speedColumnMin = 280.dp
    val speedColumnMax = 420.dp

    /** Phone portrait: the speed block takes 30% of the height. */
    const val PHONE_SPEED_FRACTION = 0.3f
}
