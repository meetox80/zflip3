package dev.kotwicha.zflip3.editor;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import dev.kotwicha.zflip3.R;
import dev.kotwicha.zflip3.clock.ClockPage;
import dev.kotwicha.zflip3.plugin.CoverIcon;
import dev.kotwicha.zflip3.plugins.PluginHost;
import dev.kotwicha.zflip3.plugins.SkinDots;
import dev.kotwicha.zflip3.plugins.SkinLabel;
import dev.kotwicha.zflip3.plugins.Skins;
import dev.kotwicha.zflip3.ui.Motion;
import dev.kotwicha.zflip3.ui.SnapStrip;
import dev.kotwicha.zflip3.ui.Style;
import dev.kotwicha.zflip3.widgets.TileStore;
import dev.kotwicha.zflip3.widgets.Tiles;
import dev.kotwicha.zflip3.widgets.WidgetHost;

import java.util.ArrayList;
import java.util.List;

public final class CoverEditor extends FrameLayout {
    public enum Mode { CLOCK, WIDGET_ENABLED }

    public interface Listener {
        void onClockChosen(String face, int palette);

        void onTilesEdited(List<String> tiles, String focusKey);

        void onEditorClosed();

        View liveTile(String key);

        CharSequence tileLabel(String key);
    }

    private static final int PANEL_WIDTH = 512;
    private static final int PANEL_HEIGHT = 260;
    private static final int ITEM_WIDTH = 336;
    private static final int ITEM_HEIGHT = 200;
    private static final int CARD_WIDTH = 307;
    private static final int CARD_HEIGHT = 156;
    private static final float CARD_RADIUS = 21.6f;
    private static final int LIST_TOP = 30;
    private static final int SKIN_GAP = 20;
    private static final int SKIN_TOP = 4;
    private static final int REMOVE_SIZE = 44;
    private static final int REMOVE_CIRCLE = 34;
    private static final int EDIT_WIDTH = 154;
    private static final int EDIT_HEIGHT = 54;
    private static final int EDIT_COLOR = 0xFF6B6B6B;
    private static final float EDIT_RADIUS = 27f;
    private static final int HANDLE_COLOR = 0xFF008CFF;
    private static final int BACK_SIZE = 56;
    private static final int DOT_SIZE = 30;
    private static final int MAX_DOTS = 13;
    private static final float DOT_DIM = 0.3f;
    private static final int PALETTE_DOT = 36;
    private static final int PALETTE_GAP = 8;
    private static final long ENTER_MS = 300;
    private static final long RETURN_MS = 200;

    private final Mode mode;
    private final Listener listener;
    private final TileStore store;
    private final WidgetHost widgets;
    private final PluginHost plugins;
    private final SnapStrip scroll;
    private final LinearLayout row;
    private final LinearLayout dots;
    private final SkinLabel caption;
    private final List<Item> items = new ArrayList<>();
    private SkinDots skinnedDots;
    private LinearLayout palettePanel;
    private int pitch = ITEM_WIDTH;
    private int cardWidth;
    private int selected;
    private boolean dragging;
    private float dragAnchor;

    private static final class Item {
        String key;
        String face;
        ClockPage clock;
        int palette;
        FrameLayout view;
        View skinned;
        View handle;
        View editButton;
        CharSequence caption;
        Runnable action;
    }

    public CoverEditor(Context context, Mode mode, TileStore store, WidgetHost widgets, PluginHost plugins, Listener listener) {
        super(context);
        this.mode = mode;
        this.store = store;
        this.widgets = widgets;
        this.plugins = plugins;
        this.listener = listener;
        setBackgroundColor(Style.editor());
        setClickable(true);

        scroll = new SnapStrip(context, ITEM_WIDTH);
        row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setClipChildren(false);
        scroll.addView(row, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT));
        addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        scroll.setOnScrollChangeListener((view, x, y, oldX, oldY) -> updateSelection());

