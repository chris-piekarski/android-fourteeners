package com.cpiekarski.fourteeners.ui.home

import android.os.Bundle
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.preference.PreferenceManager
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.cpiekarski.fourteeners.R
import com.cpiekarski.fourteeners.SummitRegister
import com.cpiekarski.fourteeners.ui.SummitDates
import com.cpiekarski.fourteeners.ui.SummitViewModelFactory
import kotlinx.coroutines.launch

class HomeFragment : Fragment(R.layout.fragment_home) {
    private val viewModel: HomeViewModel by viewModels {
        SummitViewModelFactory(requireActivity().application as SummitRegister)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val userName = view.findViewById<TextView>(R.id.user_name)
        showUserName(userName)
        val count = view.findViewById<TextView>(R.id.progress_count)
        val bar = view.findViewById<ProgressBar>(R.id.progress_bar)
        val percent = view.findViewById<TextView>(R.id.progress_percent)
        val empty = view.findViewById<TextView>(R.id.empty_line)
        val lastLabel = view.findViewById<TextView>(R.id.last_label)
        val lastSummit = view.findViewById<TextView>(R.id.last_summit)
        val total = view.findViewById<TextView>(R.id.total_summits)
        view.findViewById<View>(R.id.start_hike).setOnClickListener {
            findNavController().navigate(R.id.hikeFragment)
        }
        view.findViewById<View>(R.id.log_past).setOnClickListener {
            findNavController().navigate(R.id.addSummitFragment)
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.progress.collect { snapshot ->
                    if (snapshot == null) return@collect
                    count.text = getString(R.string.progress_count, snapshot.uniqueSummits)
                    bar.progress = snapshot.uniqueSummits
                    percent.text = getString(R.string.progress_percent, snapshot.uniqueSummits * 100 / 53)
                    val noSummits = snapshot.uniqueSummits == 0
                    empty.visibility = if (noSummits) View.VISIBLE else View.GONE
                    val name = snapshot.lastSummitName
                    val showLast = !name.isNullOrBlank()
                    lastLabel.visibility = if (showLast) View.VISIBLE else View.GONE
                    lastSummit.visibility = if (showLast) View.VISIBLE else View.GONE
                    if (showLast) {
                        val date = SummitDates.day(snapshot.lastSummitDate)
                        lastSummit.text = if (date.isBlank()) {
                            name
                        } else {
                            getString(R.string.last_summit_line, name, date)
                        }
                    }
                    val showTotal = snapshot.totalSummits > 0
                    total.visibility = if (showTotal) View.VISIBLE else View.GONE
                    if (showTotal) {
                        total.text = getString(R.string.total_summits_line, snapshot.totalSummits)
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        view?.findViewById<TextView>(R.id.user_name)?.let { showUserName(it) }
        viewModel.refresh()
    }

    private fun showUserName(label: TextView) {
        val stored = PreferenceManager.getDefaultSharedPreferences(requireContext())
            .getString("general_name_text", null)
        label.text = if (stored.isNullOrBlank()) {
            getString(R.string.pref_default_user_name)
        } else {
            stored
        }
    }
}
