package dev.kotwicha.kwsh;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;

final class Ticker extends View {
    private static final long HOLD_MS = 2000;
    private static final long STEP_MS = 32;
    private static final int GAP = 28;
    private static final int DESCENT = 6;

    private final TextPaint type;
    private final Paint paint = new Paint();
    private final int line;
    private final int color;
    private CharSequence shown = "";
    private Bitmap strip;
    private long since;

    Ticker(Context context, TextPaint type, int line, int color) {
        super(context);
        this.type = type;
        this.line = line;
        this.color = color;
    }

    void setText(CharSequence text) {
        String single = TextUtils.isEmpty(text) ? "" : text.toString().replaceAll("\\s+", " ").trim();
        if (TextUtils.equals(single, shown)) {
            return;
        }
        shown = single;
        since = SystemClock.uptimeMillis();
        strip = single.isEmpty() ? null : new Sheet(Type.width(type, single) + 1, line + DESCENT).text(type, single, 0, line, color).bitmap();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (strip == null) {
            return;
        }
        canvas.scale(PixelDrawable.SCALE, PixelDrawable.SCALE);
        int wide = getWidth() / PixelDrawable.SCALE;
        if (strip.getWidth() <= wide + 1) {
            canvas.drawBitmap(strip, 0, 0, paint);
            return;
        }
        int loop = strip.getWidth() + GAP;
        long cycle = HOLD_MS + loop * STEP_MS;
        long at = (SystemClock.uptimeMillis() - since) % cycle;
        int moved = at < HOLD_MS ? 0 : (int) ((at - HOLD_MS) / STEP_MS);
        canvas.clipRect(0, 0, wide, strip.getHeight());
        canvas.drawBitmap(strip, -moved, 0, paint);
        canvas.drawBitmap(strip, loop - moved, 0, paint);
        postInvalidateDelayed(at < HOLD_MS ? HOLD_MS - at : STEP_MS);
    }
}
