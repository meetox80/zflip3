package dev.kotwicha.zflip3.editor;

import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.UserHandle;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import dev.kotwicha.zflip3.R;
import dev.kotwicha.zflip3.plugin.CoverIcon;
import dev.kotwicha.zflip3.plugins.LoadedPlugin;
import dev.kotwicha.zflip3.plugins.PluginHost;
import dev.kotwicha.zflip3.plugins.SkinDots;
import dev.kotwicha.zflip3.plugins.SkinLabel;
import dev.kotwicha.zflip3.plugins.Skins;
import dev.kotwicha.zflip3.ui.Motion;
import dev.kotwicha.zflip3.ui.Profiles;
import dev.kotwicha.zflip3.ui.SnapStrip;
import dev.kotwicha.zflip3.ui.Style;
import dev.kotwicha.zflip3.widgets.TileStore;
import dev.kotwicha.zflip3.widgets.Tiles;
import dev.kotwicha.zflip3.widgets.WidgetHost;

import java.text.Collator;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

public final class WidgetPicker extends FrameLayout {
    public interface Listener {
        void onTileAdded(String key);

        void onEditorClosed();

        View createTilePreview(String key);

        CharSequence tileLabel(String key);
    }

    private static final String TAG = "Flip3Cover";
    private static final int PANEL_WIDTH = 512;
    private static final int DIM_TEXT = 0xB3FAFAFA;
    private static final int HEADER_HEIGHT = 52;
    private static final int BACK_SIZE = 56;
    private static final int BACK_PADDING = 8;
    private static final int HEADER_ICON = 30;
    private static final int COLUMNS = 4;
    private static final int ROWS = 2;
    private static final int GRID_SIDE = 12;
    private static final int CELL_HEIGHT = 97;
    private static final int CELL_ICON = 56;
    private static final int CELL_PADDING = 1;
    private static final float CELL_RADIUS = 20f;
    private static final int DOT_SIZE = 5;
    private static final int DOT_GAP = 12;
    private static final int DOTS_HEIGHT = 12;
    private static final float DOT_DIM = 0.35f;
    private static final int ITEM_WIDTH = 336;
    private static final int CARD_HEIGHT = 156;
    private static final float CARD_SCALE = 0.6f;
    private static final int IMAGE_PADDING = 12;
    private static final int FALLBACK_ICON = 84;
    private static final int ADD_WIDTH = 116;
    private static final int ADD_HEIGHT = 46;
    private static final float ADD_RADIUS = 23f;
    private static final int ADD_COLOR = 0xFF008CFF;
    private static final int SIDE = 24;
    private static final float ZOOM_FROM = 0.92f;
    private static final long ENTER_MS = 220;

    private static final class Choice {
        CharSequence label;
        String page;
        Supplier<View> preview;
        Supplier<String> key;
    }

    private static final class Group {
        CharSequence label;
        Supplier<Drawable> icon;
        final List<Choice> choices = new ArrayList<>();
    }

    private final TileStore store;
    private final WidgetHost widgets;
    private final PluginHost plugins;
    private final Listener listener;
    private final FrameLayout appsView;
    private final FrameLayout choicesView;
    private final ExecutorService iconLoader = Executors.newSingleThreadExecutor();

