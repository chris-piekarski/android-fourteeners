package com.cpiekarski.fourteeners.data.map

import com.cpiekarski.fourteeners.data.RangeBox
import com.cpiekarski.fourteeners.data.weather.HttpWeatherClient
import com.cpiekarski.fourteeners.utils.SRLOG
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class TopoDownloader(
    private val store: TopoStore,
    private val online: () -> Boolean
) {
    suspend fun downloadRange(range: String, box: RangeBox, onProgress: (Int, Int) -> Unit): File? {
        if (!online()) return null
        val tiles = TopoMaps.tiles(box, TopoMaps.RANGE_MIN_ZOOM..TopoMaps.RANGE_MAX_ZOOM)
        val saved = mutableListOf<Pair<SlippyTile, ByteArray>>()
        val gate = Semaphore(4)
        coroutineScope {
            tiles.mapIndexed { index, tile ->
                async(Dispatchers.IO) {
                    gate.withPermit {
                        val bytes = fetch(TopoMaps.tileUrl(tile))
                        if (bytes != null) {
                            synchronized(saved) { saved += tile to bytes }
                        }
                        if (index % 8 == 0) onProgress(index + 1, tiles.size)
                    }
                }
            }.awaitAll()
        }
        onProgress(tiles.size, tiles.size)
        if (saved.isEmpty()) return null
        val dest = store.rangeFile(range)
        withContext(Dispatchers.IO) {
            store.writeTiles(dest, saved, box, TopoMaps.RANGE_MIN_ZOOM, TopoMaps.RANGE_MAX_ZOOM)
        }
        return dest
    }

    private fun fetch(url: String): ByteArray? {
        return try {
            val connection = URL(url).openConnection() as HttpURLConnection
            connection.connectTimeout = 15_000
            connection.readTimeout = 20_000
            connection.setRequestProperty("User-Agent", HttpWeatherClient.USER_AGENT)
            if (connection.responseCode !in 200..299) {
                connection.disconnect()
                return null
            }
            connection.inputStream.use { it.readBytes() }.also { connection.disconnect() }
                .takeIf { it.size >= 200 }
        } catch (e: Exception) {
            SRLOG.w(TAG, "tile $url $e")
            null
        }
    }

    companion object {
        private const val TAG = "TopoDownloader"
    }
}
