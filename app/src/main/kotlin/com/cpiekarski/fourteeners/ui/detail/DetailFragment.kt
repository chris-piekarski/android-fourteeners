package com.cpiekarski.fourteeners.ui.detail

import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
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
import com.cpiekarski.fourteeners.databinding.FragmentDetailBinding
import com.cpiekarski.fourteeners.ui.SummitDates
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch
import java.io.File

class DetailFragment : Fragment() {
    private var _binding: FragmentDetailBinding? = null
    private val binding get() = _binding!!
    private val viewModel: DetailViewModel by viewModels {
        val app = requireActivity().application as SummitRegister
        val recordId = DetailFragmentArgs.fromBundle(requireArguments()).recordId
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return DetailViewModel(app.container.repository, app.container.catalog, recordId) as T
            }
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.deleteEntry.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setMessage(R.string.delete_entry_confirm)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete) { _, _ -> viewModel.delete() }
                .show()
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    if (state == null || _binding == null) return@collect
                    binding.detailName.text = state.name
                    binding.detailPlace.text = state.place
                    binding.detailElevation.text =
                        getString(R.string.detail_elevation, SummitDates.feet(state.elevationFeet))
                    binding.detailStatus.setText(
                        if (state.summited) R.string.summited else R.string.attempted
                    )
                    binding.detailDate.text = SummitDates.day(state.startTime)
                    val start = SummitDates.clock(state.startTime)
                    val end = SummitDates.clock(state.endTime)
                    binding.detailTime.text = when {
                        start.isBlank() -> ""
                        end.isBlank() -> start
                        else -> "$start – $end"
                    }
                    val notes = state.notes
                    val showNotes = !notes.isNullOrBlank()
                    binding.detailNotesLabel.visibility = if (showNotes) View.VISIBLE else View.GONE
                    binding.detailNotes.visibility = if (showNotes) View.VISIBLE else View.GONE
                    binding.detailNotes.text = notes
                    val path = state.proofPath
                    if (!path.isNullOrBlank() && File(path).exists()) {
                        val options = BitmapFactory.Options().apply { inSampleSize = 4 }
                        binding.detailPhoto.setImageBitmap(BitmapFactory.decodeFile(path, options))
                        binding.detailPhoto.visibility = View.VISIBLE
                    } else {
                        binding.detailPhoto.visibility = View.GONE
                    }
                }
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.deleted.collect {
                    findNavController().popBackStack()
                }
            }
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
