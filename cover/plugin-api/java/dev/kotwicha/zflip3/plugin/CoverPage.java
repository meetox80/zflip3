package dev.kotwicha.zflip3.plugin;

import android.content.Context;
import android.view.View;

public abstract class CoverPage extends CoverView {
    private final String id;
    private final CharSequence label;

    protected CoverPage(String id, CharSequence label) {
        this.id = CoverIds.check(id);
        this.label = label;
    }

    public final String id() {
        return id;
    }

    public final CharSequence label() {
        return label;
    }

    public boolean hideWhenLocked() {
        return false;
    }

    public View onCreatePreview(Context context) {
        return onCreateView(context);
    }
}
