package dev.kotwicha.zflip3.plugin;

import android.service.notification.StatusBarNotification;
import android.view.KeyEvent;
import android.view.MotionEvent;

public abstract class CoverPlugin {
    public abstract void onLoad(Cover cover);

    public void onUnload() {
    }

    public void onCoverShown() {
    }

    public void onCoverHidden() {
    }

    public void onPageChanged(String pageId) {
    }

    public void onLockChanged(boolean locked) {
    }

    public void onBatteryChanged(int percent, boolean charging) {
    }

    public void onNotificationPosted(StatusBarNotification notification) {
    }

    public void onNotificationRemoved(StatusBarNotification notification) {
    }

    public boolean onNotificationAlert(StatusBarNotification notification) {
        return false;
    }

    public boolean onKey(KeyEvent event) {
        return false;
    }

    public boolean onTouch(MotionEvent event) {
        return false;
    }
}
