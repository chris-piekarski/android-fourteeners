package com.cpiekarski.fourteeners.data

import android.content.Context
import android.content.res.XmlResourceParser
import android.location.Location
import com.cpiekarski.fourteeners.R
import com.cpiekarski.fourteeners.utils.Mountain
import com.cpiekarski.fourteeners.utils.SRLOG
import java.util.TreeMap
import kotlin.math.cos
import kotlin.math.max

/**
 * Official Colorado fourteeners loaded from mountain_data.xml.
 * Peaks with rank <= 0 are unofficial and are left out.
 */
class PeakCatalog(context: Context) {
    private val mountains = TreeMap<String, Mountain>()
    private val ranges = TreeMap<String, ArrayList<String>>()

    init {
        parse(context.applicationContext)
    }

    fun ranges(): List<String> = ranges.keys.toList()

    fun namesInRange(range: String): List<String>? = ranges[range]?.toList()

    fun allNames(): List<String> = mountains.keys.toList()

    fun size(): Int = mountains.size

    fun peak(name: String): Mountain? = mountains[name]

    fun peak(name: String, range: String): Mountain? {
        val mountain = mountains[name] ?: return null
        return if (mountain.getRange() == range) mountain else null
    }

    fun all(): List<Mountain> = mountains.values.toList()

    fun peaksInRange(range: String): List<Mountain> {
        return namesInRange(range).orEmpty().mapNotNull { peak(it) }
    }

    /**
     * Box around the summits in [range], expanded by [marginKm]. Radar and lightning use this.
     */
    fun rangeBox(range: String, marginKm: Double = RANGE_MARGIN_KM): RangeBox? {
        val peaks = peaksInRange(range)
        if (peaks.isEmpty()) return null
        val lats = peaks.map { it.getLatitude() }
        val lons = peaks.map { it.getLongitude() }
        val midLat = lats.average()
        val latMargin = marginKm / KM_PER_DEGREE
        val lonScale = max(0.2, cos(Math.toRadians(midLat)))
        val lonMargin = marginKm / (KM_PER_DEGREE * lonScale)
        return RangeBox(
            west = lons.min() - lonMargin,
            south = lats.min() - latMargin,
            east = lons.max() + lonMargin,
            north = lats.max() + latMargin,
            centerLat = midLat,
            centerLon = lons.average()
        )
    }

    /**
     * Nearest official peaks. With no fix, the first [limit] names in alphabetical order.
     */
    fun nearest(location: Location?, limit: Int): List<Mountain> {
        val peaks = all()
        if (location == null) {
            return peaks.take(limit)
        }
        return peaks
            .map { mountain -> mountain to location.distanceTo(point(mountain)) }
            .sortedBy { it.second }
            .take(limit)
            .map { it.first }
    }

    private fun point(mountain: Mountain): Location {
        return Location("peak").apply {
            latitude = mountain.getLatitude()
            longitude = mountain.getLongitude()
        }
    }

    private fun parse(context: Context) {
        val parser: XmlResourceParser = context.resources.getXml(R.xml.mountain_data)
        try {
            parser.next()
            while (parser.eventType != XmlResourceParser.END_DOCUMENT) {
                parser.next()
                if (parser.eventType == XmlResourceParser.START_TAG && parser.name == "mountain") {
                    addMountain(parser)
                }
            }
        } catch (e: Exception) {
            SRLOG.e(TAG, e.toString())
        } finally {
            parser.close()
        }
    }

    private fun addMountain(parser: XmlResourceParser) {
        val name = parser.getAttributeValue(null, "name")
        val rank = parser.getAttributeValue(null, "rank")
        val elevation = parser.getAttributeValue(null, "elevation")
        val range = parser.getAttributeValue(null, "range")
        val longitude = parser.getAttributeValue(null, "long")
        val latitude = parser.getAttributeValue(null, "lat")
        val county = parser.getAttributeValue(null, "county")
        if (name == null || rank == null || elevation == null || range == null ||
            longitude == null || latitude == null || county == null
        ) {
            SRLOG.w(TAG, "Skipping mountain with missing attributes: name=$name")
            return
        }
        val rankValue = rank.toInt()
        if (rankValue <= 0) return
        val mountain = Mountain(
            name = name,
            range = range,
            county = county,
            longitude = longitude.toDouble(),
            latitude = latitude.toDouble(),
            rank = rankValue,
            elevation = elevation.toInt()
        )
        mountains[name] = mountain
        val names = ranges.getOrPut(range) { ArrayList() }
        names.add(name)
    }

    companion object {
        private const val TAG = "PeakCatalog"
        const val RANGE_MARGIN_KM = 25.0
        private const val KM_PER_DEGREE = 111.0
    }
}

data class RangeBox(
    val west: Double,
    val south: Double,
    val east: Double,
    val north: Double,
    val centerLat: Double,
    val centerLon: Double
)
