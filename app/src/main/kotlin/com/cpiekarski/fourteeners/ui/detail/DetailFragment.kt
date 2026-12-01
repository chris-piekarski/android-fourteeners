package com.cpiekarski.fourteeners.ui.detail

import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.View
import android.widget.ImageView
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
import com.cpiekarski.fourteeners.ui.SummitDates
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch
import java.io.File

class DetailFragment : Fragment(R.layout.fragment_detail) {
    private val viewModel: DetailViewModel by viewModels {
        val app = requireActivity().application as SummitRegister
        val recordId = requireArguments().getLong("recordId")
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return DetailViewModel(app.container.repository, app.container.catalog, recordId) as T
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        view.findViewById<View>(R.id.delete_entry).setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setMessage(R.string.delete_entry_confirm)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete) { _, _ -> viewModel.delete() }
                .show()
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    if (state == null) return@collect
                    view.findViewById<TextView>(R.id.detail_name).text = state.name
                    view.findViewById<TextView>(R.id.detail_place).text = state.place
                    view.findViewById<TextView>(R.id.detail_elevation).text =
                        getString(R.string.detail_elevation, SummitDates.feet(state.elevationFeet))
                    view.findViewById<TextView>(R.id.detail_status).setText(
                        if (state.summited) R.string.summited else R.string.attempted
                    )
                    view.findViewById<TextView>(R.id.detail_date).text = SummitDates.day(state.startTime)
                    val start = SummitDates.clock(state.startTime)
                    val end = SummitDates.clock(state.endTime)
                    view.findViewById<TextView>(R.id.detail_time).text = when {
                        start.isBlank() -> ""
                        end.isBlank() -> start
                        else -> "$start – $end"
                    }
                    val notes = state.notes
                    val showNotes = !notes.isNullOrBlank()
                    view.findViewById<View>(R.id.detail_notes_label).visibility =
                        if (showNotes) View.VISIBLE else View.GONE
                    view.findViewById<TextView>(R.id.detail_notes).apply {
                        visibility = if (showNotes) View.VISIBLE else View.GONE
                        text = notes
                    }
                    val photo = view.findViewById<ImageView>(R.id.detail_photo)
                    val path = state.proofPath
                    if (!path.isNullOrBlank() && File(path).exists()) {
                        val options = BitmapFactory.Options().apply { inSampleSize = 4 }
                        photo.setImageBitmap(BitmapFactory.decodeFile(path, options))
                        photo.visibility = View.VISIBLE
                    } else {
                        photo.visibility = View.GONE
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
}
