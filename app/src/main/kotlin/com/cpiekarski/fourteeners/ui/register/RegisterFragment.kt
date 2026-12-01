package com.cpiekarski.fourteeners.ui.register

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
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
import com.cpiekarski.fourteeners.data.SummitRecord
import com.cpiekarski.fourteeners.databinding.FragmentRegisterBinding
import com.cpiekarski.fourteeners.databinding.ItemRegisterBinding
import com.cpiekarski.fourteeners.ui.SummitDates
import com.cpiekarski.fourteeners.ui.SummitViewModelFactory
import kotlinx.coroutines.launch

class RegisterFragment : Fragment() {
    private var _binding: FragmentRegisterBinding? = null
    private val binding get() = _binding!!
    private val viewModel: RegisterViewModel by viewModels {
        SummitViewModelFactory(requireActivity().application as SummitRegister)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentRegisterBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.registerList.layoutManager = LinearLayoutManager(requireContext())
        binding.emptyLog.setOnClickListener {
            findNavController().navigate(R.id.addSummitFragment)
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.records.collect { records ->
                    if (records == null || _binding == null) return@collect
                    val emptyRegister = records.isEmpty()
                    binding.registerEmpty.visibility = if (emptyRegister) View.VISIBLE else View.GONE
                    binding.registerContent.visibility = if (emptyRegister) View.GONE else View.VISIBLE
                    val summited = records.count { it.summited }
                    binding.registerCount.text = getString(R.string.register_count, summited)
                    binding.registerList.adapter = RecordAdapter(records) { record ->
                        findNavController().navigate(
                            RegisterFragmentDirections.actionRegisterFragmentToDetailFragment(record.id)
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    private class RecordAdapter(
        private val records: List<SummitRecord>,
        private val onClick: (SummitRecord) -> Unit
    ) : RecyclerView.Adapter<RecordAdapter.Holder>() {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val binding = ItemRegisterBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return Holder(binding)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val record = records[position]
            val context = holder.binding.root.context
            holder.binding.rowName.text = record.name
            holder.binding.rowElevation.text = context.getString(
                R.string.detail_elevation,
                SummitDates.feet(record.elevationFeet)
            )
            val date = SummitDates.day(record.startTime)
            holder.binding.rowStatus.text = context.getString(
                if (record.summited) R.string.row_summited else R.string.row_attempted,
                date
            )
            holder.binding.root.setOnClickListener { onClick(record) }
        }

        override fun getItemCount(): Int = records.size

        class Holder(val binding: ItemRegisterBinding) : RecyclerView.ViewHolder(binding.root)
    }
}
