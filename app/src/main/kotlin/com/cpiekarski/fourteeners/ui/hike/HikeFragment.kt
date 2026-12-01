package com.cpiekarski.fourteeners.ui.hike

import android.Manifest
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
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
import com.cpiekarski.fourteeners.databinding.FragmentHikeBinding
import com.cpiekarski.fourteeners.databinding.ItemPeakBinding
import com.cpiekarski.fourteeners.databinding.SheetSummitBinding
import com.cpiekarski.fourteeners.data.weather.HikeWeather
import com.cpiekarski.fourteeners.ui.SummitDates
import com.cpiekarski.fourteeners.ui.SummitViewModelFactory
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import com.cpiekarski.fourteeners.utils.Mountain
import com.google.android.material.bottomsheet.BottomSheetDialog
import kotlinx.coroutines.launch
import java.util.Locale

class HikeFragment : Fragment() {
    private var _binding: FragmentHikeBinding? = null
    private val binding get() = _binding!!
    private val viewModel: HikeViewModel by viewModels {
        SummitViewModelFactory(requireActivity().application as SummitRegister)
    }
    private val locationPermission = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.onScreenVisible()
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHikeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.peakList.layoutManager = LinearLayoutManager(requireContext())
        binding.turnOnLocation.setOnClickListener {
            locationPermission.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
        binding.chooseAll.setOnClickListener { viewModel.toggleCatalog() }
        binding.openMap.setOnClickListener {
            val name = viewModel.state.value.peaks.firstOrNull()?.mountain?.getName()
            findNavController().navigate(HikeFragmentDirections.actionHikeFragmentToMapFragment(name))
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    if (_binding == null) return@collect
                    render(state)
                }
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.effects.collect { effect ->
                    val message = when (effect) {
                        is HikeViewModel.Effect.SavedSummit ->
                            getString(R.string.saved_summit, effect.name)
                        is HikeViewModel.Effect.SavedAttempt ->
                            getString(R.string.saved_attempt, effect.name)
                        HikeViewModel.Effect.Failed -> getString(R.string.save_failed)
                    }
                    Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
                    if (effect !is HikeViewModel.Effect.Failed) {
                        findNavController().popBackStack(R.id.homeFragment, false)
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onScreenVisible()
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    private fun render(state: HikeViewModel.State) {
        when (state.header) {
            HikeViewModel.Header.NEAREST -> {
                binding.hikeTitle.setText(R.string.near_you)
                binding.hikeBody.setText(R.string.using_your_location)
                binding.turnOnLocation.visibility = View.GONE
            }
            HikeViewModel.Header.NO_PERMISSION -> {
                binding.hikeTitle.setText(R.string.location_off_title)
                binding.hikeBody.setText(R.string.location_off_body)
                binding.turnOnLocation.visibility = View.VISIBLE
            }
            HikeViewModel.Header.NO_FIX -> {
                binding.hikeTitle.setText(R.string.no_fix_title)
                binding.hikeBody.setText(R.string.no_fix_body)
                binding.turnOnLocation.visibility = View.GONE
            }
            HikeViewModel.Header.ALL -> {
                binding.hikeTitle.setText(R.string.pick_all_mountains)
                binding.hikeBody.text = ""
                binding.turnOnLocation.visibility = View.GONE
            }
        }
        binding.chooseAll.setText(
            if (state.showingAll) R.string.show_nearest else R.string.choose_from_all
        )
        binding.peakList.adapter = PeakAdapter(state.peaks) { showSheet(it.mountain) }
    }

    private fun showSheet(mountain: Mountain) {
        val dialog = BottomSheetDialog(requireContext())
        val sheet = SheetSummitBinding.inflate(layoutInflater)
        sheet.sheetTitle.text = mountain.getName()
        sheet.sheetDetail.text = getString(
            R.string.peak_meta,
            mountain.getRange(),
            SummitDates.feet(mountain.getElevation())
        )
        viewLifecycleOwner.lifecycleScope.launch {
            val weather = viewModel.hikeWeather(mountain.getName())
            if (_binding == null) return@launch
            sheet.sheetWeather.text = when (weather) {
                is HikeWeather.Turnaround -> getString(
                    R.string.hike_weather_turnaround,
                    DateTimeFormatter.ofPattern("h:mm a").format(
                        Instant.ofEpochMilli(weather.timeMillis).atZone(ZoneId.systemDefault())
                    )
                )
                is HikeWeather.StrikeNearby -> getString(
                    R.string.hike_weather_strike,
                    weather.kilometers,
                    weather.ageMinutes
                )
                HikeWeather.None -> ""
            }
            sheet.sheetWeather.visibility = if (sheet.sheetWeather.text.isNullOrBlank()) View.GONE else View.VISIBLE
        }
        sheet.sheetSummited.setOnClickListener {
            viewModel.save(mountain, true)
            dialog.dismiss()
        }
        sheet.sheetAttempted.setOnClickListener {
            viewModel.save(mountain, false)
            dialog.dismiss()
        }
        sheet.sheetMap.setOnClickListener {
            dialog.dismiss()
            findNavController().navigate(HikeFragmentDirections.actionHikeFragmentToMapFragment(mountain.getName()))
        }
        sheet.sheetCancel.setOnClickListener { dialog.dismiss() }
        dialog.setContentView(sheet.root)
        dialog.show()
    }

    private class PeakAdapter(
        private val peaks: List<HikeViewModel.ListedPeak>,
        private val onClick: (HikeViewModel.ListedPeak) -> Unit
    ) : RecyclerView.Adapter<PeakAdapter.Holder>() {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val binding = ItemPeakBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return Holder(binding)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val item = peaks[position]
            holder.binding.peakName.text = item.mountain.getName()
            holder.binding.peakMeta.text = holder.binding.root.context.getString(
                R.string.peak_meta,
                item.mountain.getRange(),
                SummitDates.feet(item.mountain.getElevation())
            )
            val miles = item.miles
            holder.binding.peakMiles.text = if (miles == null) {
                ""
            } else {
                String.format(Locale.US, "%.1f mi", miles)
            }
            holder.binding.root.setOnClickListener { onClick(item) }
        }

        override fun getItemCount(): Int = peaks.size

        class Holder(val binding: ItemPeakBinding) : RecyclerView.ViewHolder(binding.root)
    }
}
