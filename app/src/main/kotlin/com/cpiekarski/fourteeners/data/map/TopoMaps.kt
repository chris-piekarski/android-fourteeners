package com.cpiekarski.fourteeners.data.map

import com.cpiekarski.fourteeners.data.RangeBox
import java.io.File
import java.net.URLEncoder
import kotlin.math.PI
import kotlin.math.asinh
import kotlin.math.tan

data class SlippyTile(val zoom: Int, val x: Int, val y: Int) {
    val tmsY: Int get() = (1 shl zoom) - 1 - y
}

object TopoMaps {
    const val OVERVIEW_MIN_ZOOM = 6
    const val OVERVIEW_MAX_ZOOM = 10
    const val RANGE_MIN_ZOOM = 11
    const val RANGE_MAX_ZOOM = 13
    const val TILE_URL = "https://basemap.nationalmap.gov/arcgis/rest/services/USGSTopo/MapServer/tile/"
    const val CREDIT = "U.S. Geological Survey, National Geospatial Program"

    fun choose(rangeFile: File?, overview: File): File {
        if (rangeFile != null && rangeFile.isFile && rangeFile.length() > 0L) return rangeFile
        return overview
    }

    fun xyz(latitude: Double, longitude: Double, zoom: Int): SlippyTile {
        val n = 1 shl zoom
        val x = ((longitude + 180.0) / 360.0 * n).toInt()
        val y = ((1.0 - asinh(tan(latitude * PI / 180.0)) / PI) / 2.0 * n).toInt()
        return SlippyTile(zoom, x.coerceIn(0, n - 1), y.coerceIn(0, n - 1))
    }

    fun tiles(box: RangeBox, zooms: IntRange): List<SlippyTile> {
        val tiles = mutableListOf<SlippyTile>()
        zooms.forEach { zoom ->
            val northWest = xyz(box.north, box.west, zoom)
            val southEast = xyz(box.south, box.east, zoom)
            for (x in minOf(northWest.x, southEast.x)..maxOf(northWest.x, southEast.x)) {
                for (y in minOf(northWest.y, southEast.y)..maxOf(northWest.y, southEast.y)) {
                    tiles += SlippyTile(zoom, x, y)
                }
            }
        }
        return tiles
    }

    fun tileUrl(tile: SlippyTile): String = "$TILE_URL${tile.zoom}/${tile.y}/${tile.x}"

    fun googleMaps(latitude: Double, longitude: Double, name: String): String {
        val query = URLEncoder.encode("$latitude,$longitude ($name)", "UTF-8")
        return "https://www.google.com/maps/search/?api=1&query=$query"
    }

    fun allTrails(name: String): String {
        val query = URLEncoder.encode("$name Colorado", "UTF-8")
        return "https://www.alltrails.com/search?q=$query"
    }

    fun fileName(range: String): String = range.replace(' ', '_') + ".mbtiles"
}
