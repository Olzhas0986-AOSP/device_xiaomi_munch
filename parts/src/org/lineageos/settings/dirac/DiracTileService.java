/*
 * Copyright (C) 2026 olzhas0986
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.dirac;

import android.content.Context;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

import org.lineageos.settings.R;

public class DiracTileService extends TileService {

    private DiracUtils mDiracUtils;

    private boolean ensureDiracUtils() {
        if (mDiracUtils == null) {
            try {
                mDiracUtils = DiracUtils.getInstance(getApplicationContext());
            } catch (RuntimeException e) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void onStartListening() {
        Tile tile = getQsTile();
        if (!ensureDiracUtils()) {
            tile.setState(Tile.STATE_UNAVAILABLE);
            tile.updateTile();
            super.onStartListening();
            return;
        }

        if (mDiracUtils.isDiracEnabled()) {
            tile.setState(Tile.STATE_ACTIVE);
        } else {
            tile.setState(Tile.STATE_INACTIVE);
        }

        tile.updateTile();
        super.onStartListening();
    }

    @Override
    public void onClick() {
        Tile tile = getQsTile();
        if (!ensureDiracUtils()) {
            super.onClick();
            return;
        }

        if (mDiracUtils.isDiracEnabled()) {
            mDiracUtils.setEnabled(false);
            tile.setState(Tile.STATE_INACTIVE);
        } else {
            mDiracUtils.setEnabled(true);
            tile.setState(Tile.STATE_ACTIVE);
        }
        tile.updateTile();
        super.onClick();
    }
}
