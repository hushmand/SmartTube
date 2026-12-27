package com.liskovsoft.smartyoutubetv2.tv.ui.browse.video;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.GradientDrawable.Orientation;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.view.ViewCompat;
import androidx.leanback.widget.ListRowPresenter;
import androidx.leanback.widget.VerticalGridView;

import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.interfaces.VideoGroupPresenter;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.common.utils.ClickbaitRemover;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.presenter.ImmersiveCardPresenter;
import com.liskovsoft.smartyoutubetv2.tv.presenter.ImmersiveListRowPresenter;
import com.liskovsoft.smartyoutubetv2.tv.presenter.VideoCardPresenter;
import com.liskovsoft.smartyoutubetv2.tv.ui.common.LeanbackActivity;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

/**
 * Title and image of the focused video above the rows.<br/>
 * They become smaller when the second row or below is focused. So, three rows fit.
 */
public class VideoRowsFragment extends MultipleRowsFragment {
    private static final int ANIMATION_MS = 500;
    private static final int VISIBLE_ROWS = 3;
    private View mRows;
    private View mHero;
    private View mCompactHero;
    private Video mSelectedVideo;
    private boolean mIsCompact;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (getMainFragmentAdapter().getFragmentHost() != null) {
            getMainFragmentAdapter().getFragmentHost().notifyDataReady(getMainFragmentAdapter());
        }
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        mRows = super.onCreateView(inflater, container, savedInstanceState);
        ViewGroup root = (ViewGroup) inflater.inflate(R.layout.fragment_immersive_rows, container, false);

        mHero = root.findViewById(R.id.hero);
        mCompactHero = root.findViewById(R.id.compact_hero);
        mIsCompact = false;

        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        params.topMargin = getResources().getDimensionPixelSize(R.dimen.home_compact_rows_top);
        root.addView(mRows, 0, params);
        mRows.setTranslationY(getRowsOffset(false));

        View fade = root.findViewById(R.id.rows_fade);
        int color = ContextCompat.getColor(root.getContext(), Helpers.getThemeAttr(root.getContext(), R.attr.shelfBackground));
        ViewCompat.setBackground(fade, new GradientDrawable(ViewUtil.isRtl(root.getContext()) ? Orientation.RIGHT_LEFT : Orientation.LEFT_RIGHT,
                new int[] {color, color, ColorUtils.setAlphaComponent(color, 0)}));

        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Don't scroll the last rows higher than needed
        getVerticalGridView().addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            int padding = Math.max(0, bottom - top - VISIBLE_ROWS * getRowHeight());

            if (v.getPaddingBottom() != padding) {
                v.post(() -> v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), padding));
            }
        });
    }

    @Override
    public void onDestroyView() {
        ((LeanbackActivity) getActivity()).getBackgroundManager().stopBackgroundTimer();
        mRows = null;
        mHero = null;
        mCompactHero = null;

        super.onDestroyView();
    }

    @Override
    protected VideoGroupPresenter getMainPresenter() {
        return BrowsePresenter.instance(getContext());
    }

    @Override
    protected VideoCardPresenter createCardPresenter(boolean isShorts) {
        return new ImmersiveCardPresenter(isShorts);
    }

    @Override
    protected ListRowPresenter createRowPresenter() {
        return new ImmersiveListRowPresenter();
    }

    @Override
    protected void onVideoSelected(Video item) {
        mSelectedVideo = item;
        updateHero();
    }

    @Override
    public void update(VideoGroup group) {
        super.update(group);

        // The title or the image could be changed (e.g. DeArrow)
        updateHero();
    }

    private void updateHero() {
        if (mSelectedVideo == null || mHero == null) {
            return;
        }

        String author = mSelectedVideo.getAuthor();
        String info = Helpers.toString(mSelectedVideo.getSecondTitle());
        String shortInfo = info != null && author != null && info.startsWith(author) ?
                info.substring(author.length()).replaceFirst("^[\\s\\u00A0" + Video.TERTIARY_TEXT_DELIM + "]+", "") : info;

        mHero.findViewById(R.id.hero_author).setVisibility(author != null && !author.isEmpty() ? View.VISIBLE : View.INVISIBLE);
        setText(mHero, R.id.hero_author_icon, author != null && !author.isEmpty() ? author.substring(0, author.offsetByCodePoints(0, 1)) : null);
        setText(mHero, R.id.hero_author_name, author);
        setText(mHero, R.id.hero_title, mSelectedVideo.getTitle());
        setText(mHero, R.id.hero_info, shortInfo);
        setText(mCompactHero, R.id.compact_hero_title, mSelectedVideo.getTitle());
        setText(mCompactHero, R.id.compact_hero_info, info);

        setCompact(getSelectedPosition() > 0 && getAdapter().size() >= VISIBLE_ROWS);

        ((LeanbackActivity) getActivity()).getBackgroundManager().startBackgroundTimer(
                ClickbaitRemover.updateThumbnail(mSelectedVideo, MainUIData.instance(getContext()).getThumbQuality()), !mIsCompact);
    }

    private static void setText(View parent, int viewId, CharSequence text) {
        ((TextView) parent.findViewById(viewId)).setText(text);
    }

    private void setCompact(boolean isCompact) {
        if (mIsCompact == isCompact) {
            return;
        }

        mIsCompact = isCompact;
        mRows.animate().translationY(getRowsOffset(isCompact)).setDuration(ANIMATION_MS).start();
        mHero.animate().alpha(isCompact ? 0 : 1).setDuration(ANIMATION_MS / 2).start();
        mCompactHero.animate().alpha(isCompact ? 1 : 0).setDuration(ANIMATION_MS).start();
    }

    private float getRowsOffset(boolean isCompact) {
        return isCompact ? 0 : getResources().getDimension(R.dimen.home_rows_top) - getResources().getDimension(R.dimen.home_compact_rows_top);
    }

    private int getRowHeight() {
        Context context = getContext();
        Resources res = context.getResources();

        return res.getDimensionPixelSize(R.dimen.home_row_header_height)
                + 2 * res.getDimensionPixelSize(R.dimen.card_focus_inset)
                + (int) (res.getDimensionPixelSize(R.dimen.home_card_height) * MainUIData.instance(context).getVideoGridScale())
                + res.getDimensionPixelSize(R.dimen.home_row_padding_bottom);
    }

    @Override
    public void setAlignment(int windowAlignOffsetFromTop) {
        super.setAlignment(windowAlignOffsetFromTop);

        VerticalGridView grid = getVerticalGridView();

        // Could be called before the fragment is attached. Will be called again when the view is created.
        if (grid != null && getContext() != null) {
            // Focused row is the second one except the first and the last rows
            grid.setWindowAlignmentOffset(getRowHeight() + getResources().getDimensionPixelSize(R.dimen.home_row_header_height));
            grid.setWindowAlignment(VerticalGridView.WINDOW_ALIGN_BOTH_EDGE);
        }
    }

    @Override
    public void setExpand(boolean expand) {
        // force expand by default
        super.setExpand(true);
    }
}
