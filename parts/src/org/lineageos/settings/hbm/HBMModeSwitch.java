/*
 * Copyright (C) 2026 olzhas0986
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.hbm;

import android.provider.Settings;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import androidx.preference.Preference;
import androidx.preference.Preference.OnPreferenceChangeListener;
import androidx.preference.PreferenceManager;
import android.widget.Toast;
import org.lineageos.settings.R;
import org.lineageos.settings.utils.FileUtils;

public class HBMModeSwitch implements OnPreferenceChangeListener {
    private static final String DC_DIMMING_KEY = "dc_dimming";
    private static final String HBM_NODE = "/sys/devices/platform/soc/soc:qcom,dsi-display-primary/hbm";
    private static final String BACKLIGHT_NODE = "/sys/class/backlight/panel0-backlight/brightness";
    private static final String MAX_BACKLIGHT_NODE =
            "/sys/class/backlight/panel0-backlight/max_brightness";
    private static final int DEFAULT_MAX_BACKLIGHT = 4095;
    private final Context mContext;

    private static boolean sScreenOffReceiverRegistered = false;

    private static final BroadcastReceiver sScreenOffReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
            boolean turnOffOnScreenOff = prefs.getBoolean(
                    HBMFragment.HBM_TURN_OFF_ON_SCREEN_OFF_KEY, false);
            if (turnOffOnScreenOff && prefs.getBoolean(HBMFragment.HBM_SWITCH_KEY, false)) {
                disableHBM(context, prefs);
            }
        }
    };

    public HBMModeSwitch(Context context) {
        mContext = context;
    }

    public static synchronized void registerScreenOffReceiver(Context context) {
        if (sScreenOffReceiverRegistered) {
            return;
        }
        context.getApplicationContext().registerReceiver(sScreenOffReceiver,
                new IntentFilter(Intent.ACTION_SCREEN_OFF));
        sScreenOffReceiverRegistered = true;
    }

    public static void disableHBM(Context context, SharedPreferences prefs) {
        executeHBMAction(context, prefs, false);
        prefs.edit()
                .putBoolean(HBMFragment.HBM_SWITCH_KEY, false)
                .remove("last_brightness")
                .remove("last_brightness_mode")
                .apply();
    }

    public static String getHBM() {
        return FileUtils.isFileWritable(HBM_NODE) ? HBM_NODE : null;
    }

    public static String getBACKLIGHT() {
        return FileUtils.isFileWritable(BACKLIGHT_NODE) ? BACKLIGHT_NODE : null;
    }

    public static int getMaxBacklight() {
        try {
            return Integer.parseInt(FileUtils.getFileValue(MAX_BACKLIGHT_NODE,
                    String.valueOf(DEFAULT_MAX_BACKLIGHT)).trim());
        } catch (NumberFormatException e) {
            return DEFAULT_MAX_BACKLIGHT;
        }
    }

    /** Scales a 0-255 SCREEN_BRIGHTNESS value to the panel backlight range. */
    public static String toBacklight(int brightness) {
        return String.valueOf(Math.round(brightness * getMaxBacklight() / 255f));
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        boolean enabled = (Boolean) newValue;

        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(mContext);
        boolean dcDimmingEnabled = prefs.getBoolean(DC_DIMMING_KEY, false);

        if (enabled && dcDimmingEnabled) {
            Toast.makeText(
                    mContext,
                    R.string.hbm_disable_dc_dimming_first,
                    Toast.LENGTH_SHORT
            ).show();
            return false;
        }

        executeHBMAction(mContext, prefs, enabled);
        return true;
    }

    public static void executeHBMAction(Context context, SharedPreferences prefs, boolean enabled) {
        String hbmNode = getHBM();
        String backlightNode = getBACKLIGHT();

        if (enabled) {
            registerScreenOffReceiver(context);

            int currentBrightness = Settings.System.getInt(
                    context.getContentResolver(),
                    Settings.System.SCREEN_BRIGHTNESS,
                    128
            );
            int currentBrightnessMode = Settings.System.getInt(
                    context.getContentResolver(),
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            );
            
            prefs.edit()
                    .putInt("last_brightness", currentBrightness)
                    .putInt("last_brightness_mode", currentBrightnessMode)
                    .apply();

            Settings.System.putInt(
                    context.getContentResolver(),
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            );

            if (hbmNode != null) FileUtils.writeLine(hbmNode, "1");
            if (backlightNode != null) FileUtils.writeLine(backlightNode, String.valueOf(getMaxBacklight()));
            
            Settings.System.putInt(
                    context.getContentResolver(),
                    Settings.System.SCREEN_BRIGHTNESS,
                    255
            );
        } else {
            if (hbmNode != null) FileUtils.writeLine(hbmNode, "0");

            int lastBrightness = prefs.getInt("last_brightness", 128);
            if (backlightNode != null) FileUtils.writeLine(backlightNode, toBacklight(lastBrightness));
            
            Settings.System.putInt(
                    context.getContentResolver(),
                    Settings.System.SCREEN_BRIGHTNESS,
                    lastBrightness
            );

            int lastBrightnessMode = prefs.getInt("last_brightness_mode",
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
            Settings.System.putInt(
                    context.getContentResolver(),
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    lastBrightnessMode
            );
        }
    }
}