    public WidgetPicker(Context context, TileStore store, WidgetHost widgets, PluginHost plugins, Listener listener) {
        super(context);
        this.store = store;
        this.widgets = widgets;
        this.plugins = plugins;
        this.listener = listener;
        setBackgroundColor(Style.editor());
        setClickable(true);
        appsView = new FrameLayout(context);
        addView(appsView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        choicesView = new FrameLayout(context);
        choicesView.setVisibility(GONE);
        addView(choicesView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        showApps(findGroups());
        setAlpha(0f);
        animate().alpha(1f).setDuration(ENTER_MS).start();
        zoomIn(appsView);
    }

    public boolean handleBack() {
        if (choicesView.getVisibility() != VISIBLE) {
            return false;
        }
        choicesView.setVisibility(GONE);
        choicesView.removeAllViews();
        appsView.setVisibility(VISIBLE);
        zoomIn(appsView);
        return true;
    }

    private static void zoomIn(View view) {
        view.setScaleX(ZOOM_FROM);
        view.setScaleY(ZOOM_FROM);
        view.setAlpha(0f);
        view.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(ENTER_MS).setInterpolator(Motion.PAGE).start();
    }

    private List<Group> findGroups() {
        Context context = getContext();
        List<String> enabled = store.enabledTiles();
        List<Group> groups = new ArrayList<>();
        Group stock = new Group();
        stock.label = "Cover";
        stock.icon = () -> Profiles.appIcon(context, context.getPackageName(), null);
        for (String key : new String[] {TileStore.MUSIC, TileStore.ALARM, TileStore.SCHEDULE}) {
            addTileChoice(stock, key, enabled);
        }
        if (!stock.choices.isEmpty()) {
            groups.add(stock);
        }
        for (LoadedPlugin plugin : plugins.plugins()) {
            Group group = new Group();
            group.label = plugin.info.label(context);
            group.icon = () -> Profiles.appIcon(context, plugin.info.packageName, null);
            for (String key : plugin.pages.keySet()) {
                addTileChoice(group, key, enabled);
            }
            if (!group.choices.isEmpty()) {
                groups.add(group);
            }
        }
        groups.addAll(findWidgetGroups());
        return groups;
    }

    private void addTileChoice(Group group, String key, List<String> enabled) {
        if (enabled.contains(key)) {
            return;
        }
        Choice choice = new Choice();
        choice.label = listener.tileLabel(key);
        choice.page = key;
        choice.preview = () -> listener.createTilePreview(key);
        choice.key = () -> key;
        group.choices.add(choice);
    }

    private List<Group> findWidgetGroups() {
        Context context = getContext();
        Map<String, Group> byApp = new LinkedHashMap<>();
        for (AppWidgetProviderInfo info : widgets.available()) {
            String packageName = info.provider.getPackageName();
            UserHandle user = info.getProfile();
            Group group = byApp.computeIfAbsent(packageName + "/" + user.hashCode(), id -> {
                Group made = new Group();
                made.label = Profiles.badgedLabel(context, Profiles.appLabel(context, packageName, user), user);
                made.icon = () -> Profiles.appIcon(context, packageName, user);
                return made;
            });
            Choice choice = new Choice();
            choice.label = widgets.label(info);
            choice.preview = () -> widgetPreview(info);
            choice.key = () -> {
                int id = widgets.bind(info);
                return id < 0 ? null : TileStore.widgetKey(id);
            };
            group.choices.add(choice);
        }
        Collator names = Collator.getInstance();
        List<Group> groups = new ArrayList<>(byApp.values());
        groups.sort((a, b) -> names.compare(a.label.toString(), b.label.toString()));
        for (Group group : groups) {
            group.choices.sort((a, b) -> names.compare(a.label.toString(), b.label.toString()));
        }
        return groups;
    }

    private View widgetPreview(AppWidgetProviderInfo info) {
        View live = widgets.livePreview(getContext(), info);
        if (live != null) {
            return live;
        }
        ImageView image = new ImageView(getContext());
        Drawable picture = widgets.previewImage(info);
        if (picture != null) {
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            image.setPadding(IMAGE_PADDING, IMAGE_PADDING, IMAGE_PADDING, IMAGE_PADDING);
            image.setImageDrawable(picture);
            image.setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        } else {
            image.setImageDrawable(Profiles.appIcon(getContext(), info.provider.getPackageName(), info.getProfile()));
            image.setLayoutParams(new LayoutParams(FALLBACK_ICON, FALLBACK_ICON, Gravity.CENTER));
        }
        return image;
    }

    private LinearLayout header(CharSequence title, Supplier<Drawable> icon, Runnable onBack) {
        Context context = getContext();
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(GRID_SIDE, 0, SIDE, 0);
        ImageView back = new ImageView(context);
        back.setImageResource(R.drawable.ic_back);
        back.setImageTintList(ColorStateList.valueOf(Color.WHITE));
        back.setPadding(BACK_PADDING, BACK_PADDING, BACK_PADDING, BACK_PADDING);
        back.setContentDescription("Back");
        back.setOnClickListener(view -> onBack.run());
        header.addView(back, new LinearLayout.LayoutParams(BACK_SIZE, HEADER_HEIGHT));
        if (icon != null) {
            ImageView image = new ImageView(context);
            LinearLayout.LayoutParams imageParams = new LinearLayout.LayoutParams(HEADER_ICON, HEADER_ICON);
            imageParams.rightMargin = 10;
            header.addView(image, imageParams);
            loadIcon(image, icon);
        }
        Skins.icon(back, CoverIcon.BACK);
        SkinLabel name = new SkinLabel(context, 25f, Color.WHITE, Gravity.START, true);
        name.setText(title);
        header.addView(name, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        return header;
    }

    private void loadIcon(ImageView view, Supplier<Drawable> icon) {
        iconLoader.execute(() -> {
            Drawable loaded;
            try {
                loaded = icon.get();
            } catch (RuntimeException failed) {
                Log.w(TAG, "Could not load an app icon", failed);
                return;
            }
            post(() -> view.setImageDrawable(loaded));
        });
    }

    private void showApps(List<Group> groups) {
        Context context = getContext();
        LinearLayout header = header("Add widget", null, listener::onEditorClosed);
        appsView.addView(header, new LayoutParams(LayoutParams.MATCH_PARENT, HEADER_HEIGHT));
        if (groups.isEmpty()) {
            SkinLabel none = new SkinLabel(context, 26f, Style.dim(DIM_TEXT), Gravity.CENTER_HORIZONTAL, false);
            none.setText("No widgets available");
            appsView.addView(none, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER));
            return;
        }
        SnapStrip strip = new SnapStrip(context, PANEL_WIDTH);
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        strip.addView(row, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT));
        int perPage = COLUMNS * ROWS;
        int pages = (groups.size() + perPage - 1) / perPage;
        for (int page = 0; page < pages; page++) {
            List<Group> shown = groups.subList(page * perPage, Math.min(groups.size(), (page + 1) * perPage));
            row.addView(appPage(shown), new LinearLayout.LayoutParams(PANEL_WIDTH, LayoutParams.MATCH_PARENT));
        }
        strip.setCount(pages);
        LayoutParams stripParams = new LayoutParams(LayoutParams.MATCH_PARENT, CELL_HEIGHT * ROWS);
        stripParams.topMargin = HEADER_HEIGHT;
        appsView.addView(strip, stripParams);
        SkinDots skinnedDots = pages > 1 ? SkinDots.create(context, pages) : null;
        if (skinnedDots != null) {
            appsView.addView(skinnedDots, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));
            strip.setOnScrollChangeListener((view, x, y, oldX, oldY) -> skinnedDots.select(strip.index()));
        } else if (pages > 1) {
            LinearLayout dots = dots(pages);
            appsView.addView(dots, new LayoutParams(LayoutParams.MATCH_PARENT, DOTS_HEIGHT, Gravity.BOTTOM));
            select(dots, 0);
            strip.setOnScrollChangeListener((view, x, y, oldX, oldY) -> select(dots, strip.index()));
        }
    }

