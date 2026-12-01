package com.cpiekarski.fourteeners.ui.info

import android.os.Bundle
import android.text.method.LinkMovementMethod
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.text.HtmlCompat
import androidx.fragment.app.Fragment
import com.cpiekarski.fourteeners.R
import com.cpiekarski.fourteeners.databinding.FragmentTextPageBinding

class LeaveNoTraceFragment : Fragment() {
    private var _binding: FragmentTextPageBinding? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentTextPageBinding.inflate(inflater, container, false)
        return _binding!!.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val body = _binding!!.pageBody
        val logo = ImageView(requireContext()).apply {
            setImageResource(R.drawable.leave_no_trace_logo)
            adjustViewBounds = true
            maxHeight = (120 * resources.displayMetrics.density).toInt()
            contentDescription = getString(R.string.leave_no_trace)
        }
        body.addView(logo)
        val principles = listOf(
            R.string.lnt_principle_one,
            R.string.lnt_principle_two,
            R.string.lnt_principle_three,
            R.string.lnt_principle_four,
            R.string.lnt_principle_five,
            R.string.lnt_principle_six,
            R.string.lnt_principle_seven,
            R.string.lnt_copyright
        )
        principles.forEach { addParagraph(body, it) }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    private fun addParagraph(body: LinearLayout, text: Int) {
        val paragraph = TextView(requireContext()).apply {
            setTextAppearance(R.style.TextAppearance_Fourteeners_Body)
            this.text = HtmlCompat.fromHtml(getString(text), HtmlCompat.FROM_HTML_MODE_LEGACY)
            setPadding(0, (12 * resources.displayMetrics.density).toInt(), 0, 0)
            movementMethod = LinkMovementMethod.getInstance()
        }
        body.addView(paragraph)
    }
}
