/*
 * Copyright (C) 2026 olzhas0986
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.perfoverlay;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;
import java.util.function.IntConsumer;

/** A transparent strip of metrics drawn on top of every app. */
final class PerfOverlayView extends LinearLayout {

    private static final int COLOR_TEXT = 0xFFFFFFFF;
    private static final int COLOR_DIVIDER = 0xB3FFFFFF;
    private static final int COLOR_SHADOW = 0xCC000000;

    private final LinearLayout mRow;
    private final LinearLayout mRow2;
    private final FpsGraphView mGraph;
    private final float mDensity;

    private final TextView mFps;
    private final TextView mGpu;
    private final TextView mCpu;
    private final TextView mRam;
    private final TextView mBattery;

    private boolean mShowFps;
    private boolean mShowGraph;
    private boolean mShowCpu;
    private boolean mShowGpu;
    private boolean mShowTemps;
    private boolean mShowBattery;
    private boolean mShowRam;
    private float mTextSp = 13f;
    private IntConsumer mInsetsCallback;

    PerfOverlayView(Context context) {
        super(context);
        mDensity = context.getResources().getDisplayMetrics().density;
        setOrientation(VERTICAL);

        mRow = newRow(context);
        mRow2 = newRow(context);

        mFps = createText();
        mGpu = createText();
        mCpu = createText();
        mRam = createText();
        mBattery = createText();
        addView(mRow);
        addView(mRow2);

        mGraph = new FpsGraphView(context);
        LayoutParams gp = new LayoutParams(dp(140), dp(28));
        gp.topMargin = dp(4);
        mGraph.setLayoutParams(gp);
        addView(mGraph);

        setOnApplyWindowInsetsListener((v, insets) -> {
            if (mInsetsCallback != null) {
                mInsetsCallback.accept(
                        insets.getInsets(WindowInsets.Type.statusBars()).top);
            }
            return insets;
        });
    }

    /** Reports the height of the status bar while it is visible, 0 once it is hidden. */
    void setStatusBarCallback(IntConsumer callback) {
        mInsetsCallback = callback;
    }

    private LinearLayout newRow(Context context) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    private View newDivider() {
        View divider = new View(getContext());
        divider.setBackgroundColor(COLOR_DIVIDER);
        LayoutParams lp = new LayoutParams(Math.max(1, dp(1)), dp(16));
        lp.setMargins(dp(10), 0, dp(10), 0);
        divider.setLayoutParams(lp);
        return divider;
    }

    /** Fills the rows; in portrait the strip is split in two so it fits the width. */
    private void arrange(boolean portrait) {
        mRow.removeAllViews();
        mRow2.removeAllViews();
        TextView[] items = {mFps, mGpu, mCpu, mRam, mBattery};
        boolean[] shown = {mShowFps, mShowGpu, mShowCpu, mShowRam, mShowBattery};
        for (int i = 0; i < items.length; i++) {
            if (!shown[i]) {
                continue;
            }
            LinearLayout row = portrait && i >= 2 ? mRow2 : mRow;
            if (row.getChildCount() > 0) {
                row.addView(newDivider());
            }
            row.addView(items[i]);
        }
        mRow2.setVisibility(mRow2.getChildCount() > 0 ? View.VISIBLE : View.GONE);
        mRow.setVisibility(mRow.getChildCount() > 0 ? View.VISIBLE : View.GONE);
    }

    private TextView createText() {
        TextView view = new TextView(getContext());
        view.setTypeface(Typeface.DEFAULT_BOLD);
        // Equal-width digits so the strip does not shake while values change
        view.setFontFeatureSettings("tnum");
        view.setTextColor(COLOR_TEXT);
        view.setSingleLine(true);
        view.setIncludeFontPadding(false);
        view.setShadowLayer(dp(3), 0f, 0f, COLOR_SHADOW);
        view.setLayoutParams(new LayoutParams(LayoutParams.WRAP_CONTENT,
                LayoutParams.WRAP_CONTENT));
        return view;
    }

