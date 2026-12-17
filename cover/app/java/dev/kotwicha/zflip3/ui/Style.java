package dev.kotwicha.zflip3.ui;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.ImageView;

import dev.kotwicha.zflip3.clock.ClockPage;
import dev.kotwicha.zflip3.plugin.CoverStyle;

import java.util.List;

public final class Style {
    private static final float LINE_WIDTH = 2f;

    private static CoverStyle current = new CoverStyle();

    private Style() {
    }

    public static void apply(List<CoverStyle> styles) {
        CoverStyle merged = new CoverStyle();
        for (CoverStyle style : styles) {
            merged.background = pick(style.background, merged.background);
            merged.text = pick(style.text, merged.text);
            merged.dimText = pick(style.dimText, merged.dimText);
            merged.accent = pick(style.accent, merged.accent);
            merged.card = pick(style.card, merged.card);
            merged.button = pick(style.button, merged.button);
            merged.panel = pick(style.panel, merged.panel);
            merged.editor = pick(style.editor, merged.editor);
            merged.tileOn = pick(style.tileOn, merged.tileOn);
            merged.tileOff = pick(style.tileOff, merged.tileOff);
            merged.iconCircle = pick(style.iconCircle, merged.iconCircle);
            merged.dotOff = pick(style.dotOff, merged.dotOff);
            merged.barFill = pick(style.barFill, merged.barFill);
            merged.barTrack = pick(style.barTrack, merged.barTrack);
            merged.outline = pick(style.outline, merged.outline);
            merged.ripple = pick(style.ripple, merged.ripple);
            merged.lineWidth = pick(style.lineWidth, merged.lineWidth);
            merged.clockColors = style.clockColors != null && style.clockColors.length > 0 ? style.clockColors.clone() : merged.clockColors;
            merged.clockFont = pick(style.clockFont, merged.clockFont);
            merged.textFont = pick(style.textFont, merged.textFont);
        }
        current = merged;
    }

    private static <T> T pick(T wanted, T fallback) {
        return wanted != null ? wanted : fallback;
    }

    public static int background() {
        return pick(current.background, 0xFF000000);
    }

    public static int text() {
        return pick(current.text, 0xFFFAFAFA);
    }

    public static int body() {
        return pick(current.text, 0xFFE5E5E5);
    }

    public static int dimText() {
        return pick(current.dimText, 0x99FAFAFA);
    }

    public static int timeText() {
        return pick(current.dimText, 0xFF999999);
    }

    public static int accent(int stock) {
        return pick(current.accent, stock);
    }

    public static int dim(int stock) {
        return pick(current.dimText, stock);
    }

    public static int card() {
        return card(0xFF252525);
    }

    public static int card(int stock) {
        return pick(current.card, stock);
    }

    public static int button() {
        return button(0xFF484848);
    }

    public static int button(int stock) {
        return pick(current.button, stock);
    }

    public static int editor() {
        return pick(current.editor, 0xFF2F2F2F);
    }

    public static int iconCircle(int stock) {
        return pick(current.iconCircle, stock);
    }

    public static int ripple(int stock) {
        return pick(current.ripple, stock);
    }

    public static float lineWidth(float stock) {
        return pick(current.lineWidth, stock);
    }

    public static GradientDrawable rounded(int color, float radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(radius);
        return outlined(shape);
    }

    public static GradientDrawable circle(int color) {
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.OVAL);
        shape.setColor(color);
        return outlined(shape);
    }

    private static GradientDrawable outlined(GradientDrawable shape) {
        if (current.outline != null) {
            shape.setStroke(Math.round(lineWidth(LINE_WIDTH)), current.outline);
        }
        return shape;
    }

    public static Drawable frame(float radius) {
        return current.outline == null ? null : rounded(Color.TRANSPARENT, radius);
    }

    public static int outline(int stock) {
        return pick(current.outline, accent(stock));
    }

    public static int dotSize(int stock) {
        return Math.max(stock, Math.round(lineWidth(0f) * 2f));
    }

    public static boolean selectDot(View dot, boolean selected) {
        if (current.dotOff == null) {
            return false;
        }
        ColorStateList tint = selected ? null : ColorStateList.valueOf(current.dotOff);
        if (dot instanceof ImageView) {
            ((ImageView) dot).setImageTintList(tint);
        } else {
            dot.setBackgroundTintList(tint);
        }
        dot.setAlpha(1f);
        return true;
    }

    public static Paint outline() {
        if (current.outline == null) {
            return null;
        }
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(lineWidth(LINE_WIDTH));
        paint.setColor(current.outline);
        return paint;
    }

    public static int panel() {
        return pick(current.panel, 0xFF000000);
    }

    public static int tileOn() {
        return pick(current.tileOn, 0xFF2D66FF);
    }

    public static int tileOff() {
        return pick(current.tileOff, 0x66FFFFFF);
    }

    public static int barFill() {
        return pick(current.barFill, 0xFFFFFFFF);
    }

    public static int barTrack(int stock) {
        return pick(current.barTrack, stock);
    }

    public static int[] clockColors() {
        return current.clockColors != null ? current.clockColors : ClockPage.PALETTE;
    }

    static Typeface clockFont() {
        return current.clockFont;
    }

    static Typeface textFont() {
        return current.textFont;
    }
}
