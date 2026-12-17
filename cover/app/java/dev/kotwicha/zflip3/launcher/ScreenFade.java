package dev.kotwicha.zflip3.launcher;

import android.app.Activity;
import android.os.FileObserver;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import dev.kotwicha.zflip3.daemon.CoverCommands;
import dev.kotwicha.zflip3.ui.Motion;

final class ScreenFade {
    private static final long IN_MS = 200;
    private static final long FIRST_FRAME_LIMIT_MS = 500;
    private static final long STILL_ON_MS = 1000;

    private final Activity activity;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable begin = this::begin;
    private final Runnable recover = this::show;
    private final FileObserver daemonSignals;
    private Runnable afterOut;
    private boolean showing;
    private int request;

    ScreenFade(Activity activity) {
        this.activity = activity;
        daemonSignals = new FileObserver(CoverCommands.directory(activity), FileObserver.CLOSE_WRITE) {
            @Override
            public void onEvent(int event, String name) {
                if (CoverCommands.FADE_OUT.equals(name)) {
                    handler.post(() -> hide(null));
                } else if (CoverCommands.FADE_IN.equals(name)) {
                    handler.post(ScreenFade.this::show);
                }
            }
        };
    }

    private View content() {
        return activity.findViewById(android.R.id.content);
    }

    void start() {
        daemonSignals.startWatching();
    }

    void stop() {
        daemonSignals.stopWatching();
        clear();
        content().setAlpha(0f);
    }

    private void clear() {
        request++;
        handler.removeCallbacks(begin);
        handler.removeCallbacks(recover);
        content().animate().cancel();
        afterOut = null;
        showing = false;
    }

    void show() {
        if (showing) {
            return;
        }
        clear();
        showing = true;
        if (content().getAlpha() > 0f) {
            begin();
            return;
        }
        int current = request;
        View decor = activity.getWindow().getDecorView();
        decor.getViewTreeObserver().registerFrameCommitCallback(() -> handler.post(() -> {
            if (current == request) {
                begin();
            }
        }));
        decor.invalidate();
        handler.postDelayed(begin, FIRST_FRAME_LIMIT_MS);
    }

    private void begin() {
        handler.removeCallbacks(begin);
        content().animate().alpha(1f).setDuration(IN_MS).setInterpolator(Motion.SCRIM).start();
    }

    void hide(Runnable done) {
        clear();
        afterOut = done;
        content().animate().alpha(0f).setDuration(CoverCommands.FADE_OUT_MS).setInterpolator(Motion.SCRIM).withEndAction(() -> {
            afterOut = null;
            if (done != null) {
                done.run();
            }
        }).start();
        handler.postDelayed(recover, CoverCommands.FADE_OUT_MS + STILL_ON_MS);
    }

    boolean canReturn() {
        return afterOut != null;
    }

    boolean isDark() {
        return content().getAlpha() == 0f;
    }
}
