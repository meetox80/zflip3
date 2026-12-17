package dev.kotwicha.kwsh;

import android.content.res.AssetManager;

import dev.kotwicha.zflip3.plugin.Cover;
import dev.kotwicha.zflip3.plugin.CoverPlugin;
import dev.kotwicha.zflip3.plugin.CoverStyle;

public final class KwshPlugin extends CoverPlugin {
    @Override
    public void onLoad(Cover cover) {
        AssetManager assets = cover.context().getAssets();
        Fonts fonts = new Fonts(assets);
        cover.setSkin(new KwshSkin(assets, new Type(assets, fonts)));
        cover.setStyle(style());
        for (Face face : Face.ALL) {
            cover.addClock(new PixelClock(face, fonts));
        }
    }

    private static CoverStyle style() {
        CoverStyle style = new CoverStyle();
        style.editor = Ink.RED;
        style.clockColors = new int[] {Ink.WHITE, Ink.YELLOW, Ink.CYAN, Ink.GREEN, Ink.MAGENTA};
        return style;
    }
}
