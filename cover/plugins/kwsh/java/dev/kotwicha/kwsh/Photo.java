package dev.kotwicha.kwsh;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.content.res.Resources;

final class Photo {
    static final int FRAME = 2;
    static final int MARGIN = FRAME + Sheet.SIDE;

    private static final int RADIUS = 7;

    private Photo() {
    }

    static Drawable framed(Resources resources, Bitmap picture, int w, int h) {
        int scale = PixelDrawable.SCALE;
        Sheet frame = new Sheet(w + MARGIN * 2, h + MARGIN * 2);
        frame.sticker(frame.mask().round(Sheet.SIDE, Sheet.SIDE, w + FRAME * 2, h + FRAME * 2, RADIUS + 1), Ink.WHITE);
        Sheet hole = new Sheet(w, h);
        hole.stamp(hole.mask().round(0, 0, w, h, RADIUS), Ink.WHITE);
        Rect inside = new Rect(0, 0, w * scale, h * scale);
        Bitmap cut = Bitmap.createBitmap(inside.width(), inside.height(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(cut);
        canvas.drawBitmap(hole.bitmap(), null, inside, null);
        Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
        canvas.drawBitmap(Sheet.software(picture), crop(picture, w, h), inside, paint);
        Bitmap whole = Bitmap.createBitmap(frame.width * scale, frame.height * scale, Bitmap.Config.ARGB_8888);
        whole.setDensity(resources.getDisplayMetrics().densityDpi);
        Canvas joined = new Canvas(whole);
        joined.drawBitmap(frame.bitmap(), null, new Rect(0, 0, whole.getWidth(), whole.getHeight()), null);
        joined.drawBitmap(cut, MARGIN * scale, MARGIN * scale, null);
        return new BitmapDrawable(resources, whole);
    }

    private static Rect crop(Bitmap picture, int w, int h) {
        int wide = picture.getWidth();
        int tall = picture.getHeight();
        int keepWide = Math.min(wide, Math.round(tall * w / (float) h));
        int keepTall = Math.min(tall, Math.round(wide * h / (float) w));
        int left = (wide - keepWide) / 2;
        int top = (tall - keepTall) / 2;
        return new Rect(left, top, left + keepWide, top + keepTall);
    }
}
