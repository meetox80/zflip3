package dev.kotwicha.zflip3.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.util.SparseArray;

public final class CoverFonts {
    private static final String CLOCK = "fonts/Clock2021.ttf";
    private static final String ONE_UI = "fonts/OneUISans-VF.ttf";

    private static Typeface clock;
    private static final SparseArray<Typeface> ONE_UI_WEIGHTS = new SparseArray<>();

    private CoverFonts() {
    }

    public static synchronized Typeface clock(Context context) {
        if (Style.clockFont() != null) {
            return Style.clockFont();
        }
        if (clock == null) {
            clock = Typeface.createFromAsset(context.getAssets(), CLOCK);
        }
        return clock;
    }

    public static synchronized Typeface oneUi(Context context, int weight) {
        if (Style.textFont() != null) {
            return Typeface.create(Style.textFont(), weight, false);
        }
        Typeface typeface = ONE_UI_WEIGHTS.get(weight);
        if (typeface == null) {
            typeface = new Typeface.Builder(context.getAssets(), ONE_UI)
                .setFontVariationSettings("'wght' " + weight)
                .setWeight(weight)
                .build();
            ONE_UI_WEIGHTS.put(weight, typeface);
        }
        return typeface;
    }
}
