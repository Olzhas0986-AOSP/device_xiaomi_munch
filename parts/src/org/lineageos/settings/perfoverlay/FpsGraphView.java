/*
 * Copyright (C) 2026 olzhas0986
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.perfoverlay;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Small line chart with the recent FPS history. */
final class FpsGraphView extends View {

    private static final int HISTORY = 60;
    private static final int GRID_COLOR = 0x33FFFFFF;

    private final float[] mHistory = new float[HISTORY];
    private int mCount;
    private float mScaleMax = 60f;
    private int mLineColor = 0xFFFFFFFF;

    private final Paint mLinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mGridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path mPath = new Path();

    FpsGraphView(Context context) {
        super(context);
        float density = context.getResources().getDisplayMetrics().density;
        mLinePaint.setStyle(Paint.Style.STROKE);
        mLinePaint.setStrokeWidth(1.5f * density);
        mLinePaint.setStrokeJoin(Paint.Join.ROUND);
        mGridPaint.setStyle(Paint.Style.STROKE);
        mGridPaint.setStrokeWidth(density);
        mGridPaint.setColor(GRID_COLOR);
    }

    void setScaleMax(float max) {
        mScaleMax = Math.max(30f, max);
    }

    void setLineColor(int color) {
        mLineColor = color;
    }

    void add(float fps) {
        if (mCount < HISTORY) {
            mHistory[mCount++] = Math.max(0f, fps);
        } else {
            System.arraycopy(mHistory, 1, mHistory, 0, HISTORY - 1);
            mHistory[HISTORY - 1] = Math.max(0f, fps);
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final float w = getWidth();
        final float h = getHeight();
        canvas.drawLine(0f, h * 0.5f, w, h * 0.5f, mGridPaint);
        canvas.drawLine(0f, h - 1f, w, h - 1f, mGridPaint);
        if (mCount < 2) {
            return;
        }
        mPath.reset();
        final float step = w / (HISTORY - 1);
        final float offset = (HISTORY - mCount) * step;
        for (int i = 0; i < mCount; i++) {
            float x = offset + i * step;
            float y = h - Math.min(1f, mHistory[i] / mScaleMax) * (h - 2f) - 1f;
            if (i == 0) {
                mPath.moveTo(x, y);
            } else {
                mPath.lineTo(x, y);
            }
        }
        mLinePaint.setColor(mLineColor);
        canvas.drawPath(mPath, mLinePaint);
    }
}
