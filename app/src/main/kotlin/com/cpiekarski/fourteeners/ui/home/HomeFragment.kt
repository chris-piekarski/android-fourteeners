package com.cpiekarski.fourteeners.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.preference.PreferenceManager
import com.cpiekarski.fourteeners.R
import com.cpiekarski.fourteeners.SummitRegister
import com.cpiekarski.fourteeners.databinding.FragmentHomeBinding
import com.cpiekarski.fourteeners.ui.SummitDates
import com.cpiekarski.fourteeners.ui.SummitViewModelFactory
import kotlinx.coroutines.launch

class HomeFragment : Fragment() {
    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private val viewModel: HomeViewModel by viewModels {
        SummitViewModelFactory(requireActivity().application as SummitRegister)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        showUserName(binding.userName)
        binding.startHike.setOnClickListener {
            findNavController().navigate(R.id.hikeFragment)
        }
        binding.logPast.setOnClickListener {
            findNavController().navigate(R.id.addSummitFragment)
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.progress.collect { snapshot ->
                    if (snapshot == null || _binding == null) return@collect
                    binding.progressCount.text = getString(R.string.progress_count, snapshot.uniqueSummits)
                    binding.progressBar.progress = snapshot.uniqueSummits
                    binding.progressPercent.text = getString(
                        R.string.progress_percent,
                        snapshot.uniqueSummits * 100 / 53
                    )
                    val noSummits = snapshot.uniqueSummits == 0
                    binding.emptyLine.visibility = if (noSummits) View.VISIBLE else View.GONE
                    val name = snapshot.lastSummitName
                    val showLast = !name.isNullOrBlank()
                    binding.lastLabel.visibility = if (showLast) View.VISIBLE else View.GONE
                    binding.lastSummit.visibility = if (showLast) View.VISIBLE else View.GONE
                    if (showLast) {
                        val date = SummitDates.day(snapshot.lastSummitDate)
                        binding.lastSummit.text = if (date.isBlank()) {
                            name
                        } else {
                            getString(R.string.last_summit_line, name, date)
                        }
                    }
                    val showTotal = snapshot.totalSummits > 0
                    binding.totalSummits.visibility = if (showTotal) View.VISIBLE else View.GONE
                    if (showTotal) {
                        binding.totalSummits.text = getString(R.string.total_summits_line, snapshot.totalSummits)
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        _binding?.userName?.let { showUserName(it) }
        viewModel.refresh()
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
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
