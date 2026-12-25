package com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.headers;

import android.graphics.Rect;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View.OnLayoutChangeListener;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.leanback.app.HeadersSupportFragment;
import androidx.leanback.widget.ItemBridgeAdapter;
import androidx.leanback.widget.ObjectAdapter;
import androidx.leanback.widget.OnChildViewHolderSelectedListener;
import androidx.leanback.widget.Row;
import androidx.leanback.widget.RowHeaderPresenter;
import androidx.leanback.widget.VerticalGridView;
import androidx.recyclerview.widget.RecyclerView.ItemDecoration;
import androidx.recyclerview.widget.RecyclerView.OnChildAttachStateChangeListener;
import androidx.recyclerview.widget.RecyclerView;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.helpers.KeyHelpers;
import com.liskovsoft.smartyoutubetv2.tv.R;

public class ExtendedHeadersSupportFragment extends HeadersSupportFragment {
    public interface OnHeaderLongPressedListener {
        /**
         * Called when a header item has been long pressed.
         *
         * @param viewHolder Row ViewHolder object corresponding to the selected Header.
         * @param row Row object corresponding to the selected Header.
         */
        void onHeaderLongPressed(RowHeaderPresenter.ViewHolder viewHolder, Row row);
    }

    private OnHeaderLongPressedListener mOnHeaderLongPressedListener;
    private boolean mLabelsShown;

    public ExtendedHeadersSupportFragment() {
        Helpers.setField(this, "mAdapterListener", mCustomAdapterListener);
    }

    public void setOnHeaderLongPressedListener(OnHeaderLongPressedListener listener) {
        mOnHeaderLongPressedListener = listener;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        VerticalGridView grid = getVerticalGridView();

        grid.addOnChildAttachStateChangeListener(new OnChildAttachStateChangeListener() {
            @Override
            public void onChildViewAttachedToWindow(@NonNull View child) {
                child.setActivated(grid.getChildAdapterPosition(child) == grid.getSelectedPosition());
                View label = child.findViewById(R.id.header_label);
                label.animate().cancel();
                label.setAlpha(mLabelsShown ? 1 : 0);
            }

            @Override
            public void onChildViewDetachedFromWindow(@NonNull View child) {
                // NOP
            }
        });

        // Mark the current section
        grid.addOnChildViewHolderSelectedListener(new OnChildViewHolderSelectedListener() {
            @Override
            public void onChildViewHolderSelected(RecyclerView parent, RecyclerView.ViewHolder selected, int position, int subposition) {
                for (int i = 0; i < parent.getChildCount(); i++) {
                    View child = parent.getChildAt(i);
                    child.setActivated(selected != null && child == selected.itemView);
                }
            }
        });

        grid.addItemDecoration(new ItemDecoration() {
            @Override
            public void getItemOffsets(@NonNull Rect outRect, @NonNull View child, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
                outRect.set(0, getSettingsOffset(parent.getChildAdapterPosition(child)), 0, 0);
            }
        });
    }

    /**
     * Settings are pinned to the bottom when there is free space
     */
    private int getSettingsOffset(int position) {
        ObjectAdapter adapter = getAdapter();

        if (adapter == null || position <= 0 || position != adapter.size() - 1 ||
                ((Row) adapter.get(position)).getHeaderItem().getId() != MediaGroup.TYPE_SETTINGS) {
            return 0;
        }

        VerticalGridView grid = getVerticalGridView();
        int spacing = getResources().getDimensionPixelSize(R.dimen.browse_headers_vertical_spacing);
        int itemHeight = getResources().getDimensionPixelSize(R.dimen.sidebar_item_height);
        int listHeight = adapter.size() * (itemHeight + spacing) - spacing;

        return Math.max(0, grid.getHeight() - grid.getPaddingTop() - grid.getPaddingBottom() - listHeight);
    }

