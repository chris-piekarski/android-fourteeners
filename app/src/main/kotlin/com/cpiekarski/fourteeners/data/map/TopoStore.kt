package com.cpiekarski.fourteeners.data.map

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.cpiekarski.fourteeners.data.RangeBox
import java.io.File

class TopoStore(context: Context) {
    private val root = File(context.applicationContext.filesDir, "maps")
    private val appContext = context.applicationContext

    fun overview(): File {
        root.mkdirs()
        val dest = File(root, OVERVIEW)
        if (dest.isFile && dest.length() > 1000L) return dest
        appContext.assets.open("maps/$OVERVIEW").use { input ->
            dest.outputStream().use { output -> input.copyTo(output) }
        }
        return dest
    }

    fun rangeFile(range: String): File = File(root, TopoMaps.fileName(range))

    fun mapFor(range: String?): File = TopoMaps.choose(
        range?.let { rangeFile(it) },
        overview()
    )

    fun writeTiles(dest: File, tiles: List<Pair<SlippyTile, ByteArray>>, box: RangeBox, minZoom: Int, maxZoom: Int) {
        root.mkdirs()
        val temp = File(dest.parentFile, dest.name + ".part")
        if (temp.exists()) temp.delete()
        val db = SQLiteDatabase.openOrCreateDatabase(temp, null)
        try {
            db.execSQL("CREATE TABLE metadata (name TEXT, value TEXT)")
            db.execSQL("CREATE TABLE tiles (zoom_level INTEGER, tile_column INTEGER, tile_row INTEGER, tile_data BLOB)")
            db.execSQL("CREATE UNIQUE INDEX tile_index ON tiles (zoom_level, tile_column, tile_row)")
            listOf(
                "name" to "USGS topo",
                "format" to "jpg",
                "minzoom" to minZoom.toString(),
                "maxzoom" to maxZoom.toString(),
                "bounds" to "${box.west},${box.south},${box.east},${box.north}",
                "attribution" to TopoMaps.CREDIT
            ).forEach { (name, value) ->
                db.execSQL("INSERT INTO metadata (name, value) VALUES (?, ?)", arrayOf(name, value))
            }
            tiles.forEach { (tile, bytes) ->
                val values = ContentValues().apply {
                    put("zoom_level", tile.zoom)
                    put("tile_column", tile.x)
                    put("tile_row", tile.tmsY)
                    put("tile_data", bytes)
                }
                db.insert("tiles", null, values)
            }
        } finally {
            db.close()
        }
        if (dest.exists()) dest.delete()
        if (!temp.renameTo(dest)) {
            temp.copyTo(dest, overwrite = true)
            temp.delete()
        }
    }

    companion object {
        const val OVERVIEW = "fourteeners-overview.mbtiles"
    }
}
