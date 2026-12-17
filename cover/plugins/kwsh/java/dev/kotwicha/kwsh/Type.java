package dev.kotwicha.kwsh;

import android.content.res.AssetManager;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.fonts.Font;
import android.graphics.fonts.FontFamily;
import android.text.TextPaint;
import android.text.TextUtils;

import java.io.IOException;
import java.io.UncheckedIOException;

final class Type {
    static final int LINE = 16;

    private static final String TEXT_FILE = "Jersey10-Regular.ttf";
    private static final String HEADING_FILE = "Jersey15-Regular.ttf";
    private static final float TEXT_SIZE = 1400f / 75f;
    private static final float HEADING_SIZE = 1350f / 50f;
    private static final int DIGIT_WEIGHT = 1000;
    private static final int DIGIT_WIDTH = 62;

    final TextPaint text;
    final TextPaint heading;
    private final Fonts fonts;

    Type(AssetManager assets, Fonts fonts) {
        this.fonts = fonts;
        text = paint(load(assets, TEXT_FILE), TEXT_SIZE);
        heading = paint(load(assets, HEADING_FILE), HEADING_SIZE);
    }

    TextPaint digits(int size) {
        return paint(fonts.get(DIGIT_WEIGHT, DIGIT_WIDTH, size), size);
    }

    private static TextPaint paint(Typeface font, float size) {
        TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG | Paint.LINEAR_TEXT_FLAG);
        paint.setHinting(Paint.HINTING_OFF);
        paint.setTypeface(font);
        paint.setTextSize(size);
        return paint;
    }

    private static Typeface load(AssetManager assets, String file) {
        try {
            Font font = new Font.Builder(assets, file).build();
            return new Typeface.CustomFallbackBuilder(new FontFamily.Builder(font).build()).setSystemFallback("sans-serif").build();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static int width(TextPaint paint, CharSequence value) {
        return (int) Math.ceil(paint.measureText(value, 0, value.length()));
    }

    TextPaint headingFor(CharSequence value, int max) {
        return value != null && width(heading, value) > max ? text : heading;
    }

    static CharSequence fit(TextPaint paint, CharSequence value, int max) {
        if (TextUtils.isEmpty(value)) {
            return "";
        }
        CharSequence line = value.toString().replaceAll("\\s+", " ").trim();
        return TextUtils.ellipsize(line, paint, max, TextUtils.TruncateAt.END);
    }
}