    private int dp(int value) {
        return Math.round(value * mDensity);
    }

    void applyConfig(SharedPreferences prefs, float refreshRate, boolean portrait) {
        mShowFps = prefs.getBoolean(PerfOverlayUtils.KEY_SHOW_FPS, true);
        mShowGraph = prefs.getBoolean(PerfOverlayUtils.KEY_SHOW_GRAPH, false);
        mShowCpu = prefs.getBoolean(PerfOverlayUtils.KEY_SHOW_CPU, true);
        mShowGpu = prefs.getBoolean(PerfOverlayUtils.KEY_SHOW_GPU, true);
        mShowTemps = prefs.getBoolean(PerfOverlayUtils.KEY_SHOW_TEMPS, true);
        mShowRam = prefs.getBoolean(PerfOverlayUtils.KEY_SHOW_RAM, true);
        mShowBattery = prefs.getBoolean(PerfOverlayUtils.KEY_SHOW_BATTERY, true);

        switch (prefs.getString(PerfOverlayUtils.KEY_SIZE, "medium")) {
            case "small":
                mTextSp = 11f;
                break;
            case "large":
                mTextSp = 15f;
                break;
            default:
                mTextSp = 13f;
                break;
        }
        for (TextView view : new TextView[] {mFps, mGpu, mCpu, mRam, mBattery}) {
            view.setTextSize(TypedValue.COMPLEX_UNIT_SP, mTextSp);
        }

        for (TextView view : new TextView[] {mFps, mGpu, mCpu, mRam, mBattery}) {
            view.setMinWidth(0);
        }
        mGraph.setScaleMax(refreshRate);
        setAlpha(PerfOverlayUtils.getInt(prefs, PerfOverlayUtils.KEY_OPACITY, 100) / 100f);

        arrange(portrait);
        mGraph.setVisibility(mShowFps && mShowGraph ? View.VISIBLE : View.GONE);
    }

    void bind(PerfStats stats) {
        if (mShowFps) {
            setStable(mFps, String.format(Locale.US, "FPS  %.0f", Math.max(0f, stats.fps)));
            mGraph.add(Math.max(0f, stats.fps));
        }
        if (mShowGpu) {
            StringBuilder sb = new StringBuilder("GPU ").append(percent(stats.gpuLoad));
            if (stats.gpuMhz >= 0) {
                sb.append("  ").append(stats.gpuMhz).append(" MHz");
            }
            if (mShowTemps) {
                sb.append("  ").append(temp(stats.gpuTemp));
            }
            setStable(mGpu, sb);
        }
        if (mShowCpu) {
            StringBuilder sb = new StringBuilder("CPU ").append(percent(stats.cpuLoad));
            int max = -1;
            for (int mhz : stats.cpuMhz) {
                max = Math.max(max, mhz);
            }
            if (max >= 0) {
                sb.append(String.format(Locale.US, "  %.1f GHz", max / 1000f));
            }
            if (mShowTemps) {
                sb.append("  ").append(temp(stats.cpuTemp));
            }
            setStable(mCpu, sb);
        }
        if (mShowRam) {
            setStable(mRam, stats.ramTotalMb < 0 ? "RAM -"
                    : "RAM " + stats.ramUsedMb + "/" + stats.ramTotalMb + " MB");
        }
        if (mShowBattery) {
            setStable(mBattery, "BAT " + percent(stats.batteryLevel));
        }
    }

    /** Sets the text and only ever grows the view, so neighbours never jump around. */
    private static void setStable(TextView view, CharSequence text) {
        int needed = (int) Math.ceil(view.getPaint().measureText(text, 0, text.length()));
        if (needed > view.getMinWidth()) {
            view.setMinWidth(needed);
        }
        view.setText(text);
    }

    private static String percent(int value) {
        return value < 0 ? "-" : value + "%";
    }

    private static String temp(float celsius) {
        return Float.isNaN(celsius) ? "-" : String.format(Locale.US, "%.0f°C", celsius);
    }
}
