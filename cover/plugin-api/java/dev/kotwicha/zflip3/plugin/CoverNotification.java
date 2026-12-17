package dev.kotwicha.zflip3.plugin;

import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.service.notification.StatusBarNotification;

import java.util.List;

public interface CoverNotification {
    StatusBarNotification source();

    CharSequence app();

    CharSequence title();

    CharSequence preview();

    CharSequence text();

    Drawable icon();

    Drawable badge();

    Bitmap picture();

    long time();

    boolean isSilent();

    boolean canOpen();

    boolean open();

    boolean canClear();

    void clear();

    List<String> replies();

    boolean reply(CharSequence text);

    void close();
}
