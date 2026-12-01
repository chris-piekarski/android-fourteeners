package com.cpiekarski.fourteeners.ui.settings

import android.os.Bundle
import androidx.preference.PreferenceFragmentCompat
import com.cpiekarski.fourteeners.R

class SettingsFragment : PreferenceFragmentCompat() {
    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.pref_settings, rootKey)
    }
}
