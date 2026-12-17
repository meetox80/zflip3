package dev.kotwicha.zflip3.plugins;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.provider.Settings;
import android.text.TextUtils;
import android.text.format.DateUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import dev.kotwicha.zflip3.R;
import dev.kotwicha.zflip3.daemon.CoverCommands;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class PluginsActivity extends Activity {
    private static final String EXTRA_PLUGIN = "plugin";
    private static final long UNRESPONSIVE_MS = 3000;

    private static final class Entry {
        PluginInfo info;
        CharSequence label;
        Drawable icon;
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final BroadcastReceiver packageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refresh();
        }
    };
    private PluginStore store;
    private LinearLayout page;
    private String selected;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new PluginStore(this);
        selected = getIntent().getStringExtra(EXTRA_PLUGIN);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(page, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        scroll.setClipToPadding(false);
        scroll.setOnApplyWindowInsetsListener((view, insets) -> {
            android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsets.CONSUMED;
        });
        setContentView(scroll);
    }

    @Override
    protected void onStart() {
        super.onStart();
        IntentFilter filter = new IntentFilter(Intent.ACTION_PACKAGE_ADDED);
        filter.addAction(Intent.ACTION_PACKAGE_REPLACED);
        filter.addAction(Intent.ACTION_PACKAGE_FULLY_REMOVED);
        filter.addDataScheme("package");
        registerReceiver(packageReceiver, filter);
        refresh();
    }

    @Override
    protected void onStop() {
        unregisterReceiver(packageReceiver);
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        worker.shutdown();
        super.onDestroy();
    }

    private void refresh() {
        worker.execute(() -> {
            List<Entry> entries = new ArrayList<>();
            List<String> order = new ArrayList<>(store.enabled().keySet());
            List<PluginInfo> found = new ArrayList<>();
            if (selected == null) {
                found.addAll(PluginInfo.scan(this));
            } else {
                PluginInfo one = PluginInfo.read(this, selected);
                if (one != null) {
                    found.add(one);
                }
            }
            for (PluginInfo info : found) {
                Entry entry = new Entry();
                entry.info = info;
                entry.label = info.label(this);
                entry.icon = getPackageManager().getApplicationIcon(info.app);
                entries.add(entry);
            }
            entries.sort((a, b) -> {
                int first = order.indexOf(a.info.packageName);
                int second = order.indexOf(b.info.packageName);
                if (first >= 0 || second >= 0) {
                    return first < 0 ? 1 : second < 0 ? -1 : Integer.compare(first, second);
                }
                return a.label.toString().compareToIgnoreCase(b.label.toString());
            });
            handler.post(() -> show(entries));
        });
    }

    private void show(List<Entry> entries) {
        if (isDestroyed()) {
            return;
        }
        page.removeAllViews();
        if (selected == null) {
            showList(entries);
        } else if (entries.isEmpty()) {
            finish();
        } else {
            showDetail(entries.get(0));
        }
    }

    private void showList(List<Entry> entries) {
        page.addView(title("Cover plugins"));
        if (store.isPaused()) {
            LinearLayout paused = group();
            paused.addView(body("The cover crashed several times in a row, so plugins are paused. Turn off the one you suspect, then resume.", true));
            paused.addView(action("Resume plugins", () -> {
                store.resume();
                notifyCover(false);
                refresh();
            }));
            page.addView(paused, groupParams());
        }
        if (entries.isEmpty()) {
            LinearLayout none = group();
            none.addView(body("No plugins installed. A plugin is a normal app, so install its APK and it shows up here.", true));
            page.addView(none, groupParams());
            return;
        }
        LinearLayout list = group();
        for (Entry entry : entries) {
            list.addView(row(entry));
        }
        page.addView(list, groupParams());
        if (entries.size() > 1) {
            page.addView(note("Plugins run in this order from top to bottom. When two change the same thing, the lower one wins."));
        }
    }

    private View row(Entry entry) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(20), dp(12), dp(20), dp(12));
        row.setMinimumHeight(dp(72));
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(attribute(android.R.attr.colorControlHighlight)), null, new android.graphics.drawable.ColorDrawable(-1)));
        row.setOnClickListener(view -> startActivity(new Intent(this, PluginsActivity.class).putExtra(EXTRA_PLUGIN, entry.info.packageName)));
        ImageView icon = new ImageView(this);
        icon.setImageDrawable(entry.icon);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(40), dp(40));
        iconParams.rightMargin = dp(16);
        row.addView(icon, iconParams);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        TextView name = text(17, android.R.attr.textColorPrimary);
        name.setText(entry.label);
        column.addView(name);
        TextView status = text(14, android.R.attr.textColorSecondary);
        status.setText(status(entry.info));
        column.addView(status);
        row.addView(column, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(toggle(entry));
        return row;
    }

    private String status(PluginInfo info) {
        PluginStore.Problem problem = store.problem(info.packageName);
        if (!info.isSupported()) {
            return "Needs a newer Flip3 Cover";
        }
        if (problem != null) {
            return problem.stopped ? "Turned off after it kept failing" : "Had a problem";
        }
        return info.versionName.isEmpty() ? info.packageName : "Version " + info.versionName;
    }

    private Switch toggle(Entry entry) {
        Switch toggle = new Switch(this);
        toggle.setContentDescription(entry.label);
        toggle.setChecked(store.enabled().containsKey(entry.info.packageName));
        toggle.setEnabled(entry.info.isSupported() || toggle.isChecked());
        toggle.setOnCheckedChangeListener((view, checked) -> {
            if (checked) {
                confirm(entry, toggle);
            } else {
                store.disable(entry.info.packageName);
                notifyCover(true);
                refresh();
            }
        });
        return toggle;
    }

    private void confirm(Entry entry, Switch toggle) {
        new AlertDialog.Builder(this)
            .setTitle("Turn on " + entry.label + "?")
            .setMessage("It will run inside Flip3 Cover and can do everything the cover can: read your notifications and calendar, control media, change settings and use the internet. Only turn on plugins you trust.")
            .setPositiveButton("Turn on", (dialog, which) -> {
                store.enable(entry.info);
                notifyCover(false);
                refresh();
            })
            .setNegativeButton("Cancel", (dialog, which) -> dialog.cancel())
            .setOnCancelListener(dialog -> refresh())
            .show();
    }

    private void showDetail(Entry entry) {
        PluginInfo info = entry.info;
        page.addView(title(entry.label));
        LinearLayout main = group();
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(20), dp(12), dp(20), dp(12));
        row.setMinimumHeight(dp(64));
        TextView label = text(17, android.R.attr.textColorPrimary);
        label.setText("Run on the cover");
        row.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(toggle(entry));
        main.addView(row);
        CharSequence description = info.app.loadDescription(getPackageManager());
        if (!TextUtils.isEmpty(description)) {
            main.addView(body(description, false));
        }
        main.addView(body((info.versionName.isEmpty() ? "" : "Version " + info.versionName + "\n") + info.packageName, false));
        page.addView(main, groupParams());

        LinearLayout actions = group();
        Intent preferences = new Intent(Intent.ACTION_APPLICATION_PREFERENCES).setPackage(info.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (preferences.resolveActivity(getPackageManager()) != null) {
            actions.addView(action("Plugin settings", () -> startActivity(preferences)));
        }
        Map<String, String> enabled = store.enabled();
        List<String> order = new ArrayList<>(enabled.keySet());
        int position = order.indexOf(info.packageName);
        if (position > 0) {
            actions.addView(action("Move up", () -> move(info, -1)));
        }
        if (position >= 0 && position < order.size() - 1) {
            actions.addView(action("Move down", () -> move(info, 1)));
        }
        actions.addView(action("App info", () -> startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", info.packageName, null)))));
        page.addView(actions, groupParams());

        PluginStore.Problem problem = store.problem(info.packageName);
        if (problem != null) {
            page.addView(note("Last problem, " + DateUtils.getRelativeTimeSpanString(problem.time)));
            LinearLayout trace = group();
            TextView text = body(problem.trace, false);
            text.setTypeface(Typeface.MONOSPACE);
            text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            text.setTextIsSelectable(true);
            trace.addView(text);
            trace.addView(action("Copy", () -> getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText(info.packageName, problem.trace))));
            page.addView(trace, groupParams());
        }
    }

    private void move(PluginInfo info, int by) {
        store.move(info.packageName, by);
        notifyCover(false);
        refresh();
    }

    private void notifyCover(boolean mustAnswer) {
        boolean[] answered = new boolean[1];
        sendOrderedBroadcast(PluginStore.changedIntent(this), null, new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                answered[0] = true;
            }
        }, handler, 0, null, null);
        if (mustAnswer) {
            handler.postDelayed(() -> {
                if (!answered[0]) {
                    restartCover();
                }
            }, UNRESPONSIVE_MS);
        }
    }

    private void restartCover() {
        List<ActivityManager.RunningAppProcessInfo> processes = getSystemService(ActivityManager.class).getRunningAppProcesses();
        if (processes == null) {
            return;
        }
        for (ActivityManager.RunningAppProcessInfo process : processes) {
            if (process.processName.equals(getPackageName())) {
                CoverCommands.command(this, "restart");
                Process.killProcess(process.pid);
            }
        }
    }

    private int dp(float value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics()));
    }

    private int attribute(int attribute) {
        TypedValue value = new TypedValue();
        getTheme().resolveAttribute(attribute, value, true);
        return value.resourceId != 0 ? getColor(value.resourceId) : value.data;
    }

    private TextView text(float size, int color) {
        TextView view = new TextView(this);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        view.setTextColor(attribute(color));
        return view;
    }

    private TextView title(CharSequence value) {
        TextView view = text(32, android.R.attr.textColorPrimary);
        view.setText(value);
        view.setPadding(dp(24), dp(56), dp(24), dp(20));
        return view;
    }

    private TextView note(CharSequence value) {
        TextView view = text(14, android.R.attr.textColorSecondary);
        view.setText(value);
        view.setPadding(dp(28), dp(12), dp(28), dp(8));
        return view;
    }

    private TextView body(CharSequence value, boolean primary) {
        TextView view = text(15, primary ? android.R.attr.textColorPrimary : android.R.attr.textColorSecondary);
        view.setText(value);
        view.setPadding(dp(20), dp(10), dp(20), dp(12));
        return view;
    }

    private TextView action(String label, Runnable run) {
        TextView view = text(17, android.R.attr.textColorPrimary);
        view.setText(label);
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setMinHeight(dp(56));
        view.setPadding(dp(20), 0, dp(20), 0);
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(attribute(android.R.attr.colorControlHighlight)), null, new android.graphics.drawable.ColorDrawable(-1)));
        view.setOnClickListener(pressed -> run.run());
        return view;
    }

    private LinearLayout group() {
        LinearLayout group = new LinearLayout(this);
        group.setOrientation(LinearLayout.VERTICAL);
        group.setPadding(0, dp(6), 0, dp(6));
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(getColor(R.color.settings_group));
        shape.setCornerRadius(dp(26));
        group.setBackground(shape);
        group.setClipToOutline(true);
        return group;
    }

    private LinearLayout.LayoutParams groupParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.leftMargin = dp(12);
        params.rightMargin = dp(12);
        params.bottomMargin = dp(12);
        return params;
    }
}
