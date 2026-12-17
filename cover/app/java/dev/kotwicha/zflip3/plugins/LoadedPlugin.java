package dev.kotwicha.zflip3.plugins;

import android.app.ActivityOptions;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.media.session.MediaController;
import android.service.notification.StatusBarNotification;
import android.util.Log;
import android.view.Display;

import dev.kotwicha.zflip3.daemon.CoverCommands;
import dev.kotwicha.zflip3.notifications.CoverNotificationListener;
import dev.kotwicha.zflip3.notifications.NotificationPage;
import dev.kotwicha.zflip3.plugin.Cover;
import dev.kotwicha.zflip3.plugin.CoverClock;
import dev.kotwicha.zflip3.plugin.CoverPage;
import dev.kotwicha.zflip3.plugin.CoverPlugin;
import dev.kotwicha.zflip3.plugin.CoverSkin;
import dev.kotwicha.zflip3.plugin.CoverStyle;
import dev.kotwicha.zflip3.plugin.CoverTile;
import dev.kotwicha.zflip3.plugin.CoverTransition;
import dev.kotwicha.zflip3.plugin.CoverView;
import dev.kotwicha.zflip3.widgets.TileStore;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class LoadedPlugin implements Cover {
    private static final String TAG = "Flip3Cover";
    private static final String SETTINGS = "settings";

    public final PluginInfo info;
    final CoverPlugin code;
    public final Map<String, CoverPage> pages = new LinkedHashMap<>();
    final Map<String, CoverClock> clocks = new LinkedHashMap<>();
    public final List<CoverTile> tiles = new ArrayList<>();
    public CoverView background;
    public CoverView foreground;
    public CoverView content;
    CoverStyle style;
    CoverSkin skin;
    CoverTransition transition;
    boolean keepsAwake;

    private final PluginHost host;
    private final PluginLoader loader;
    private final PluginContext context;
    private WeakReference<PluginContext> skinContext = new WeakReference<>(null);

    LoadedPlugin(PluginHost host, Context hostContext, PluginInfo info) throws ReflectiveOperationException, PackageManager.NameNotFoundException {
        this.host = host;
        this.info = info;
        loader = new PluginLoader(info.app);
        context = PluginContext.forApplication(hostContext, info, loader);
        code = loader.create(info.className);
    }

    PluginContext windowContext(Context window) throws PackageManager.NameNotFoundException {
        return context.forWindow(window);
    }

    PluginContext skinContext(Context window) throws PackageManager.NameNotFoundException {
        PluginContext current = skinContext.get();
        if (current == null || current.getBaseContext() != window) {
            current = context.forWindow(window);
            skinContext = new WeakReference<>(current);
        }
        return current;
    }

    boolean owns(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            for (StackTraceElement frame : cause.getStackTrace()) {
                if (loader.defines(frame.getClassName())) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public int apiVersion() {
        return API_VERSION;
    }

    @Override
    public Context context() {
        return context;
    }

    @Override
    public Context hostContext() {
        return context.getBaseContext();
    }

    @Override
    public SharedPreferences settings() {
        return context.getSharedPreferences(SETTINGS, Context.MODE_PRIVATE);
    }

    @Override
    public void addPage(CoverPage page) {
        host.onMain(() -> {
            String key = TileStore.pluginKey(info.packageName, page.id());
            pages.put(key, page);
            host.onPageAdded(this, key);
            host.scheduleRebuild(this);
        });
    }

    @Override
    public void addClock(CoverClock clock) {
        host.onMain(() -> {
            String key = TileStore.pluginKey(info.packageName, clock.id());
            clocks.put(key, clock);
            host.onClockAdded(key);
            host.scheduleRebuild(this);
        });
    }

    @Override
    public void addTile(CoverTile tile) {
        host.onMain(() -> {
            tiles.removeIf(other -> other.id().equals(tile.id()));
            tiles.add(tile);
            host.scheduleRebuild(this);
        });
    }

    @Override
    public void refreshTiles() {
        host.withScreen(PluginHost.Screen::refreshTiles);
    }

    @Override
    public void setBackground(CoverView view) {
        host.onMain(() -> {
            background = view;
            host.scheduleRebuild(this);
        });
    }

    @Override
    public void setForeground(CoverView view) {
        host.onMain(() -> {
            foreground = view;
            host.scheduleRebuild(this);
        });
    }

    @Override
    public void setContent(CoverView view) {
        host.onMain(() -> {
            content = view;
            host.scheduleRebuild(this);
        });
    }

    @Override
    public void setStyle(CoverStyle value) {
        host.onMain(() -> {
            style = value;
            host.scheduleRebuild(this);
        });
    }

    @Override
    public void setSkin(CoverSkin value) {
        host.onMain(() -> {
            skin = value;
            host.scheduleRebuild(this);
        });
    }

    @Override
    public void setTransition(CoverTransition value) {
        host.onMain(() -> {
            transition = value;
            host.scheduleRebuild(this);
        });
    }

    @Override
    public void rebuild() {
        host.onMain(() -> host.scheduleRebuild(this));
    }

    @Override
    public boolean isShown() {
        return host.isShown();
    }

    @Override
    public boolean isLocked() {
        return host.isLocked();
    }

    @Override
    public void showPage(String pageId) {
        host.withScreen(screen -> {
            String own = TileStore.pluginKey(info.packageName, pageId);
            screen.showPage(pages.containsKey(own) ? own : pageId);
        });
    }

    @Override
    public void openPanel() {
        host.withScreen(screen -> screen.setPanelOpen(true));
    }

    @Override
    public void closePanel() {
        host.withScreen(screen -> screen.setPanelOpen(false));
    }

    private void command(String name) {
        host.onMain(() -> CoverCommands.command(hostContext(), name));
    }

    @Override
    public void wake() {
        command("wake");
    }

    @Override
    public void sleep() {
        host.onMain(() -> {
            if (host.isShown()) {
                host.withScreen(PluginHost.Screen::sleep);
            } else {
                CoverCommands.command(hostContext(), "sleep");
            }
        });
    }

    @Override
    public void keepAwake(boolean awake) {
        host.onMain(() -> {
            keepsAwake = awake;
            host.withScreen(PluginHost.Screen::updateTimeout);
        });
    }

    @Override
    public void setBrightness(int percent) {
        host.withScreen(screen -> screen.setBrightness(Math.max(0, Math.min(100, percent))));
    }

    @Override
    public void setWifi(boolean on) {
        command(on ? "wifi_on" : "wifi_off");
    }

    @Override
    public void setBluetooth(boolean on) {
        command(on ? "bluetooth_on" : "bluetooth_off");
    }

    @Override
    public void setAirplaneMode(boolean on) {
        command(on ? "airplane_on" : "airplane_off");
    }

    @Override
    public boolean openOnMainScreen(Intent intent) {
        try {
            hostContext().startActivity(new Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                ActivityOptions.makeBasic().setLaunchDisplayId(Display.DEFAULT_DISPLAY).toBundle());
            return true;
        } catch (RuntimeException failed) {
            log("Could not open " + intent, failed);
            return false;
        }
    }

    @Override
    public boolean openOnMainScreen(PendingIntent intent) {
        return NotificationPage.openOnPhone(hostContext(), intent);
    }

    @Override
    public List<StatusBarNotification> notifications() {
        return CoverNotificationListener.visibleNotifications();
    }

    @Override
    public boolean isContentHidden(StatusBarNotification notification) {
        return CoverNotificationListener.shouldHideContent(notification);
    }

    @Override
    public void dismiss(StatusBarNotification notification) {
        CoverNotificationListener.dismiss(notification);
    }

    @Override
    public List<MediaController> mediaSessions() {
        return host.mediaSessions();
    }

    @Override
    public void log(String message) {
        Log.i(TAG, info.packageName + ": " + message);
    }

    @Override
    public void log(String message, Throwable error) {
        Log.e(TAG, info.packageName + ": " + message, error);
    }
}
