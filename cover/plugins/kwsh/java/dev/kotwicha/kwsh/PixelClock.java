package dev.kotwicha.kwsh;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.View;

import dev.kotwicha.zflip3.plugin.CoverClock;

final class PixelClock extends CoverClock {
    private final Face face;
    private final Fonts fonts;

    PixelClock(Face face, Fonts fonts) {
        super(face.id(), face.label());
        this.face = face;
        this.fonts = fonts;
    }

    @Override
    public View onCreateView(Context context) {
        return new PixelView(context, new Scene(context.getAssets(), face, fonts));
    }

    @Override
    public void onColorChanged(View view, int color) {
        ((PixelView) view).setChoice(color);
    }

    @Override
    public Drawable notificationIndicator(View view) {
        return Sprite.MESSAGE.toDrawable(view.getResources(), face.left(), face.right());
    }

    @Override
    public Drawable musicIndicator(View view) {
        return Sprite.NOTE.toDrawable(view.getResources(), face.left(), face.right());
    }
}
