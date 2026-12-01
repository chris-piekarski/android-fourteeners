package com.cpiekarski.fourteeners.ui.weather

import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.cpiekarski.fourteeners.R
import com.cpiekarski.fourteeners.SummitRegister
import com.cpiekarski.fourteeners.data.weather.WeatherRules
import com.cpiekarski.fourteeners.databinding.FragmentWeatherPeakBinding
import com.cpiekarski.fourteeners.databinding.ItemWeatherHourBinding
import com.cpiekarski.fourteeners.ui.SummitDates
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class WeatherPeakFragment : Fragment() {
    private var _binding: FragmentWeatherPeakBinding? = null
    private val binding get() = _binding!!
    private val clock = DateTimeFormatter.ofPattern("h:mm a")
    private val hourClock = DateTimeFormatter.ofPattern("h a")
    private val viewModel: WeatherPeakViewModel by viewModels {
        val app = requireActivity().application as SummitRegister
        val name = WeatherPeakFragmentArgs.fromBundle(requireArguments()).peakName
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return WeatherPeakViewModel(
                    app.container.weatherRepository,
                    app.container.weatherSync,
                    name,
                    { app.container.currentFix() }
                ) as T
            }
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentWeatherPeakBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    if (state == null || _binding == null) return@collect
                    render(state)
                }
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                var index = 0
                while (isActive) {
                    val frames = viewModel.state.value?.radar.orEmpty().filter { File(it.filePath).exists() }
                    val image = _binding?.radarImage
                    val caption = _binding?.radarCaption
                    if (image != null && frames.isNotEmpty()) {
                        val newest = frames.maxBy { it.timeMillis }
                        caption?.text = time(newest.timeMillis)
                        val frame = frames[index % frames.size]
                        image.setImageBitmap(BitmapFactory.decodeFile(frame.filePath))
                        index++
                    }
                    delay(800)
                }
            }
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    private fun render(state: WeatherPeakViewModel.State) {
        binding.openMap.setOnClickListener {
            findNavController().navigate(
                WeatherPeakFragmentDirections.actionWeatherPeakFragmentToMapFragment(state.name)
            )
        }
        binding.peakTitle.text = state.name
        binding.peakElevation.text = getString(
            R.string.weather_summit_elevation,
            SummitDates.feet(state.elevationFeet)
        )
        binding.peakEmpty.visibility = if (state.empty) View.VISIBLE else View.GONE
        binding.peakEmpty.text = getString(R.string.weather_empty, state.range)
        binding.peakSaved.text = when {
            state.savedAt == null -> ""
            state.hourlyStale -> getString(R.string.weather_too_old, time(state.savedAt))
            else -> getString(R.string.weather_saved_at, time(state.savedAt))
        }
        binding.hourlyRows.removeAllViews()
        state.hourly.forEach { slot ->
            val tile = ItemWeatherHourBinding.inflate(layoutInflater, binding.hourlyRows, false)
            val whenText = hourClock.format(Instant.ofEpochMilli(slot.timeMillis).atZone(ZoneId.systemDefault()))
            tile.hourTime.text = whenText
            tile.hourTemp.text = getString(R.string.weather_tile_temp, slot.tempF?.toString() ?: "–")
            tile.hourWind.text = getString(R.string.weather_tile_wind, slot.gustMph ?: slot.windMph ?: 0)
            tile.hourPrecip.text = getString(R.string.weather_tile_precip, slot.precipPercent ?: 0)
            tile.hourSky.text = WeatherRules.tileSky(slot.sky)
            tile.root.contentDescription = listOf(
                whenText,
                tile.hourTemp.text,
                tile.hourWind.text,
                tile.hourPrecip.text,
                tile.hourSky.text
            ).joinToString(", ")
            binding.hourlyRows.addView(tile.root)
        }
        binding.dailyRows.removeAllViews()
        state.daily.forEach { slot ->
            val label = if (slot.fromNws) R.string.weather_day_forecast else R.string.weather_day_outlook
            binding.dailyRows.addView(line(
                getString(label, slot.date, slot.highF ?: 0, slot.lowF ?: 0, slot.precipPercent ?: 0)
            ))
        }
        binding.lightningStatus.text = when {
            state.lightningStale -> getString(R.string.weather_lightning_stale)
            state.strikes.isEmpty() -> getString(R.string.weather_no_strikes)
            else -> ""
        }
        binding.lightningRows.removeAllViews()
        state.strikes.forEach { strike ->
            binding.lightningRows.addView(line(
                getString(R.string.weather_strike_line, strike.kilometers, strike.ageMinutes)
            ))
        }
    }

    private fun line(text: String): TextView {
        return TextView(requireContext()).apply {
            setTextAppearance(R.style.TextAppearance_Fourteeners_Body)
            this.text = text
            setPadding(0, 8, 0, 8)
        }
    }

    private fun time(epoch: Long): String {
        return clock.format(Instant.ofEpochMilli(epoch).atZone(ZoneId.systemDefault()))
    }
}
