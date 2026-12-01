/**
 * Copyright (C) 2020 The LineageOS Project
 * Copyright (C) 2026 olzhas0986
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.lineageos.settings.thermal;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;

import androidx.preference.Preference;
import androidx.preference.PreferenceManager;

import com.android.settingslib.widget.MainSwitchPreference;
import com.android.settingslib.widget.SettingsBasePreferenceFragment;

import org.lineageos.settings.R;
import org.lineageos.settings.hbm.CustomSeekBarPreference;

public class TouchSettingsFragment extends SettingsBasePreferenceFragment
        implements Preference.OnPreferenceChangeListener {

    public static final String EXTRA_PACKAGE_NAME = "packageName";

    private static final String DEFAULT_VALUES = "0,0,0,0";

    private SharedPreferences mSharedPrefs;
    private String mPackageName;

    private MainSwitchPreference mGameMode;
    private CustomSeekBarPreference mTouchResponse;
    private CustomSeekBarPreference mTouchSensitivity;
    private CustomSeekBarPreference mTouchResistant;

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        setPreferencesFromResource(R.xml.touch_settings, rootKey);
        mSharedPrefs = PreferenceManager.getDefaultSharedPreferences(requireContext());

        mPackageName = requireActivity().getIntent().getStringExtra(EXTRA_PACKAGE_NAME);
        if (TextUtils.isEmpty(mPackageName)) {
            requireActivity().finish();
            return;
        }

        mGameMode = findPreference(Constants.PREF_TOUCH_GAME_MODE);
        mTouchResponse = findPreference(Constants.PREF_TOUCH_RESPONSE);
        mTouchSensitivity = findPreference(Constants.PREF_TOUCH_SENSITIVITY);
        mTouchResistant = findPreference(Constants.PREF_TOUCH_RESISTANT);

        mGameMode.setOnPreferenceChangeListener(this);
        for (CustomSeekBarPreference slider : getSliders()) {
            slider.setOnPreferenceChangeListener(this);
        }

        updateDefaults();
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        final String key = preference.getKey();
        if (Constants.PREF_TOUCH_GAME_MODE.equals(key)) {
            updateTouchMode(Constants.TOUCH_GAME_MODE, (Boolean) newValue ? 1 : 0);
        } else if (Constants.PREF_TOUCH_RESPONSE.equals(key)) {
            updateTouchMode(Constants.TOUCH_RESPONSE, (Integer) newValue);
        } else if (Constants.PREF_TOUCH_SENSITIVITY.equals(key)) {
            updateTouchMode(Constants.TOUCH_SENSITIVITY, (Integer) newValue);
        } else if (Constants.PREF_TOUCH_RESISTANT.equals(key)) {
            updateTouchMode(Constants.TOUCH_RESISTANT, (Integer) newValue);
        }
        return true;
    }

    private CustomSeekBarPreference[] getSliders() {
        return new CustomSeekBarPreference[] { mTouchResponse, mTouchSensitivity, mTouchResistant };
    }

    private void updateDefaults() {
        final int[] values = getTouchValues();
        mGameMode.setChecked(values[Constants.TOUCH_GAME_MODE] == 1);
        mTouchResponse.setValue(values[Constants.TOUCH_RESPONSE]);
        mTouchSensitivity.setValue(values[Constants.TOUCH_SENSITIVITY]);
        mTouchResistant.setValue(values[Constants.TOUCH_RESISTANT]);
    }

    private int[] getTouchValues() {
        final String[] stored = mSharedPrefs.getString(mPackageName, DEFAULT_VALUES).split(",");
        final int[] values = new int[4];
        for (int i = 0; i < values.length; i++) {
            try {
                values[i] = Integer.parseInt(stored[i].trim());
            } catch (ArrayIndexOutOfBoundsException | NumberFormatException e) {
                values[i] = 0;
            }
        }
        return values;
    }

    private void updateTouchMode(int mode, int value) {
        final int[] values = getTouchValues();
        values[mode] = value;
        mSharedPrefs.edit().putString(mPackageName, values[Constants.TOUCH_GAME_MODE] + ","
                + values[Constants.TOUCH_RESPONSE] + ","
                + values[Constants.TOUCH_SENSITIVITY] + ","
                + values[Constants.TOUCH_RESISTANT]).apply();
    }
}
