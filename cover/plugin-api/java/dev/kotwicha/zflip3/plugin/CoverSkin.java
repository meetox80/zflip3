package dev.kotwicha.zflip3.plugin;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.view.View;

import java.util.List;

public abstract class CoverSkin {
    public Drawable pageBackground(Context context, String pageId) {
        return null;
    }

    public View notificationCard(Context context, CoverNotification notification) {
        return null;
    }

    public View notificationPopup(Context context, CoverNotification notification) {
        return null;
    }

    public View notificationAlert(Context context, CoverNotification notification) {
        return null;
    }

    public View notificationDetails(Context context, CoverNotification notification) {
        return null;
    }

    public View noNotifications(Context context) {
        return null;
    }

    public View music(Context context, CoverMusic music) {
        return null;
    }

    public View alarm(Context context, CoverAlarm alarm) {
        return null;
    }

    public View schedule(Context context, List<CoverEvent> events) {
        return null;
    }

    public View addWidget(Context context) {
        return null;
    }

    public View locked(Context context, CharSequence label) {
        return null;
    }

    public Drawable tile(Context context, CoverIcon icon, Drawable custom, boolean on) {
        return null;
    }

    public View brightness(Context context, CoverBrightness brightness) {
        return null;
    }

    public View volume(Context context) {
        return null;
    }

    public void onVolumeChanged(View view, CoverIcon icon, float level) {
    }

    public Drawable pageDot(Context context, String pageId, boolean selected) {
        return null;
    }

    public View widgetCard(Context context, String pageId, CharSequence label, Bitmap snapshot) {
        return null;
    }

    public Drawable previewFrame(Context context) {
        return null;
    }

    public boolean pageDotsOnTop() {
        return false;
    }

    public float previewScale() {
        return 0.6f;
    }

    public Drawable colorDot(Context context, int color, boolean selected) {
        return null;
    }

    public Drawable icon(Context context, CoverIcon icon) {
        return null;
    }

    public View button(Context context, CharSequence label) {
        return null;
    }

    public View label(Context context, CharSequence text, boolean heading) {
        return null;
    }
}
