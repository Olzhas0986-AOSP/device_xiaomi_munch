/*
 * Copyright (C) 2026 olzhas0986
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.perfoverlay;

import android.content.SharedPreferences;
import android.os.Bundle;

import androidx.preference.Preference;
import androidx.preference.TwoStatePreference;

import com.android.settingslib.widget.SettingsBasePreferenceFragment;

import org.lineageos.settings.R;

public class PerfOverlaySettingsFragment extends SettingsBasePreferenceFragment
        implements Preference.OnPreferenceChangeListener {

    private TwoStatePreference mEnable;

    private final SharedPreferences.OnSharedPreferenceChangeListener mPrefsListener =
            (prefs, key) -> {
                if (PerfOverlayUtils.KEY_ENABLE.equals(key) && mEnable != null) {
                    mEnable.setChecked(prefs.getBoolean(PerfOverlayUtils.KEY_ENABLE, false));
                }
            };

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        addPreferencesFromResource(R.xml.perf_overlay_settings);

        mEnable = findPreference(PerfOverlayUtils.KEY_ENABLE);
        if (mEnable != null) {
            mEnable.setOnPreferenceChangeListener(this);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        SharedPreferences prefs = PerfOverlayUtils.getPrefs(requireContext());
        prefs.registerOnSharedPreferenceChangeListener(mPrefsListener);
        if (mEnable != null) {
            mEnable.setChecked(PerfOverlayUtils.isEnabled(requireContext()));
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        if (getContext() != null) {
            PerfOverlayUtils.getPrefs(getContext())
                    .unregisterOnSharedPreferenceChangeListener(mPrefsListener);
        }
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        if (PerfOverlayUtils.KEY_ENABLE.equals(preference.getKey())) {
            PerfOverlayUtils.setEnabled(requireContext(), (Boolean) newValue);
            return true;
        }
        return false;
    }
}
