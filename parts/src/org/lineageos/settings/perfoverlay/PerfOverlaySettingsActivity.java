/*
 * Copyright (C) 2026 olzhas0986
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.perfoverlay;

import android.os.Bundle;

import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity;

public class PerfOverlaySettingsActivity extends CollapsingToolbarBaseActivity {

    private static final String TAG_PERF_OVERLAY = "perfoverlay";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction().replace(
                    com.android.settingslib.collapsingtoolbar.R.id.content_frame,
                    new PerfOverlaySettingsFragment(), TAG_PERF_OVERLAY).commit();
        }
    }
}
