package dev.kotwicha.zflip3.plugin;

import android.content.Context;
import android.graphics.drawable.Drawable;

public abstract class CoverTile {
    private final String id;
    private final CharSequence label;

    protected CoverTile(String id, CharSequence label) {
        this.id = CoverIds.check(id);
        this.label = label;
    }

    public final String id() {
        return id;
    }

    public final CharSequence label() {
        return label;
    }

    public abstract Drawable onCreateIcon(Context context);

    public boolean isOn() {
        return false;
    }

    public boolean tintIcon() {
        return true;
    }

    public abstract void onClick();

    public boolean onLongClick() {
        return false;
    }
}
