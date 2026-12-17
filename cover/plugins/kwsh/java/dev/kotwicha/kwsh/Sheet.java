package dev.kotwicha.kwsh;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;

import java.util.Arrays;

final class Sheet {
    static final int WIDTH = 256;
    static final int HEIGHT = 130;
    static final int EDGE = 2;
    static final int FRINGE = 2;
    static final int SIDE = EDGE + FRINGE;

    private static final int OPAQUE = 127;
    private static final int SOLID = 0xFF000000;

    final int width;
    final int height;
    private final int[] pixels;

    Sheet(int width, int height) {
        this.width = width;
        this.height = height;
        pixels = new int[width * height];
    }

    static Sheet page(int color) {
        return new Sheet(WIDTH, HEIGHT).fill(color);
    }

    Mask mask() {
        return new Mask(width, height);
    }

    Sheet fill(int color) {
        Arrays.fill(pixels, color);
        return this;
    }

    Sheet rect(int x, int y, int w, int h, int color) {
        int from = Math.max(0, x);
        int to = Math.min(width, x + w);
        for (int row = Math.max(0, y); row < Math.min(height, y + h) && from < to; row++) {
            Arrays.fill(pixels, row * width + from, row * width + to, color);
        }
        return this;
    }

    Sheet stamp(Mask mask, int color) {
        mask.paint(pixels, 0, color);
        return this;
    }

    Sheet edged(Mask mask, int edge, int under, int color) {
        mask.grow(edge, 0).paint(pixels, 0, under);
        return stamp(mask, color);
    }

    Sheet sticker(Mask mask, int color) {
        Ink.stamp(pixels, mask, mask.grow(EDGE, FRINGE), FRINGE, Ink.BLUE, Ink.MAGENTA, color);
        return this;
    }

    Sheet erase(Mask mask) {
        return stamp(mask, 0);
    }

    Sheet copy(Bitmap art) {
        art.getPixels(pixels, 0, width, 0, 0, width, height);
        return this;
    }

    Sheet sprite(Sprite sprite, int cx, int cy, int color) {
        return stamp(place(sprite, cx, cy), color);
    }

    Mask place(Sprite sprite, int cx, int cy) {
        Mask mask = mask();
        sprite.draw(mask, cx - sprite.width / 2, cy - sprite.height / 2);
        return mask;
    }

    Sheet text(TextPaint paint, CharSequence value, int x, int line, int color) {
        return text(paint, value, x, line, color, 0f);
    }

    Sheet text(TextPaint paint, CharSequence value, int x, int line, int color, float anchor) {
        if (value.length() == 0) {
            return this;
        }
        int wide = Type.width(paint, value);
        int rise = (int) Math.ceil(-paint.ascent()) + 1;
        Bitmap scratch = Bitmap.createBitmap(wide + 2, rise + (int) Math.ceil(paint.descent()) + 1, Bitmap.Config.ARGB_8888);
        paint.setColor(color);
        new Canvas(scratch).drawText(value, 0, value.length(), 1, rise, paint);
        return blend(scratch, Math.round(x - wide * anchor) - 1, line - rise);
    }

    Sheet heading(Type type, CharSequence value, int max, int x, int line, int color, float anchor) {
        TextPaint paint = type.headingFor(value, max);
        return text(paint, Type.fit(paint, value, max), x, line, color, anchor);
    }

    Mask letters(TextPaint paint, CharSequence value, int x, int line, float anchor) {
        Sheet other = new Sheet(width, height);
        other.text(paint, value, x, line, Ink.WHITE, anchor);
        Mask mask = mask();
        for (int index = 0; index < pixels.length; index++) {
            if (other.pixels[index] != 0) {
                mask.set(index % width, index / width);
            }
        }
        return mask;
    }

    static StaticLayout paragraph(TextPaint paint, CharSequence value, int wide, int maxLines) {
        Paint.FontMetricsInt metrics = paint.getFontMetricsInt();
        return StaticLayout.Builder.obtain(value, 0, value.length(), paint, wide)
            .setIncludePad(false)
            .setUseLineSpacingFromFallbacks(false)
            .setLineSpacing(Type.LINE - (metrics.descent - metrics.ascent), 1f)
            .setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY)
            .setEllipsize(TextUtils.TruncateAt.END)
            .setMaxLines(maxLines)
            .build();
    }

    Sheet paragraph(StaticLayout lines, int x, int firstLine, int color) {
        int rise = lines.getLineBaseline(0);
        Bitmap scratch = Bitmap.createBitmap(lines.getWidth() + 2, lines.getHeight() + Type.LINE, Bitmap.Config.ARGB_8888);
        lines.getPaint().setColor(color);
        Canvas canvas = new Canvas(scratch);
        canvas.translate(1, 0);
        lines.draw(canvas);
        return blend(scratch, x - 1, firstLine - rise);
    }

    Sheet drawable(Drawable drawable, int x, int y, int size) {
        Bitmap scratch = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Drawable source = software(drawable);
        source.setBounds(0, 0, size, size);
        source.draw(new Canvas(scratch));
        return blend(scratch, x, y);
    }

    private static Drawable software(Drawable drawable) {
        if (drawable instanceof BitmapDrawable && ((BitmapDrawable) drawable).getBitmap() != null) {
            return new BitmapDrawable(null, software(((BitmapDrawable) drawable).getBitmap()));
        }
        return drawable.mutate();
    }

    static Bitmap software(Bitmap bitmap) {
        return bitmap.getConfig() == Bitmap.Config.HARDWARE ? bitmap.copy(Bitmap.Config.ARGB_8888, false) : bitmap;
    }

    Sheet silhouette(Drawable drawable, int cx, int cy, int size, int color) {
        Sheet other = new Sheet(size, size).drawable(drawable, 0, 0, size);
        Mask mask = mask();
        for (int index = 0; index < other.pixels.length; index++) {
            if (other.pixels[index] != 0) {
                mask.set(cx - size / 2 + index % size, cy - size / 2 + index / size);
            }
        }
        return stamp(mask, color);
    }

    private Sheet blend(Bitmap scratch, int left, int top) {
        int wide = scratch.getWidth();
        int[] cells = new int[wide * scratch.getHeight()];
        scratch.getPixels(cells, 0, wide, 0, 0, wide, scratch.getHeight());
        scratch.recycle();
        for (int index = 0; index < cells.length; index++) {
            int x = left + index % wide;
            int y = top + index / wide;
            if (cells[index] >>> 24 > OPAQUE && x >= 0 && y >= 0 && x < width && y < height) {
                pixels[y * width + x] = cells[index] | SOLID;
            }
        }
        return this;
    }

    Bitmap bitmap() {
        Bitmap bitmap = Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888);
        bitmap.setDensity(Bitmap.DENSITY_NONE);
        return bitmap;
    }
}
