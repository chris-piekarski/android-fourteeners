package com.cpiekarski.fourteeners.ui.add

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Spinner
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.cpiekarski.fourteeners.R
import com.cpiekarski.fourteeners.SummitRegister
import com.cpiekarski.fourteeners.databinding.FragmentAddBinding
import com.cpiekarski.fourteeners.ui.SummitViewModelFactory
import kotlinx.coroutines.launch
import java.io.File

class AddSummitFragment : Fragment() {
    private var _binding: FragmentAddBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AddSummitViewModel by viewModels {
        SummitViewModelFactory(requireActivity().application as SummitRegister)
    }
    private var proofPath: String? = null
    private var updating = false
    private val photoPicker = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) storePhoto(uri)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAddBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.pickDate.setOnClickListener { showDatePicker() }
        binding.pickStart.setOnClickListener { showStartPicker() }
        binding.pickEnd.setOnClickListener { showEndPicker() }
        binding.addPhoto.setOnClickListener {
            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        binding.cancelAdd.setOnClickListener {
            findNavController().popBackStack()
        }
        binding.saveAdd.setOnClickListener {
            viewModel.save(
                binding.rangeSpinner.selectedItem as? String,
                binding.peakSpinner.selectedItem as? String,
                binding.notes.text.toString(),
                proofPath
            )
        }
        binding.summitChoice.setOnCheckedChangeListener { _, checkedId ->
            if (!updating) viewModel.setSummited(checkedId == R.id.choice_summited)
        }
        binding.rangeSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: android.widget.AdapterView<*>?,
                itemView: View?,
                position: Int,
                id: Long
            ) {
                if (updating) return
                val range = parent?.getItemAtPosition(position) as? String ?: return
                viewModel.selectRange(range)
            }

            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    if (_binding == null) return@collect
                    updating = true
                    if (spinnerItems(binding.rangeSpinner) != state.ranges) {
                        binding.rangeSpinner.adapter = adapter(state.ranges)
                    }
                    val selectedPeak = binding.peakSpinner.selectedItem as? String
                    if (spinnerItems(binding.peakSpinner) != state.peaks) {
                        binding.peakSpinner.adapter = adapter(state.peaks)
                        val index = state.peaks.indexOf(selectedPeak)
                        if (index >= 0) binding.peakSpinner.setSelection(index)
                    }
                    binding.pickDate.text = state.dateText.ifEmpty { getString(R.string.choose_a_date) }
                    binding.pickStart.text = getString(R.string.pick_start_label, state.startText.ifEmpty { getString(R.string.not_set) })
                    binding.pickEnd.text = getString(R.string.pick_end_label, state.endText.ifEmpty { getString(R.string.not_set) })
                    binding.summitChoice.check(if (state.summited) R.id.choice_summited else R.id.choice_attempted)
                    updating = false
                    binding.proofImage.visibility = if (proofPath == null) View.GONE else View.VISIBLE
                }
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.effects.collect { effect ->
                    when (effect) {
                        AddSummitViewModel.Effect.NeedPeak -> toast(R.string.choose_a_peak)
                        AddSummitViewModel.Effect.NeedDate -> toast(R.string.choose_a_date)
                        AddSummitViewModel.Effect.Failed -> toast(R.string.save_failed)
                        is AddSummitViewModel.Effect.SavedSummit -> {
                            toastText(getString(R.string.saved_summit, effect.name))
                            findNavController().popBackStack()
                        }
                        is AddSummitViewModel.Effect.SavedAttempt -> {
                            toastText(getString(R.string.saved_attempt, effect.name))
                            findNavController().popBackStack()
                        }
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    private fun showDatePicker() {
        val (year, month, day) = viewModel.dateFields()
        DatePickerDialog(requireContext(), { _, pickedYear, pickedMonth, pickedDay ->
            viewModel.onDatePicked(pickedYear, pickedMonth, pickedDay)
        }, year, month, day).show()
    }

    private fun showStartPicker() {
        if (!viewModel.hasDate()) {
            toast(R.string.choose_a_date)
            return
        }
        val (hour, minute) = viewModel.startTimeFields()
        TimePickerDialog(requireContext(), { _, pickedHour, pickedMinute ->
            viewModel.onStartTimePicked(pickedHour, pickedMinute)
        }, hour, minute, false).show()
    }

    private fun showEndPicker() {
        if (!viewModel.hasDate()) {
            toast(R.string.choose_a_date)
            return
        }
        val (hour, minute) = viewModel.endTimeFields()
        TimePickerDialog(requireContext(), { _, pickedHour, pickedMinute ->
            viewModel.onEndTimePicked(pickedHour, pickedMinute)
        }, hour, minute, false).show()
    }

    private fun storePhoto(uri: Uri) {
        val dest = File(requireContext().filesDir, "proof-${System.currentTimeMillis()}.jpg")
        val copied = requireContext().contentResolver.openInputStream(uri)?.use { input ->
            dest.outputStream().use { output -> input.copyTo(output) }
        } ?: 0L
        if (copied <= 0L || !dest.exists()) {
            dest.delete()
            toast(R.string.photo_not_saved)
            return
        }
        proofPath = dest.absolutePath
        val options = BitmapFactory.Options().apply { inSampleSize = 4 }
        _binding?.proofImage?.setImageBitmap(BitmapFactory.decodeFile(dest.absolutePath, options))
        _binding?.proofImage?.visibility = View.VISIBLE
    }

    private fun spinnerItems(spinner: Spinner): List<String> {
        val current = spinner.adapter ?: return emptyList()
        return (0 until current.count).map { current.getItem(it) as String }
    }

    private fun adapter(items: List<String>): ArrayAdapter<String> {
        return ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, items).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
    }

    private fun toast(message: Int) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
    }

    private fun toastText(message: String) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
    }
}
