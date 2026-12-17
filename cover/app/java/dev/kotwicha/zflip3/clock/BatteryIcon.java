package dev.kotwicha.zflip3.clock;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;

import dev.kotwicha.zflip3.R;

final class BatteryIcon extends View {
    private static final int NUB_HEIGHT = 2;
    private static final float NUB_WIDTH = 6f;
    private static final float STROKE = 1.5f;
    private static final int INSET = 3;
    private static final int CHARGING_FILL_ALPHA = 80;

    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Drawable bolt;
    private float level;
    private boolean charging;

    BatteryIcon(Context context) {
        super(context);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(STROKE);
        fill.setStyle(Paint.Style.FILL);
        bolt = context.getDrawable(R.drawable.ic_battery_charging).mutate();
    }

    void setColor(int color) {
        stroke.setColor(color);
        fill.setColor(color);
        bolt.setTint(color | 0xFF000000);
        invalidate();
    }

    void setBattery(float level, boolean charging) {
        this.level = Math.max(0f, Math.min(1f, level));
        this.charging = charging;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        rect.set((w - NUB_WIDTH) / 2f, 0f, (w + NUB_WIDTH) / 2f, NUB_HEIGHT + 1f);
        canvas.drawRoundRect(rect, 1f, 1f, fill);
        float half = STROKE / 2f;
        rect.set(half, NUB_HEIGHT + half, w - half, h - half);
        canvas.drawRoundRect(rect, 2.5f, 2.5f, stroke);
        float top = NUB_HEIGHT + INSET;
        float bottom = h - INSET;
        float fillTop = bottom - (bottom - top) * level;
        rect.set(INSET, fillTop, w - INSET, bottom);
        if (!charging) {
            canvas.drawRoundRect(rect, 1f, 1f, fill);
            return;
        }
        int alpha = fill.getAlpha();
        fill.setAlpha(CHARGING_FILL_ALPHA);
        canvas.drawRoundRect(rect, 1f, 1f, fill);
        fill.setAlpha(alpha);
        bolt.setBounds(INSET, NUB_HEIGHT + INSET, getWidth() - INSET, getHeight() - INSET);
        bolt.draw(canvas);
    }
}
