package dev.kotwicha.zflip3.panel;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.ColorStateList;
import android.database.ContentObserver;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;

import dev.kotwicha.zflip3.R;
import dev.kotwicha.zflip3.launcher.CoverRoot;
import dev.kotwicha.zflip3.plugin.Cover;
import dev.kotwicha.zflip3.plugin.CoverBrightness;
import dev.kotwicha.zflip3.plugin.CoverIcon;
import dev.kotwicha.zflip3.plugin.CoverTile;
import dev.kotwicha.zflip3.plugins.LoadedPlugin;
import dev.kotwicha.zflip3.plugins.PluginHost;
import dev.kotwicha.zflip3.plugins.SkinDots;
import dev.kotwicha.zflip3.plugins.Skins;
import dev.kotwicha.zflip3.ui.Motion;
import dev.kotwicha.zflip3.ui.Style;

import java.util.ArrayList;
import java.util.List;

public final class QuickPanel extends FrameLayout {
    public interface Host {
        void onBrightnessLevel(int level, boolean committed);

        void onSystemCommand(String command);
    }

    static final int[] LEVELS = {0, 24, 49, 73, 96, 120};
    public static final int MAX_LEVEL = 120;
    public static final int DEFAULT_LEVEL = 73;

    private static final String TAG = "Flip3Cover";
    private static final int PANEL_RADIUS = 36;
    private static final int PANEL_INSET_BOTTOM = 8;
    private static final int SIDE_MARGIN = 45;
    private static final int TILE_SIZE = 118;
    private static final int TILE_GAP = 34;
    private static final int TILE_PADDING = 17;
    private static final int PAGER_HEIGHT = 188;
    private static final int PAGER_BOTTOM = 22;
    private static final int DOT_SIZE = 4;
    private static final int DOT_GAP = 16;
    private static final int DOTS_HEIGHT = 10;
    private static final int DOTS_BOTTOM = 14;
    private static final int PAGE_TILES = 3;
    private static final float PLUGIN_ICON_FRACTION = 0.2f;
    private static final int COLOR_RIPPLE = 0x33FFFFFF;
    private static final int BAR_TOP = 81;
    private static final int BAR_WIDTH = 422;
    private static final int BAR_HEIGHT = 108;
    private static final int BACK_SIZE = 82;
    private static final int BACK_PADDING = 20;
    private static final int SCRIM_START = Color.rgb(128, 128, 128);
    private static final ArgbEvaluator SCRIM_BLEND = new ArgbEvaluator();

