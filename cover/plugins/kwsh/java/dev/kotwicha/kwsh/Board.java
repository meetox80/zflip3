package dev.kotwicha.kwsh;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;

class Board extends FrameLayout {
    Board(Context context) {
        super(context);
    }

    Board(Context context, Drawable background) {
        super(context);
        setBackground(background);
    }

    static View picture(Context context, Drawable drawable) {
        ImageView view = new ImageView(context);
        view.setScaleType(ImageView.ScaleType.MATRIX);
        view.setImageDrawable(drawable);
        return view;
    }

    final <T extends View> T put(T view, int x, int y) {
        return put(view, x, y, LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
    }

    final <T extends View> T put(T view, int x, int y, int w, int h) {
        LayoutParams params = new LayoutParams(w > 0 ? w * PixelDrawable.SCALE : w, h > 0 ? h * PixelDrawable.SCALE : h);
        params.leftMargin = x * PixelDrawable.SCALE;
        params.topMargin = y * PixelDrawable.SCALE;
        addView(view, params);
        return view;
    }

    final View button(Type type, CharSequence label, int x, int y, int width, int color, int ink, Runnable action) {
        View view = picture(getContext(), Parts.button(type, label, width, color, ink));
        view.setContentDescription(label);
        view.setOnClickListener(pressed -> action.run());
        return put(view, x - Sheet.SIDE, y - Sheet.EDGE);
    }

    final View hotspot(int x, int y, int w, int h, CharSequence label, Runnable action) {
        View view = new View(getContext());
        view.setContentDescription(label);
        view.setOnClickListener(pressed -> action.run());
        return put(view, x, y, w, h);
    }
}
