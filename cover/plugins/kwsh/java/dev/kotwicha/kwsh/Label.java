package dev.kotwicha.kwsh;

import android.content.Context;
import android.graphics.Canvas;
import android.text.TextPaint;
import android.view.View;

final class Label extends View {
    private static final int TEXT_LINE = 14;
    private static final int TEXT_HEIGHT = 18;
    private static final int HEADING_LINE = 18;
    private static final int HEADING_HEIGHT = 24;

    private final TextPaint paint;
    private final CharSequence text;
    private final boolean heading;
    private PixelDrawable look;

    Label(Context context, Type type, CharSequence text, boolean heading) {
        super(context);
        this.text = text;
        this.heading = heading;
        paint = heading ? type.heading : type.text;
        setContentDescription(text);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int wanted = (Type.width(paint, text) + 1) * PixelDrawable.SCALE;
        int height = (heading ? HEADING_HEIGHT : TEXT_HEIGHT) * PixelDrawable.SCALE;
        setMeasuredDimension(resolveSize(wanted, widthSpec), resolveSize(height, heightSpec));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        int wide = w / PixelDrawable.SCALE;
        if (wide <= 0) {
            look = null;
            return;
        }
        Sheet sheet = new Sheet(wide, heading ? HEADING_HEIGHT : TEXT_HEIGHT);
        sheet.text(paint, Type.fit(paint, text, wide), 0, heading ? HEADING_LINE : TEXT_LINE, Ink.WHITE);
        look = new PixelDrawable(sheet);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (look != null) {
            look.draw(canvas);
        }
    }
}
