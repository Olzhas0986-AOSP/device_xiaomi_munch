/*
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

import android.os.Bundle;
import android.text.TextUtils;

import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity;

import org.lineageos.settings.R;

public class TouchSettingsActivity extends CollapsingToolbarBaseActivity {

    public static final String EXTRA_APP_NAME = "appName";

    private static final String TAG_TOUCH = "touch";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        final String appName = getIntent().getStringExtra(EXTRA_APP_NAME);
        setTitle(TextUtils.isEmpty(appName) ? getString(R.string.touch_control_title) : appName);

        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction().replace(
                    com.android.settingslib.collapsingtoolbar.R.id.content_frame,
                    new TouchSettingsFragment(), TAG_TOUCH).commit();
        }
    }
}
