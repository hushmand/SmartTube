package com.liskovsoft.smartyoutubetv2.tv.presenter;

import android.content.Context;
import android.util.Pair;
import android.view.ViewGroup;
import androidx.core.content.ContextCompat;
import androidx.leanback.widget.BaseCardView;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.complexcardview.ComplexImageCardView;

/**
 * Image only card. The text of the focused card is shown above the row.
 */
public class ImmersiveCardPresenter extends VideoCardPresenter {
    private final boolean mIsShorts;

    public ImmersiveCardPresenter(boolean isShorts) {
        mIsShorts = isShorts;
    }

    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent) {
        ViewHolder viewHolder = super.onCreateViewHolder(parent);
        ((ComplexImageCardView) viewHolder.view).setCardType(BaseCardView.CARD_TYPE_MAIN_ONLY);
        return viewHolder;
    }

    @Override
    protected void updateCardBackgroundColor(ComplexImageCardView view, boolean selected) {
        view.setForeground(selected ? ContextCompat.getDrawable(view.getContext(), R.drawable.card_focus_border) : null);
    }

    @Override
    protected Pair<Integer, Integer> getCardDimensPx(Context context) {
        Pair<Integer, Integer> dimens = super.getCardDimensPx(context);

        // All rows have the same height
        return mIsShorts ? new Pair<>(dimens.second * 3 / 5, dimens.second) : dimens;
    }
}