        dots = new LinearLayout(context);
        dots.setOrientation(LinearLayout.HORIZONTAL);
        dots.setGravity(Gravity.CENTER);
        LayoutParams dotsParams = new LayoutParams(LayoutParams.MATCH_PARENT, DOT_SIZE, Gravity.TOP);
        addView(dots, dotsParams);

        caption = new SkinLabel(context, 24f, Color.WHITE, Gravity.CENTER_HORIZONTAL, false);
        LayoutParams captionParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        captionParams.bottomMargin = 16;
        captionParams.leftMargin = 24;
        captionParams.rightMargin = 24;
        addView(caption, captionParams);

        ImageView back = new ImageView(context);
        back.setImageResource(R.drawable.ic_back);
        back.setImageTintList(ColorStateList.valueOf(Color.WHITE));
        back.setPadding(5, 5, 5, 5);
        boolean skinnedBack = Skins.icon(back, CoverIcon.BACK);
        back.setOnClickListener(view -> listener.onEditorClosed());
        LayoutParams backParams = new LayoutParams(BACK_SIZE, BACK_SIZE);
        backParams.topMargin = skinnedBack ? 0 : 13;
        backParams.leftMargin = skinnedBack ? 0 : 10;
        addView(back, backParams);

        switch (mode) {
            case CLOCK:
                buildClockItems();
                break;
            default:
                buildEnabledItems();
                break;
        }
        applyPitch();
        rebuildDots();
        setAlpha(0f);
        scroll.setScaleX(0.9f);
        scroll.setScaleY(0.9f);
        animate().alpha(1f).setDuration(ENTER_MS).start();
        scroll.animate().scaleX(1f).scaleY(1f).setDuration(ENTER_MS).setInterpolator(Motion.PAGE).start();
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        if (changed && mode == Mode.CLOCK) {
            for (int index = 0; index < items.size(); index++) {
                if (items.get(index).face.equals(store.clockFace())) {
                    int target = index;
                    post(() -> jumpTo(target));
                    break;
                }
            }
        }
        updateSelection();
    }

    private void applyPitch() {
        pitch = cardWidth == 0 ? ITEM_WIDTH : cardWidth + SKIN_GAP;
        int side = (PANEL_WIDTH - pitch) / 2;
        row.setPadding(side, LIST_TOP, side, 0);
        for (Item item : items) {
            item.view.getLayoutParams().width = pitch;
        }
        scroll.setPitch(pitch);
    }

    private void buildClockItems() {
        List<String> faces = new ArrayList<>(plugins.clockKeys());
        for (int type : ClockPage.SELECTABLE) {
            faces.add(String.valueOf(type));
        }
        for (String face : faces) {
            Item item = new Item();
            item.face = face;
            item.palette = store.paletteIndex(face);
            item.clock = new ClockPage(getContext(), plugins, face, item.palette);
            FrameLayout live = new FrameLayout(getContext());
            live.addView(item.clock, new LayoutParams(PANEL_WIDTH, PANEL_HEIGHT));
            item.action = () -> listener.onClockChosen(item.face, item.palette);
            addItem(item, live, false);
            item.editButton = editButton(item);
        }
    }

    private void buildEnabledItems() {
        for (String key : store.enabledTiles()) {
            View live = listener.liveTile(key);
            if (live == null) {
                continue;
            }
            Item item = new Item();
            item.key = key;
            item.caption = listener.tileLabel(key);
            item.action = () -> listener.onTilesEdited(currentKeys(), item.key);
            Bitmap picture = snapshot(live);
            View skinned = Skins.make(getContext(), (skin, window) -> skin.widgetCard(window, key, item.caption, picture));
            item.skinned = skinned;
            addItem(item, skinned != null ? skinned : pictureView(picture), true);
            makeDraggable(item);
        }
    }

    private View pictureView(Bitmap picture) {
        ImageView image = new ImageView(getContext());
        image.setScaleType(ImageView.ScaleType.FIT_XY);
        image.setImageBitmap(picture);
        return image;
    }

    private Bitmap snapshot(View source) {
        Bitmap bitmap = Bitmap.createBitmap(PANEL_WIDTH, PANEL_HEIGHT, Bitmap.Config.ARGB_8888);
        try {
            if (source.getWidth() != PANEL_WIDTH || source.getHeight() != PANEL_HEIGHT) {
                source.measure(MeasureSpec.makeMeasureSpec(PANEL_WIDTH, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(PANEL_HEIGHT, MeasureSpec.EXACTLY));
                source.layout(0, 0, PANEL_WIDTH, PANEL_HEIGHT);
            }
            Canvas canvas = new Canvas(bitmap);
            float translation = source.getTranslationX();
            source.draw(canvas);
            source.setTranslationX(translation);
        } catch (RuntimeException notDrawable) {
            bitmap.eraseColor(Color.BLACK);
        }
        return bitmap;
    }

    private void addItem(Item item, View content, boolean removable) {
        Context context = getContext();
        item.view = new FrameLayout(context);
        item.view.setClipChildren(false);
        FrameLayout card = item.clock != null ? PreviewCard.create(context, content) : new FrameLayout(context);
        if (item.clock == null) {
            if (item.skinned == null) {
                PreviewCard.round(card);
            }
            card.addView(content, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        }
        View shield = new View(context);
        shield.setOnClickListener(view -> onCardTapped(item));
        card.addView(shield, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        LayoutParams cardParams = item.clock != null ? PreviewCard.params(card)
            : item.skinned != null ? PreviewCard.ownSize(item.skinned) : new LayoutParams(CARD_WIDTH, CARD_HEIGHT, Gravity.CENTER);
        if (item.skinned != null || (item.clock != null && cardParams.width != CARD_WIDTH)) {
            cardWidth = Math.max(cardWidth, cardParams.width);
        }
        if (item.clock != null && cardParams.width != CARD_WIDTH) {
            cardParams.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            cardParams.topMargin = SKIN_TOP;
        }
        item.view.addView(card, cardParams);
        if (mode == Mode.WIDGET_ENABLED && item.skinned == null) {
            View handle = new View(context);
            GradientDrawable outline = new GradientDrawable();
            outline.setCornerRadius(CARD_RADIUS);
            outline.setStroke(Math.round(Style.lineWidth(2)), Style.outline(HANDLE_COLOR));
            handle.setBackground(outline);
            handle.setVisibility(GONE);
            item.view.addView(handle, new LayoutParams(CARD_WIDTH, CARD_HEIGHT, Gravity.CENTER));
            item.handle = handle;
        }
        if (removable) {
            FrameLayout remove = new FrameLayout(context);
            View circle = new View(context);
            GradientDrawable shape = new GradientDrawable();
            shape.setShape(GradientDrawable.OVAL);
            shape.setColor(Color.WHITE);
            circle.setBackground(shape);
            remove.addView(circle, new LayoutParams(REMOVE_CIRCLE, REMOVE_CIRCLE, Gravity.CENTER));
            ImageView minus = new ImageView(context);
            minus.setImageResource(R.drawable.ic_minus);
            remove.addView(minus, new LayoutParams(REMOVE_CIRCLE, REMOVE_CIRCLE, Gravity.CENTER));
            if (Skins.icon(minus, CoverIcon.REMOVE)) {
                circle.setVisibility(GONE);
                minus.setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
            }
            remove.setOnClickListener(view -> removeItem(item));
            item.view.addView(remove, new LayoutParams(REMOVE_SIZE, REMOVE_SIZE, Gravity.TOP | Gravity.END));
        }
        items.add(item);
        row.addView(item.view, new LinearLayout.LayoutParams(ITEM_WIDTH, ITEM_HEIGHT));
    }

    private View editButton(Item item) {
        View skinned = Skins.button(getContext(), "Edit", () -> showPalette(item.palette));
        if (skinned != null) {
            skinned.setVisibility(GONE);
            LayoutParams skinnedParams = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            skinnedParams.bottomMargin = 4;
            item.view.addView(skinned, skinnedParams);
            return skinned;
        }
        TextView button = Tiles.text(getContext(), 25f, Color.WHITE);
        button.setText("Edit");
        button.setGravity(Gravity.CENTER);
        button.setBackground(Tiles.ripple(Style.button(EDIT_COLOR), EDIT_RADIUS));
        button.setOnClickListener(view -> showPalette(item.palette));
        button.setVisibility(GONE);
        LayoutParams params = new LayoutParams(EDIT_WIDTH, EDIT_HEIGHT - 4, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        params.bottomMargin = 4;
        item.view.addView(button, params);
        return button;
    }

    private void showPalette(int current) {
        if (palettePanel != null) {
            return;
        }
        Context context = getContext();
        palettePanel = new LinearLayout(context);
        palettePanel.setOrientation(LinearLayout.HORIZONTAL);
        palettePanel.setGravity(Gravity.CENTER);
        for (int index = 0; index < Style.clockColors().length; index++) {
            int choice = index;
            View dot = new View(context);
            dot.setBackground(paletteDot(index, index == current));
            dot.setOnClickListener(view -> choosePalette(choice));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(PALETTE_DOT, PALETTE_DOT);
            params.leftMargin = PALETTE_GAP / 2;
            params.rightMargin = PALETTE_GAP / 2;
            palettePanel.addView(dot, params);
        }
        LayoutParams panelParams = new LayoutParams(LayoutParams.MATCH_PARENT, PALETTE_DOT, Gravity.BOTTOM);
        panelParams.bottomMargin = 8;
        addView(palettePanel, panelParams);
        caption.setVisibility(GONE);
        selected = -1;
        updateSelection();
    }

    private Drawable paletteDot(int index, boolean chosen) {
        Drawable skinned = Skins.make(getContext(), (skin, window) -> skin.colorDot(window, Style.clockColors()[index], chosen));
        if (skinned != null) {
            return skinned;
        }
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.OVAL);
        shape.setColor(Style.clockColors()[index]);
        if (chosen) {
            shape.setStroke(4, Style.accent(HANDLE_COLOR));
        }
        return shape;
    }

    private void choosePalette(int index) {
        for (Item item : items) {
            item.palette = index;
            item.clock.setPaletteIndex(index);
        }
        for (int position = 0; position < palettePanel.getChildCount(); position++) {
            palettePanel.getChildAt(position).setBackground(paletteDot(position, position == index));
        }
    }

    private void onCardTapped(Item item) {
        int index = items.indexOf(item);
        if (index != selected) {
            scroll.settleTo(index);
        } else if (item.action != null) {
            item.action.run();
        }
    }

    private void removeItem(Item item) {
        int position = items.indexOf(item);
        items.remove(item);
        row.removeView(item.view);
        if (TileStore.isWidget(item.key)) {
            widgets.delete(TileStore.widgetId(item.key));
        }
        store.setEnabledTiles(currentKeys());
        rebuildDots();
        if (items.isEmpty()) {
            listener.onTilesEdited(currentKeys(), null);
        } else {
            scroll.settleTo(Math.min(position, items.size() - 1));
            updateSelection();
        }
    }

    private List<String> currentKeys() {
        List<String> keys = new ArrayList<>();
        for (Item item : items) {
            keys.add(item.key);
        }
        return keys;
    }

    private void makeDraggable(Item item) {
        item.view.setOnLongClickListener(view -> false);
        View card = item.view.getChildAt(0);
        View shield = ((FrameLayout) card).getChildAt(1);
        shield.setOnLongClickListener(view -> {
            dragging = true;
            dragAnchor = lastRawX;
            item.view.animate().scaleX(1.04f).scaleY(1.04f).setDuration(RETURN_MS).start();
            view.getParent().requestDisallowInterceptTouchEvent(true);
            return true;
        });
        shield.setOnTouchListener((view, event) -> {
            lastRawX = event.getRawX();
            if (!dragging) {
                return false;
            }
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_MOVE:
                    dragTo(item, event.getRawX());
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    finishDrag(item);
                    return true;
                default:
                    return true;
            }
        });
    }

    private float lastRawX;

    private void dragTo(Item item, float rawX) {
        float dx = rawX - dragAnchor;
        int index = items.indexOf(item);
        if (dx > pitch / 2f && index < items.size() - 1) {
            swap(index, index + 1);
            dragAnchor += pitch;
            scroll.settleBy(1);
            dx -= pitch;
        } else if (dx < -pitch / 2f && index > 0) {
            swap(index - 1, index);
            dragAnchor -= pitch;
            scroll.settleBy(-1);
            dx += pitch;
        }
        item.view.setTranslationX(dx);
    }

    private void swap(int first, int second) {
        Item moved = items.get(first);
        items.set(first, items.get(second));
        items.set(second, moved);
        View neighbour = dragNeighbour(first, second);
        int target = neighbour == row.getChildAt(first) ? second : first;
        row.removeView(neighbour);
        row.addView(neighbour, target);
    }

    private View dragNeighbour(int first, int second) {
        View a = row.getChildAt(first);
        View b = row.getChildAt(second);
        return a.isPressed() || a.getTranslationX() != 0f || a.getScaleX() != 1f ? b : a;
    }

    private void finishDrag(Item item) {
        dragging = false;
        item.view.animate().translationX(0f).scaleX(1f).scaleY(1f).setDuration(RETURN_MS).start();
        store.setEnabledTiles(currentKeys());
        scroll.settleTo(items.indexOf(item));
    }

    public void focusKey(String key) {
        for (int index = 0; index < items.size(); index++) {
            if (key.equals(items.get(index).key)) {
                int target = index;
                scroll.post(() -> jumpTo(target));
                return;
            }
        }
    }

    private void jumpTo(int index) {
        scroll.jumpTo(index);
        updateSelection();
    }

    private void updateSelection() {
        if (items.isEmpty()) {
            return;
        }
        int index = scroll.index();
        if (index == selected) {
            return;
        }
        selected = index;
        for (int position = 0; position < items.size(); position++) {
            Item item = items.get(position);
            if (item.skinned != null) {
                item.skinned.setSelected(position == index);
            }
            if (item.handle != null) {
                item.handle.setVisibility(position == index ? VISIBLE : INVISIBLE);
            }
            if (item.editButton != null) {
                item.editButton.setVisibility(position == index && palettePanel == null ? VISIBLE : INVISIBLE);
            }
        }
        Item current = items.get(index);
        if (current.caption != null) {
            caption.setText(current.caption);
        }
        if (skinnedDots != null) {
            skinnedDots.select(index);
            return;
        }
        for (int position = 0; position < dots.getChildCount(); position++) {
            if (!Style.selectDot(dots.getChildAt(position), position == index)) {
                dots.getChildAt(position).setAlpha(position == index ? 1f : DOT_DIM);
            }
        }
    }

    private void rebuildDots() {
        scroll.setCount(items.size());
        selected = -1;
        dots.removeAllViews();
        skinnedDots = null;
        if (items.size() < 2 || items.size() > MAX_DOTS) {
            return;
        }
        skinnedDots = SkinDots.create(getContext(), items.size());
        if (skinnedDots != null) {
            dots.addView(skinnedDots);
            return;
        }
        for (int position = 0; position < items.size(); position++) {
            ImageView dot = new ImageView(getContext());
            dot.setImageResource(R.drawable.page_dot_selected);
            dots.addView(dot, new LinearLayout.LayoutParams(DOT_SIZE, DOT_SIZE));
        }
    }
}
