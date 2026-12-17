package dev.kotwicha.zflip3.plugins;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.ImageView;

import dev.kotwicha.zflip3.plugin.CoverIcon;
import dev.kotwicha.zflip3.plugin.CoverSkin;

public final class Skins {
    public interface Piece<T> {
        T make(CoverSkin skin, Context context);
    }

    private Skins() {
    }

    public static <T> T make(Context window, Piece<T> piece) {
        return PluginHost.get(window).skinned(window, piece);
    }

    public static boolean icon(ImageView view, CoverIcon icon) {
        Drawable drawable = make(view.getContext(), (skin, context) -> skin.icon(context, icon));
        if (drawable == null) {
            return false;
        }
        view.setImageTintList(null);
        view.setPadding(0, 0, 0, 0);
        view.setScaleType(ImageView.ScaleType.CENTER);
        view.setImageDrawable(drawable);
        return true;
    }

    public static View button(Context window, CharSequence label, Runnable action) {
        View view = make(window, (skin, context) -> skin.button(context, label));
        if (view != null) {
            view.setOnClickListener(pressed -> action.run());
        }
        return view;
    }
}
