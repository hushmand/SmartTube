package com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.misc;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Animatable;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.liskovsoft.smartyoutubetv2.tv.R;

/**
 * Thin ring with an arc that grows, shrinks and turns.
 */
public final class LoadingDrawable extends Drawable implements Animatable {
    private static final long CYCLE_MS = 1_400;
    private static final long TURN_MS = 2_600;
    private static final float ARC_STEP = 260;
    private static final float ARC_MIN = 16;
    private final Paint mBackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mRing = new RectF();
    private final int mSize;
    private final int mTrackColor;
    private final int mArcColor;
    private boolean mRunning;

    public LoadingDrawable(Context context) {
        mSize = context.getResources().getDimensionPixelSize(R.dimen.loading_size);
        mTrackColor = ContextCompat.getColor(context, R.color.loading_track);
        mArcColor = ContextCompat.getColor(context, R.color.modern_ink);
        mBackPaint.setColor(ContextCompat.getColor(context, R.color.loading_background));
        mRingPaint.setStyle(Paint.Style.STROKE);
        mRingPaint.setStrokeCap(Paint.Cap.ROUND);
        mRingPaint.setStrokeWidth(context.getResources().getDimension(R.dimen.loading_stroke));
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        float centerX = getBounds().exactCenterX();
        float centerY = getBounds().exactCenterY();
        float radius = Math.min(getBounds().width(), getBounds().height()) / 2f;
        float ringRadius = radius * 0.6f;

        // Keeps the ring visible over a bright video
        canvas.drawCircle(centerX, centerY, radius, mBackPaint);

        mRingPaint.setColor(mTrackColor);
        canvas.drawCircle(centerX, centerY, ringRadius, mRingPaint);

        long now = SystemClock.uptimeMillis();
        float cycle = (now % CYCLE_MS) / (float) CYCLE_MS;
        float head = ARC_STEP * ease(Math.min(1, cycle * 2));
        float tail = ARC_STEP * ease(Math.max(0, cycle * 2 - 1));
        // Every cycle starts where the previous one has ended
        float start = (now / CYCLE_MS * (long) ARC_STEP) % 360 + 360f * (now % TURN_MS) / TURN_MS;

        mRing.set(centerX - ringRadius, centerY - ringRadius, centerX + ringRadius, centerY + ringRadius);
        mRingPaint.setColor(mArcColor);
        canvas.drawArc(mRing, start + tail, head - tail + ARC_MIN, false, mRingPaint);

        if (mRunning) {
            invalidateSelf();
        }
    }

    private static float ease(float value) {
        return value * value * (3 - 2 * value);
    }

    @Override
    public void start() {
        mRunning = true;
        invalidateSelf();
    }

    @Override
    public void stop() {
        mRunning = false;
    }

    @Override
    public boolean isRunning() {
        return mRunning;
    }

    @Override
    public int getIntrinsicWidth() {
        return mSize;
    }

    @Override
    public int getIntrinsicHeight() {
        return mSize;
    }

    @Override
    public void setAlpha(int alpha) {
        // NOP: never faded
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
        mRingPaint.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
