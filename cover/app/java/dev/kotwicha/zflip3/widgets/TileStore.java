package dev.kotwicha.zflip3.widgets;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import dev.kotwicha.zflip3.clock.ClockPage;
import dev.kotwicha.zflip3.ui.Style;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

public final class TileStore {
    public static final String MUSIC = "music";
    public static final String ALARM = "alarm";
    public static final String SCHEDULE = "schedule";
    static final String WIDGET_PREFIX = "widget:";
    static final String PLUGIN_PREFIX = "plugin:";

    private static final String PREFS = "cover";
    private static final String KEY_ENABLED = "enable_widgets_list";
    private static final String KEY_CLOCK = "selected_clock_type";
    private static final String KEY_PLUGIN_CLOCK = "selected_plugin_clock";
    private static final String KEY_PALETTE = "selected_palette_index";
    private static final String KEY_PLUGIN_PALETTE = "selected_plugin_palette_index";
    private static final String KEY_SEEN = "seen_plugin_pages";
    private static final String KEY_SEEN_CLOCKS = "seen_plugin_clocks";
    private static final String SEPARATOR = ",";
    private static final String DEFAULT_TILES = MUSIC + SEPARATOR + ALARM + SEPARATOR + SCHEDULE;

    private final SharedPreferences prefs;

    public TileStore(Context context) {
        prefs = context.createDeviceProtectedStorageContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public List<String> enabledTiles() {
        String stored = prefs.getString(KEY_ENABLED, DEFAULT_TILES);
        List<String> tiles = new ArrayList<>();
        if (!TextUtils.isEmpty(stored)) {
            tiles.addAll(Arrays.asList(stored.split(SEPARATOR)));
        }
        return tiles;
    }

    public void setEnabledTiles(List<String> tiles) {
        prefs.edit().putString(KEY_ENABLED, TextUtils.join(SEPARATOR, tiles)).apply();
    }

    public void addOnce(String key) {
        Set<String> seen = new HashSet<>(prefs.getStringSet(KEY_SEEN, Set.of()));
        if (!seen.add(key)) {
            return;
        }
        List<String> tiles = enabledTiles();
        if (!tiles.contains(key)) {
            tiles.add(key);
        }
        prefs.edit().putStringSet(KEY_SEEN, seen).putString(KEY_ENABLED, TextUtils.join(SEPARATOR, tiles)).apply();
    }

    public void useClockOnce(String key) {
        Set<String> seen = new HashSet<>(prefs.getStringSet(KEY_SEEN_CLOCKS, Set.of()));
        if (seen.add(pluginPackage(key))) {
            prefs.edit().putStringSet(KEY_SEEN_CLOCKS, seen).putString(KEY_PLUGIN_CLOCK, key).remove(KEY_PLUGIN_PALETTE).apply();
        }
    }

    public void keepPlugins(Set<String> packages) {
        Predicate<String> dropped = key -> isPlugin(key) && !packages.contains(pluginPackage(key));
        List<String> tiles = enabledTiles();
        Set<String> seen = new HashSet<>(prefs.getStringSet(KEY_SEEN, Set.of()));
        boolean changed = tiles.removeIf(dropped);
        changed |= seen.removeIf(dropped);
        SharedPreferences.Editor edit = prefs.edit();
        if (changed) {
            edit.putStringSet(KEY_SEEN, seen).putString(KEY_ENABLED, TextUtils.join(SEPARATOR, tiles));
        }
        Set<String> seenClocks = new HashSet<>(prefs.getStringSet(KEY_SEEN_CLOCKS, Set.of()));
        if (seenClocks.retainAll(packages)) {
            edit.putStringSet(KEY_SEEN_CLOCKS, seenClocks);
        }
        if (dropped.test(prefs.getString(KEY_PLUGIN_CLOCK, ""))) {
            edit.remove(KEY_PLUGIN_CLOCK);
        }
        edit.apply();
    }

    public String clockFace() {
        String plugin = prefs.getString(KEY_PLUGIN_CLOCK, "");
        return plugin.isEmpty() ? String.valueOf(prefs.getInt(KEY_CLOCK, ClockPage.TYPE_HORIZONTAL)) : plugin;
    }

    public int paletteIndex(String face) {
        int index = prefs.getInt(isPlugin(face) ? KEY_PLUGIN_PALETTE : KEY_PALETTE, 0);
        return index < Style.clockColors().length ? index : 0;
    }

    public void setClock(String face, int palette) {
        SharedPreferences.Editor edit = prefs.edit();
        if (isPlugin(face)) {
            edit.putString(KEY_PLUGIN_CLOCK, face).putInt(KEY_PLUGIN_PALETTE, palette);
        } else {
            edit.remove(KEY_PLUGIN_CLOCK).putInt(KEY_CLOCK, Integer.parseInt(face)).putInt(KEY_PALETTE, palette);
        }
        edit.apply();
    }

    public static String pluginKey(String packageName, String id) {
        return PLUGIN_PREFIX + packageName + "/" + id;
    }

    public static boolean isPlugin(String key) {
        return key.startsWith(PLUGIN_PREFIX);
    }

    private static String pluginPackage(String key) {
        return key.substring(PLUGIN_PREFIX.length(), key.indexOf('/'));
    }

    public static String widgetKey(int appWidgetId) {
        return WIDGET_PREFIX + appWidgetId;
    }

    public static boolean isWidget(String key) {
        return key.startsWith(WIDGET_PREFIX);
    }

    public static int widgetId(String key) {
        return Integer.parseInt(key.substring(WIDGET_PREFIX.length()));
    }
}
