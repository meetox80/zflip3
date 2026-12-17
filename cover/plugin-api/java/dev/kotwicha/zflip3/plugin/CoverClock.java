package dev.kotwicha.zflip3.plugin;

import android.graphics.drawable.Drawable;
import android.view.View;

public abstract class CoverClock extends CoverView {
    private final String id;
    private final CharSequence label;

    protected CoverClock(String id, CharSequence label) {
        this.id = CoverIds.check(id);
        this.label = label;
    }

    public final String id() {
        return id;
    }

    public final CharSequence label() {
        return label;
    }

    public void onColorChanged(View view, int color) {
    }

    public Drawable notificationIndicator(View view) {
        return null;
    }

    public Drawable musicIndicator(View view) {
        return null;
    }
}
