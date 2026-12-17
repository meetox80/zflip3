package dev.kotwicha.zflip3.plugins;

import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.service.notification.StatusBarNotification;
import android.util.Log;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import dev.kotwicha.zflip3.daemon.CoverCommands;
import dev.kotwicha.zflip3.notifications.CoverNotificationListener;
import dev.kotwicha.zflip3.plugin.CoverClock;
import dev.kotwicha.zflip3.plugin.CoverPage;
import dev.kotwicha.zflip3.plugin.CoverPlugin;
import dev.kotwicha.zflip3.plugin.CoverStyle;
import dev.kotwicha.zflip3.plugin.CoverTransition;
import dev.kotwicha.zflip3.plugin.CoverView;
import dev.kotwicha.zflip3.ui.Style;
import dev.kotwicha.zflip3.widgets.TileStore;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Predicate;

public final class PluginHost {
    public interface Screen {
        boolean isShown();

        void rebuild();

        void refreshTiles();

        void showPage(String key);

        void setPanelOpen(boolean open);

        void setBrightness(int percent);

        void updateTimeout();

        void sleep();
    }

    static final int RESULT_HANDLED = 1;

    private static final String TAG = "Flip3Cover";
    private static PluginHost instance;

    private final Context context;
    private final PluginStore store;
    private final TileStore tileStore;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<LoadedPlugin> plugins = new CopyOnWriteArrayList<>();
    private final Runnable rebuild = this::rebuildScreen;
    private Screen screen;
    private LoadedPlugin loading;
    private LoadedPlugin touchOwner;
    private Boolean locked;
    private int batteryPercent = -1;
    private boolean batteryCharging;

    public static PluginHost get(Context context) {
        if (instance == null) {
            instance = new PluginHost(context.getApplicationContext());
            instance.start();
        }
        return instance;
    }

    private PluginHost(Context context) {
        this.context = context;
        store = new PluginStore(context);
        tileStore = new TileStore(context);
    }

    private void start() {
        Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> onCrash(previous, thread, error));
        context.registerReceiver(new BroadcastReceiver() {
            @Override
            public void onReceive(Context receiverContext, Intent intent) {
                reload();
                if (isOrderedBroadcast()) {
                    setResultCode(RESULT_HANDLED);
                }
            }
        }, new IntentFilter(PluginStore.ACTION_CHANGED), Context.RECEIVER_NOT_EXPORTED);
        IntentFilter packages = new IntentFilter(Intent.ACTION_PACKAGE_ADDED);
        packages.addAction(Intent.ACTION_PACKAGE_REPLACED);
        packages.addAction(Intent.ACTION_PACKAGE_CHANGED);
        packages.addAction(Intent.ACTION_PACKAGE_FULLY_REMOVED);
        packages.addDataScheme("package");
        context.registerReceiver(new BroadcastReceiver() {
            @Override
            public void onReceive(Context receiverContext, Intent intent) {
                onPackageChanged(intent);
            }
        }, packages);
        context.registerReceiver(new BroadcastReceiver() {
            @Override
            public void onReceive(Context receiverContext, Intent intent) {
                onBattery(intent);
            }
        }, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        reload();
    }

    private void onCrash(Thread.UncaughtExceptionHandler previous, Thread thread, Throwable error) {
        if (plugins.isEmpty() && loading == null) {
            previous.uncaughtException(thread, error);
            return;
        }
        LoadedPlugin guilty = null;
        for (LoadedPlugin plugin : plugins) {
            if (plugin.owns(error)) {
                guilty = plugin;
            }
        }
        if (guilty == null && loading != null && loading.owns(error)) {
            guilty = loading;
        }
        CoverCommands.command(context, "restart");
        if (guilty == null) {
            Log.e(TAG, "The cover crashed", error);
            store.recordCrash();
        } else {
            Log.e(TAG, "Plugin " + guilty.info.packageName + " crashed the cover", error);
            store.recordProblem(guilty.info.packageName, error);
        }
        Process.killProcess(Process.myPid());
        System.exit(10);
    }

