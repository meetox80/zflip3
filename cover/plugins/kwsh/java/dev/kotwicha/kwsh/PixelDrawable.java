package dev.kotwicha.kwsh;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

final class PixelDrawable extends Drawable {
    static final int SCALE = 2;

    private final Bitmap normal;
    private final Bitmap active;
    private final int activeState;
    private final int inset;
    private final Paint paint = new Paint();
    private boolean isActive;

    PixelDrawable(Sheet sheet) {
        this(sheet.bitmap(), null, 0, 0);
    }

    PixelDrawable(Bitmap normal, Bitmap active, int activeState, int inset) {
        this.normal = normal;
        this.active = active;
        this.activeState = activeState;
        this.inset = inset;
    }

    static PixelDrawable pressable(Sheet normal, Sheet pressed) {
        return new PixelDrawable(normal.bitmap(), pressed.bitmap(), android.R.attr.state_pressed, 0);
    }

    static PixelDrawable selectable(Sheet normal, Sheet selected) {
        return new PixelDrawable(normal.bitmap(), selected.bitmap(), android.R.attr.state_selected, 0);
    }

    static PixelDrawable framing(Sheet sheet, int inset) {
        return new PixelDrawable(sheet.bitmap(), null, 0, inset);
    }

    @Override
    public void draw(Canvas canvas) {
        Rect bounds = getBounds();
        canvas.save();
        canvas.translate(bounds.left, bounds.top);
        canvas.scale(SCALE, SCALE);
        canvas.drawBitmap(isActive ? active : normal, 0, 0, paint);
        canvas.restore();
    }

    @Override
    public boolean isStateful() {
        return active != null;
    }

    @Override
    protected boolean onStateChange(int[] states) {
        boolean wanted = false;
        for (int state : states) {
            wanted |= active != null && state == activeState;
        }
        if (wanted == isActive) {
            return false;
        }
        isActive = wanted;
        invalidateSelf();
        return true;
    }

    @Override
    public boolean getPadding(Rect padding) {
        padding.set(inset * SCALE, inset * SCALE, inset * SCALE, inset * SCALE);
        return inset > 0;
    }

    @Override
    public int getIntrinsicWidth() {
        return normal.getWidth() * SCALE;
    }

    @Override
    public int getIntrinsicHeight() {
        return normal.getHeight() * SCALE;
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public void setColorFilter(ColorFilter filter) {
        paint.setColorFilter(filter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
