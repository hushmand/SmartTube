package com.liskovsoft.smartyoutubetv2.tv.presenter;

import android.content.res.Resources;
import android.view.View;

import androidx.leanback.widget.HorizontalGridView;
import androidx.leanback.widget.RowPresenter;

import com.liskovsoft.smartyoutubetv2.tv.R;

/**
 * Home page row. All rows have the same height. The focused card is always at the start.
 */
public class ImmersiveListRowPresenter extends CustomListRowPresenter {
    private static final float UNSELECTED_ALPHA = 0.62f;

    @Override
    protected void initializeRowViewHolder(RowPresenter.ViewHolder holder) {
        super.initializeRowViewHolder(holder);

        HorizontalGridView grid = ((ViewHolder) holder).getGridView();
        Resources res = grid.getResources();

        grid.setItemSpacing(res.getDimensionPixelSize(R.dimen.home_card_spacing));
        grid.setItemAlignmentOffset(0);
        grid.setItemAlignmentOffsetPercent(HorizontalGridView.ITEM_ALIGN_OFFSET_PERCENT_DISABLED);
        grid.setWindowAlignment(HorizontalGridView.WINDOW_ALIGN_NO_EDGE);
        grid.setWindowAlignmentOffset(res.getDimensionPixelSize(R.dimen.page_card_padding_start));
        grid.setWindowAlignmentOffsetPercent(HorizontalGridView.WINDOW_ALIGN_OFFSET_PERCENT_DISABLED);

        holder.getHeaderViewHolder().view.getLayoutParams().height = res.getDimensionPixelSize(R.dimen.home_row_header_height);
        updatePadding(holder);
    }

    @Override
    protected void onRowViewSelected(RowPresenter.ViewHolder holder, boolean selected) {
        super.onRowViewSelected(holder, selected);
        updatePadding(holder);
    }

    @Override
    protected void onRowViewExpanded(RowPresenter.ViewHolder holder, boolean expanded) {
        super.onRowViewExpanded(holder, expanded);
        updatePadding(holder);
    }

    /**
     * The parent changes padding of the selected row
     */
    private void updatePadding(RowPresenter.ViewHolder holder) {
        View grid = ((ViewHolder) holder).getGridView();
        grid.setPaddingRelative(grid.getPaddingStart(), 0, grid.getPaddingEnd(),
                grid.getResources().getDimensionPixelSize(R.dimen.home_row_padding_bottom));
    }

    @Override
    protected void onSelectLevelChanged(RowPresenter.ViewHolder holder) {
        super.onSelectLevelChanged(holder);

        float alpha = UNSELECTED_ALPHA + (1 - UNSELECTED_ALPHA) * holder.getSelectLevel();
        holder.view.setAlpha(alpha);
        holder.getHeaderViewHolder().view.setAlpha(alpha);
    }
}