    private void reload() {
        Map<String, String> enabled = store.enabled();
        boolean paused = store.isPaused();
        boolean changed = false;
        for (LoadedPlugin plugin : plugins) {
            if (paused || !enabled.containsKey(plugin.info.packageName)) {
                unload(plugin);
                changed = true;
            }
        }
        tileStore.keepPlugins(enabled.keySet());
        if (paused) {
            Log.w(TAG, "Plugins are paused after repeated crashes");
        } else {
            for (Map.Entry<String, String> entry : enabled.entrySet()) {
                if (find(entry.getKey()) == null) {
                    changed |= load(entry.getKey(), entry.getValue());
                }
            }
            changed |= sort(new ArrayList<>(enabled.keySet()));
        }
        if (changed) {
            rebuildSoon();
        }
    }

    private boolean sort(List<String> order) {
        List<LoadedPlugin> sorted = new ArrayList<>(plugins);
        sorted.sort((a, b) -> Integer.compare(order.indexOf(a.info.packageName), order.indexOf(b.info.packageName)));
        if (sorted.equals(plugins)) {
            return false;
        }
        plugins.clear();
        plugins.addAll(sorted);
        return true;
    }

    private LoadedPlugin find(String packageName) {
        for (LoadedPlugin plugin : plugins) {
            if (plugin.info.packageName.equals(packageName)) {
                return plugin;
            }
        }
        return null;
    }

    private boolean load(String packageName, String signer) {
        PluginInfo info = PluginInfo.read(context, packageName);
        if (info == null || !info.isSupported()) {
            return false;
        }
        if (!info.signer.equals(signer)) {
            Log.w(TAG, "Not loading " + packageName + ", it is signed with a different key than when it was turned on");
            store.disable(packageName);
            return false;
        }
        LoadedPlugin plugin = null;
        try {
            plugin = new LoadedPlugin(this, context, info);
            loading = plugin;
            plugin.code.onLoad(plugin);
        } catch (Throwable failed) {
            loading = null;
            fail(packageName, failed);
            return false;
        }
        loading = null;
        plugins.add(plugin);
        Log.i(TAG, "Loaded plugin " + packageName + " " + info.versionName);
        LoadedPlugin loaded = plugin;
        if (batteryPercent >= 0) {
            guard(loaded, code -> code.onBatteryChanged(batteryPercent, batteryCharging));
        }
        if (isShown()) {
            guard(loaded, CoverPlugin::onCoverShown);
        }
        return true;
    }

    private void unload(LoadedPlugin plugin) {
        if (!plugins.remove(plugin)) {
            return;
        }
        if (touchOwner == plugin) {
            touchOwner = null;
        }
        try {
            plugin.code.onUnload();
        } catch (Throwable failed) {
            Log.e(TAG, "Plugin " + plugin.info.packageName + " failed while unloading", failed);
        }
        Log.i(TAG, "Unloaded plugin " + plugin.info.packageName);
    }

    private void onPackageChanged(Intent intent) {
        Uri data = intent.getData();
        String packageName = data == null ? null : data.getSchemeSpecificPart();
        if (packageName == null) {
            return;
        }
        if (Intent.ACTION_PACKAGE_FULLY_REMOVED.equals(intent.getAction())) {
            if (store.enabled().containsKey(packageName) || store.problem(packageName) != null) {
                store.forget(packageName);
            }
            LoadedPlugin plugin = find(packageName);
            if (plugin != null) {
                unload(plugin);
                rebuildSoon();
            }
            tileStore.keepPlugins(store.enabled().keySet());
            deleteData(packageName);
            return;
        }
        if (Intent.ACTION_PACKAGE_ADDED.equals(intent.getAction()) && intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) {
            return;
        }
        String signer = store.enabled().get(packageName);
        if (signer == null) {
            return;
        }
        LoadedPlugin plugin = find(packageName);
        if (plugin != null) {
            unload(plugin);
        }
        store.clearProblem(packageName);
        if (!store.isPaused()) {
            load(packageName, signer);
            sort(new ArrayList<>(store.enabled().keySet()));
        }
        rebuildSoon();
    }

    private void deleteData(String packageName) {
        File directory = PluginContext.directory(context, packageName);
        if (directory.exists()) {
            deleteTree(directory);
        }
        Context storage = context.createDeviceProtectedStorageContext();
        String[] preferences = new File(storage.getDataDir(), "shared_prefs").list();
        String prefix = PluginContext.preferencesName(packageName, "");
        for (String file : preferences == null ? new String[0] : preferences) {
            if (file.startsWith(prefix) && file.endsWith(".xml")) {
                storage.deleteSharedPreferences(file.substring(0, file.length() - 4));
            }
        }
    }

