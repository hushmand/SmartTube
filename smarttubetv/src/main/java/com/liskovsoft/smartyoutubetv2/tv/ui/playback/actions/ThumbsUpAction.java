package com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions;

import android.content.Context;
import android.graphics.drawable.Drawable;
import androidx.core.content.ContextCompat;
import com.liskovsoft.smartyoutubetv2.tv.R;

public class ThumbsUpAction extends TwoStateAction {
    public ThumbsUpAction(Context context) {
        super(context, R.id.action_thumbs_up, R.drawable.action_like, false);

        setDrawables(new Drawable[]{
                ContextCompat.getDrawable(context, R.drawable.action_like),
                ContextCompat.getDrawable(context, R.drawable.action_like_on)
        });

        String[] labels = new String[2];
        // Note, labels denote the action taken when clicked
        labels[INDEX_OFF] = context.getString(R.string.action_like);
        labels[INDEX_ON] = context.getString(R.string.action_like);
        setLabels(labels);
    }
}
