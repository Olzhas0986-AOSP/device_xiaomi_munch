/*
 * Copyright (C) 2026 olzhas0986
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.perfoverlay;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.UserHandle;

import androidx.preference.PreferenceManager;

public final class PerfOverlayUtils {

    public static final String KEY_ENABLE = "perf_overlay_enable";
    public static final String KEY_SHOW_FPS = "perf_overlay_show_fps";
    public static final String KEY_SHOW_GRAPH = "perf_overlay_show_graph";
    public static final String KEY_SHOW_CPU = "perf_overlay_show_cpu";
    public static final String KEY_SHOW_GPU = "perf_overlay_show_gpu";
    public static final String KEY_SHOW_TEMPS = "perf_overlay_show_temps";
    public static final String KEY_SHOW_BATTERY = "perf_overlay_show_battery";
    public static final String KEY_SHOW_RAM = "perf_overlay_show_ram";
    public static final String KEY_POS_X = "perf_overlay_pos_x";
    public static final String KEY_POS_Y = "perf_overlay_pos_y";
    public static final String KEY_SIZE = "perf_overlay_size";
    public static final String KEY_OPACITY = "perf_overlay_opacity";
    public static final String KEY_INTERVAL = "perf_overlay_interval";

    private PerfOverlayUtils() {
        // This class is not supposed to be instantiated
    }

    public static boolean isEnabled(Context context) {
        return getPrefs(context).getBoolean(KEY_ENABLE, false);
    }

    public static void setEnabled(Context context, boolean enabled) {
        getPrefs(context).edit().putBoolean(KEY_ENABLE, enabled).apply();
        if (enabled) {
            startService(context);
        } else {
            stopService(context);
        }
    }

    public static void startService(Context context) {
        context.startServiceAsUser(new Intent(context, PerfOverlayService.class),
                UserHandle.CURRENT);
    }

    public static void stopService(Context context) {
        context.stopServiceAsUser(new Intent(context, PerfOverlayService.class),
                UserHandle.CURRENT);
    }

    public static SharedPreferences getPrefs(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context);
    }

    public static int getInt(SharedPreferences prefs, String key, int def) {
        try {
            return Integer.parseInt(prefs.getString(key, String.valueOf(def)));
        } catch (NumberFormatException e) {
            return def;
        }
    }
}
