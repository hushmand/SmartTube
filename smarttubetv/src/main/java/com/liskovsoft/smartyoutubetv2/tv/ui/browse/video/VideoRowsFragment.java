package com.liskovsoft.smartyoutubetv2.tv.ui.browse.video;

import android.content.Context;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.interfaces.VideoGroupPresenter;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.common.utils.ClickbaitRemover;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.presenter.ImmersiveCardPresenter;
import com.liskovsoft.smartyoutubetv2.tv.presenter.VideoCardPresenter;
import com.liskovsoft.smartyoutubetv2.tv.ui.common.LeanbackActivity;

/**
 * Immersive list: single row at the bottom, title and image of the focused video above and behind it.<br/>
 * https://developer.android.com/design/ui/tv/guides/components/immersive-list
 */
public class VideoRowsFragment extends MultipleRowsFragment {
    private TextView mVideoTitle;
    private TextView mVideoInfo;
    private Video mSelectedVideo;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (getMainFragmentAdapter().getFragmentHost() != null) {
            getMainFragmentAdapter().getFragmentHost().notifyDataReady(getMainFragmentAdapter());
        }
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View rows = super.onCreateView(inflater, container, savedInstanceState);
        ViewGroup root = (ViewGroup) inflater.inflate(R.layout.fragment_immersive_rows, container, false);
        Context context = root.getContext();

        mVideoTitle = root.findViewById(R.id.immersive_title);
        mVideoInfo = root.findViewById(R.id.immersive_info);

        // Only one row fits. The others are cut off by the view bounds.
        int cardHeight = GridFragmentHelper.getCardDimensPx(
                context, R.dimen.card_width, R.dimen.card_height, MainUIData.instance(context).getVideoGridScale()).second;
        root.addView(rows, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                cardHeight + getResources().getDimensionPixelSize(R.dimen.immersive_row_extra_height)));

        // Keep the scrolled cards out of the navigation rail
        int railWidth = getResources().getDimensionPixelSize(R.dimen.navigation_rail_width);
        rows.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            boolean isRtl = ViewCompat.getLayoutDirection(v) == ViewCompat.LAYOUT_DIRECTION_RTL;
            int width = right - left;
            ViewCompat.setClipBounds(v, new Rect(isRtl ? 0 : railWidth, 0, isRtl ? width - railWidth : width, bottom - top));
        });

        return root;
    }

    @Override
    public void onDestroyView() {
        ((LeanbackActivity) getActivity()).getBackgroundManager().stopBackgroundTimer();
        mVideoTitle = null;
        mVideoInfo = null;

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
    protected void onVideoSelected(Video item) {
        mSelectedVideo = item;
        updateVideoInfo();
    }

    @Override
    public void update(VideoGroup group) {
        super.update(group);

        // The title or the image could be changed (e.g. DeArrow)
        updateVideoInfo();
    }

    private void updateVideoInfo() {
        if (mSelectedVideo == null || mVideoTitle == null) {
            return;
        }

        mVideoTitle.setText(mSelectedVideo.getTitle());
        mVideoInfo.setText(mSelectedVideo.getShortInfo());
        ((LeanbackActivity) getActivity()).getBackgroundManager().startBackgroundTimer(
                ClickbaitRemover.updateThumbnail(mSelectedVideo, MainUIData.instance(getContext()).getThumbQuality()));
    }

    @Override
    public void setAlignment(int windowAlignOffsetFromTop) {
        // Could be called before the fragment is attached. Will be called again when the view is created.
        super.setAlignment(getContext() == null ?
                windowAlignOffsetFromTop : getResources().getDimensionPixelSize(R.dimen.immersive_row_align_top));
    }

    @Override
    public void setExpand(boolean expand) {
        // force expand by default
        super.setExpand(true);
    }
}
