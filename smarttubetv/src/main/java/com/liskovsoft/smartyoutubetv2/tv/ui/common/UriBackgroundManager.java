package com.liskovsoft.smartyoutubetv2.tv.ui.common;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Color;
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
import androidx.leanback.app.BackgroundManager;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.request.RequestOptions;
import com.bumptech.glide.request.target.SimpleTarget;
import com.bumptech.glide.request.transition.Transition;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.common.utils.ClickbaitRemover;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

public class UriBackgroundManager {
    private static final String TAG = UriBackgroundManager.class.getSimpleName();
    private static final int BACKGROUND_UPDATE_DELAY_MS = 300;
    private Uri mBackgroundURI;
    private boolean mShowImage;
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

    /**
     * Shows the image in the corner, or only its color. Delayed, so fast navigation doesn't load anything.
     */
    public void startBackgroundTimer(String bgImageUrl, boolean showImage) {
        if (bgImageUrl == null) {
            return;
        }

        Uri backgroundURI = Uri.parse(bgImageUrl);
        boolean isModeChanged = mShowImage != showImage;

        if (backgroundURI.equals(mBackgroundURI) && !isModeChanged) {
            return;
        }

        mBackgroundURI = backgroundURI;
        mShowImage = showImage;
        mHandler.removeCallbacks(mBackgroundTask);
        mHandler.postDelayed(mBackgroundTask, isModeChanged ? 0 : BACKGROUND_UPDATE_DELAY_MS);
    }

    /**
     * Reverts {@link #startBackgroundTimer(String, boolean)}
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

    /**
     * Soft light in the color of the video
     */
    public void setBackgroundFrom(Video item) {
        startBackgroundTimer(ClickbaitRemover.updateThumbnail(item, MainUIData.instance(mActivity).getThumbQuality()), false);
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

    private final SimpleTarget<Bitmap> mImmersiveTarget = new SimpleTarget<Bitmap>(AmbientTransformation.IMAGE_WIDTH_PX, AmbientTransformation.IMAGE_HEIGHT_PX) {
        @Override
        public void onResourceReady(@NonNull Bitmap resource, Transition<? super Bitmap> transition) {
            if (mBackgroundManager != null && mBackgroundManager.isAttached()) {
                // Glide reuses its bitmaps, but the old background is still visible during the animation
                mBackgroundManager.setBitmap(resource.copy(Bitmap.Config.ARGB_8888, false));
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
        int color = mDefaultBackground instanceof ColorDrawable ? ((ColorDrawable) mDefaultBackground).getColor() : Color.BLACK;

        Glide.with(mActivity)
                .asBitmap()
                .load(mBackgroundURI.toString())
                .apply(ViewUtil.glideOptions().transform(new AmbientTransformation(color, mShowImage, ViewUtil.isRtl(mActivity))))
                // Hardware bitmaps (Android 9+) can't be drawn on a canvas. See AmbientTransformation
                .disallowHardwareConfig()
                // The card has already downloaded this image. See VideoCardPresenter
                .diskCacheStrategy(VERSION.SDK_INT > 21 ? DiskCacheStrategy.DATA : DiskCacheStrategy.NONE)
                .into(mImmersiveTarget);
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
