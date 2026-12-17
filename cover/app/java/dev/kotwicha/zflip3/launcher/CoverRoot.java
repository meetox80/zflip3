package dev.kotwicha.zflip3.launcher;

import android.animation.ValueAnimator;
import android.app.KeyguardManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.service.notification.StatusBarNotification;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;

import dev.kotwicha.zflip3.R;
import dev.kotwicha.zflip3.clock.ClockPage;
import dev.kotwicha.zflip3.editor.CoverEditor;
import dev.kotwicha.zflip3.editor.WidgetPicker;
import dev.kotwicha.zflip3.music.MusicPage;
import dev.kotwicha.zflip3.notifications.NotificationAlert;
import dev.kotwicha.zflip3.notifications.NotificationPage;
import dev.kotwicha.zflip3.panel.PillBar;
import dev.kotwicha.zflip3.panel.QuickPanel;
import dev.kotwicha.zflip3.plugin.Cover;
import dev.kotwicha.zflip3.plugin.CoverIcon;
import dev.kotwicha.zflip3.plugin.CoverPage;
import dev.kotwicha.zflip3.plugin.CoverSkin;
import dev.kotwicha.zflip3.plugin.CoverView;
import dev.kotwicha.zflip3.plugins.LoadedPlugin;
import dev.kotwicha.zflip3.plugins.PluginHost;
import dev.kotwicha.zflip3.plugins.SkinDots;
import dev.kotwicha.zflip3.plugins.Skins;
import dev.kotwicha.zflip3.ui.Motion;
import dev.kotwicha.zflip3.ui.SnapMotion;
import dev.kotwicha.zflip3.ui.Style;
import dev.kotwicha.zflip3.widgets.TileStore;
import dev.kotwicha.zflip3.widgets.Tiles;
import dev.kotwicha.zflip3.widgets.WidgetHost;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class CoverRoot extends FrameLayout implements CoverEditor.Listener, WidgetPicker.Listener {
    public interface KeyHandler {
        boolean onKey(KeyEvent event);
    }

    public static final int COMMIT_DISTANCE = 56;

    private static final float FLICK_VELOCITY = 300f;
    private static final float RETURN_VELOCITY = 80f;
    private static final long QUICK_SWIPE_MS = 300;
    private static final float HARD_VELOCITY = 7000f;
    private static final float HARD_STEP = 3500f;
    private static final int HARD_PAGES = 3;
    private static final float FLICK_TRAVEL = 20f;
    private static final float COMMIT_FRACTION = 0.35f;
    private static final float HORIZONTAL_BIAS = 0.75f;
    private static final float CATCH_FRACTION = 0.08f;
    private static final float PANEL_REACH = 0.2f;
    private static final float EDGE_LIMIT = 0.2f;
    private static final float EDGE_RESISTANCE = 0.5f;
    private static final int NOTIFICATION_PAGE = 0;
    private static final int DEFAULT_PAGE = 1;
    private static final int QUICK_PANEL_ZONE = 90;
    private static final float TIMELINE_MS = 300f;
    private static final float CLOCK_MS = 250f;
    private static final float PAGER_DELAY_MS = 50f;
    private static final float CLOCK_MIN_SCALE = 0.9f;
    private static final int INDICATOR_SIZE = 30;
    private static final int INDICATOR_MARGIN = 2;
    private static final int MAX_DOTS = 13;
    private static final float DOT_DIM = 0.3f;
    private static final long DOT_MS = 300;
    private static final long INDICATOR_MOVE_MS = 150;
    private static final long INDICATOR_HOLD_MS = 500;
    private static final int NOTI_CONTAINER_WIDTH = 38;
    private static final int NOTI_CONTAINER_HEIGHT = 44;
    private static final int NOTI_MARGIN_START = -2;
    private static final int NOTI_DOT_SIZE = 18;
    private static final int ONGOING_CONTAINER_WIDTH = 44;
    private static final int ONGOING_CONTAINER_HEIGHT = 46;
    private static final int ONGOING_INNER_SIZE = 40;
    private static final int ONGOING_INNER_PADDING = 2;
    private static final int VOLUME_MARGIN = 12;
    private static final int VOLUME_BOTTOM = 38;
    private static final int VOLUME_HEIGHT = 48;
    private static final long VOLUME_VISIBLE_MS = 1500;
    private static final long VOLUME_FADE_MS = 200;
    private static final int NOTI_DOT_COLOR = 0xFFFF9E00;

    private enum Mode { NONE, HORIZONTAL, VERTICAL, IGNORE, CONSUMED }

    private final PluginHost plugins;
    private final TileStore store;
    private final WidgetHost widgets;
    private final ClockPage clock;
    private final FrameLayout pageHost;
    private final List<View> pages = new ArrayList<>();
    private final List<String> pageKeys = new ArrayList<>();
    private final Map<String, View> tileViews = new HashMap<>();
    private final NotificationPage notificationPage;
    private final View defaultPage;
    private final View addTile;
    private final QuickPanel panel;
    private final View volumeBar;
    private final LinearLayout indicator;
    private final boolean dotsOnTop;
    private final FrameLayout notificationDot;
    private final View unread;
    private final ImageView clockUnread;
    private final FrameLayout musicIndicator;
    private final ImageView musicIcon;
    private final ImageView clockMusic;
    private final FrameLayout overlayHost;
    private final FrameLayout contentHost;
    private final List<Layer> layers = new ArrayList<>();
    private final SnapMotion motion = new SnapMotion();
    private final Choreographer.FrameCallback pageFrame = this::onPageFrame;
    private final int touchSlop;
    private final int flingVelocity;
    private final int longPressTimeout;
    private final Runnable hideVolume = this::fadeOutVolume;
    private final Runnable hideIndicator = this::slideIndicatorAway;
    private final Runnable longPress = this::onLongPress;
    private final Runnable hideAlert = this::dismissAlert;

    private KeyHandler keyHandler;
    private VelocityTracker tracker;
    private ValueAnimator panelAnimator;
    private View editor;
    private View alertView;
    private Mode mode = Mode.NONE;
    private float position = DEFAULT_PAGE;
    private float panelOffset;
    private int anchorPage = DEFAULT_PAGE;
    private float gestureStart;
    private float dragBase;
    private float dragX;
    private float lastX;
    private float startPanel;
    private float downX;
    private float downY;
    private int activePointer;
    private boolean touching;
    private boolean shown;
    private int shownPage = -1;
    private boolean panelAllowed;
    private boolean hasNotifications;
    private boolean musicPlaying;
    private int selectedDot = -1;
    private SkinDots skinnedDots;

    private static final class Layer {
        final LoadedPlugin owner;
        final CoverView source;
        final View view;

        Layer(LoadedPlugin owner, CoverView source, View view) {
            this.owner = owner;
            this.source = source;
            this.view = view;
        }
    }

    CoverRoot(Context context, QuickPanel.Host host, PluginHost plugins) {
        super(context);
        this.plugins = plugins;
        plugins.applyStyle();
        setBackgroundColor(Style.background());
        setFocusable(true);
        setFocusableInTouchMode(true);
        ViewConfiguration config = ViewConfiguration.get(context);
        touchSlop = config.getScaledTouchSlop();
        flingVelocity = config.getScaledMinimumFlingVelocity() * 4;
        longPressTimeout = ViewConfiguration.getLongPressTimeout();
        store = new TileStore(context);
        widgets = new WidgetHost(context);

        for (LoadedPlugin plugin : plugins.plugins()) {
            addLayer(this, plugin, plugin.background);
        }
        clock = new ClockPage(context, plugins, store.clockFace(), store.paletteIndex(store.clockFace()));
        addView(clock, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        pageHost = new FrameLayout(context);
        addView(pageHost, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        notificationPage = new NotificationPage(context, count -> {
            hasNotifications = count > 0;
            updateSideIndicators();
        });
        defaultPage = new View(context);
        addTile = new Tiles.AddTile(context, this::openPicker);

        notificationDot = new FrameLayout(context);
        unread = new View(context);
        GradientDrawable unreadShape = new GradientDrawable();
        unreadShape.setShape(GradientDrawable.OVAL);
        unreadShape.setColor(Style.accent(NOTI_DOT_COLOR));
        unread.setBackground(unreadShape);
        notificationDot.addView(unread, new LayoutParams(NOTI_DOT_SIZE, NOTI_DOT_SIZE, Gravity.CENTER));
        clockUnread = addClockIndicator(notificationDot);
        notificationDot.setOnClickListener(view -> goToPage(NOTIFICATION_PAGE));
        LayoutParams notiParams = new LayoutParams(NOTI_CONTAINER_WIDTH, NOTI_CONTAINER_HEIGHT, Gravity.START | Gravity.CENTER_VERTICAL);
        notiParams.leftMargin = NOTI_MARGIN_START;
        addView(notificationDot, notiParams);

        musicIndicator = new FrameLayout(context);
        musicIcon = new ImageView(context);
        musicIcon.setImageResource(R.drawable.ic_music_indicator);
        musicIcon.setPadding(ONGOING_INNER_PADDING, ONGOING_INNER_PADDING, ONGOING_INNER_PADDING, ONGOING_INNER_PADDING);
        musicIndicator.addView(musicIcon, new LayoutParams(ONGOING_INNER_SIZE, ONGOING_INNER_SIZE, Gravity.CENTER));
        clockMusic = addClockIndicator(musicIndicator);
        musicIndicator.setOnClickListener(view -> {
            int index = pageKeys.indexOf(TileStore.MUSIC);
            if (index >= 0) {
                goToPage(index);
            }
        });
        addView(musicIndicator, new LayoutParams(ONGOING_CONTAINER_WIDTH, ONGOING_CONTAINER_HEIGHT, Gravity.END | Gravity.CENTER_VERTICAL));

        dotsOnTop = Boolean.TRUE.equals(Skins.make(context, (skin, window) -> skin.pageDotsOnTop()));
        indicator = new LinearLayout(context);
        indicator.setOrientation(LinearLayout.HORIZONTAL);
        indicator.setGravity(Gravity.CENTER);
        LayoutParams indicatorParams = new LayoutParams(LayoutParams.MATCH_PARENT, INDICATOR_SIZE, dotsOnTop ? Gravity.TOP : Gravity.BOTTOM);
        indicatorParams.topMargin = INDICATOR_MARGIN;
        indicatorParams.bottomMargin = INDICATOR_MARGIN;
        addView(indicator, indicatorParams);
        indicator.setTranslationY(hiddenIndicator());

        contentHost = new FrameLayout(context);
        List<LoadedPlugin> candidates = plugins.plugins();
        for (int index = candidates.size() - 1; index >= 0 && !hasContent(); index--) {
            addLayer(contentHost, candidates.get(index), candidates.get(index).content);
        }
        addView(contentHost, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        panel = new QuickPanel(context, host, plugins);
        panel.setVisibility(INVISIBLE);
        addView(panel, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        View skinnedVolume = Skins.make(context, CoverSkin::volume);
        volumeBar = skinnedVolume != null ? skinnedVolume : new PillBar(context);
        volumeBar.setAlpha(0f);
        LayoutParams volumeParams = new LayoutParams(LayoutParams.MATCH_PARENT, VOLUME_HEIGHT, Gravity.BOTTOM);
        if (skinnedVolume != null) {
            volumeParams.height = LayoutParams.WRAP_CONTENT;
        } else {
            volumeParams.leftMargin = VOLUME_MARGIN;
            volumeParams.rightMargin = VOLUME_MARGIN;
            volumeParams.bottomMargin = VOLUME_BOTTOM;
        }
        addView(volumeBar, volumeParams);

        for (LoadedPlugin plugin : plugins.plugins()) {
            addLayer(this, plugin, plugin.foreground);
        }
        overlayHost = new FrameLayout(context);
        addView(overlayHost, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        rebuildPages();
        styleSideIndicators();
        updateSideIndicators();
        if (hasContent()) {
            clock.setVisibility(GONE);
            pageHost.setVisibility(GONE);
            indicator.setVisibility(GONE);
        }
    }

    private void addLayer(FrameLayout parent, LoadedPlugin owner, CoverView source) {
        if (source == null) {
            return;
        }
        View view = plugins.createView(owner, getContext(), source);
        if (view != null) {
            parent.addView(view, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
            layers.add(new Layer(owner, source, view));
        }
    }

    private boolean hasContent() {
        return contentHost.getChildCount() > 0;
    }

    void setShown(boolean value) {
        if (shown == value) {
            return;
        }
        shown = value;
        for (Layer layer : layers) {
            plugins.attempt(layer.owner, () -> {
                if (value) {
                    layer.source.onShown(layer.view);
                } else {
                    layer.source.onHidden(layer.view);
                }
            });
        }
        updateShownPage();
    }

    private void updateShownPage() {
        int page = shown && !hasContent() ? Math.max(0, Math.min(pages.size() - 1, Math.round(position))) : -1;
        if (page == shownPage) {
            return;
        }
        int previous = shownPage;
        shownPage = page;
        notifyPage(previous, false);
        notifyPage(page, true);
        if (page >= 0) {
            plugins.onPageChanged(pageKeys.get(page));
        }
    }

    private void notifyPage(int index, boolean visible) {
        if (index < 0 || index >= pages.size()) {
            return;
        }
        if (index == DEFAULT_PAGE) {
            clock.setShown(visible);
            return;
        }
        String key = pageKeys.get(index);
        CoverPage page = plugins.page(key);
        if (page == null) {
            return;
        }
        View view = liveTile(key);
        plugins.attempt(plugins.owner(key), () -> {
            if (visible) {
                page.onShown(view);
            } else {
                page.onHidden(view);
            }
        });
    }

    String currentPage() {
        return pageKeys.get(Math.max(0, Math.min(pages.size() - 1, Math.round(position))));
    }

    void jumpToPage(String key) {
        int index = pageKeys.indexOf(key);
        jumpTo(index >= 0 ? index : DEFAULT_PAGE);
    }

    void showPage(String key) {
        if (!pageKeys.contains(key) || hasContent()) {
            return;
        }
        closeEditor();
        int index = pageKeys.indexOf(key);
        if (index >= 0) {
            goToPage(index);
        }
    }

    void setPanelOpen(boolean open) {
        settlePanel(open ? 1f : 0f);
    }

    public void setKeyHandler(KeyHandler handler) {
        keyHandler = handler;
    }

    public QuickPanel getPanel() {
        return panel;
    }

    public void startWidgets() {
        widgets.startListening();
    }

    public void stopWidgets() {
        widgets.stopListening();
    }

    public boolean missedUnlock() {
        return widgets.missedUnlock();
    }

    public void refreshPrivacy() {
        KeyguardManager keyguard = getContext().getSystemService(KeyguardManager.class);
        boolean locked = keyguard != null && keyguard.isKeyguardLocked();
        for (View tile : tileViews.values()) {
            if (tile instanceof Tiles.SecureFrame) {
                ((Tiles.SecureFrame) tile).setLocked(locked);
            }
        }
        notificationPage.onNotificationsChanged();
    }

    public boolean handleBack() {
        if (editor instanceof WidgetPicker && ((WidgetPicker) editor).handleBack()) {
            return true;
        }
        if (editor != null) {
            closeEditor();
            return true;
        }
        if (notificationPage.closeDetail()) {
            return true;
        }
        if (panelOffset > 0f) {
            if (!panel.closeSubView()) {
                settlePanel(0f);
            }
            return true;
        }
        if (Math.round(position) != DEFAULT_PAGE) {
            goToPage(DEFAULT_PAGE);
            return true;
        }
        return false;
    }

    public void resetToClock() {
        if (panelAnimator != null) {
            panelAnimator.cancel();
        }
        closeEditor();
        dismissAlert();
        notificationPage.closeDetail();
        panel.reset();
        applyPanel(0f);
        jumpTo(DEFAULT_PAGE);
    }

    private void jumpTo(int page) {
        motion.stop();
        anchorPage = page;
        applyPosition(page);
        updateShownPage();
    }

    void showPageForPreview(float page, float panelValue) {
        motion.stop();
        applyPosition(page);
        applyPanel(panelValue);
    }

    public void showVolume(float fraction, CoverIcon icon) {
        if (volumeBar instanceof PillBar) {
            ((PillBar) volumeBar).setIcon(icon);
            ((PillBar) volumeBar).setValue(fraction);
        } else {
            Skins.make(getContext(), (skin, window) -> {
                skin.onVolumeChanged(volumeBar, icon, fraction);
                return null;
            });
        }
        volumeBar.animate().cancel();
        volumeBar.setAlpha(1f);
        removeCallbacks(hideVolume);
        postDelayed(hideVolume, VOLUME_VISIBLE_MS);
    }

    private void fadeOutVolume() {
        volumeBar.animate().alpha(0f).setDuration(VOLUME_FADE_MS).start();
    }

    public void showAlert(StatusBarNotification item, boolean full, long durationMs) {
        dismissAlert();
        alertView = full
            ? NotificationAlert.full(getContext(), item, () -> openAlert(item))
            : NotificationAlert.top(getContext(), item, () -> openAlert(item));
        overlayHost.addView(alertView);
        if (!full) {
            NotificationAlert.slideIn(alertView);
        }
        postDelayed(hideAlert, durationMs);
    }

    private void openAlert(StatusBarNotification item) {
        dismissAlert();
        resetEditorOnly();
        goToPage(NOTIFICATION_PAGE);
        notificationPage.showDetail(item);
    }

    private void dismissAlert() {
        removeCallbacks(hideAlert);
        if (alertView != null) {
            overlayHost.removeView(alertView);
            alertView = null;
        }
    }

    private void resetEditorOnly() {
        closeEditor();
        if (panelOffset > 0f) {
            applyPanel(0f);
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (keyHandler != null && keyHandler.onKey(event)) {
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    private View createTile(String key, boolean live) {
        Context context = getContext();
        switch (key) {
            case TileStore.MUSIC:
                return new MusicPage(context, live ? playing -> {
                    musicPlaying = playing;
                    updateSideIndicators();
                } : playing -> { });
            case TileStore.ALARM:
                return new Tiles.AlarmTile(context);
            case TileStore.SCHEDULE:
                return live ? new Tiles.SecureFrame(context, new Tiles.ScheduleTile(context), tileLabel(key)) : new Tiles.ScheduleTile(context);
            default:
                if (TileStore.isPlugin(key)) {
                    return createPluginTile(key, live);
                }
                if (!TileStore.isWidget(key)) {
                    return null;
                }
                View view = widgets.createView(context, TileStore.widgetId(key));
                return view == null ? null : new Tiles.SecureFrame(context, view, tileLabel(key));
        }
    }

    private View createPluginTile(String key, boolean live) {
        LoadedPlugin owner = plugins.owner(key);
        CoverPage page = plugins.page(key);
        if (page == null) {
            return null;
        }
        View view = live ? plugins.createView(owner, getContext(), page) : plugins.createPreview(owner, getContext(), page);
        if (view == null || !live || !page.hideWhenLocked()) {
            return view;
        }
        return new Tiles.SecureFrame(getContext(), view, page.label());
    }

    private void rebuildPages() {
        motion.stop();
        notifyPage(shownPage, false);
        shownPage = -1;
        pageHost.removeAllViews();
        pages.clear();
        pageKeys.clear();
        pages.add(notificationPage);
        pageKeys.add("notifications");
        pages.add(defaultPage);
        pageKeys.add("clock");
        List<String> enabled = store.enabledTiles();
        tileViews.keySet().retainAll(enabled);
        for (String key : enabled) {
            View tile = tileViews.get(key);
            if (tile == null) {
                tile = createTile(key, true);
                if (tile == null) {
                    continue;
                }
                tileViews.put(key, tile);
            }
            pages.add(tile);
            pageKeys.add(key);
        }
        if (!enabled.contains(TileStore.MUSIC)) {
            musicPlaying = false;
        }
        pages.add(addTile);
        pageKeys.add("add");
        for (View page : pages) {
            pageHost.addView(page, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        }
        rebuildDots();
        refreshPrivacy();
        jumpTo(Math.max(0, Math.min(pages.size() - 1, Math.round(position))));
        updateSideIndicators();
    }

    private void rebuildDots() {
        indicator.removeAllViews();
        selectedDot = -1;
        skinnedDots = pages.size() > MAX_DOTS ? null : SkinDots.create(getContext(), dotIds());
        if (skinnedDots != null) {
            indicator.addView(skinnedDots);
            updateDots();
            return;
        }
        int count = Math.min(pages.size(), MAX_DOTS);
        for (int index = 0; index < count; index++) {
            ImageView dot = new ImageView(getContext());
            dot.setImageResource(index == NOTIFICATION_PAGE ? R.drawable.page_notification_selected
                : index == DEFAULT_PAGE ? R.drawable.page_home_selected : R.drawable.page_dot_selected);
            dot.setAlpha(DOT_DIM);
            indicator.addView(dot, new LinearLayout.LayoutParams(INDICATOR_SIZE, INDICATOR_SIZE));
        }
        updateDots();
    }

    private List<String> dotIds() {
        List<String> ids = new ArrayList<>(Collections.nCopies(pages.size(), null));
        ids.set(NOTIFICATION_PAGE, Cover.PAGE_NOTIFICATIONS);
        ids.set(DEFAULT_PAGE, Cover.PAGE_CLOCK);
        return ids;
    }

    private void openEditor(CoverEditor.Mode editorMode) {
        if (editor != null) {
            return;
        }
        showEditor(new CoverEditor(getContext(), editorMode, store, widgets, plugins, this));
    }

    private void openPicker() {
        if (editor == null) {
            showEditor(new WidgetPicker(getContext(), store, widgets, plugins, this));
        }
    }

    private void showEditor(View view) {
        dismissAlert();
        editor = view;
        overlayHost.addView(editor, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    private void closeEditor() {
        if (editor == null) {
            return;
        }
        overlayHost.removeView(editor);
        editor = null;
        if (!pageKeys.subList(DEFAULT_PAGE + 1, pageKeys.size() - 1).equals(store.enabledTiles())) {
            rebuildPages();
        }
    }

    @Override
    public void onClockChosen(String face, int palette) {
        store.setClock(face, palette);
        clock.setFace(face);
        clock.setPaletteIndex(palette);
        styleSideIndicators();
        closeEditor();
        jumpTo(DEFAULT_PAGE);
    }

    @Override
    public void onTilesEdited(List<String> tiles, String focusKey) {
        store.setEnabledTiles(tiles);
        closeEditor();
        int index = focusKey == null ? -1 : pageKeys.indexOf(focusKey);
        jumpTo(index >= 0 ? index : DEFAULT_PAGE);
    }

    @Override
    public void onTileAdded(String key) {
        List<String> tiles = store.enabledTiles();
        tiles.add(key);
        onTilesEdited(tiles, key);
    }

    @Override
    public void onEditorClosed() {
        closeEditor();
    }

    @Override
    public View createTilePreview(String key) {
        return createTile(key, false);
    }

    @Override
    public View liveTile(String key) {
        View tile = tileViews.get(key);
        return tile instanceof Tiles.SecureFrame ? ((Tiles.SecureFrame) tile).getChildAt(0) : tile;
    }

    @Override
    public CharSequence tileLabel(String key) {
        switch (key) {
            case TileStore.MUSIC:
                return "Music";
            case TileStore.ALARM:
                return "Next alarm";
            case TileStore.SCHEDULE:
                return "Today's schedule";
            default:
                CoverPage page = plugins.page(key);
                if (page != null) {
                    return page.label();
                }
                AppWidgetProviderInfo info = TileStore.isWidget(key) ? widgets.info(TileStore.widgetId(key)) : null;
                return info == null ? "" : widgets.label(info);
        }
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        applyPosition(position);
        applyPanel(panelOffset);
    }

    @Override
    public void requestDisallowInterceptTouchEvent(boolean disallow) {
        if (disallow) {
            removeCallbacks(longPress);
        }
        super.requestDisallowInterceptTouchEvent(disallow);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        if (editor != null) {
            return interceptHeldTouch(event);
        }
        track(event);
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            return motion.isRunning() && Math.abs(position - anchorPage) > CATCH_FRACTION;
        }
        return mode == Mode.HORIZONTAL || mode == Mode.VERTICAL || mode == Mode.CONSUMED;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (editor == null) {
            track(event);
        } else {
            interceptHeldTouch(event);
        }
        return true;
    }

    private boolean interceptHeldTouch(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            mode = Mode.NONE;
        }
        boolean held = mode == Mode.CONSUMED;
        if (held && (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL)) {
            endGesture();
        }
        return held;
    }

    private void begin(MotionEvent event) {
        if (panelAnimator != null) {
            panelAnimator.cancel();
        }
        activePointer = event.getPointerId(0);
        downX = event.getX();
        downY = event.getY();
        lastX = downX;
        startPanel = panelOffset;
        mode = Mode.NONE;
        touching = true;
        boolean atDefault = anchorPage == DEFAULT_PAGE && Math.abs(position - DEFAULT_PAGE) < PANEL_REACH;
        panelAllowed = panelOffset > 0f || (atDefault && !hasContent() && downY < QUICK_PANEL_ZONE);
        recycleTracker();
        tracker = VelocityTracker.obtain();
        tracker.addMovement(event);
        removeCallbacks(longPress);
        postDelayed(longPress, longPressTimeout);
        showNeighbours();
    }

    private void onLongPress() {
        if (mode != Mode.NONE || panelOffset > 0f || hasContent() || motion.isRunning()) {
            return;
        }
        int page = Math.round(position);
        String key = pageKeys.get(page);
        if (page == DEFAULT_PAGE) {
            mode = Mode.CONSUMED;
            openEditor(CoverEditor.Mode.CLOCK);
        } else if (page > DEFAULT_PAGE && !"add".equals(key) && widgets.isReady()) {
            mode = Mode.CONSUMED;
            openEditor(CoverEditor.Mode.WIDGET_ENABLED);
            ((CoverEditor) editor).focusKey(key);
        }
    }

    private int activeIndex(MotionEvent event) {
        return Math.max(0, event.findPointerIndex(activePointer));
    }

    private void track(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            begin(event);
            return;
        }
        if (!touching) {
            return;
        }
        if (tracker != null) {
            tracker.addMovement(event);
        }
        switch (action) {
            case MotionEvent.ACTION_POINTER_DOWN:
                if (mode == Mode.NONE || mode == Mode.HORIZONTAL) {
                    follow(event, event.getActionIndex());
                }
                break;
            case MotionEvent.ACTION_POINTER_UP:
                if (event.getPointerId(event.getActionIndex()) == activePointer) {
                    follow(event, event.getActionIndex() == 0 ? 1 : 0);
                }
                break;
            case MotionEvent.ACTION_MOVE:
                move(event.getX(activeIndex(event)), event.getY(activeIndex(event)));
                break;
            case MotionEvent.ACTION_UP:
                finishGesture(event);
                endGesture();
                break;
            case MotionEvent.ACTION_CANCEL:
                if (mode == Mode.HORIZONTAL) {
                    settlePage(nearestPage(), 0f, event.getEventTimeNanos());
                } else if (mode == Mode.VERTICAL) {
                    settlePanel(panelOffset >= 0.5f ? 1f : 0f);
                } else {
                    settleInterrupted();
                }
                endGesture();
                break;
            default:
                break;
        }
    }

    private void follow(MotionEvent event, int index) {
        activePointer = event.getPointerId(index);
        lastX = event.getX(index);
        if (mode == Mode.HORIZONTAL) {
            grab(lastX);
        } else {
            downX = lastX;
            downY = event.getY(index);
            if (mode == Mode.VERTICAL) {
                startPanel = panelOffset;
            }
        }
    }

    private void grab(float x) {
        dragBase = unresist(position);
        dragX = x;
    }

    private void move(float x, float y) {
        if (mode == Mode.NONE) {
            lockDirection(x, y);
        }
        if (mode == Mode.HORIZONTAL) {
            applyPosition(resist(dragBase - (x - dragX) / Math.max(1, getWidth())));
            updateShownPage();
        } else if (mode == Mode.VERTICAL) {
            applyPanel(Motion.clamp(startPanel + (y - downY) / Math.max(1, getHeight())));
        }
        lastX = x;
    }

    private void lockDirection(float x, float y) {
        float dx = x - downX;
        float dy = y - downY;
        float across = Math.abs(dx);
        float along = Math.abs(dy);
        if (Math.max(across, along) <= touchSlop) {
            return;
        }
        removeCallbacks(longPress);
        if (panelOffset > 0f || hasContent()) {
            boolean closing = panelOffset == 1f && dy < 0f && along >= across;
            mode = closing ? Mode.VERTICAL : Mode.IGNORE;
        } else if (panelAllowed && dy > touchSlop && along >= across) {
            mode = Mode.VERTICAL;
        } else if (across > touchSlop && across > along * HORIZONTAL_BIAS) {
            boolean onCard = Math.round(position) == NOTIFICATION_PAGE && dx > 0 && notificationPage.isCardAt(downX, downY);
            mode = onCard ? Mode.IGNORE : Mode.HORIZONTAL;
            if (mode == Mode.HORIZONTAL) {
                motion.stop();
                gestureStart = position;
                grab(dx > 0f ? Math.max(downX + touchSlop, lastX) : Math.min(downX - touchSlop, lastX));
                showIndicator();
            }
        }
        if (mode == Mode.HORIZONTAL || mode == Mode.VERTICAL) {
            getParent().requestDisallowInterceptTouchEvent(true);
        }
    }

    private float lastPage() {
        return pages.size() - 1f;
    }

    private static float stretch(float beyond) {
        return EDGE_LIMIT * (1f - 1f / (beyond * EDGE_RESISTANCE / EDGE_LIMIT + 1f));
    }

    private static float unstretch(float shownBeyond) {
        float limited = Math.min(shownBeyond, EDGE_LIMIT * 0.95f);
        return EDGE_LIMIT / EDGE_RESISTANCE * limited / (EDGE_LIMIT - limited);
    }

    private float resist(float page) {
        if (page < 0f) {
            return -stretch(-page);
        }
        return page > lastPage() ? lastPage() + stretch(page - lastPage()) : page;
    }

    private float unresist(float page) {
        if (page < 0f) {
            return -unstretch(-page);
        }
        return page > lastPage() ? lastPage() + unstretch(page - lastPage()) : page;
    }

    private int nearestPage() {
        return Math.max(0, Math.min(pages.size() - 1, Math.round(position)));
    }

    private int landingPage(float velocity) {
        float moved = position - gestureStart;
        float speed = Math.abs(velocity);
        int direction = velocity < 0f ? 1 : -1;
        if (speed >= FLICK_VELOCITY && Math.abs(moved) * getWidth() >= FLICK_TRAVEL) {
            if (moved * direction < 0f) {
                return direction > 0 ? (int) Math.ceil(position) : (int) Math.floor(position);
            }
            int step = speed < HARD_VELOCITY ? 1 : Math.min(HARD_PAGES, 2 + (int) ((speed - HARD_VELOCITY) / HARD_STEP));
            return direction > 0
                ? Math.max(anchorPage + step, (int) Math.floor(position) + step)
                : Math.min(anchorPage - step, (int) Math.ceil(position) - step);
        }
        if (Math.abs(anchorPage - gestureStart) > CATCH_FRACTION && moved * (anchorPage - gestureStart) > 0f) {
            return moved > 0f ? Math.max(anchorPage, Math.round(position)) : Math.min(anchorPage, Math.round(position));
        }
        boolean forward = speed > RETURN_VELOCITY ? direction > 0 : moved > 0f;
        int origin = forward ? (int) Math.floor(position) : (int) Math.ceil(position);
        return Math.abs(position - origin) > COMMIT_FRACTION ? origin + (forward ? 1 : -1) : origin;
    }

    private void finishGesture(MotionEvent event) {
        float velocityX = 0f;
        float velocityY = 0f;
        if (tracker != null) {
            tracker.computeCurrentVelocity(1000);
            velocityX = tracker.getXVelocity(activePointer);
            velocityY = tracker.getYVelocity(activePointer);
        }
        if (mode == Mode.HORIZONTAL) {
            move(event.getX(activeIndex(event)), event.getY(activeIndex(event)));
            if (Math.abs(velocityX) < RETURN_VELOCITY) {
                velocityX = wholeSwipeVelocity(event, (gestureStart - position) * getWidth());
            }
            int target = Math.max(0, Math.min(pages.size() - 1, landingPage(velocityX)));
            settlePage(target, -velocityX, event.getEventTimeNanos());
        } else if (mode == Mode.VERTICAL) {
            move(event.getX(activeIndex(event)), event.getY(activeIndex(event)));
            if (Math.abs(velocityY) < RETURN_VELOCITY) {
                velocityY = wholeSwipeVelocity(event, (panelOffset - startPanel) * getHeight());
            }
            float dy = event.getY(activeIndex(event)) - downY;
            float target;
            if (startPanel == 0f && dy < COMMIT_DISTANCE) {
                target = 0f;
            } else if (Math.abs(velocityY) > flingVelocity) {
                target = velocityY > 0 ? 1f : 0f;
            } else {
                target = panelOffset >= 0.5f ? 1f : 0f;
            }
            settlePanel(target);
        } else {
            settleInterrupted();
        }
    }

    private float wholeSwipeVelocity(MotionEvent event, float distance) {
        long duration = event.getEventTime() - event.getDownTime();
        if (duration <= 0 || duration > QUICK_SWIPE_MS) {
            return 0f;
        }
        return distance * 1000f / duration;
    }

    private void endGesture() {
        removeCallbacks(longPress);
        mode = Mode.NONE;
        touching = false;
        recycleTracker();
        showNeighbours();
    }

    private void settleInterrupted() {
        if (!motion.isRunning() && Math.abs(position - nearestPage()) > 0.001f) {
            settlePage(nearestPage(), 0f, System.nanoTime());
        }
        if (panelOffset > 0f && panelOffset < 1f) {
            settlePanel(panelOffset >= 0.5f ? 1f : 0f);
        }
    }

    private void goToPage(int page) {
        showIndicator();
        settlePage(page, 0f, System.nanoTime());
    }

    private void settlePage(int target, float velocity, long startNanos) {
        int width = Math.max(1, getWidth());
        anchorPage = target;
        motion.spring(position * width, target * width, velocity, width, startNanos);
        Choreographer.getInstance().removeFrameCallback(pageFrame);
        if (motion.isRunning() && ValueAnimator.areAnimatorsEnabled()) {
            Choreographer.getInstance().postFrameCallback(pageFrame);
        } else {
            jumpTo(target);
        }
        scheduleIndicatorHide();
    }

    private void onPageFrame(long nanos) {
        if (!motion.isRunning()) {
            return;
        }
        float value = motion.at(nanos) / Math.max(1, getWidth());
        if (motion.isRunning()) {
            applyPosition(value);
            Choreographer.getInstance().postFrameCallback(pageFrame);
        } else {
            applyPosition(anchorPage);
        }
        updateShownPage();
    }

    @Override
    protected void onDetachedFromWindow() {
        motion.stop();
        Choreographer.getInstance().removeFrameCallback(pageFrame);
        super.onDetachedFromWindow();
    }

    private void settlePanel(float target) {
        if (panelAnimator != null) {
            panelAnimator.cancel();
        }
        panelAnimator = ValueAnimator.ofFloat(panelOffset, target);
        panelAnimator.setDuration(Motion.PAGE_MS);
        panelAnimator.setInterpolator(Motion.PAGE);
        panelAnimator.addUpdateListener(animation -> applyPanel((float) animation.getAnimatedValue()));
        panelAnimator.start();
        if (target == 0f) {
            postDelayed(panel::reset, Motion.PAGE_MS);
        }
    }

    private void applyPosition(float value) {
        position = value;
        int width = getWidth();
        for (int index = 0; index < pages.size(); index++) {
            float offset = index - value;
            View page = pages.get(index);
            page.setTranslationX(offset * width);
            if (Math.abs(offset) < 1f) {
                plugins.transform(page, offset);
            }
        }
        showNeighbours();
        applyClock();
        updateDots();
        updateSideIndicators();
    }

    private void showNeighbours() {
        float reach = touching || motion.isRunning() ? 2f : 1f;
        for (int index = 0; index < pages.size(); index++) {
            pages.get(index).setVisibility(Math.abs(index - position) < reach ? VISIBLE : INVISIBLE);
        }
    }

    private void applyPanel(float value) {
        panelOffset = value;
        panel.setVisibility(value > 0f ? VISIBLE : INVISIBLE);
        panel.setTranslationY((value - 1f) * getHeight());
        panel.setRevealFraction(value);
        applyClock();
        updateSideIndicators();
    }

    private void applyClock() {
        float pageProgress = Math.min(1f, Math.abs(position - DEFAULT_PAGE));
        float progress = Math.max(pageProgress, panelOffset);
        float clockProgress = Motion.clamp(progress * TIMELINE_MS / CLOCK_MS);
        clock.setAlpha(1f - clockProgress);
        float scale = 1f - (1f - CLOCK_MIN_SCALE) * Motion.scaleCurve(clockProgress);
        clock.setScaleX(scale);
        clock.setScaleY(scale);
        pageHost.setAlpha(pageProgress == 0f ? 1f : Motion.clamp((pageProgress * TIMELINE_MS - PAGER_DELAY_MS) / CLOCK_MS));
    }

    private ImageView addClockIndicator(FrameLayout container) {
        ImageView view = new ImageView(getContext());
        view.setScaleType(ImageView.ScaleType.CENTER);
        container.addView(view, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        return view;
    }

    private void styleSideIndicators() {
        styleSideIndicator(unread, clockUnread, clock.notificationIndicator());
        styleSideIndicator(musicIcon, clockMusic, clock.musicIndicator());
    }

    private static void styleSideIndicator(View stock, ImageView custom, Drawable drawable) {
        custom.setImageDrawable(drawable);
        stock.setVisibility(drawable == null ? VISIBLE : INVISIBLE);
    }

    private void updateSideIndicators() {
        boolean resting = Math.abs(position - DEFAULT_PAGE) < 0.001f && panelOffset == 0f && !hasContent();
        notificationDot.setVisibility(resting && hasNotifications ? VISIBLE : INVISIBLE);
        musicIndicator.setVisibility(resting && musicPlaying ? VISIBLE : INVISIBLE);
    }

    private void updateDots() {
        int selected = Math.round(position);
        if (selected == selectedDot) {
            return;
        }
        selectedDot = selected;
        if (skinnedDots != null) {
            skinnedDots.select(selected);
            return;
        }
        for (int index = 0; index < indicator.getChildCount(); index++) {
            if (Style.selectDot(indicator.getChildAt(index), index == selected)) {
                continue;
            }
            indicator.getChildAt(index).animate().alpha(index == selected ? 1f : DOT_DIM).setDuration(DOT_MS).setInterpolator(Motion.PAGE).start();
        }
    }

    private void showIndicator() {
        removeCallbacks(hideIndicator);
        indicator.animate().cancel();
        indicator.animate().translationY(0f).setDuration(INDICATOR_MOVE_MS).setInterpolator(Motion::scaleCurve).start();
    }

    private void scheduleIndicatorHide() {
        removeCallbacks(hideIndicator);
        postDelayed(hideIndicator, INDICATOR_HOLD_MS + Motion.PAGE_MS);
    }

    private int hiddenIndicator() {
        int distance = INDICATOR_SIZE + INDICATOR_MARGIN;
        return dotsOnTop ? -distance : distance;
    }

    private void slideIndicatorAway() {
        indicator.animate().translationY(hiddenIndicator()).setDuration(INDICATOR_MOVE_MS).setInterpolator(Motion::scaleCurve).start();
    }

    private void recycleTracker() {
        if (tracker != null) {
            tracker.recycle();
            tracker = null;
        }
    }
}
