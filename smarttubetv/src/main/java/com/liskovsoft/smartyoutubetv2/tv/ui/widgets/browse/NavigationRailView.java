package com.liskovsoft.smartyoutubetv2.tv.ui.widgets.browse;

import android.content.Context;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import androidx.leanback.widget.ObjectAdapter;
import androidx.leanback.widget.PageRow;
import com.bumptech.glide.Glide;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.SectionHeaderItem;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

/**
 * Icons of the collapsed sidebar. Decorative: never takes the focus or touches.
 */
public class NavigationRailView extends LinearLayout {
    private static final int MAX_ICONS = 9; // fits the screen height

    public NavigationRailView(Context context) {
        super(context);
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_VERTICAL);
    }

    public void update(ObjectAdapter sections, int selectedPosition) {
        removeAllViews();

        int first = Math.max(0, Math.min(selectedPosition - MAX_ICONS / 2, sections.size() - MAX_ICONS));
        int last = Math.min(sections.size(), first + MAX_ICONS);

        for (int i = first; i < last; i++) {
            SectionHeaderItem section = (SectionHeaderItem) ((PageRow) sections.get(i)).getHeaderItem();
            ImageView icon = (ImageView) LayoutInflater.from(getContext()).inflate(R.layout.navigation_rail_icon, this, false);

            if (section.getIconUrl() != null) {
                Glide.with(getContext()).load(section.getIconUrl()).apply(ViewUtil.glideOptions().error(R.drawable.icon_pin)).into(icon);
            } else if (section.getResId() > 0) {
                icon.setImageResource(section.getResId());
            }

            if (i == selectedPosition) {
                icon.setBackgroundResource(R.drawable.sidebar_item_bg);
                icon.setAlpha(1f);
            }

            addView(icon);
        }
    }

    public void show(boolean show) {
        animate().cancel();
        setVisibility(show ? View.VISIBLE : View.GONE);
        setAlpha(0);
        animate().alpha(1).setDuration(250);
    }
}
