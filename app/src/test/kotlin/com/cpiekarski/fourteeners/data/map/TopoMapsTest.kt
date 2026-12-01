package com.cpiekarski.fourteeners.data.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TopoMapsTest {
    @Test
    fun `equator origin is tile 1 1 at zoom 1`() {
        val tile = TopoMaps.xyz(0.0, 0.0, 1)
        assertEquals(1, tile.x)
        assertEquals(1, tile.y)
        assertEquals(0, tile.tmsY)
    }

    @Test
    fun `a saved range file wins and an empty file does not`() {
        val overview = File.createTempFile("overview", ".mbtiles")
        val range = File.createTempFile("range", ".mbtiles")
        overview.writeBytes(byteArrayOf(1, 2, 3))
        assertEquals(overview.absolutePath, TopoMaps.choose(null, overview).absolutePath)
        assertEquals(overview.absolutePath, TopoMaps.choose(range, overview).absolutePath)
        range.writeBytes(byteArrayOf(9))
        assertEquals(range.absolutePath, TopoMaps.choose(range, overview).absolutePath)
        overview.delete()
        range.delete()
    }

    @Test
    fun `google maps and alltrails links carry the peak`() {
        val google = TopoMaps.googleMaps(40.2549, -105.6157, "Longs Peak")
        val trails = TopoMaps.allTrails("Longs Peak")
        assertTrue(google.startsWith("https://www.google.com/maps/search/"))
        assertTrue(google.contains("40.2549"))
        assertTrue(trails.startsWith("https://www.alltrails.com/search"))
        assertTrue(trails.contains("Longs"))
    }

    @Test
    fun `usgs tile url puts row before column`() {
        val tile = SlippyTile(10, 212, 388)
        assertEquals(
            "https://basemap.nationalmap.gov/arcgis/rest/services/USGSTopo/MapServer/tile/10/388/212",
            TopoMaps.tileUrl(tile)
        )
    }
}
