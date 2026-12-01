package com.cpiekarski.fourteeners.ui.info

import android.os.Bundle
import android.text.method.LinkMovementMethod
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.cpiekarski.fourteeners.BuildConfig
import com.cpiekarski.fourteeners.R
import com.cpiekarski.fourteeners.databinding.FragmentTextPageBinding

class AboutFragment : Fragment() {
    private var _binding: FragmentTextPageBinding? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentTextPageBinding.inflate(inflater, container, false)
        return _binding!!.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val body = _binding!!.pageBody
        body.addView(ImageView(requireContext()).apply {
            setImageResource(R.drawable.gnu_logo)
            adjustViewBounds = true
            contentDescription = getString(R.string.license)
        })
        listOf(
            R.string.license_header,
            R.string.license_github_link,
            R.string.license_legal,
            R.string.license_footer
        ).forEach { resId ->
            body.addView(paragraph(getString(resId)))
        }
        body.addView(paragraph(getString(R.string.version_name, BuildConfig.VERSION_NAME)))
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    private fun paragraph(value: String): TextView {
        return TextView(requireContext()).apply {
            setTextAppearance(R.style.TextAppearance_Fourteeners_Body)
            text = value
            setPadding(0, (12 * resources.displayMetrics.density).toInt(), 0, 0)
            movementMethod = LinkMovementMethod.getInstance()
        }
    }
}
