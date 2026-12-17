package dev.kotwicha.kwsh;

import android.content.Context;
import android.view.View;

import dev.kotwicha.zflip3.plugin.CoverIcon;

final class VolumeView extends View {
    private static final int HEIGHT = 46;
    private static final int COUNT = 15;

    private CoverIcon shownIcon;
    private int shown = -1;

    VolumeView(Context context) {
        super(context);
    }

    void show(CoverIcon icon, float level) {
        int on = Math.round(level * COUNT);
        if (icon == shownIcon && on == shown) {
            return;
        }
        shownIcon = icon;
        shown = on;
        Sheet sheet = new Sheet(Sheet.WIDTH, HEIGHT);
        sheet.sticker(sheet.mask().round(8, 2, 240, 38, 14), Ink.WHITE);
        sheet.stamp(sheet.mask().round(10, 4, 236, 34, 12), Ink.BLACK);
        sheet.sprite(Icons.of(icon), 29, 21, Ink.WHITE);
        Parts.segments(sheet, 47, 11, COUNT, on, 9, 20, 13, Ink.RED);
        setBackground(new PixelDrawable(sheet));
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(Sheet.WIDTH * PixelDrawable.SCALE, HEIGHT * PixelDrawable.SCALE);
    }
}
