/*
 * Copyright (C) 2026 olzhas0986
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.perfoverlay;

import android.content.SharedPreferences;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

public class PerfOverlayTileService extends TileService {

    private final SharedPreferences.OnSharedPreferenceChangeListener mPrefsListener =
            (prefs, key) -> {
                if (PerfOverlayUtils.KEY_ENABLE.equals(key)) {
                    updateUI(prefs.getBoolean(PerfOverlayUtils.KEY_ENABLE, false));
                }
            };

    private void updateUI(boolean enabled) {
        final Tile tile = getQsTile();
        if (tile != null) {
            tile.setState(enabled ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
            tile.updateTile();
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        PerfOverlayUtils.getPrefs(this).registerOnSharedPreferenceChangeListener(mPrefsListener);
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        PerfOverlayUtils.getPrefs(this).unregisterOnSharedPreferenceChangeListener(mPrefsListener);
    }

    @Override
    public void onStartListening() {
        super.onStartListening();
        updateUI(PerfOverlayUtils.isEnabled(this));
    }

    @Override
    public void onClick() {
        super.onClick();
        PerfOverlayUtils.setEnabled(this, !PerfOverlayUtils.isEnabled(this));
    }
}
