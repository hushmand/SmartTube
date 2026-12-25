package com.liskovsoft.smartyoutubetv2.tv.ui.common;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;

import androidx.annotation.NonNull;

import com.bumptech.glide.load.engine.bitmap_recycle.BitmapPool;
import com.bumptech.glide.load.resource.bitmap.BitmapTransformation;

import java.security.MessageDigest;

/**
 * Creates the whole background from the video image: soft light in the color of the image and
 * (optionally) the image itself in the top corner.
 */
class AmbientTransformation extends BitmapTransformation {
    private static final int WIDTH_PX = 1280;
    private static final int HEIGHT_PX = 720;
    static final int IMAGE_WIDTH_PX = 787;
    static final int IMAGE_HEIGHT_PX = 443;
    private static final int LIGHT_BRIGHTNESS = 96;
    private static final int LIGHT_ALPHA = 0xCC;
    private final int mBackgroundColor;
    private final boolean mShowImage;
    private final boolean mIsRtl;

    AmbientTransformation(int backgroundColor, boolean showImage, boolean isRtl) {
        mBackgroundColor = backgroundColor;
        mShowImage = showImage;
        mIsRtl = isRtl;
    }

    @Override
    protected Bitmap transform(@NonNull BitmapPool pool, @NonNull Bitmap image, int outWidth, int outHeight) {
        Bitmap result = pool.get(WIDTH_PX, HEIGHT_PX, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(result);
        canvas.drawColor(mBackgroundColor);

        int light = getLightColor(image);
        Paint paint = new Paint(Paint.DITHER_FLAG | Paint.FILTER_BITMAP_FLAG);
        Shader gradient = new RadialGradient(0, 0, 1, new int[] {light, light & 0xFFFFFF}, new float[] {0, 0.8f}, Shader.TileMode.CLAMP);
        Matrix matrix = new Matrix();
        matrix.setScale(WIDTH_PX * 0.885f, HEIGHT_PX * 1.065f);
        matrix.postTranslate(WIDTH_PX * (mIsRtl ? 0.2f : 0.8f), HEIGHT_PX * 0.3f);
        gradient.setLocalMatrix(matrix);
        paint.setShader(gradient);
        canvas.drawRect(0, 0, WIDTH_PX, HEIGHT_PX, paint);

        if (mShowImage) {
            drawImage(canvas, image);
        }

        return result;
    }

    /**
     * The image fades out on the text side and at the bottom
     */
    private void drawImage(Canvas canvas, Bitmap image) {
        float left = mIsRtl ? 0 : WIDTH_PX - IMAGE_WIDTH_PX;
        RectF bounds = new RectF(left, 0, left + IMAGE_WIDTH_PX, IMAGE_HEIGHT_PX);

        int layer = canvas.saveLayer(bounds, null, Canvas.ALL_SAVE_FLAG);
        canvas.drawBitmap(image, centerCrop(image), bounds, new Paint(Paint.FILTER_BITMAP_FLAG));

        Paint mask = new Paint();
        mask.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        mask.setShader(new LinearGradient(mIsRtl ? bounds.right : bounds.left, 0, mIsRtl ? bounds.left : bounds.right, 0,
                new int[] {0, 0x22000000, 0x88000000, Color.BLACK}, new float[] {0.01f, 0.14f, 0.32f, 0.6f}, Shader.TileMode.CLAMP));
        canvas.drawRect(bounds, mask);
        mask.setShader(new LinearGradient(0, bounds.bottom, 0, 0, new int[] {0, Color.BLACK}, new float[] {0, 0.46f}, Shader.TileMode.CLAMP));
        canvas.drawRect(bounds, mask);

        canvas.restoreToCount(layer);
    }

    private static Rect centerCrop(Bitmap image) {
        int width = Math.min(image.getWidth(), image.getHeight() * IMAGE_WIDTH_PX / IMAGE_HEIGHT_PX);
        int height = Math.min(image.getHeight(), image.getWidth() * IMAGE_HEIGHT_PX / IMAGE_WIDTH_PX);
        int left = (image.getWidth() - width) / 2;
        int top = (image.getHeight() - height) / 2;

        return new Rect(left, top, left + width, top + height);
    }

    /**
     * Average color. Vivid pixels matter more, otherwise the most images are grey.
     */
    private static int getLightColor(Bitmap image) {
        Bitmap small = Bitmap.createScaledBitmap(image, 32, 18, true);
        int[] pixels = new int[32 * 18];
        small.getPixels(pixels, 0, 32, 0, 0, 32, 18);

        long red = 0;
        long green = 0;
        long blue = 0;

        for (int pixel : pixels) {
            int r = Color.red(pixel);
            int g = Color.green(pixel);
            int b = Color.blue(pixel);
            int weight = Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) + 4;
            red += r * weight;
            green += g * weight;
            blue += b * weight;
        }

        long max = Math.max(1, Math.max(red, Math.max(green, blue)));

        return Color.argb(LIGHT_ALPHA, (int) (red * LIGHT_BRIGHTNESS / max), (int) (green * LIGHT_BRIGHTNESS / max), (int) (blue * LIGHT_BRIGHTNESS / max));
    }

    @Override
    public void updateDiskCacheKey(@NonNull MessageDigest messageDigest) {
        messageDigest.update(("AmbientTransformation" + mBackgroundColor + mShowImage + mIsRtl).getBytes());
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof AmbientTransformation && ((AmbientTransformation) o).mBackgroundColor == mBackgroundColor
                && ((AmbientTransformation) o).mShowImage == mShowImage && ((AmbientTransformation) o).mIsRtl == mIsRtl;
    }

    @Override
    public int hashCode() {
        return mBackgroundColor * 31 + (mShowImage ? 1 : 0) + (mIsRtl ? 2 : 0);
    }
}
