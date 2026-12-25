package com.liskovsoft.smartyoutubetv2.tv.ui.common;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build.VERSION;
import android.os.Handler;
import android.util.DisplayMetrics;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.leanback.app.BackgroundManager;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.request.RequestOptions;
import com.bumptech.glide.request.target.SimpleTarget;
import com.bumptech.glide.request.transition.Transition;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

public class UriBackgroundManager {
    private static final String TAG = UriBackgroundManager.class.getSimpleName();
    private static final int BACKGROUND_UPDATE_DELAY_MS = 300;
    // Small on purpose: cheap to decode. The details aren't visible anyway.
    private static final int IMMERSIVE_WIDTH_PX = 320;
    private static final int IMMERSIVE_HEIGHT_PX = 180;
    private Uri mBackgroundURI;
    private Drawable mDefaultBackground;
    private DisplayMetrics mMetrics;
    private Runnable mBackgroundTask;
    private BackgroundManager mBackgroundManager;
    private final Activity mActivity;
    private final Handler mHandler;
    private int mBackgroundColor = -1;

    public UriBackgroundManager(Activity activity) {
        mActivity = activity;
        mHandler = new Handler();
        prepareBackgroundManager();
        setDefaultBackground();
    }

    private void prepareBackgroundManager() {
        mBackgroundManager = BackgroundManager.getInstance(mActivity);
        mBackgroundManager.attach(mActivity.getWindow());
        mDefaultBackground = ContextCompat.getDrawable(mActivity, Helpers.getThemeAttr(mActivity, R.attr.shelfBackground));
        mBackgroundTask = new UpdateBackgroundTask();
        mMetrics = new DisplayMetrics();
        mActivity.getWindowManager().getDefaultDisplay().getMetrics(mMetrics);
    }

    private void startBackgroundTimer(Uri backgroundURI) {
        if (backgroundURI.equals(mBackgroundURI)) {
            return;
        }

        mBackgroundURI = backgroundURI;
        mHandler.removeCallbacks(mBackgroundTask);
        mHandler.postDelayed(mBackgroundTask, BACKGROUND_UPDATE_DELAY_MS);
    }

    /**
     * Shows dimmed full screen image behind the content. Delayed, so fast navigation doesn't load anything.
     */
    public void startBackgroundTimer(String bgImageUrl) {
        if (bgImageUrl != null) {
            startBackgroundTimer(Uri.parse(bgImageUrl));
        }
    }

    /**
     * Reverts {@link #startBackgroundTimer(String)}
     */
    public void stopBackgroundTimer() {
        mHandler.removeCallbacks(mBackgroundTask);
        mBackgroundURI = null;

        // Already detached when the activity is being destroyed
        if (mBackgroundManager != null && mBackgroundManager.isAttached()) {
            Glide.with(mActivity).clear(mImmersiveTarget);
            setDefaultBackground();
        }
    }

    public void setBackgroundFrom(Video item) {
        // Selectively change background picture
    }

    public void onStart() {
        if (mBackgroundURI != null) {
            showImmersiveBackground();
        } else if (mBackgroundColor != -1) {
            setBackgroundColor(mBackgroundColor);
        } else {
            setDefaultBackground();
        }
    }

    public void onStop() {
        mBackgroundManager.release();
    }

    public void onDestroy() {
        mHandler.removeCallbacks(mBackgroundTask);
        mBackgroundManager = null;
    }

    public void removeBackground() {
        mBackgroundManager.setDrawable(null);
    }

    public void setDefaultBackground() {
        mBackgroundManager.setDrawable(mDefaultBackground);
    }

    public void setBackgroundColor(int color) {
        mBackgroundColor = color;
        mBackgroundManager.setColor(color);
    }

    private class UpdateBackgroundTask implements Runnable {
        @Override
        public void run() {
            if (mBackgroundURI != null) {
                showImmersiveBackground();
            }
        }
    }