    /**
     * Section added, removed or moved
     */
    public void onSectionsChanged() {
        VerticalGridView grid = getVerticalGridView();

        if (grid != null) {
            grid.post(() -> { // can't be called during the layout
                if (getVerticalGridView() != null) {
                    grid.invalidateItemDecorations();
                }
            });
        }
    }

    public void setPaddingTop(int paddingTop) {
        VerticalGridView grid = getVerticalGridView();

        if (grid != null && grid.getPaddingTop() != paddingTop) {
            grid.setPadding(grid.getPaddingLeft(), paddingTop, grid.getPaddingRight(),
                    getResources().getDimensionPixelSize(R.dimen.sidebar_padding_bottom));
            onSectionsChanged();
        }
    }

    /**
     * Section names are visible when the sidebar is expanded
     */
    public void showLabels(boolean show) {
        mLabelsShown = show;

        VerticalGridView grid = getVerticalGridView();

        for (int i = 0; grid != null && i < grid.getChildCount(); i++) {
            grid.getChildAt(i).findViewById(R.id.header_label).animate().alpha(show ? 1 : 0).setDuration(200).start();
        }
    }

    @Override
    public void setAlignment(int windowAlignOffsetTop) {
        // Unlike the parent, don't move the list until it's too long for the screen
        VerticalGridView grid = getVerticalGridView();

        if (grid != null) {
            grid.setWindowAlignment(VerticalGridView.WINDOW_ALIGN_BOTH_EDGE);
            grid.setWindowAlignmentOffsetPercent(50);
        }
    }

    private final ItemBridgeAdapter.AdapterListener mCustomAdapterListener =
            new ItemBridgeAdapter.AdapterListener() {
                @Override
                public void onCreate(final ItemBridgeAdapter.ViewHolder viewHolder) {
                    ItemBridgeAdapter.Wrapper wrapper = (ItemBridgeAdapter.Wrapper) Helpers.getField(ExtendedHeadersSupportFragment.this, "mWrapper");
                    OnLayoutChangeListener layoutChangeListener = (OnLayoutChangeListener) Helpers.getField(ExtendedHeadersSupportFragment.this, "sLayoutChangeListener");

                    View headerView = viewHolder.getViewHolder().view;
                    headerView.setOnClickListener(v -> {
                        OnHeaderClickedListener onHeaderClickedListener =
                                (OnHeaderClickedListener) Helpers.getField(ExtendedHeadersSupportFragment.this, "mOnHeaderClickedListener");
                        if (onHeaderClickedListener != null) {
                            onHeaderClickedListener.onHeaderClicked(
                                    (RowHeaderPresenter.ViewHolder) viewHolder.getViewHolder(),
                                    (Row) viewHolder.getItem());
                        }
                    });

                    // NEW CODE
                    headerView.setOnLongClickListener(v -> {
                        if (mOnHeaderLongPressedListener != null) {
                            mOnHeaderLongPressedListener.onHeaderLongPressed(
                                    (RowHeaderPresenter.ViewHolder) viewHolder.getViewHolder(),
                                    (Row) viewHolder.getItem());
                            return true; // don't provoke single click event
                        }

                        return false; // work as usual
                    });

                    // NEW CODE
                    headerView.setOnKeyListener((v, keyCode, event) -> {
                        if (mOnHeaderLongPressedListener != null) {
                            if (KeyHelpers.isMenuKey(keyCode)) {
                                if (event.getAction() == KeyEvent.ACTION_DOWN) {
                                    mOnHeaderLongPressedListener.onHeaderLongPressed(
                                            (RowHeaderPresenter.ViewHolder) viewHolder.getViewHolder(),
                                            (Row) viewHolder.getItem());
                                }
                            }
                        }

                        return false; // enable navigation events
                    });

                    if (wrapper != null) {
                        viewHolder.itemView.addOnLayoutChangeListener(layoutChangeListener);
                    } else {
                        headerView.addOnLayoutChangeListener(layoutChangeListener);
                    }
                }

            };
}
