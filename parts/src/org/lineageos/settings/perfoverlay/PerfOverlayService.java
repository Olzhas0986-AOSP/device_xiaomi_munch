/*
 * Copyright (C) 2026 olzhas0986
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.perfoverlay;

import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.hardware.display.DisplayManager;
import android.animation.ValueAnimator;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.util.Log;
import android.view.Display;
import android.view.Gravity;
import android.view.animation.DecelerateInterpolator;
import android.view.WindowManager;

public class PerfOverlayService extends Service
        implements SharedPreferences.OnSharedPreferenceChangeListener {

    private static final String TAG = "PerfOverlayService";
    private static final int MIN_INTERVAL_MS = 250;

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final PerfStats mStats = new PerfStats();

    private WindowManager mWindowManager;
    private PerfOverlayView mView;
    private WindowManager.LayoutParams mParams;
    private SharedPreferences mPrefs;
    private boolean mAttached;
    private boolean mScreenOn = true;
    private int mIntervalMs = 1000;
    private int mStatusBarHeight;
    private ValueAnimator mMoveAnimator;

    private final Runnable mTick = new Runnable() {
        @Override
        public void run() {
            if (mScreenOn && mView != null) {
                mStats.update(PerfOverlayService.this);
                mView.bind(mStats);
            }
            mHandler.postDelayed(this, mIntervalMs);
        }
    };

    private final BroadcastReceiver mScreenReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            mScreenOn = Intent.ACTION_SCREEN_ON.equals(intent.getAction());
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        mPrefs = PerfOverlayUtils.getPrefs(this);
        if (!PerfOverlayUtils.isEnabled(this)) {
            stopSelf();
            return;
        }

        mWindowManager = getSystemService(WindowManager.class);
        mView = new PerfOverlayView(this);
        mView.setStatusBarCallback(this::onStatusBarChanged);
        mParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        mParams.setTitle("PerfOverlay");
        mParams.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;

        applyConfig();
        mView.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (mAttached && ((r - l) != (or - ol) || (b - t) != (ob - ot))) {
                updatePosition();
                mWindowManager.updateViewLayout(mView, mParams);
            }
        });
        try {
            mWindowManager.addView(mView, mParams);
            mAttached = true;
        } catch (RuntimeException e) {
            Log.e(TAG, "Failed to add the overlay window", e);
            stopSelf();
            return;
        }

        PowerManager pm = getSystemService(PowerManager.class);
        mScreenOn = pm == null || pm.isInteractive();
        IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        registerReceiver(mScreenReceiver, filter);
        mPrefs.registerOnSharedPreferenceChangeListener(this);
        mHandler.post(mTick);
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (mAttached) {
            applyConfig();
            mWindowManager.updateViewLayout(mView, mParams);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        mHandler.removeCallbacksAndMessages(null);
        if (mMoveAnimator != null) {
            mMoveAnimator.cancel();
        }
        if (mPrefs != null) {
            mPrefs.unregisterOnSharedPreferenceChangeListener(this);
        }
        try {
            unregisterReceiver(mScreenReceiver);
        } catch (IllegalArgumentException e) {
            // The receiver was never registered
        }
        if (mAttached) {
            mWindowManager.removeView(mView);
            mAttached = false;
        }
        super.onDestroy();
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences prefs, String key) {
        if (key == null || !key.startsWith("perf_overlay_")
                || PerfOverlayUtils.KEY_ENABLE.equals(key)) {
            return;
        }
        applyConfig();
        if (mAttached) {
            mWindowManager.updateViewLayout(mView, mParams);
        }
    }

    private void applyConfig() {
        mIntervalMs = Math.max(MIN_INTERVAL_MS,
                PerfOverlayUtils.getInt(mPrefs, PerfOverlayUtils.KEY_INTERVAL, 1000));
        mView.applyConfig(mPrefs, getRefreshRate(),
                getResources().getConfiguration().orientation
                        == Configuration.ORIENTATION_PORTRAIT);

        mParams.gravity = Gravity.TOP | Gravity.START;
        updatePosition();
    }

    /** Places the view by percentages of the free screen space, so it never leaves the screen. */
    private void updatePosition() {
        final Rect bounds = mWindowManager.getCurrentWindowMetrics().getBounds();
        final int freeX = Math.max(0, bounds.width() - mView.getWidth());
        final int percentX = mPrefs.getInt(PerfOverlayUtils.KEY_POS_X, 50);
        mParams.x = freeX * percentX / 100;
        mParams.y = getTargetY(bounds.height());
    }

    /** Vertical position that keeps the overlay below the status bar while it is visible. */
    private int getTargetY(int screenHeight) {
        final int free = Math.max(0, screenHeight - mView.getHeight() - mStatusBarHeight);
        return mStatusBarHeight + free * mPrefs.getInt(PerfOverlayUtils.KEY_POS_Y, 1) / 100;
    }

    /** Slides the overlay up or down when the status bar appears or goes away. */
    private void onStatusBarChanged(int height) {
        if (height == mStatusBarHeight || !mAttached) {
            return;
        }
        mStatusBarHeight = height;
        if (mMoveAnimator != null) {
            mMoveAnimator.cancel();
        }
        final int from = mParams.y;
        final int to = getTargetY(mWindowManager.getCurrentWindowMetrics().getBounds().height());
        mMoveAnimator = ValueAnimator.ofInt(from, to);
        mMoveAnimator.setDuration(250);
        mMoveAnimator.setInterpolator(new DecelerateInterpolator());
        mMoveAnimator.addUpdateListener(animation -> {
            if (mAttached) {
                mParams.y = (Integer) animation.getAnimatedValue();
                mWindowManager.updateViewLayout(mView, mParams);
            }
        });
        mMoveAnimator.start();
    }

    private float getRefreshRate() {
        DisplayManager dm = getSystemService(DisplayManager.class);
        Display display = dm == null ? null : dm.getDisplay(Display.DEFAULT_DISPLAY);
        return display == null ? 60f : display.getRefreshRate();
    }
}
