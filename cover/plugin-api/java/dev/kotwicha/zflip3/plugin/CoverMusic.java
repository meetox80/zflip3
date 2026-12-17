package dev.kotwicha.zflip3.plugin;

import android.graphics.Bitmap;

public interface CoverMusic {
    boolean hasSong();

    CharSequence title();

    CharSequence artist();

    CharSequence app();

    Bitmap art();

    boolean isPlaying();

    boolean canSeek();

    long duration();

    long position();

    void previous();

    void toggle();

    void next();

    void seekTo(long position);

    void resumeLast();

    void onChange(Runnable listener);
}