    private LinearLayout dots(int count) {
        LinearLayout dots = new LinearLayout(getContext());
        dots.setOrientation(LinearLayout.HORIZONTAL);
        dots.setGravity(Gravity.CENTER);
        for (int index = 0; index < count; index++) {
            View dot = new View(getContext());
            GradientDrawable shape = new GradientDrawable();
            shape.setShape(GradientDrawable.OVAL);
            shape.setColor(Color.WHITE);
            dot.setBackground(shape);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(Style.dotSize(DOT_SIZE), Style.dotSize(DOT_SIZE));
            params.leftMargin = index == 0 ? 0 : DOT_GAP;
            dots.addView(dot, params);
        }
        return dots;
    }

    private static void select(LinearLayout dots, int selected) {
        for (int index = 0; index < dots.getChildCount(); index++) {
            if (!Style.selectDot(dots.getChildAt(index), index == selected)) {
                dots.getChildAt(index).setAlpha(index == selected ? 1f : DOT_DIM);
            }
        }
    }

    private View appPage(List<Group> groups) {
        FrameLayout page = new FrameLayout(getContext());
        int cellWidth = (PANEL_WIDTH - GRID_SIDE * 2) / COLUMNS;
        for (int index = 0; index < groups.size(); index++) {
            LayoutParams params = new LayoutParams(cellWidth, CELL_HEIGHT);
            params.leftMargin = GRID_SIDE + index % COLUMNS * cellWidth;
            params.topMargin = index / COLUMNS * CELL_HEIGHT;
            page.addView(appCell(groups.get(index)), params);
        }
        return page;
    }

