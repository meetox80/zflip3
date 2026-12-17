package dev.kotwicha.kwsh;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

final class Scene {
    static final int WIDTH = 256;
    static final int HEIGHT = 130;

    private static final int SCALE = 2;
    private static final int OPAQUE = 127;
    private static final int DIGIT_WEIGHT = 1000;
    private static final int DIGIT_WIDTH = 62;
    private static final float DIGIT_SPACING = -0.03f;
    private static final float COLON_LIFT = 0.06f;
    private static final int EDGE = 2;
    private static final int FRINGE = 2;
    private static final int INFO_SIZE = 12;
    private static final int INFO_OPTICAL_SIZE = 18;
    private static final int INFO_WEIGHT = 700;
    private static final int[] INFO_WIDTHS = {100, 85, 70};
    private static final int PILL_RISE = 13;
    private static final int PILL_HEIGHT = 18;
    private static final int PILL_PADDING = 7;
    private static final int BOLT_GAP = 3;
    private static final int BOLT_RISE = 8;
    private static final int MARGIN = 4;

    private final Face face;
    private final Fonts fonts;
    private final int[] art = new int[WIDTH * HEIGHT];
    private final int[] frame = new int[WIDTH * HEIGHT];
    private final int[] output = new int[WIDTH * SCALE * HEIGHT * SCALE];
    private final Bitmap bitmap = Bitmap.createBitmap(WIDTH * SCALE, HEIGHT * SCALE, Bitmap.Config.ARGB_8888);
    private final Bitmap sheet = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
    private final Canvas canvas = new Canvas(sheet);
    private final int[] inked = new int[WIDTH * HEIGHT];
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Typeface digitFont;
    private Mask digits = new Mask(WIDTH, HEIGHT);
    private Mask digitEdge = digits;
    private Mask info = digits;
    private Mask pill = digits;
    private Mask bolt = digits;
    private int choice = Ink.WHITE;

    Scene(AssetManager assets, Face face, Fonts fonts) {
        this.face = face;
        this.fonts = fonts;
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inScaled = false;
        try (InputStream in = assets.open(face.art())) {
            Bitmap source = BitmapFactory.decodeStream(in, null, options);
            source.getPixels(art, 0, WIDTH, 0, 0, WIDTH, HEIGHT);
            source.recycle();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        digitFont = fonts.get(DIGIT_WEIGHT, DIGIT_WIDTH, face.size());
        paint.setFontFeatureSettings("'tnum'");
    }

    Bitmap bitmap() {
        return bitmap;
    }

    void setChoice(int color) {
        choice = color;
    }

    void setTime(String hour, String minute) {
        paint.setTypeface(digitFont);
        paint.setTextSize(face.size());
        clear();
        if (face.minute() == null) {
            drawDigits(hour + ":" + minute, face.hour());
        } else {
            drawDigits(hour, face.hour());
            drawDigits(minute, face.minute());
        }
        digits = read();
        digitEdge = digits.grow(EDGE, FRINGE);
    }

    private void drawDigits(String value, Spot spot) {
        float width = 0;
        for (int index = 0; index < value.length(); index++) {
            width += advance(value, index);
        }
        float x = spot.start(width);
        for (int index = 0; index < value.length(); index++) {
            float lift = value.charAt(index) == ':' ? face.size() * COLON_LIFT : 0;
            canvas.drawText(value, index, index + 1, x, spot.line() - lift, paint);
            x += advance(value, index);
        }
    }

    private float advance(String value, int index) {
        String glyph = value.charAt(index) == ':' ? ":" : "0";
        return paint.measureText(glyph) + face.size() * DIGIT_SPACING;
    }

    void setInfo(String value, boolean charging) {
        paint.setTextSize(INFO_SIZE);
        int extra = charging ? BOLT_GAP + Sprite.BOLT.width : 0;
        int textWidth = 0;
        for (int fontWidth : INFO_WIDTHS) {
            paint.setTypeface(fonts.get(INFO_WEIGHT, fontWidth, INFO_OPTICAL_SIZE));
            textWidth = (int) Math.ceil(paint.measureText(value));
            if (textWidth + extra <= face.infoWidth()) {
                break;
            }
        }
        int width = textWidth + extra;
        int line = face.info().line();
        int side = MARGIN + PILL_PADDING;
        int left = Math.max(side, Math.min(WIDTH - side - width, Math.round(face.info().start(width))));
        clear();
        canvas.drawText(value, left, line, paint);
        info = read();
        pill = new Mask(WIDTH, HEIGHT);
        if (!face.paper()) {
            int top = line - PILL_RISE;
            clear();
            canvas.drawRoundRect(left - PILL_PADDING, top, left + width + PILL_PADDING, top + PILL_HEIGHT, PILL_HEIGHT / 2f, PILL_HEIGHT / 2f, paint);
            pill = read();
        }
        bolt = new Mask(WIDTH, HEIGHT);
        if (charging) {
            Sprite.BOLT.draw(bolt, left + textWidth + BOLT_GAP, line - BOLT_RISE);
        }
    }

    private void clear() {
        sheet.eraseColor(0);
    }

    private Mask read() {
        sheet.getPixels(inked, 0, WIDTH, 0, 0, WIDTH, HEIGHT);
        Mask mask = new Mask(WIDTH, HEIGHT);
        for (int index = 0; index < inked.length; index++) {
            if (inked[index] >>> 24 > OPAQUE) {
                mask.set(index % WIDTH, index / WIDTH);
            }
        }
        return mask;
    }

    private void tintPaper() {
        for (int index = 0; index < frame.length; index++) {
            if (frame[index] == Ink.YELLOW) {
                frame[index] = choice;
            }
        }
    }

    void render() {
        System.arraycopy(art, 0, frame, 0, art.length);
        if (face.paper()) {
            if (choice != Ink.WHITE) {
                tintPaper();
            }
            digits.paint(frame, 0, Ink.BLACK);
            info.paint(frame, 0, Ink.BLACK);
        } else {
            pill.paint(frame, 0, Ink.BLACK);
            Ink.stamp(frame, digits, digitEdge, FRINGE, face.left(), face.right(), choice);
            info.paint(frame, 0, Ink.WHITE);
        }
        bolt.paint(frame, 0, face.right());
        int wide = WIDTH * SCALE;
        for (int y = 0; y < HEIGHT * SCALE; y++) {
            for (int x = 0; x < wide; x++) {
                output[y * wide + x] = frame[y / SCALE * WIDTH + x / SCALE];
            }
        }
        bitmap.setPixels(output, 0, wide, 0, 0, wide, HEIGHT * SCALE);
    }
}
