package dev.kotwicha.zflip3.plugin;

import android.content.Context;
import android.view.View;

public abstract class CoverView {
    public abstract View onCreateView(Context context);

    public void onShown(View view) {
    }

    public void onHidden(View view) {
    }
}
