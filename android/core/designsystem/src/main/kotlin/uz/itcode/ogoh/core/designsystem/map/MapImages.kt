package uz.itcode.ogoh.core.designsystem.map

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import uz.itcode.ogoh.core.designsystem.icon.OgohIcon
import uz.itcode.ogoh.core.designsystem.icon.icon
import uz.itcode.ogoh.core.designsystem.theme.OgohColors
import uz.itcode.ogoh.core.model.CameraType

/** Map symbol sizes (07 §7). */
object OgohMapSizes {
    val marker = 28.dp
    val markerIcon = 16.dp
    val markerBorder = 1.dp
    val sectorRadius = 36.dp
    const val SECTOR_DEGREES = 40f
    const val SECTOR_ALPHA = 0.35f
    val userArrow = 24.dp
    val userOutline = 1.5.dp
}

/**
 * Bitmaps for the map style's symbol layers, drawn from the design-system icons and colours so
 * markers match the rest of the app. Image ids are referenced by the style JSON and the GeoJSON
 * `icon` property built in `:feature:map`.
 */
object MapImages {
    const val SECTOR = "ogoh-sector"
    const val USER = "ogoh-user"
    private const val GRID = 24f
    private const val ICON_STROKE = 2f
    private const val DASH_ON = 3f
    private const val DASH_OFF = 2f
    private const val UP_DEG = -90f

    /** `ogoh-cam-speed_fixed`, `…-stale` (dashed border) or `…-live` (info coloured icon). */
    fun markerId(type: CameraType, stale: Boolean = false, live: Boolean = false): String {
        val suffix = when {
            live -> "-live"
            stale -> "-stale"
            else -> ""
        }
        return "ogoh-cam-${type.name.lowercase()}$suffix"
    }

    fun render(colors: OgohColors, density: Density): Map<String, Bitmap> {
        val images = LinkedHashMap<String, Bitmap>()
        for (type in CameraType.entries) {
            images[markerId(type)] = marker(type.icon, colors, density, stale = false, iconColor = colors.textPrimary)
            images[markerId(type, stale = true)] =
                marker(type.icon, colors, density, stale = true, iconColor = colors.textSecondary)
            images[markerId(type, live = true)] =
                marker(type.icon, colors, density, stale = false, iconColor = colors.info)
        }
        images[SECTOR] = sector(colors.textSecondary, density)
        images[USER] = userArrow(colors, density)
        return images
    }

    private fun marker(icon: OgohIcon, colors: OgohColors, density: Density, stale: Boolean, iconColor: Color): Bitmap {
        val size = density.px(OgohMapSizes.marker)
        val bitmap = Bitmap.createBitmap(size.toInt(), size.toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val border = density.px(OgohMapSizes.markerBorder)
        val radius = size / 2 - border
        canvas.drawCircle(size / 2, size / 2, radius, fill(colors.bgRaised))
        val ring = stroke(colors.borderStrong, border)
        if (stale) ring.pathEffect = DashPathEffect(floatArrayOf(density.px(DASH_ON.dp), density.px(DASH_OFF.dp)), 0f)
        canvas.drawCircle(size / 2, size / 2, radius, ring)
        val iconSize = density.px(OgohMapSizes.markerIcon)
        val scale = iconSize / GRID
        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate((size - iconSize) / 2, (size - iconSize) / 2)
        }
        val paint = stroke(iconColor, ICON_STROKE * scale).apply {
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        icon.paths.forEach { data ->
            val path = PathParser().parsePathString(data).toPath().asAndroidPath()
            path.transform(matrix)
            canvas.drawPath(path, paint)
        }
        return bitmap
    }

    /** 40° wedge pointing up (north); the style rotates it by the camera heading. */
    private fun sector(color: Color, density: Density): Bitmap {
        val radius = density.px(OgohMapSizes.sectorRadius)
        val size = (radius * 2).toInt()
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val oval = RectF(0f, 0f, radius * 2, radius * 2)
        val paint = fill(color.copy(alpha = OgohMapSizes.SECTOR_ALPHA))
        Canvas(bitmap).drawArc(oval, UP_DEG - OgohMapSizes.SECTOR_DEGREES / 2, OgohMapSizes.SECTOR_DEGREES, true, paint)
        return bitmap
    }

    /** Arrow pointing up, `fill.primary` with a `bg.base` outline (07 §7). */
    @Suppress("MagicNumber") // Arrow outline on the 24-unit icon grid.
    private fun userArrow(colors: OgohColors, density: Density): Bitmap {
        val size = density.px(OgohMapSizes.userArrow)
        val bitmap = Bitmap.createBitmap(size.toInt(), size.toInt(), Bitmap.Config.ARGB_8888)
        val s = size / GRID
        val arrow = Path().apply {
            moveTo(12f * s, 2f * s)
            lineTo(20f * s, 21f * s)
            lineTo(12f * s, 17f * s)
            lineTo(4f * s, 21f * s)
            close()
        }
        val canvas = Canvas(bitmap)
        canvas.drawPath(arrow, fill(colors.fillPrimary))
        canvas.drawPath(arrow, stroke(colors.bgBase, density.px(OgohMapSizes.userOutline)))
        return bitmap
    }

    private fun fill(color: Color) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        this.color = color.toArgb()
    }

    private fun stroke(color: Color, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = width
        this.color = color.toArgb()
    }

    private fun Density.px(dp: Dp): Float = dp.toPx()
}
