package dev.kotwicha.zflip3.plugins;

import android.content.Context;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import dev.kotwicha.zflip3.ui.CoverFonts;

public final class SkinLabel extends FrameLayout {
    private static final int WEIGHT = 400;

    private final boolean heading;
    private final int gravity;
    private final TextView stock;
    private CharSequence shown;

    public SkinLabel(Context context, float size, int color, int gravity, boolean heading) {
        super(context);
        this.heading = heading;
        this.gravity = gravity | Gravity.CENTER_VERTICAL;
        stock = new TextView(context);
        stock.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        stock.setTextColor(color);
        stock.setTypeface(CoverFonts.oneUi(context, WEIGHT));
        stock.setIncludeFontPadding(false);
        stock.setSingleLine(true);
        stock.setEllipsize(TextUtils.TruncateAt.END);
    }

    public void setText(CharSequence text) {
        if (TextUtils.equals(text, shown)) {
            return;
        }
        shown = text;
        removeAllViews();
        View skinned = Skins.make(getContext(), (skin, window) -> skin.label(window, text, heading));
        if (skinned == null) {
            stock.setText(text);
        }
        addView(skinned != null ? skinned : stock, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, gravity));
    }
}