    private static void deleteTree(File file) {
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                deleteTree(child);
            }
        }
        if (!file.delete()) {
            Log.w(TAG, "Could not delete " + file);
        }
    }

    private void fail(String packageName, Throwable error) {
        Log.e(TAG, "Plugin " + packageName + " failed", error);
        if (store.recordProblem(packageName, error)) {
            handler.post(this::reload);
        }
    }

    void guard(LoadedPlugin plugin, Consumer<CoverPlugin> action) {
        try {
            action.accept(plugin.code);
        } catch (Throwable failed) {
            fail(plugin.info.packageName, failed);
        }
    }

    public boolean attempt(LoadedPlugin plugin, Runnable action) {
        try {
            action.run();
            return true;
        } catch (Throwable failed) {
            fail(plugin.info.packageName, failed);
            return false;
        }
    }

    private boolean ask(LoadedPlugin plugin, Predicate<CoverPlugin> question) {
        try {
            return question.test(plugin.code);
        } catch (Throwable failed) {
            fail(plugin.info.packageName, failed);
            return false;
        }
    }

    private void each(Consumer<CoverPlugin> action) {
        for (LoadedPlugin plugin : plugins) {
            guard(plugin, action);
        }
    }

    private boolean anyOf(Predicate<CoverPlugin> question) {
        for (LoadedPlugin plugin : plugins) {
            if (ask(plugin, question)) {
                return true;
            }
        }
        return false;
    }

    void onMain(Runnable action) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action.run();
        } else {
            handler.post(action);
        }
    }

    void withScreen(Consumer<Screen> action) {
        onMain(() -> {
            if (screen != null) {
                action.accept(screen);
            }
        });
    }

    void scheduleRebuild(LoadedPlugin plugin) {
        if (plugins.contains(plugin)) {
            rebuildSoon();
        }
    }

    private void rebuildSoon() {
        handler.removeCallbacks(rebuild);
        handler.post(rebuild);
    }

    private void rebuildScreen() {
        if (screen != null) {
            screen.rebuild();
        }
    }

    void onPageAdded(LoadedPlugin plugin, String key) {
        tileStore.addOnce(key);
    }

    void onClockAdded(String key) {
        tileStore.useClockOnce(key);
    }

    public void attach(Screen newScreen) {
        screen = newScreen;
    }

    public void detach(Screen oldScreen) {
        if (screen == oldScreen) {
            screen = null;
        }
    }

    boolean isShown() {
        return screen != null && screen.isShown();
    }

    public boolean isLocked() {
        KeyguardManager keyguard = context.getSystemService(KeyguardManager.class);
        return keyguard != null && keyguard.isKeyguardLocked();
    }

    List<MediaController> mediaSessions() {
        try {
            return context.getSystemService(MediaSessionManager.class).getActiveSessions(new ComponentName(context, CoverNotificationListener.class));
        } catch (SecurityException notEnabled) {
            Log.w(TAG, "Notification access is needed to read media sessions", notEnabled);
            return Collections.emptyList();
        }
    }

    public List<LoadedPlugin> plugins() {
        return Collections.unmodifiableList(plugins);
    }

    public LoadedPlugin owner(String key) {
        for (LoadedPlugin plugin : plugins) {
            if (plugin.pages.containsKey(key) || plugin.clocks.containsKey(key)) {
                return plugin;
            }
        }
        return null;
    }

    public CoverPage page(String key) {
        LoadedPlugin owner = owner(key);
        return owner == null ? null : owner.pages.get(key);
    }

    public CoverClock clock(String key) {
        LoadedPlugin owner = owner(key);
        return owner == null ? null : owner.clocks.get(key);
    }

    List<String> pageKeys() {
        List<String> keys = new ArrayList<>();
        for (LoadedPlugin plugin : plugins) {
            keys.addAll(plugin.pages.keySet());
        }
        return keys;
    }

    public List<String> clockKeys() {
        List<String> keys = new ArrayList<>();
        for (LoadedPlugin plugin : plugins) {
            keys.addAll(plugin.clocks.keySet());
        }
        return keys;
    }

    public void applyStyle() {
        List<CoverStyle> styles = new ArrayList<>();
        for (LoadedPlugin plugin : plugins) {
            if (plugin.style != null) {
                styles.add(plugin.style);
            }
        }
        Style.apply(styles);
    }

    public boolean transform(View page, float offset) {
        for (int index = plugins.size() - 1; index >= 0; index--) {
            LoadedPlugin plugin = plugins.get(index);
            CoverTransition transition = plugin.transition;
            if (transition != null) {
                if (!attempt(plugin, () -> transition.apply(page, offset))) {
                    plugin.transition = null;
                }
                return true;
            }
        }
        return false;
    }

    public View createView(LoadedPlugin plugin, Context window, CoverView source) {
        return create(plugin, window, source::onCreateView);
    }

    public View createPreview(LoadedPlugin plugin, Context window, CoverPage page) {
        return create(plugin, window, page::onCreatePreview);
    }

    public interface Factory<T> {
        T create(Context context);
    }

    public <T> T create(LoadedPlugin plugin, Context window, Factory<T> factory) {
        try {
            T made = factory.create(plugin.windowContext(window));
            if (made == null) {
                throw new IllegalStateException("The plugin returned nothing to show");
            }
            detach(made);
            return made;
        } catch (Throwable failed) {
            fail(plugin.info.packageName, failed);
            return null;
        }
    }

    <T> T skinned(Context window, Skins.Piece<T> piece) {
        for (int index = plugins.size() - 1; index >= 0; index--) {
            LoadedPlugin plugin = plugins.get(index);
            if (plugin.skin == null) {
                continue;
            }
            try {
                T made = piece.make(plugin.skin, plugin.skinContext(window));
                if (made != null) {
                    detach(made);
                    return made;
                }
            } catch (Throwable failed) {
                fail(plugin.info.packageName, failed);
            }
        }
        return null;
    }

    private static void detach(Object made) {
        if (made instanceof View && ((View) made).getParent() != null) {
            ((ViewGroup) ((View) made).getParent()).removeView((View) made);
        }
    }

    public boolean keepsAwake() {
        for (LoadedPlugin plugin : plugins) {
            if (plugin.keepsAwake) {
                return true;
            }
        }
        return false;
    }

    public void onShown() {
        each(CoverPlugin::onCoverShown);
    }

    public void onHidden() {
        each(CoverPlugin::onCoverHidden);
    }

    public void onPageChanged(String key) {
        for (LoadedPlugin plugin : plugins) {
            CoverPage own = plugin.pages.get(key);
            guard(plugin, code -> code.onPageChanged(own != null ? own.id() : key));
        }
    }

    public void onLockState(boolean nowLocked) {
        if (locked == null || locked != nowLocked) {
            locked = nowLocked;
            each(code -> code.onLockChanged(nowLocked));
        }
    }

    private void onBattery(Intent intent) {
        int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        if (level < 0 || scale <= 0) {
            return;
        }
        int percent = level * 100 / scale;
        boolean charging = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
        if (percent != batteryPercent || charging != batteryCharging) {
            batteryPercent = percent;
            batteryCharging = charging;
            each(code -> code.onBatteryChanged(percent, charging));
        }
    }

    public void onNotificationPosted(StatusBarNotification item) {
        each(code -> code.onNotificationPosted(item));
    }

    public void onNotificationRemoved(StatusBarNotification item) {
        each(code -> code.onNotificationRemoved(item));
    }

    public boolean onAlert(StatusBarNotification item) {
        return anyOf(code -> code.onNotificationAlert(item));
    }

    public boolean onKey(KeyEvent event) {
        return anyOf(code -> code.onKey(event));
    }

    public boolean onTouch(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            touchOwner = null;
        }
        if (touchOwner != null) {
            LoadedPlugin owner = touchOwner;
            guard(owner, code -> code.onTouch(event));
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                touchOwner = null;
            }
            return true;
        }
        for (LoadedPlugin plugin : plugins) {
            if (ask(plugin, code -> code.onTouch(event))) {
                touchOwner = action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL ? null : plugin;
                return true;
            }
        }
        return false;
    }
}
