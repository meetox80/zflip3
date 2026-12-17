package dev.kotwicha.zflip3.launcher;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.service.notification.StatusBarNotification;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Display;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.window.OnBackInvokedDispatcher;

import dev.kotwicha.zflip3.daemon.CoverCommands;
import dev.kotwicha.zflip3.notifications.CoverNotificationListener;
import dev.kotwicha.zflip3.panel.QuickPanel;
import dev.kotwicha.zflip3.plugin.CoverIcon;
import dev.kotwicha.zflip3.plugins.PluginHost;

public final class CoverActivity extends Activity implements QuickPanel.Host, CoverRoot.KeyHandler, CoverNotificationListener.AlertTarget, PluginHost.Screen {
    private static final String TAG = "Flip3Cover";
    private static final int PANEL_LONG = 512;
    private static final int PANEL_SHORT = 260;
    private static final String PREFS = "cover";
    private static final String KEY_LEVEL = "brightness_level";
    private static final int BACKLIGHT_MAX = 510;
    private static final int BACKLIGHT_MIN = 6;
    private static final double BACKLIGHT_GAMMA = 1.6;
    private static final long SCREEN_TIMEOUT_MS = 15000;
    private static final long ALERT_MS = 3000;
    private static final long ALERT_SLEEP_MS = 3400;
    private static final long VOLUME_SETTLE_MS = 1000;
    private static final String VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION";
    private static final String EXTRA_VOLUME_STREAM = "android.media.EXTRA_VOLUME_STREAM_TYPE";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable sleepRunnable = this::requestSleep;
    private AudioManager audio;
    private SharedPreferences prefs;
    private CoverRoot root;
    private ScreenFade fade;
    private PluginHost plugins;
    private boolean started;
    private boolean pluginTouch;
    private boolean resumed;
    private boolean glance;
    private long lastVolumeChange;
    private final BroadcastReceiver unlockReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (root == null) {
                return;
            }
            if (root.missedUnlock()) {
                rebuild();
            }
            refreshPrivacy();
        }
    };
    private final BroadcastReceiver volumeReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            int stream = intent.getIntExtra(EXTRA_VOLUME_STREAM, -1);
            boolean shown = stream == AudioManager.STREAM_MUSIC || stream == AudioManager.STREAM_RING || stream == AudioManager.STREAM_VOICE_CALL;
            if (root != null && resumed && shown) {
                lastVolumeChange = SystemClock.elapsedRealtime();
                showVolume(stream);
                armTimeout();
            }
        }
    };

    @Override
    protected void attachBaseContext(Context base) {
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.densityDpi = DisplayMetrics.DENSITY_MEDIUM;
        config.fontScale = 1f;
        super.attachBaseContext(base.createConfigurationContext(config));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (!isOnCoverPanel()) {
            Log.w(TAG, "Refusing to run outside the cover panel");
            finishAndRemoveTask();
            return;
        }
        audio = getSystemService(AudioManager.class);
        prefs = createDeviceProtectedStorageContext().getSharedPreferences(PREFS, MODE_PRIVATE);
        plugins = PluginHost.get(this);
        plugins.attach(this);
        showRoot();
        fade = new ScreenFade(this);
        findViewById(android.R.id.content).setAlpha(0f);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        CoverCommands.write(this, CoverCommands.BRIGHTNESS, String.valueOf(backlightFor(brightnessLevel())));
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, () -> root.handleBack());
        handleVolumeIntent(getIntent());
    }

    private int brightnessLevel() {
        return prefs.getInt(KEY_LEVEL, QuickPanel.DEFAULT_LEVEL);
    }

    private void showRoot() {
        root = new CoverRoot(this, this, plugins);
        root.setKeyHandler(this);
        root.getPanel().setBrightnessLevel(brightnessLevel());
        setContentView(root);
        root.requestFocus();
    }

    private void refreshPrivacy() {
        root.refreshPrivacy();
        plugins.onLockState(plugins.isLocked());
    }

    @Override
    public boolean isShown() {
        return started;
    }

    @Override
    public void rebuild() {
        if (root == null || isFinishing()) {
            return;
        }
        String page = root.currentPage();
        root.setShown(false);
        if (started) {
            root.stopWidgets();
        }
        showRoot();
        if (started) {
            root.startWidgets();
        }
        root.jumpToPage(page);
        root.setShown(started);
        armTimeout();
    }

    @Override
    public void refreshTiles() {
        root.getPanel().refreshPluginTiles();
    }

    @Override
    public void showPage(String key) {
        root.showPage(key);
    }

    @Override
    public void setPanelOpen(boolean open) {
        root.setPanelOpen(open);
    }

    @Override
    public void setBrightness(int percent) {
        int level = Math.round(percent * QuickPanel.MAX_LEVEL / 100f);
        root.getPanel().setBrightnessLevel(level);
        onBrightnessLevel(level, true);
    }

    @Override
    public void updateTimeout() {
        armTimeout();
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        closeIfNotOnCoverPanel();
        armTimeout();
        CoverNotificationListener.setAlertTarget(this);
        if (root != null) {
            refreshPrivacy();
            fade.show();
        }
        StatusBarNotification pending = CoverNotificationListener.takePendingAlert();
        if (pending != null && root != null) {
            root.showAlert(pending, true, ALERT_MS);
            handler.removeCallbacks(sleepRunnable);
            handler.postDelayed(sleepRunnable, ALERT_SLEEP_MS);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleVolumeIntent(intent);
        armTimeout();
    }

    private void handleVolumeIntent(Intent intent) {
        if (root == null || !intent.getBooleanExtra(CoverCommands.EXTRA_SHOW_VOLUME, false)) {
            return;
        }
        if (intent.getBooleanExtra(CoverCommands.EXTRA_VOLUME_WOKE, false)) {
            glance = true;
        }
        if (SystemClock.elapsedRealtime() - lastVolumeChange > VOLUME_SETTLE_MS) {
            showVolume(activeStream());
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (root != null && root.missedUnlock()) {
            rebuild();
        }
        started = true;
        if (root != null) {
            fade.start();
            root.startWidgets();
            plugins.onShown();
            root.setShown(true);
        }
        IntentFilter filter = new IntentFilter(Intent.ACTION_USER_PRESENT);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_USER_UNLOCKED);
        registerReceiver(unlockReceiver, filter);
        registerReceiver(volumeReceiver, new IntentFilter(VOLUME_CHANGED), Context.RECEIVER_NOT_EXPORTED);
    }

    @Override
    protected void onPause() {
        resumed = false;
        glance = false;
        CoverNotificationListener.setAlertTarget(null);
        handler.removeCallbacks(sleepRunnable);
        super.onPause();
    }

    @Override
    protected void onStop() {
        unregisterReceiver(unlockReceiver);
        unregisterReceiver(volumeReceiver);
        started = false;
        if (root != null) {
            fade.stop();
            root.stopWidgets();
            root.setShown(false);
            root.resetToClock();
            plugins.onHidden();
        }
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        if (plugins != null) {
            plugins.detach(this);
        }
        super.onDestroy();
    }

    @Override
    public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        closeIfNotOnCoverPanel();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        glance = false;
        armTimeout();
        if (plugins == null) {
            return super.dispatchTouchEvent(event);
        }
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN && fade.isDark()) {
            return false;
        }
        boolean starting = event.getActionMasked() == MotionEvent.ACTION_DOWN;
        if (starting) {
            pluginTouch = false;
        }
        if (!plugins.onTouch(event)) {
            return pluginTouch || super.dispatchTouchEvent(event);
        }
        if (!pluginTouch && !starting) {
            MotionEvent cancel = MotionEvent.obtain(event);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            super.dispatchTouchEvent(cancel);
            cancel.recycle();
        }
        pluginTouch = true;
        return true;
    }

    private void armTimeout() {
        handler.removeCallbacks(sleepRunnable);
        if (fade != null && fade.canReturn()) {
            fade.show();
        }
        if (resumed && plugins != null && !plugins.keepsAwake()) {
            handler.postDelayed(sleepRunnable, glance ? ALERT_SLEEP_MS : SCREEN_TIMEOUT_MS);
        }
    }

    private void requestSleep() {
        fade.hide(() -> {
            CoverCommands.command(this, "sleep");
            armTimeout();
        });
    }

    @Override
    public void sleep() {
        handler.removeCallbacks(sleepRunnable);
        requestSleep();
    }

    @Override
    public boolean onKey(KeyEvent event) {
        if (plugins.onKey(event)) {
            armTimeout();
            return true;
        }
        int code = event.getKeyCode();
        if (code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN) {
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                adjustVolume(code == KeyEvent.KEYCODE_VOLUME_UP ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER);
                armTimeout();
            }
            return true;
        }
        return false;
    }

    private void adjustVolume(int direction) {
        int stream = activeStream();
        try {
            audio.adjustStreamVolume(stream, direction, 0);
        } catch (SecurityException blockedByDoNotDisturb) {
            Log.i(TAG, "Volume change blocked by Do Not Disturb");
        }
        lastVolumeChange = SystemClock.elapsedRealtime();
        showVolume(stream);
    }

    private void showVolume(int stream) {
        root.showVolume(streamFraction(stream), volumeIcon(stream));
    }

    private CoverIcon volumeIcon(int stream) {
        boolean silent = audio.getStreamVolume(stream) <= audio.getStreamMinVolume(stream);
        if (stream == AudioManager.STREAM_VOICE_CALL) {
            return CoverIcon.CALL;
        }
        if (stream == AudioManager.STREAM_MUSIC) {
            return silent ? CoverIcon.MEDIA_MUTE : CoverIcon.MEDIA;
        }
        int ringer = audio.getRingerMode();
        if (ringer == AudioManager.RINGER_MODE_VIBRATE) {
            return CoverIcon.RINGER_VIBRATE;
        }
        return ringer == AudioManager.RINGER_MODE_SILENT || silent ? CoverIcon.RINGER_MUTE : CoverIcon.RINGER;
    }

    private int activeStream() {
        int mode = audio.getMode();
        if (mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_IN_COMMUNICATION) {
            return AudioManager.STREAM_VOICE_CALL;
        }
        return audio.isMusicActive() ? AudioManager.STREAM_MUSIC : AudioManager.STREAM_RING;
    }

    private float streamFraction(int stream) {
        int min = audio.getStreamMinVolume(stream);
        int max = audio.getStreamMaxVolume(stream);
        if (max <= min) {
            return 0f;
        }
        return (audio.getStreamVolume(stream) - min) / (float) (max - min);
    }

    @Override
    public void onNotificationAlert(StatusBarNotification item) {
        if (root != null) {
            root.showAlert(item, false, ALERT_MS);
            armTimeout();
        }
    }

    @Override
    public void onBrightnessLevel(int level, boolean committed) {
        CoverCommands.write(this, CoverCommands.BRIGHTNESS, String.valueOf(backlightFor(level)));
        if (committed) {
            prefs.edit().putInt(KEY_LEVEL, level).apply();
        }
        armTimeout();
    }

    private static int backlightFor(int level) {
        double fraction = Math.pow(level / (double) QuickPanel.MAX_LEVEL, BACKLIGHT_GAMMA);
        return Math.max(BACKLIGHT_MIN, (int) Math.round(fraction * BACKLIGHT_MAX));
    }

    @Override
    public void onSystemCommand(String command) {
        CoverCommands.command(this, command);
        armTimeout();
    }

    private void closeIfNotOnCoverPanel() {
        if (!isFinishing() && !isOnCoverPanel()) {
            finishAndRemoveTask();
        }
    }

    private boolean isOnCoverPanel() {
        Display display = getDisplay();
        if (display == null) {
            return false;
        }
        Display.Mode mode = display.getMode();
        int width = mode.getPhysicalWidth();
        int height = mode.getPhysicalHeight();
        return Math.max(width, height) == PANEL_LONG && Math.min(width, height) == PANEL_SHORT;
    }
}
