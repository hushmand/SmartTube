package com.liskovsoft.smartyoutubetv2.tv.ui.playback.other;

import android.content.Context;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.liskovsoft.sharedutils.helpers.KeyHelpers;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.manager.PlayerUI;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

/**
 * The Shorts player: vertical video at the center, info and buttons beside it.<br/>
 * UP/DOWN - previous/next short, OK - play/pause, LEFT/RIGHT - move through the buttons.
 */
public class ShortsOverlayView extends FrameLayout {
    private static final int PROGRESS_UPDATE_MS = 200;
    private static final int NO_BUTTON = -1;
    private final View mVideoArea;
    private final View mPauseIcon;
    private final ProgressBar mProgress;
    private final View mAuthorRow;
    private final ImageView mAuthorIcon;
    private final TextView mAuthor;
    private final TextView mTitle;
    private final ViewGroup mButtons;
    private PlaybackView mPlayer;
    private PlaybackPresenter mPresenter;
    private final Runnable mUpdateProgress = new Runnable() {
        @Override
        public void run() {
            long durationMs = mPlayer.getDurationMs();
            mProgress.setProgress(durationMs > 0 ? (int) (mPlayer.getPositionMs() * mProgress.getMax() / durationMs) : 0);
            mPauseIcon.setVisibility(mPlayer.containsMedia() && !mPlayer.getPlayWhenReady() ? VISIBLE : GONE);
            postDelayed(this, PROGRESS_UPDATE_MS);
        }
    };

    public ShortsOverlayView(Context context, AttributeSet attrs) {
        super(context, attrs);

        inflate(context, R.layout.shorts_overlay, this);
        mVideoArea = findViewById(R.id.shorts_video_area);
        mPauseIcon = findViewById(R.id.shorts_pause);
        mProgress = findViewById(R.id.shorts_progress);
        mAuthorRow = findViewById(R.id.shorts_author_row);
        mAuthorIcon = findViewById(R.id.shorts_author_icon);
        mAuthor = findViewById(R.id.shorts_author);
        mTitle = findViewById(R.id.shorts_title);
        mButtons = findViewById(R.id.shorts_buttons);

        setVisibility(GONE);
        setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS); // regular player handles the rest of the keys
        setOnClickListener(v -> mPlayer.setPlayWhenReady(!mPlayer.getPlayWhenReady()));
        setFocusable(false); // clickable views are focusable by default

        for (int i = 0; i < mButtons.getChildCount(); i++) {
            ImageView button = (ImageView) mButtons.getChildAt(i);
            setIcon(button, button.getDrawable());
            button.setOnClickListener(v -> mPresenter.onButtonClicked(v.getId(), mPlayer.getButtonState(v.getId())));
        }
    }

    public void init(PlaybackView player, PlaybackPresenter presenter) {
        mPlayer = player;
        mPresenter = presenter;
    }

    public void show(boolean show) {
        removeCallbacks(mUpdateProgress);

        if (show) {
            mUpdateProgress.run();
        } else {
            leaveButtons();
        }

        setVisibility(show ? VISIBLE : GONE);
    }

    public void setVideo(Video video) {
        mTitle.setText(video.getTitleFull());
        mAuthor.setText(video.getAuthor());
        // Don't move the title when the author is loaded
        mAuthorRow.setVisibility(video.getAuthor() != null ? VISIBLE : INVISIBLE);
    }

    public void setTitle(String title) {
        mTitle.setText(title);
    }

    public void setAuthorIcon(String iconUrl) {
        Glide.with(getContext().getApplicationContext())
                .load(iconUrl)
                .placeholder(R.drawable.action_channel)
                .error(R.drawable.action_channel)
                .circleCrop()
                .into(mAuthorIcon);
    }

    public void setButtonState(int buttonId, int buttonState) {
        ImageView button = mButtons.findViewById(buttonId);

        if (button == null) {
            return;
        }

        boolean isOn = buttonState == PlayerUI.BUTTON_ON;
        button.setBackgroundResource(isOn ? R.drawable.player_button_active_bg : R.drawable.player_button_bg);

        if (buttonId == R.id.action_thumbs_up) {
            setIcon(button, ContextCompat.getDrawable(getContext(), isOn ? R.drawable.action_like_on : R.drawable.action_like));
        }
    }

    /**
     * @return true if the key belongs to the Shorts player
     */
    public boolean handleKey(KeyEvent event) {
        int keyCode = event.getKeyCode();
        int focused = getFocusedButton();

        if (KeyHelpers.isBackKey(keyCode) && focused != NO_BUTTON) {
            if (event.getAction() == KeyEvent.ACTION_UP) {
                leaveButtons();
            }
            return true;
        }

        if (!KeyHelpers.isNavigationKey(keyCode) && !KeyHelpers.isConfirmKey(keyCode)) {
            leaveButtons(); // the regular player listens for the keys (media, numbers etc) only when it has a focus
            return false;
        }

        // One press - one short. Also skip the rest of the click that opened the player.
        if (event.getAction() != KeyEvent.ACTION_DOWN || event.getRepeatCount() > 0) {
            return true;
        }

        if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
            mPresenter.onPreviousClicked();
        } else if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
            mPresenter.onNextClicked();
        } else if (KeyHelpers.isConfirmKey(keyCode)) {
            (focused != NO_BUTTON ? mButtons.getChildAt(focused) : this).performClick();
        } else {
            boolean isForward = (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) != ViewUtil.isRtl(getContext());
            focusButton(Math.min(focused + (isForward ? 1 : -1), mButtons.getChildCount() - 1));
        }

        return true;
    }

    private int getFocusedButton() {
        return mButtons.indexOfChild(mButtons.getFocusedChild());
    }

    private void focusButton(int index) {
        if (index <= NO_BUTTON) {
            leaveButtons();
            return;
        }

        setDescendantFocusability(FOCUS_AFTER_DESCENDANTS);
        mButtons.getChildAt(index).requestFocus();
    }

    private void leaveButtons() {
        setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS);

        View focused = mButtons.getFocusedChild();

        if (focused != null) {
            focused.clearFocus(); // returns the focus to the regular player
        }
    }

    private void setIcon(ImageView button, Drawable icon) {
        button.setImageDrawable(ViewUtil.tint(getContext(), icon, R.color.player_button_icon, PorterDuff.Mode.MULTIPLY));
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        mVideoArea.getLayoutParams().width = MeasureSpec.getSize(heightMeasureSpec) * 9 / 16;
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        removeCallbacks(mUpdateProgress);
    }
}
