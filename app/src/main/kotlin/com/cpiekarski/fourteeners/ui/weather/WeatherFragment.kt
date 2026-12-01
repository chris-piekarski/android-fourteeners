package com.cpiekarski.fourteeners.ui.weather

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.cpiekarski.fourteeners.R
import com.cpiekarski.fourteeners.SummitRegister
import com.cpiekarski.fourteeners.databinding.FragmentWeatherBinding
import com.cpiekarski.fourteeners.databinding.ItemWeatherPeakBinding
import com.cpiekarski.fourteeners.ui.SummitDates
import com.cpiekarski.fourteeners.ui.SummitViewModelFactory
import com.cpiekarski.fourteeners.weather.WeatherWatchService
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class WeatherFragment : Fragment() {
    private var _binding: FragmentWeatherBinding? = null
    private val binding get() = _binding!!
    private val viewModel: WeatherViewModel by viewModels {
        SummitViewModelFactory(requireActivity().application as SummitRegister)
    }
    private var updating = false
    private val clock = DateTimeFormatter.ofPattern("h:mm a")
    private val notifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) armWatch()
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentWeatherBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.weatherList.layoutManager = LinearLayoutManager(requireContext())
        binding.weatherWatch.setOnClickListener { onWatchClicked() }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    if (state == null || _binding == null) return@collect
                    render(state)
                }
            }
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    private fun render(state: WeatherViewModel.State) {
        val names = state.ranges
        if ((binding.weatherRange.adapter as? ArrayAdapter<*>)?.count != names.size) {
            binding.weatherRange.adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, names)
        }
        updating = true
        val index = names.indexOf(state.range)
        if (index >= 0 && binding.weatherRange.selectedItemPosition != index) {
            binding.weatherRange.setSelection(index)
        }
        updating = false
        binding.weatherRange.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (updating) return
                val selected = names.getOrNull(position) ?: return
                if (selected != state.range) viewModel.show(selected)
            }
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
        }
        binding.weatherEmpty.visibility = if (state.empty) View.VISIBLE else View.GONE
        binding.weatherEmpty.text = getString(R.string.weather_empty, state.range)
        binding.weatherSaved.text = when {
            state.savedAt == null -> ""
            state.hourlyStale -> getString(R.string.weather_too_old, time(state.savedAt))
            else -> getString(R.string.weather_saved_at, time(state.savedAt))
        }
        binding.weatherWatch.text = if (state.watching) {
            getString(R.string.weather_stop_watch)
        } else {
            getString(R.string.weather_watch, state.range)
        }
        binding.weatherList.adapter = Adapter(state.rows, clock) { name ->
            findNavController().navigate(WeatherFragmentDirections.actionWeatherFragmentToWeatherPeakFragment(name))
        }
    }

    private fun onWatchClicked() {
        val watching = viewModel.state.value?.watching == true
        if (!watching && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        armWatch()
    }

    private fun armWatch() {
        val range = viewModel.state.value?.range ?: return
        viewLifecycleOwner.lifecycleScope.launch {
            val enabled = viewModel.toggleWatch(range)
            val intent = Intent(requireContext(), WeatherWatchService::class.java)
            if (enabled) {
                ContextCompat.startForegroundService(requireContext(), intent)
            } else {
                requireContext().stopService(intent)
            }
        }
    }

    private fun time(epoch: Long): String {
        return clock.format(Instant.ofEpochMilli(epoch).atZone(ZoneId.systemDefault()))
    }

    private class Adapter(
        private val rows: List<WeatherViewModel.Row>,
        private val clock: DateTimeFormatter,
        private val onClick: (String) -> Unit
    ) : RecyclerView.Adapter<Adapter.Holder>() {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val binding = ItemWeatherPeakBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return Holder(binding)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val row = rows[position]
            val context = holder.binding.root.context
            holder.binding.weatherName.text = row.name
            holder.binding.weatherTurnaround.text = if (!row.hasForecast) {
                ""
            } else if (row.turnaroundAt == null) {
                context.getString(R.string.weather_no_turnaround)
            } else {
                val whenText = clock.format(Instant.ofEpochMilli(row.turnaroundAt).atZone(ZoneId.systemDefault()))
                context.getString(R.string.weather_off_summit, whenText)
            }
            holder.binding.weatherWind.text = if (row.gustMph == null) {
                ""
            } else {
                context.getString(R.string.weather_gust, row.gustMph)
            }
            holder.binding.weatherLightning.text = if (row.strikeKilometers == null || row.strikeAgeMinutes == null) {
                ""
            } else {
                context.getString(R.string.weather_strike_line, row.strikeKilometers, row.strikeAgeMinutes)
            }
            holder.binding.root.setOnClickListener { onClick(row.name) }
        }

        override fun getItemCount(): Int = rows.size

        class Holder(val binding: ItemWeatherPeakBinding) : RecyclerView.ViewHolder(binding.root)
    }
}
