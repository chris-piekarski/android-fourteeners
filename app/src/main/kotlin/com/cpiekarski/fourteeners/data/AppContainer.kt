package com.cpiekarski.fourteeners.data

import android.content.Context
import android.location.Location
import com.cpiekarski.fourteeners.data.db.AppDatabase
import com.cpiekarski.fourteeners.data.weather.HttpWeatherClient
import com.cpiekarski.fourteeners.data.weather.WeatherRepository
import com.cpiekarski.fourteeners.data.weather.WeatherSync
import java.io.File

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val weatherPrefs = appContext.getSharedPreferences("weather", Context.MODE_PRIVATE)
    val catalog = PeakCatalog(appContext)
    private val database = AppDatabase.create(appContext)
    val repository = SummitRepository(database.summitDao(), catalog)
    val weatherClient = HttpWeatherClient(appContext)
    val weatherRepository = WeatherRepository(database.weatherDao(), catalog)
    val weatherSync = WeatherSync(
        catalog,
        weatherRepository,
        weatherClient,
        File(appContext.filesDir, "radar")
    )

    fun newLocationSource(): LocationSource = LocationSource(appContext)

    fun currentFix(): Location? {
        val source = newLocationSource()
        return try {
            source.current()
        } finally {
            source.stop()
        }
    }

    fun lastWeatherRange(): String? = weatherPrefs.getString(KEY_RANGE, null)

    fun rememberWeatherRange(range: String) {
        weatherPrefs.edit().putString(KEY_RANGE, range).apply()
    }

    companion object {
        private const val KEY_RANGE = "range"
    }
}
