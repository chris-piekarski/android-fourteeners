package com.cpiekarski.fourteeners.data.weather

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.cpiekarski.fourteeners.utils.SRLOG
import java.net.HttpURLConnection
import java.net.URL

interface WeatherClient {
    fun online(): Boolean
    fun text(url: String, headers: Map<String, String> = emptyMap()): String?
    fun bytes(url: String): ByteArray?
}

class HttpWeatherClient(context: Context) : WeatherClient {
    private val appContext = context.applicationContext

    override fun online(): Boolean {
        val manager = appContext.getSystemService(ConnectivityManager::class.java) ?: return false
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    override fun text(url: String, headers: Map<String, String>): String? {
        val connection = request(url, headers) ?: return null
        return connection.read {
            if (connection.responseCode !in 200..299) {
                SRLOG.w(TAG, "GET $url -> ${connection.responseCode}")
                null
            } else {
                connection.inputStream.bufferedReader().readText()
            }
        }
    }

    override fun bytes(url: String): ByteArray? {
        val connection = request(url) ?: return null
        return connection.read {
            if (connection.responseCode !in 200..299) null else connection.inputStream.readBytes()
        }
    }

    private fun request(url: String, headers: Map<String, String> = emptyMap()): HttpURLConnection? {
        return try {
            val connection = URL(url).openConnection() as HttpURLConnection
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.setRequestProperty("User-Agent", USER_AGENT)
            connection.setRequestProperty("Accept", "application/geo+json, application/json")
            headers.forEach { (name, value) -> connection.setRequestProperty(name, value) }
            connection
        } catch (e: Exception) {
            SRLOG.w(TAG, "GET $url failed: $e")
            null
        }
    }

    private fun <T> HttpURLConnection.read(block: () -> T): T? {
        return try {
            block()
        } catch (e: Exception) {
            SRLOG.w(TAG, "read failed: $e")
            null
        } finally {
            disconnect()
        }
    }

    companion object {
        private const val TAG = "WeatherClient"
        private const val TIMEOUT_MS = 20_000
        const val USER_AGENT = "android-fourteeners (github.com/chris-piekarski/android-fourteeners)"
    }
}