    private View appCell(Group group) {
        Context context = getContext();
        LinearLayout cell = new LinearLayout(context);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER);
        cell.setPadding(CELL_PADDING, 0, CELL_PADDING, 0);
        cell.setBackground(Tiles.pressable(CELL_RADIUS));
        cell.setOnClickListener(view -> showChoices(group));
        ImageView icon = new ImageView(context);
        cell.addView(icon, new LinearLayout.LayoutParams(CELL_ICON, CELL_ICON));
        loadIcon(icon, group.icon);
        SkinLabel name = new SkinLabel(context, 19f, Color.WHITE, Gravity.CENTER_HORIZONTAL, false);
        name.setText(group.label);
        LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        nameParams.topMargin = 5;
        cell.addView(name, nameParams);
        return cell;
    }

    private void showChoices(Group group) {
        Context context = getContext();
        choicesView.removeAllViews();
        List<Choice> choices = group.choices;

        LinearLayout header = header(group.label, group.icon, this::handleBack);
        SkinLabel counter = new SkinLabel(context, 21f, Style.dim(DIM_TEXT), Gravity.END, false);
        counter.setVisibility(choices.size() > 1 ? VISIBLE : GONE);
        LinearLayout.LayoutParams counterParams = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        counterParams.leftMargin = 12;
        header.addView(counter, counterParams);
        choicesView.addView(header, new LayoutParams(LayoutParams.MATCH_PARENT, HEADER_HEIGHT));

        SnapStrip strip = new SnapStrip(context, ITEM_WIDTH);
        strip.setCount(choices.size());
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setClipChildren(false);
        int side = (PANEL_WIDTH - ITEM_WIDTH) / 2;
        row.setPadding(side, 0, side, 0);
        strip.addView(row, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT));
        LayoutParams stripParams = new LayoutParams(LayoutParams.MATCH_PARENT, CARD_HEIGHT);
        stripParams.topMargin = HEADER_HEIGHT;
        choicesView.addView(strip, stripParams);

        SkinLabel name = new SkinLabel(context, 23f, Color.WHITE, Gravity.START, false);
        LayoutParams nameParams = new LayoutParams(PANEL_WIDTH - SIDE * 3 - ADD_WIDTH, HEADER_HEIGHT, Gravity.BOTTOM | Gravity.START);
        nameParams.leftMargin = SIDE;
        choicesView.addView(name, nameParams);

        Runnable onAdd = () -> add(choices.get(strip.index()), name);
        View skinnedAdd = Skins.button(context, "Add", onAdd);
        View add = skinnedAdd != null ? skinnedAdd : stockAdd(onAdd);
        LayoutParams addParams = new LayoutParams(ADD_WIDTH, ADD_HEIGHT, Gravity.BOTTOM | Gravity.END);
        addParams.rightMargin = SIDE;
        addParams.bottomMargin = 3;
        if (skinnedAdd != null) {
            addParams.width = LayoutParams.WRAP_CONTENT;
            addParams.height = LayoutParams.WRAP_CONTENT;
            addParams.bottomMargin = 2;
        }
        choicesView.addView(add, addParams);

        for (int index = 0; index < choices.size(); index++) {
            int position = index;
            FrameLayout item = new FrameLayout(context);
            FrameLayout card = card(choices.get(index), () -> {
                if (strip.index() == position) {
                    add(choices.get(position), name);
                } else {
                    strip.settleTo(position);
                }
            });
            item.addView(card, card.getLayoutParams());
            row.addView(item, new LinearLayout.LayoutParams(ITEM_WIDTH, CARD_HEIGHT));
        }
        int[] selected = {-1};
        Runnable update = () -> {
            int index = strip.index();
            if (index != selected[0]) {
                selected[0] = index;
                name.setText(choices.get(index).label);
                counter.setText((index + 1) + " of " + choices.size());
            }
        };
        strip.setOnScrollChangeListener((view, x, y, oldX, oldY) -> update.run());
        update.run();
        appsView.setVisibility(GONE);
        choicesView.setVisibility(VISIBLE);
        zoomIn(choicesView);
    }

    private View stockAdd(Runnable action) {
        TextView add = Tiles.text(getContext(), 24f, Color.WHITE);
        add.setText("Add");
        add.setGravity(Gravity.CENTER);
        add.setBackground(Tiles.ripple(Style.button(ADD_COLOR), ADD_RADIUS));
        add.setOnClickListener(view -> action.run());
        return add;
    }

    private FrameLayout card(Choice choice, Runnable onTap) {
        Context context = getContext();
        View skinned = choice.page == null ? null : Skins.make(context, (skin, window) -> skin.widgetCard(window, choice.page, choice.label, null));
        FrameLayout card;
        if (skinned != null) {
            skinned.setSelected(true);
            card = new FrameLayout(context);
            card.addView(skinned, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
            card.setLayoutParams(PreviewCard.ownSize(skinned));
        } else {
            View preview = choice.preview.get();
            FrameLayout panel = new FrameLayout(context);
            if (preview instanceof ImageView) {
                enlarge((ImageView) preview);
            }
            if (preview != null) {
                panel.addView(preview);
            }
            card = PreviewCard.create(context, panel);
            card.setLayoutParams(PreviewCard.params(card));
        }
        View shield = new View(context);
        shield.setOnClickListener(view -> onTap.run());
        card.addView(shield, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        return card;
    }

    private static void enlarge(ImageView preview) {
        ViewGroup.LayoutParams params = preview.getLayoutParams();
        if (params.width > 0) {
            params.width = Math.round(params.width / CARD_SCALE);
            params.height = Math.round(params.height / CARD_SCALE);
        }
        int padding = Math.round(preview.getPaddingLeft() / CARD_SCALE);
        preview.setPadding(padding, padding, padding, padding);
    }

    private void add(Choice choice, SkinLabel name) {
        String key = choice.key.get();
        if (key == null) {
            name.setText("This widget can't be added");
            return;
        }
        listener.onTileAdded(key);
    }

    @Override
    protected void onDetachedFromWindow() {
        iconLoader.shutdownNow();
        super.onDetachedFromWindow();
    }
}
