package dev.kotwicha.zflip3.plugins;

import android.content.Context;
import android.content.Intent;
import android.util.Log;

import dev.kotwicha.zflip3.daemon.CoverCommands;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class PluginStore {
    static final String ACTION_CHANGED = "dev.kotwicha.zflip3.PLUGINS_CHANGED";

    private static final String TAG = "Flip3Cover";
    private static final String FILE = "plugins";
    private static final String KEY_ENABLED = "enabled";
    private static final String KEY_PACKAGE = "package";
    private static final String KEY_SIGNER = "signer";
    private static final String KEY_PROBLEMS = "problems";
    private static final String KEY_TIME = "time";
    private static final String KEY_TRACE = "trace";
    private static final String KEY_STOPPED = "stopped";
    private static final String KEY_CRASHES = "crashes";
    private static final long REPEAT_MS = 5 * 60 * 1000L;
    private static final int PAUSE_AFTER = 3;
    private static final int TRACE_LIMIT = 8000;

    static final class Problem {
        final long time;
        final String trace;
        final boolean stopped;

        private Problem(long time, String trace, boolean stopped) {
            this.time = time;
            this.trace = trace;
            this.stopped = stopped;
        }
    }

    private final Context context;

    PluginStore(Context context) {
        this.context = context.getApplicationContext();
    }

    private JSONObject read() {
        File file = new File(context.createDeviceProtectedStorageContext().getFilesDir(), FILE);
        if (!file.exists()) {
            return new JSONObject();
        }
        try {
            return new JSONObject(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
        } catch (IOException | JSONException damaged) {
            Log.e(TAG, "Could not read the plugin list", damaged);
            return new JSONObject();
        }
    }

    private interface Change {
        void apply(JSONObject state) throws JSONException;
    }

    private synchronized void update(Change change) {
        JSONObject state = read();
        try {
            change.apply(state);
        } catch (JSONException failed) {
            throw new IllegalStateException(failed);
        }
        CoverCommands.write(context, FILE, state.toString());
    }

    Map<String, String> enabled() {
        Map<String, String> result = new LinkedHashMap<>();
        JSONArray list = read().optJSONArray(KEY_ENABLED);
        for (int index = 0; list != null && index < list.length(); index++) {
            JSONObject entry = list.optJSONObject(index);
            if (entry != null) {
                result.put(entry.optString(KEY_PACKAGE), entry.optString(KEY_SIGNER));
            }
        }
        return result;
    }

    private static void putEnabled(JSONObject state, Map<String, String> enabled) throws JSONException {
        JSONArray list = new JSONArray();
        for (Map.Entry<String, String> entry : enabled.entrySet()) {
            list.put(new JSONObject().put(KEY_PACKAGE, entry.getKey()).put(KEY_SIGNER, entry.getValue()));
        }
        state.put(KEY_ENABLED, list);
    }

    void enable(PluginInfo plugin) {
        Map<String, String> enabled = enabled();
        enabled.put(plugin.packageName, plugin.signer);
        update(state -> {
            putEnabled(state, enabled);
            clearProblem(state, plugin.packageName);
            state.remove(KEY_CRASHES);
        });
    }

    void disable(String packageName) {
        Map<String, String> enabled = enabled();
        if (enabled.remove(packageName) != null) {
            update(state -> putEnabled(state, enabled));
        }
    }

    void forget(String packageName) {
        disable(packageName);
        update(state -> clearProblem(state, packageName));
    }

    void move(String packageName, int by) {
        Map<String, String> enabled = enabled();
        List<String> order = new ArrayList<>(enabled.keySet());
        int from = order.indexOf(packageName);
        int to = from + by;
        if (from < 0 || to < 0 || to >= order.size()) {
            return;
        }
        order.remove(from);
        order.add(to, packageName);
        Map<String, String> sorted = new LinkedHashMap<>();
        for (String name : order) {
            sorted.put(name, enabled.get(name));
        }
        update(state -> putEnabled(state, sorted));
    }

    Problem problem(String packageName) {
        JSONObject problems = read().optJSONObject(KEY_PROBLEMS);
        JSONObject entry = problems == null ? null : problems.optJSONObject(packageName);
        return entry == null ? null : new Problem(entry.optLong(KEY_TIME), entry.optString(KEY_TRACE), entry.optBoolean(KEY_STOPPED));
    }

    void clearProblem(String packageName) {
        update(state -> clearProblem(state, packageName));
    }

    private static void clearProblem(JSONObject state, String packageName) {
        JSONObject problems = state.optJSONObject(KEY_PROBLEMS);
        if (problems != null) {
            problems.remove(packageName);
        }
    }

    boolean recordProblem(String packageName, Throwable error) {
        long now = System.currentTimeMillis();
        Problem previous = problem(packageName);
        boolean stop = previous != null && now - previous.time < REPEAT_MS;
        String trace = Log.getStackTraceString(error);
        String text = trace.isEmpty() ? error.toString() : trace;
        Map<String, String> enabled = enabled();
        update(state -> {
            JSONObject problems = state.optJSONObject(KEY_PROBLEMS);
            if (problems == null) {
                problems = new JSONObject();
                state.put(KEY_PROBLEMS, problems);
            }
            problems.put(packageName, new JSONObject()
                .put(KEY_TIME, now)
                .put(KEY_TRACE, text.substring(0, Math.min(TRACE_LIMIT, text.length())))
                .put(KEY_STOPPED, stop));
            if (stop) {
                enabled.remove(packageName);
                putEnabled(state, enabled);
            }
        });
        return stop;
    }

    void recordCrash() {
        long now = System.currentTimeMillis();
        update(state -> {
            JSONArray recent = new JSONArray();
            JSONArray crashes = state.optJSONArray(KEY_CRASHES);
            for (int index = 0; crashes != null && index < crashes.length(); index++) {
                if (now - crashes.optLong(index) < REPEAT_MS) {
                    recent.put(crashes.optLong(index));
                }
            }
            state.put(KEY_CRASHES, recent.put(now));
        });
    }

    boolean isPaused() {
        JSONArray crashes = read().optJSONArray(KEY_CRASHES);
        return crashes != null && crashes.length() >= PAUSE_AFTER;
    }

    void resume() {
        update(state -> state.remove(KEY_CRASHES));
    }

    static Intent changedIntent(Context context) {
        return new Intent(ACTION_CHANGED).setPackage(context.getPackageName()).addFlags(Intent.FLAG_RECEIVER_FOREGROUND);
    }
}
