package dev.kotwicha.zflip3.plugin;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.session.MediaController;
import android.service.notification.StatusBarNotification;

import java.util.List;

public interface Cover {
    int API_VERSION = 1;
    int WIDTH = 512;
    int HEIGHT = 260;

    String PAGE_CLOCK = "clock";
    String PAGE_NOTIFICATIONS = "notifications";
    String PAGE_MUSIC = "music";
    String PAGE_ALARM = "alarm";
    String PAGE_SCHEDULE = "schedule";
    String PANEL = "panel";

    int apiVersion();

    Context context();

    Context hostContext();

    SharedPreferences settings();

    void addPage(CoverPage page);

    void addClock(CoverClock clock);

    void addTile(CoverTile tile);

    void refreshTiles();

    void setBackground(CoverView view);

    void setForeground(CoverView view);

    void setContent(CoverView view);

    void setStyle(CoverStyle style);

    void setSkin(CoverSkin skin);

    void setTransition(CoverTransition transition);

    void rebuild();

    boolean isShown();

    boolean isLocked();

    void showPage(String pageId);

    void openPanel();

    void closePanel();

    void wake();

    void sleep();

    void keepAwake(boolean awake);

    void setBrightness(int percent);

    void setWifi(boolean on);

    void setBluetooth(boolean on);

    void setAirplaneMode(boolean on);

    boolean openOnMainScreen(Intent intent);

    boolean openOnMainScreen(PendingIntent intent);

    List<StatusBarNotification> notifications();

    boolean isContentHidden(StatusBarNotification notification);

    void dismiss(StatusBarNotification notification);

    List<MediaController> mediaSessions();

    void log(String message);

    void log(String message, Throwable error);
}
