package dev.kotwicha.zflip3.plugins;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;

import java.util.Collections;
import java.util.List;

public final class SkinDots extends LinearLayout {
    private final List<String> pageIds;
    private int selected = -1;

    private SkinDots(Context context, List<String> pageIds) {
        super(context);
        this.pageIds = pageIds;
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER);
        for (int index = 0; index < pageIds.size(); index++) {
            addView(new ImageView(context), new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        }
    }

    public static SkinDots create(Context context, int count) {
        return create(context, Collections.nCopies(count, null));
    }


    public static SkinDots create(Context context, List<String> pageIds) {
        if (pageIds.isEmpty() || look(context, pageIds.get(0), true) == null) {
            return null;
        }
        SkinDots dots = new SkinDots(context, pageIds);
        dots.select(0);
        return dots;
    }

    private static Drawable look(Context context, String pageId, boolean selected) {
        return Skins.make(context, (skin, window) -> skin.pageDot(window, pageId, selected));
    }

    public void select(int index) {
        if (index == selected) {
            return;
        }
        for (int position = 0; position < getChildCount(); position++) {
            if (selected < 0 || position == index || position == selected) {
                ((ImageView) getChildAt(position)).setImageDrawable(look(getContext(), pageIds.get(position), position == index));
            }
        }
        selected = index;
    }
}
