package com.cpiekarski.fourteeners.ui.register

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.os.bundleOf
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
import com.cpiekarski.fourteeners.ui.SummitDates
import com.cpiekarski.fourteeners.ui.SummitViewModelFactory
import kotlinx.coroutines.launch

class RegisterFragment : Fragment(R.layout.fragment_register) {
    private val viewModel: RegisterViewModel by viewModels {
        SummitViewModelFactory(requireActivity().application as SummitRegister)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val content = view.findViewById<View>(R.id.register_content)
        val empty = view.findViewById<View>(R.id.register_empty)
        val count = view.findViewById<TextView>(R.id.register_count)
        val list = view.findViewById<RecyclerView>(R.id.register_list)
        list.layoutManager = LinearLayoutManager(requireContext())
        view.findViewById<View>(R.id.empty_log).setOnClickListener {
            findNavController().navigate(R.id.addSummitFragment)
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.records.collect { records ->
                    if (records == null) return@collect
                    val emptyRegister = records.isEmpty()
                    empty.visibility = if (emptyRegister) View.VISIBLE else View.GONE
                    content.visibility = if (emptyRegister) View.GONE else View.VISIBLE
                    val summited = records.count { it.summited }
                    count.text = getString(R.string.register_count, summited)
                    list.adapter = RecordAdapter(records) { record ->
                        findNavController().navigate(
                            R.id.detailFragment,
                            bundleOf("recordId" to record.id)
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

    private class RecordAdapter(
        private val records: List<SummitRecord>,
        private val onClick: (SummitRecord) -> Unit
    ) : RecyclerView.Adapter<RecordAdapter.Holder>() {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_register, parent, false)
            return Holder(view)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val record = records[position]
            val context = holder.itemView.context
            holder.name.text = record.name
            holder.elevation.text = context.getString(
                R.string.detail_elevation,
                SummitDates.feet(record.elevationFeet)
            )
            val date = SummitDates.day(record.startTime)
            holder.status.text = context.getString(
                if (record.summited) R.string.row_summited else R.string.row_attempted,
                date
            )
            holder.itemView.setOnClickListener { onClick(record) }
        }

        override fun getItemCount(): Int = records.size

        class Holder(view: View) : RecyclerView.ViewHolder(view) {
            val name: TextView = view.findViewById(R.id.row_name)
            val elevation: TextView = view.findViewById(R.id.row_elevation)
            val status: TextView = view.findViewById(R.id.row_status)
        }
    }
}