    private final Host host;
    private final AudioManager audio;
    private final CameraManager cameras;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final GradientDrawable panelShape = new GradientDrawable();
    private final FrameLayout pager;
    private final FrameLayout dots;
    private final SkinDots skinnedDots;
    private final List<LinearLayout> pages = new ArrayList<>();
    private final List<PluginTile> pluginTiles = new ArrayList<>();
    private final PluginHost plugins;
    private final FrameLayout brightnessView;
    private final View skinnedBrightness;
    private final BrightnessBar brightnessBar;
    private float level = DEFAULT_LEVEL;
    private final ImageView wifi;
    private final ImageView sound;
    private final ImageView bluetooth;
    private final ImageView airplane;
    private final ImageView flashlight;
    private final int touchSlop;
    private final ContentObserver settingsObserver = new ContentObserver(handler) {
        @Override
        public void onChange(boolean selfChange, Uri uri) {
            refreshToggles();
        }
    };
    private final BroadcastReceiver ringerReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refreshSound();
        }
    };
    private final CameraManager.TorchCallback torchCallback = new CameraManager.TorchCallback() {
        @Override
        public void onTorchModeChanged(String cameraId, boolean enabled) {
            if (cameraId.equals(torchCamera)) {
                torchOn = enabled;
                setTileOn(flashlight, enabled);
            }
        }
    };

    private String torchCamera;
    private boolean torchOn;
    private float pagePosition;
    private float dragStart;
    private float downX;
    private float downY;
    private boolean dragging;
    private boolean ignoring;
    private ValueAnimator pageAnimator;

    private static final class PluginTile {
        final LoadedPlugin owner;
        final CoverTile tile;
        final ImageView view;

        PluginTile(LoadedPlugin owner, CoverTile tile, ImageView view) {
            this.owner = owner;
            this.tile = tile;
            this.view = view;
        }
    }

    public QuickPanel(Context context, Host host, PluginHost plugins) {
        super(context);
        this.host = host;
        this.plugins = plugins;
        audio = context.getSystemService(AudioManager.class);
        cameras = context.getSystemService(CameraManager.class);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();

        panelShape.setCornerRadii(new float[] {0, 0, 0, 0, PANEL_RADIUS, PANEL_RADIUS, PANEL_RADIUS, PANEL_RADIUS});
        panelShape.setColor(Style.panel());
        Drawable skinnedBackground = Skins.make(context, (skin, window) -> skin.pageBackground(window, Cover.PANEL));
        setBackground(skinnedBackground != null ? skinnedBackground : new InsetDrawable(panelShape, 0, 0, 0, PANEL_INSET_BOTTOM));

        pager = new FrameLayout(context);
        LayoutParams pagerParams = new LayoutParams(LayoutParams.MATCH_PARENT, PAGER_HEIGHT, Gravity.CENTER);
        pagerParams.bottomMargin = PAGER_BOTTOM;
        addView(pager, pagerParams);

        wifi = addTile(CoverIcon.WIFI, this::toggleWifi);
        sound = addTile(CoverIcon.SOUND, this::cycleRinger);
        bluetooth = addTile(CoverIcon.BLUETOOTH, this::toggleBluetooth);
        airplane = addTile(CoverIcon.AIRPLANE, this::toggleAirplane);
        flashlight = addTile(CoverIcon.FLASHLIGHT, this::toggleTorch);
        addTile(CoverIcon.BRIGHTNESS, this::showBrightness);
        addPluginTiles();

        dots = new FrameLayout(context);
        skinnedDots = SkinDots.create(context, pages.size());
        if (skinnedDots != null) {
            dots.addView(skinnedDots, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
            LayoutParams dotsParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
            dotsParams.bottomMargin = DOTS_BOTTOM;
            addView(dots, dotsParams);
        } else {
            addStockDots(context);
        }

        brightnessView = new FrameLayout(context);
        brightnessView.setVisibility(GONE);
        brightnessBar = new BrightnessBar(context);
        LayoutParams barParams = new LayoutParams(BAR_WIDTH, BAR_HEIGHT);
        barParams.leftMargin = SIDE_MARGIN;
        barParams.topMargin = BAR_TOP;
        brightnessView.addView(brightnessBar, barParams);
        ImageView back = new ImageView(context);
        back.setImageResource(R.drawable.ic_back);
        back.setPadding(BACK_PADDING, BACK_PADDING, BACK_PADDING, BACK_PADDING);
        back.setOnClickListener(view -> hideBrightness());
        brightnessView.addView(back, new LayoutParams(BACK_SIZE, BACK_SIZE));
        skinnedBrightness = Skins.make(context, (skin, window) -> skin.brightness(window, new Brightness()));
        if (skinnedBrightness != null) {
            brightnessView.removeAllViews();
            brightnessView.addView(skinnedBrightness, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        }
        addView(brightnessView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        findTorchCamera();
        updateDots();
    }

    private void addStockDots(Context context) {
        int dotSize = Style.dotSize(DOT_SIZE);
        for (int index = 0; index < pages.size(); index++) {
            LayoutParams dotParams = new LayoutParams(dotSize, dotSize, Gravity.CENTER_VERTICAL);
            dotParams.leftMargin = DOT_GAP * index;
            dots.addView(dot(context), dotParams);
        }
        LayoutParams dotsParams = new LayoutParams(DOT_GAP * (pages.size() - 1) + dotSize, DOTS_HEIGHT + (dotSize - DOT_SIZE) / 2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        dotsParams.bottomMargin = DOTS_BOTTOM;
        addView(dots, dotsParams);
    }

    private final class Brightness implements CoverBrightness {
        @Override
        public float level() {
            return level / MAX_LEVEL;
        }

        @Override
        public void set(float value, boolean done) {
            level = Motion.clamp(value) * MAX_LEVEL;
            host.onBrightnessLevel(Math.round(level), done);
        }

        @Override
        public void close() {
            hideBrightness();
        }
    }

    private void addPluginTiles() {
        for (LoadedPlugin plugin : plugins.plugins()) {
            for (CoverTile tile : plugin.tiles) {
                ImageView view = addTile(null, () -> {
                    plugins.attempt(plugin, tile::onClick);
                    refreshPluginTiles();
                });
                view.setContentDescription(tile.label());
                view.setOnLongClickListener(pressed -> {
                    boolean[] handled = new boolean[1];
                    plugins.attempt(plugin, () -> handled[0] = tile.onLongClick());
                    refreshPluginTiles();
                    return handled[0];
                });
                pluginTiles.add(new PluginTile(plugin, tile, view));
            }
        }
        refreshPluginTiles();
    }

    public void refreshPluginTiles() {
        for (PluginTile entry : pluginTiles) {
            Drawable icon = plugins.create(entry.owner, getContext(), entry.tile::onCreateIcon);
            plugins.attempt(entry.owner, () -> {
                boolean on = entry.tile.isOn();
                Drawable look = Skins.make(getContext(), (skin, window) -> skin.tile(window, null, icon, on));
                if (look != null) {
                    showSkinnedTile(entry.view, look);
                    return;
                }
                entry.view.setImageTintList(entry.tile.tintIcon() ? ColorStateList.valueOf(Color.WHITE) : null);
                setTileOn(entry.view, on);
                entry.view.setImageDrawable(icon == null ? null : new InsetDrawable(icon, PLUGIN_ICON_FRACTION));
            });
        }
    }

    private static LinearLayout tileRow(Context context) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        return row;
    }

    private View dot(Context context) {
        View view = new View(context);
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.OVAL);
        shape.setColor(Color.WHITE);
        view.setBackground(shape);
        return view;
    }

    private LinearLayout openRow() {
        LinearLayout last = pages.isEmpty() ? null : pages.get(pages.size() - 1);
        if (last != null && last.getChildCount() < PAGE_TILES) {
            return last;
        }
        LinearLayout row = tileRow(getContext());
        pages.add(row);
        pager.addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        return row;
    }

    private ImageView addTile(CoverIcon icon, Runnable action) {
        LinearLayout row = openRow();
        ImageView tile = new ImageView(getContext());
        tile.setImageResource(icon == null ? 0 : stockIcon(icon));
        tile.setTag(icon);
        tile.setImageTintList(ColorStateList.valueOf(Color.WHITE));
        tile.setScaleType(ImageView.ScaleType.FIT_CENTER);
        tile.setPadding(TILE_PADDING, TILE_PADDING, TILE_PADDING, TILE_PADDING);
        tile.setOnClickListener(view -> action.run());
        tile.setClickable(true);
        setTileOn(tile, false);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(TILE_SIZE, TILE_SIZE);
        if (row.getChildCount() > 0) {
            params.leftMargin = TILE_GAP;
        }
        row.addView(tile, params);
        return tile;
    }

    private static int stockIcon(CoverIcon icon) {
        return switch (icon) {
            case WIFI -> R.drawable.ic_tile_wifi;
            case SOUND -> R.drawable.ic_tile_sound;
            case VIBRATE -> R.drawable.ic_tile_vibrate;
            case MUTE -> R.drawable.ic_tile_mute;
            case BLUETOOTH -> R.drawable.ic_tile_bluetooth;
            case AIRPLANE -> R.drawable.ic_tile_airplane;
            case FLASHLIGHT -> R.drawable.ic_tile_flashlight;
            default -> R.drawable.ic_tile_brightness;
        };
    }

    private static void showSkinnedTile(ImageView tile, Drawable look) {
        tile.setImageDrawable(null);
        tile.setBackground(look);
    }

    private void setTileOn(ImageView tile, boolean on) {
        CoverIcon icon = (CoverIcon) tile.getTag();
        Drawable look = icon == null ? null : Skins.make(getContext(), (skin, window) -> skin.tile(window, icon, null, on));
        if (look != null) {
            showSkinnedTile(tile, look);
            return;
        }
        Drawable ripple = new RippleDrawable(ColorStateList.valueOf(Style.ripple(COLOR_RIPPLE)), Style.circle(on ? Style.tileOn() : Style.tileOff()), null);
        tile.setBackground(ripple);
    }

    public void setRevealFraction(float fraction) {
        float eased = Motion.SCRIM.getInterpolation(Motion.clamp(fraction));
        panelShape.setColor((int) SCRIM_BLEND.evaluate(eased, SCRIM_START, Style.panel()));
    }

    public void setBrightnessLevel(int value) {
        level = value;
        brightnessBar.setLevel(value);
        if (skinnedBrightness != null) {
            skinnedBrightness.invalidate();
        }
    }

    public void reset() {
        hideBrightness();
        setPagePosition(0f);
    }

    public boolean closeSubView() {
        if (brightnessView.getVisibility() == VISIBLE) {
            hideBrightness();
            return true;
        }
        return false;
    }

    private void showBrightness() {
        pager.setVisibility(GONE);
        dots.setVisibility(GONE);
        brightnessView.setVisibility(VISIBLE);
    }

    private void hideBrightness() {
        brightnessView.setVisibility(GONE);
        pager.setVisibility(VISIBLE);
        dots.setVisibility(VISIBLE);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Context context = getContext();
        context.getContentResolver().registerContentObserver(Settings.Global.getUriFor(Settings.Global.WIFI_ON), false, settingsObserver);
        context.getContentResolver().registerContentObserver(Settings.Global.getUriFor(Settings.Global.BLUETOOTH_ON), false, settingsObserver);
        context.getContentResolver().registerContentObserver(Settings.Global.getUriFor(Settings.Global.AIRPLANE_MODE_ON), false, settingsObserver);
        context.registerReceiver(ringerReceiver, new IntentFilter(AudioManager.RINGER_MODE_CHANGED_ACTION));
        if (torchCamera != null) {
            cameras.registerTorchCallback(torchCallback, handler);
        }
        refreshToggles();
        refreshSound();
    }

    @Override
    protected void onDetachedFromWindow() {
        Context context = getContext();
        context.getContentResolver().unregisterContentObserver(settingsObserver);
        context.unregisterReceiver(ringerReceiver);
        if (torchCamera != null) {
            cameras.unregisterTorchCallback(torchCallback);
        }
        super.onDetachedFromWindow();
    }

    private boolean globalOn(String key) {
        return Settings.Global.getInt(getContext().getContentResolver(), key, 0) != 0;
    }

    private void refreshToggles() {
        setTileOn(wifi, globalOn(Settings.Global.WIFI_ON));
        setTileOn(bluetooth, globalOn(Settings.Global.BLUETOOTH_ON));
        setTileOn(airplane, globalOn(Settings.Global.AIRPLANE_MODE_ON));
    }

    private void refreshSound() {
        int mode = audio.getRingerMode();
        CoverIcon icon = mode == AudioManager.RINGER_MODE_VIBRATE ? CoverIcon.VIBRATE
            : mode == AudioManager.RINGER_MODE_SILENT ? CoverIcon.MUTE : CoverIcon.SOUND;
        sound.setTag(icon);
        sound.setImageResource(stockIcon(icon));
        setTileOn(sound, mode == AudioManager.RINGER_MODE_NORMAL || mode == AudioManager.RINGER_MODE_VIBRATE);
    }

    private void toggleWifi() {
        host.onSystemCommand(globalOn(Settings.Global.WIFI_ON) ? "wifi_off" : "wifi_on");
    }

    private void toggleBluetooth() {
        host.onSystemCommand(globalOn(Settings.Global.BLUETOOTH_ON) ? "bluetooth_off" : "bluetooth_on");
    }

    private void toggleAirplane() {
        host.onSystemCommand(globalOn(Settings.Global.AIRPLANE_MODE_ON) ? "airplane_off" : "airplane_on");
    }

    private void cycleRinger() {
        int mode = audio.getRingerMode();
        int next = mode == AudioManager.RINGER_MODE_NORMAL ? AudioManager.RINGER_MODE_VIBRATE
            : mode == AudioManager.RINGER_MODE_VIBRATE ? AudioManager.RINGER_MODE_SILENT
            : AudioManager.RINGER_MODE_NORMAL;
        try {
            audio.setRingerMode(next);
        } catch (SecurityException noPolicyAccess) {
            Log.e(TAG, "Ringer change needs Do Not Disturb access", noPolicyAccess);
        }
        refreshSound();
    }

    private void findTorchCamera() {
        try {
            for (String id : cameras.getCameraIdList()) {
                Boolean hasFlash = cameras.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (Boolean.TRUE.equals(hasFlash)) {
                    torchCamera = id;
                    return;
                }
            }
        } catch (CameraAccessException | RuntimeException unavailable) {
            Log.e(TAG, "Could not find a flash", unavailable);
        }
    }

    private void toggleTorch() {
        if (torchCamera == null) {
            return;
        }
        try {
            cameras.setTorchMode(torchCamera, !torchOn);
        } catch (CameraAccessException | RuntimeException failed) {
            Log.e(TAG, "Could not switch the flashlight", failed);
        }
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        applyPagePosition();
    }

    private void setPagePosition(float position) {
        pagePosition = Math.max(0f, Math.min(pages.size() - 1f, position));
        applyPagePosition();
    }

    private void applyPagePosition() {
        int width = getWidth();
        for (int index = 0; index < pages.size(); index++) {
            pages.get(index).setTranslationX((index - pagePosition) * width);
        }
        updateDots();
    }

    private void updateDots() {
        int selected = Math.round(pagePosition);
        if (skinnedDots != null) {
            skinnedDots.select(selected);
            return;
        }
        for (int index = 0; index < dots.getChildCount(); index++) {
            if (!Style.selectDot(dots.getChildAt(index), index == selected)) {
                dots.getChildAt(index).setAlpha(index == selected ? 1f : 0.5f);
            }
        }
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        if (brightnessView.getVisibility() == VISIBLE) {
            return false;
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                begin(event);
                return false;
            case MotionEvent.ACTION_MOVE:
                return lockDirection(event);
            default:
                return dragging;
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                begin(event);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!dragging) {
                    lockDirection(event);
                }
                if (dragging) {
                    setPagePosition(dragStart - (event.getX() - downX) / Math.max(1, getWidth()));
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (dragging) {
                    settlePage();
                }
                dragging = false;
                return true;
            default:
                return true;
        }
    }

    private void begin(MotionEvent event) {
        if (pageAnimator != null) {
            pageAnimator.cancel();
        }
        downX = event.getX();
        downY = event.getY();
        dragStart = pagePosition;
        dragging = false;
        ignoring = false;
    }

    private boolean lockDirection(MotionEvent event) {
        if (dragging || ignoring) {
            return dragging;
        }
        float dx = Math.abs(event.getX() - downX);
        float dy = Math.abs(event.getY() - downY);
        if (Math.max(dx, dy) > touchSlop) {
            if (dx > dy) {
                dragging = true;
                getParent().requestDisallowInterceptTouchEvent(true);
            } else {
                ignoring = true;
            }
        }
        return dragging;
    }

    private void settlePage() {
        float moved = pagePosition - dragStart;
        float target = Math.round(pagePosition);
        if (Math.abs(moved) * getWidth() < CoverRoot.COMMIT_DISTANCE) {
            target = Math.round(dragStart);
        } else if (dragStart == Math.round(dragStart)) {
            target = dragStart + Math.signum(moved);
        }
        target = Math.max(0f, Math.min(pages.size() - 1f, target));
        pageAnimator = ValueAnimator.ofFloat(pagePosition, target);
        pageAnimator.setDuration(Motion.PAGE_MS);
        pageAnimator.setInterpolator(Motion.PAGE);
        pageAnimator.addUpdateListener(animation -> setPagePosition((float) animation.getAnimatedValue()));
        pageAnimator.start();
    }

    private final class BrightnessBar extends View {
        private static final float RADIUS = 24f;
        private static final int ICON_MARGIN = 20;
        private static final int ICON_SIZE = 74;
        private static final int TRACK = 0x26FFFFFF;
        private static final int ICON_TINT = 0xFF252525;

        private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint outline = Style.outline();
        private final RectF rect = new RectF();
        private final Path clip = new Path();
        private final Drawable icon;
        private float level = DEFAULT_LEVEL;
        private float touchDownX;
        private float touchDownY;
        private boolean tracking;
        private ValueAnimator snap;

        BrightnessBar(Context context) {
            super(context);
            track.setColor(Style.barTrack(TRACK));
            fill.setColor(Style.barFill());
            icon = context.getDrawable(R.drawable.ic_tile_brightness).mutate();
            icon.setTint(ICON_TINT);
        }

        void setLevel(int value) {
            level = value;
            invalidate();
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            clip.reset();
            rect.set(0, 0, w, h);
            clip.addRoundRect(rect, RADIUS, RADIUS, Path.Direction.CW);
            int top = (h - ICON_SIZE) / 2;
            icon.setBounds(ICON_MARGIN, top, ICON_MARGIN + ICON_SIZE, top + ICON_SIZE);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            int floor = ICON_MARGIN * 2 + ICON_SIZE;
            canvas.save();
            canvas.clipPath(clip);
            canvas.drawRect(0, 0, w, h, track);
            canvas.drawRect(0, 0, floor + (w - floor) * (level / MAX_LEVEL), h, fill);
            canvas.restore();
            if (outline != null) {
                float inset = outline.getStrokeWidth() / 2f;
                canvas.drawRoundRect(inset, inset, w - inset, h - inset, RADIUS - inset, RADIUS - inset, outline);
            }
            icon.draw(canvas);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    if (snap != null) {
                        snap.cancel();
                    }
                    touchDownX = event.getX();
                    touchDownY = event.getY();
                    tracking = false;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float dx = Math.abs(event.getX() - touchDownX);
                    float dy = Math.abs(event.getY() - touchDownY);
                    if (!tracking && dx > dy && dx > touchSlop) {
                        tracking = true;
                        getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    if (tracking) {
                        int floor = ICON_MARGIN * 2 + ICON_SIZE;
                        level = Motion.clamp((event.getX() - floor) / Math.max(1, getWidth() - floor)) * MAX_LEVEL;
                        invalidate();
                        host.onBrightnessLevel(Math.round(level), false);
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    if (tracking) {
                        snapToNearest();
                    }
                    tracking = false;
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    tracking = false;
                    return true;
                default:
                    return true;
            }
        }

        private void snapToNearest() {
            int nearest = LEVELS[0];
            for (int candidate : LEVELS) {
                if (Math.abs(candidate - level) < Math.abs(nearest - level)) {
                    nearest = candidate;
                }
            }
            int finalLevel = nearest;
            host.onBrightnessLevel(finalLevel, true);
            snap = ValueAnimator.ofFloat(level, finalLevel);
            snap.setDuration(150);
            snap.setInterpolator(Motion.PAGE);
            snap.addUpdateListener(animation -> {
                level = (float) animation.getAnimatedValue();
                invalidate();
            });
            snap.start();
        }
    }
}
