package com.liskovsoft.smartyoutubetv2.tv.presenter;

import android.content.Context;
import android.util.Pair;
import android.view.ViewGroup;
import androidx.leanback.widget.BaseCardView;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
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
    protected Pair<Integer, Integer> getCardDimensPx(Context context) {
        float scale = MainUIData.instance(context).getVideoGridScale();
        int width = (int) (context.getResources().getDimensionPixelSize(R.dimen.home_card_width) * scale);
        int height = (int) (context.getResources().getDimensionPixelSize(R.dimen.home_card_height) * scale);

        // All rows have the same height
        return new Pair<>(mIsShorts ? height * 9 / 14 : width, height);
    }
}
