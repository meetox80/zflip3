package dev.kotwicha.zflip3.editor;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;

import dev.kotwicha.zflip3.plugin.CoverSkin;
import dev.kotwicha.zflip3.plugins.Skins;
import dev.kotwicha.zflip3.ui.Style;

final class PreviewCard {
    static final int WIDTH = 307;
    static final int HEIGHT = 156;

    private static final int PANEL_WIDTH = 512;
    private static final int PANEL_HEIGHT = 260;
    private static final float RADIUS = 21.6f;
    private static final float SCALE = 0.6f;

    private PreviewCard() {
    }

    static void round(FrameLayout card) {
        card.setBackgroundColor(Color.BLACK);
        card.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), RADIUS);
            }
        });
        card.setClipToOutline(true);
    }

    static FrameLayout create(Context context, View panel) {
        FrameLayout card = new FrameLayout(context);
        Drawable frame = Skins.make(context, CoverSkin::previewFrame);
        Float scale = frame == null ? null : Skins.make(context, (skin, window) -> skin.previewScale());
        if (frame == null || scale == null) {
            round(card);
            card.setForeground(Style.frame(RADIUS));
            card.addView(scaled(context, panel, SCALE), new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            return card;
        }
        Rect inset = new Rect();
        frame.getPadding(inset);
        card.setForeground(frame);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(Math.round(PANEL_WIDTH * scale), Math.round(PANEL_HEIGHT * scale));
        params.setMargins(inset.left, inset.top, inset.right, inset.bottom);
        card.addView(scaled(context, panel, scale), params);
        return card;
    }

    static FrameLayout.LayoutParams params(FrameLayout card) {
        FrameLayout.LayoutParams content = (FrameLayout.LayoutParams) card.getChildAt(0).getLayoutParams();
        if (content.width == FrameLayout.LayoutParams.MATCH_PARENT) {
            return new FrameLayout.LayoutParams(WIDTH, HEIGHT, Gravity.CENTER);
        }
        return new FrameLayout.LayoutParams(content.leftMargin + content.width + content.rightMargin,
            content.topMargin + content.height + content.bottomMargin, Gravity.CENTER);
    }

    static FrameLayout.LayoutParams ownSize(View card) {
        int any = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        card.measure(any, any);
        return new FrameLayout.LayoutParams(card.getMeasuredWidth(), card.getMeasuredHeight(), Gravity.CENTER);
    }

    private static View scaled(Context context, View panel, float scale) {
        FrameLayout holder = new FrameLayout(context);
        holder.setBackgroundColor(Color.BLACK);
        panel.setPivotX(0f);
        panel.setPivotY(0f);
        panel.setScaleX(scale);
        panel.setScaleY(scale);
        holder.addView(panel, new FrameLayout.LayoutParams(PANEL_WIDTH, PANEL_HEIGHT));
        return holder;
    }
}
