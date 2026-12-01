package com.cpiekarski.fourteeners.ui.hike

import android.Manifest
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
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
import com.cpiekarski.fourteeners.ui.SummitDates
import com.cpiekarski.fourteeners.ui.SummitViewModelFactory
import com.cpiekarski.fourteeners.utils.Mountain
import com.google.android.material.bottomsheet.BottomSheetDialog
import kotlinx.coroutines.launch
import java.util.Locale

class HikeFragment : Fragment(R.layout.fragment_hike) {
    private val viewModel: HikeViewModel by viewModels {
        SummitViewModelFactory(requireActivity().application as SummitRegister)
    }
    private val locationPermission = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.onScreenVisible()
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val title = view.findViewById<TextView>(R.id.hike_title)
        val body = view.findViewById<TextView>(R.id.hike_body)
        val turnOn = view.findViewById<View>(R.id.turn_on_location)
        val list = view.findViewById<RecyclerView>(R.id.peak_list)
        val chooseAll = view.findViewById<com.google.android.material.button.MaterialButton>(R.id.choose_all)
        list.layoutManager = LinearLayoutManager(requireContext())
        turnOn.setOnClickListener {
            locationPermission.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
        chooseAll.setOnClickListener { viewModel.toggleCatalog() }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    render(state, title, body, turnOn, list, chooseAll)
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

    private fun render(
        state: HikeViewModel.State,
        title: TextView,
        body: TextView,
        turnOn: View,
        list: RecyclerView,
        chooseAll: com.google.android.material.button.MaterialButton
    ) {
        when (state.header) {
            HikeViewModel.Header.NEAREST -> {
                title.setText(R.string.near_you)
                body.setText(R.string.using_your_location)
                turnOn.visibility = View.GONE
            }
            HikeViewModel.Header.NO_PERMISSION -> {
                title.setText(R.string.location_off_title)
                body.setText(R.string.location_off_body)
                turnOn.visibility = View.VISIBLE
            }
            HikeViewModel.Header.NO_FIX -> {
                title.setText(R.string.no_fix_title)
                body.setText(R.string.no_fix_body)
                turnOn.visibility = View.GONE
            }
            HikeViewModel.Header.ALL -> {
                title.setText(R.string.pick_all_mountains)
                body.text = ""
                turnOn.visibility = View.GONE
            }
        }
        chooseAll.setText(
            if (state.showingAll) R.string.show_nearest else R.string.choose_from_all
        )
        list.adapter = PeakAdapter(state.peaks) { showSheet(it.mountain) }
    }

    private fun showSheet(mountain: Mountain) {
        val dialog = BottomSheetDialog(requireContext())
        val sheet = layoutInflater.inflate(R.layout.sheet_summit, null)
        sheet.findViewById<TextView>(R.id.sheet_title).text = mountain.getName()
        sheet.findViewById<TextView>(R.id.sheet_detail).text = getString(
            R.string.peak_meta,
            mountain.getRange(),
            SummitDates.feet(mountain.getElevation())
        )
        sheet.findViewById<View>(R.id.sheet_summited).setOnClickListener {
            viewModel.save(mountain, true)
            dialog.dismiss()
        }
        sheet.findViewById<View>(R.id.sheet_attempted).setOnClickListener {
            viewModel.save(mountain, false)
            dialog.dismiss()
        }
        sheet.findViewById<View>(R.id.sheet_cancel).setOnClickListener { dialog.dismiss() }
        dialog.setContentView(sheet)
        dialog.show()
    }

    private class PeakAdapter(
        private val peaks: List<HikeViewModel.ListedPeak>,
        private val onClick: (HikeViewModel.ListedPeak) -> Unit
    ) : RecyclerView.Adapter<PeakAdapter.Holder>() {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_peak, parent, false)
            return Holder(view)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val item = peaks[position]
            holder.name.text = item.mountain.getName()
            holder.meta.text = holder.itemView.context.getString(
                R.string.peak_meta,
                item.mountain.getRange(),
                SummitDates.feet(item.mountain.getElevation())
            )
            val miles = item.miles
            if (miles == null) {
                holder.miles.text = ""
            } else {
                holder.miles.text = String.format(Locale.US, "%.1f mi", miles)
            }
            holder.itemView.setOnClickListener { onClick(item) }
        }

        override fun getItemCount(): Int = peaks.size

        class Holder(view: View) : RecyclerView.ViewHolder(view) {
            val name: TextView = view.findViewById(R.id.peak_name)
            val meta: TextView = view.findViewById(R.id.peak_meta)
            val miles: TextView = view.findViewById(R.id.peak_miles)
        }
    }
}
