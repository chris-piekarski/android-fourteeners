package com.cpiekarski.fourteeners.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.cpiekarski.fourteeners.SummitRegister
import com.cpiekarski.fourteeners.ui.add.AddSummitViewModel
import com.cpiekarski.fourteeners.ui.hike.HikeViewModel
import com.cpiekarski.fourteeners.ui.home.HomeViewModel
import com.cpiekarski.fourteeners.ui.register.RegisterViewModel
import com.cpiekarski.fourteeners.ui.weather.WeatherViewModel

class SummitViewModelFactory(
    private val app: SummitRegister
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val container = app.container
        val viewModel = when (modelClass) {
            HomeViewModel::class.java -> HomeViewModel(container.repository)
            HikeViewModel::class.java -> HikeViewModel(
                container.catalog,
                container.repository,
                container.newLocationSource(),
                readWeather = { name ->
                    container.weatherRepository.hikeWeather(name, System.currentTimeMillis())
                }
            )
            WeatherViewModel::class.java -> WeatherViewModel(
                container.catalog,
                container.weatherRepository,
                container.weatherSync,
                { container.currentFix() },
                { container.lastWeatherRange() },
                { range -> container.rememberWeatherRange(range) }
            )
            AddSummitViewModel::class.java -> AddSummitViewModel(container.catalog, container.repository)
            RegisterViewModel::class.java -> RegisterViewModel(container.repository)
            else -> throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
        }
        return viewModel as T
    }
}
