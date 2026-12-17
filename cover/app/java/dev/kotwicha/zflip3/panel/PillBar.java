package dev.kotwicha.zflip3.panel;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;

import dev.kotwicha.zflip3.R;
import dev.kotwicha.zflip3.plugin.CoverIcon;
import dev.kotwicha.zflip3.ui.Motion;
import dev.kotwicha.zflip3.ui.Style;

public final class PillBar extends View {
    private static final float RADIUS = 23f;
    private static final int TRACK = 0xFF797979;
    private static final int ICON_TINT = 0xFF252525;
    private static final int ICON_SIZE = 36;
    private static final int ICON_MARGIN = 7;

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint outline = Style.outline();
    private final RectF rect = new RectF();
    private final Path clip = new Path();
    private Drawable icon;
    private CoverIcon shownIcon;
    private float value;

    public PillBar(Context context) {
        super(context);
        trackPaint.setColor(Style.barTrack(TRACK));
        fillPaint.setColor(Style.barFill());
    }

    public void setValue(float value) {
        this.value = Motion.clamp(value);
        invalidate();
    }

    private static int stockIcon(CoverIcon icon) {
        return switch (icon) {
            case CALL -> R.drawable.ic_volume_call;
            case MEDIA -> R.drawable.ic_volume_media;
            case MEDIA_MUTE -> R.drawable.ic_volume_media_mute;
            case RINGER_VIBRATE -> R.drawable.ic_volume_ringer_vibrate;
            case RINGER_MUTE -> R.drawable.ic_volume_ringer_mute;
            default -> R.drawable.ic_volume_ringer;
        };
    }

    public void setIcon(CoverIcon wanted) {
        if (wanted == shownIcon) {
            return;
        }
        shownIcon = wanted;
        icon = getContext().getDrawable(stockIcon(wanted)).mutate();
        icon.setTint(ICON_TINT);
        placeIcon();
        invalidate();
    }

    private void placeIcon() {
        if (icon != null) {
            int top = (getHeight() - ICON_SIZE) / 2;
            icon.setBounds(ICON_MARGIN, top, ICON_MARGIN + ICON_SIZE, top + ICON_SIZE);
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        clip.reset();
        rect.set(0, 0, w, h);
        clip.addRoundRect(rect, RADIUS, RADIUS, Path.Direction.CW);
        placeIcon();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        canvas.save();
        canvas.clipPath(clip);
        canvas.drawRect(0, 0, w, h, trackPaint);
        canvas.drawRect(0, 0, h + (w - h) * value, h, fillPaint);
        canvas.restore();
        if (outline != null) {
            float inset = outline.getStrokeWidth() / 2f;
            canvas.drawRoundRect(inset, inset, w - inset, h - inset, RADIUS - inset, RADIUS - inset, outline);
        }
        if (icon != null) {
            icon.draw(canvas);
        }
    }
}
