package uz.itcode.ogoh.core.location.simulation

import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import uz.itcode.ogoh.core.location.RawLocation

/**
 * Reads GPX 1.0 tracks (`<trkpt>` with `<time>`, optional `<speed>` m/s, `<course>`, `<hdop>`) for
 * the simulation (docs/11-quality.md §2). Times become milliseconds from the first point.
 */
object Gpx {
    private const val DEFAULT_ACCURACY_M = 5.0
    private const val METERS_PER_HDOP = 5.0

    fun parse(input: InputStream): List<RawLocation> {
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(input)
        val points = document.getElementsByTagName("trkpt")
        val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        var firstMs: Long? = null
        return (0 until points.length).map { i ->
            val element = points.item(i) as Element
            val epochMs = requireNotNull(format.parse(element.child("time") ?: error("trkpt $i has no time"))).time
            val start = firstMs ?: epochMs.also { firstMs = it }
            RawLocation(
                lat = element.getAttribute("lat").toDouble(),
                lng = element.getAttribute("lon").toDouble(),
                accuracyM = element.child("hdop")?.toDouble()?.times(METERS_PER_HDOP) ?: DEFAULT_ACCURACY_M,
                timeMs = epochMs - start,
                speedMps = element.child("speed")?.toDouble(),
                bearingDeg = element.child("course")?.toDouble(),
            )
        }
    }

    private fun Element.child(name: String): String? {
        val nodes = getElementsByTagName(name)
        return if (nodes.length == 0) null else nodes.item(0).textContent.trim()
    }
}