    private final SimpleTarget<Bitmap> mImmersiveTarget = new SimpleTarget<Bitmap>(IMMERSIVE_WIDTH_PX, IMMERSIVE_HEIGHT_PX) {
        @Override
        public void onResourceReady(@NonNull Bitmap resource, Transition<? super Bitmap> transition) {
            if (mBackgroundManager != null && mBackgroundManager.isAttached()) {
                mBackgroundManager.setBitmap(dim(resource));
            }
        }

        @Override
        public void onLoadFailed(@Nullable Drawable errorDrawable) {
            if (mBackgroundManager != null && mBackgroundManager.isAttached()) {
                setDefaultBackground();
            }
        }
    };

    private void showImmersiveBackground() {
        Glide.with(mActivity)
                .asBitmap()
                .load(mBackgroundURI.toString())
                .apply(ViewUtil.glideOptions().centerCrop())
                // Hardware bitmaps (Android 9+) can't be drawn on a canvas. See dim()
                .disallowHardwareConfig()
                // The card has already downloaded this image. See VideoCardPresenter
                .diskCacheStrategy(VERSION.SDK_INT > 21 ? DiskCacheStrategy.DATA : DiskCacheStrategy.NONE)
                .into(mImmersiveTarget);
    }

    /**
     * Darker behind the text (start side) and the cards (bottom)
     */
    private Bitmap dim(Bitmap image) {
        int width = image.getWidth();
        int height = image.getHeight();
        int color = mDefaultBackground instanceof ColorDrawable ? ((ColorDrawable) mDefaultBackground).getColor() : Color.BLACK;
        boolean isRtl = mActivity.getResources().getConfiguration().getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;

        Bitmap result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(result);
        // Cheap blur: shrink and stretch back. Step by step, otherwise the picture becomes blocky.
        for (int scale : new int[] {2, 4, 2, 1}) {
            image = Bitmap.createScaledBitmap(image, width / scale, height / scale, true);
        }
        canvas.drawBitmap(image, 0, 0, null);

        Paint paint = new Paint(Paint.DITHER_FLAG);
        paint.setShader(new LinearGradient(isRtl ? width : 0, 0, isRtl ? 0 : width, 0,
                ColorUtils.setAlphaComponent(color, 0xF0), ColorUtils.setAlphaComponent(color, 0x90), Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, width, height, paint);
        paint.setShader(new LinearGradient(0, height * 0.4f, 0, height,
                ColorUtils.setAlphaComponent(color, 0), ColorUtils.setAlphaComponent(color, 0xC0), Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, width, height, paint);

        return result;
    }

    public BackgroundManager getBackgroundManager() {
        return mBackgroundManager;
    }

    public void showBackground(String uri) {
        View videoView = mActivity.findViewById(R.id.video_surface);

        if (videoView != null) {
            videoView.setVisibility(uri == null ? View.VISIBLE : View.INVISIBLE);
        }

        if (uri == null) {
            removeBackground();
            return;
        }

        int width = mMetrics.widthPixels;
        int height = mMetrics.heightPixels;

        RequestOptions options = ViewUtil.glideOptions()
                .centerCrop()
                .error(mDefaultBackground);

        Glide.with(mActivity)
                .asBitmap()
                .load(uri)
                .apply(options)
                .into(new SimpleTarget<Bitmap>(width, height) {
                    @Override
                    public void onResourceReady(
                            @NonNull Bitmap resource,
                            Transition<? super Bitmap> transition) {
                        mBackgroundManager.setBitmap(resource);
                    }
                });
    }

    public void showBackgroundColor(int colorResId) {
        try {
            showBackgroundColorInternal(colorResId);
        } catch (NullPointerException e) {
            // Likely caused by OOM in View.setVisibility
            Log.w(TAG, "showBackgroundColor: NPE swallowed", e);
        }
    }

    private void showBackgroundColorInternal(int colorResId) {
        View videoView = mActivity.findViewById(R.id.video_surface);

        if (videoView != null) {
            videoView.setVisibility(colorResId == -1 ? View.VISIBLE : View.INVISIBLE);
        }

        if (colorResId == -1) {
            removeBackground();
            return;
        }

        if (mBackgroundManager != null) {
            mBackgroundManager.setColor(ContextCompat.getColor(mActivity, colorResId));
        }
    }
}
