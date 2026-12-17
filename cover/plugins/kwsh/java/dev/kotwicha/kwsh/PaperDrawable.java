package dev.kotwicha.kwsh;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

final class PaperDrawable extends Drawable {
    private final int x;
    private final int top;
    private final int width;
    private final int margin;
    private final int color;
    private PixelDrawable look;

    PaperDrawable(int x, int top, int width, int margin, int color) {
        this.x = x;
        this.top = top;
        this.width = width;
        this.margin = margin;
        this.color = color;
    }

    @Override
    protected void onBoundsChange(Rect bounds) {
        int height = bounds.height() / PixelDrawable.SCALE;
        if (height <= top + margin) {
            look = null;
            return;
        }
        Sheet sheet = new Sheet(Sheet.WIDTH, height);
        Parts.paper(sheet, x, top, width, height - top - margin, color);
        look = new PixelDrawable(sheet);
        look.setBounds(bounds);
    }

    @Override
    public void draw(Canvas canvas) {
        if (look != null) {
            look.draw(canvas);
        }
    }

    @Override
    public void setAlpha(int alpha) {
        if (look != null) {
            look.setAlpha(alpha);
        }
    }

    @Override
    public void setColorFilter(ColorFilter filter) {
        if (look != null) {
            look.setColorFilter(filter);
        }
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
