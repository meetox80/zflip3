package dev.kotwicha.kwsh;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.ImageView;

import dev.kotwicha.zflip3.plugin.CoverMusic;

import java.util.Locale;

final class MusicView extends Board {
    private static final int ART = 56;
    private static final int ART_X = 13;
    private static final int ART_Y = 12;
    private static final int TEXT_X = 84;
    private static final int TEXT_WIDTH = 160;
    private static final int BUTTON_SPOT = 40;
    private static final int PLAY_SIZE = 33;

    private final CoverMusic music;
    private final Type type;
    private final View quiet;
    private final Board player;
    private final ImageView art;
    private final Ticker title;
    private final Ticker artist;
    private final ImageView play;
    private final Loaf loaf;
    private final PixelDrawable playLook;
    private final PixelDrawable pauseLook;
    private Bitmap shownArt;
    private boolean artReady;

    MusicView(Context context, CoverMusic music, Type type, View quiet) {
        super(context);
        this.music = music;
        this.type = type;
        this.quiet = quiet;
        addView(quiet);
        player = new Board(context, new PixelDrawable(Sheet.page(Ink.BLACK)));
        addView(player, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        art = (ImageView) player.put(picture(context, null), ART_X - Photo.MARGIN, ART_Y - Photo.MARGIN);
        title = player.put(new Ticker(context, type.heading, 20, Ink.WHITE), TEXT_X, 9, TEXT_WIDTH, 26);
        artist = player.put(new Ticker(context, type.text, 14, Ink.RED), TEXT_X, 33, TEXT_WIDTH, 20);
        loaf = player.put(new Loaf(context), 0, Loaf.TOP, Sheet.WIDTH, Loaf.HEIGHT);
        side(Sprite.PREVIOUS, 68, "Previous", music::previous);
        playLook = playButton(Sprite.PLAY);
        pauseLook = playButton(Sprite.PAUSE);
        play = (ImageView) player.put(picture(context, playLook), 128 - PLAY_SIZE / 2, 112 - PLAY_SIZE / 2);
        play.setOnClickListener(view -> music.toggle());
        side(Sprite.NEXT, 188, "Next", music::next);
        music.onChange(this::refresh);
        refresh();
    }

    private void side(Sprite sprite, int x, CharSequence label, Runnable action) {
        View view = picture(getContext(), PixelDrawable.pressable(spot(sprite, Ink.WHITE), spot(sprite, Ink.YELLOW)));
        view.setContentDescription(label);
        view.setOnClickListener(pressed -> action.run());
        player.put(view, x - BUTTON_SPOT / 2, 95);
    }

    private static Sheet spot(Sprite sprite, int color) {
        return new Sheet(BUTTON_SPOT, 34).sprite(sprite, BUTTON_SPOT / 2, 17, color);
    }

    private static PixelDrawable playButton(Sprite sprite) {
        return PixelDrawable.pressable(playFace(sprite, Ink.RED, Ink.WHITE), playFace(sprite, Ink.YELLOW, Ink.BLACK));
    }

    private static Sheet playFace(Sprite sprite, int color, int ink) {
        Sheet sheet = new Sheet(PLAY_SIZE, PLAY_SIZE);
        sheet.stamp(sheet.mask().cookie(PLAY_SIZE / 2.0, PLAY_SIZE / 2.0, PLAY_SIZE / 2.0, 0.09), color);
        return sheet.sprite(sprite, PLAY_SIZE / 2, PLAY_SIZE / 2, ink);
    }

    private void refresh() {
        boolean song = music.hasSong();
        player.setVisibility(song ? VISIBLE : GONE);
        quiet.setVisibility(song ? GONE : VISIBLE);
        if (!song) {
            return;
        }
        title.setText(music.title());
        artist.setText(music.artist().length() > 0 ? music.artist() : music.app());
        showArt(music.art());
        play.setImageDrawable(music.isPlaying() ? pauseLook : playLook);
        play.setContentDescription(music.isPlaying() ? "Pause" : "Play");
        loaf.refresh();
    }

    private void showArt(Bitmap bitmap) {
        if (artReady && bitmap == shownArt) {
            return;
        }
        artReady = true;
        shownArt = bitmap;
        art.setImageDrawable(bitmap != null ? Photo.framed(getResources(), bitmap, ART, ART) : new PixelDrawable(noArt()));
    }

    private Sheet noArt() {
        int size = ART + Photo.MARGIN * 2;
        Sheet sheet = new Sheet(size, size);
        sheet.sticker(sheet.mask().round(Sheet.SIDE, Sheet.SIDE, ART + 4, ART + 4, 8), Ink.WHITE);
        sheet.stamp(sheet.mask().round(Photo.MARGIN, Photo.MARGIN, ART, ART, 7), Ink.RED);
        sheet.stamp(sheet.mask().cookie(size / 2.0, size / 2.0, 20, 0.1), Ink.BLACK);
        return sheet.sprite(Sprite.SONG, size / 2, size / 2, Ink.WHITE);
    }

    private final class Loaf extends View {
        static final int TOP = 54;
        static final int HEIGHT = 40;

        private static final int LEFT = 12;
        private static final int WIDTH = 232;
        private static final int LOAF_Y = 23;
        private static final int TIME_LINE = 13;
        private static final int TOUCH_TOP = 17;
        private static final int GRAB = 14;
        private static final long TICK_MS = 250;

        private final int slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
        private final Runnable tick = this::refresh;
        private PixelDrawable look;
        private String drawn = "";
        private boolean grabbed;
        private float downX;
        private float downY;
        private float part;

        Loaf(Context context) {
            super(context);
        }

        void refresh() {
            removeCallbacks(tick);
            long duration = music.duration();
            if (duration > 0 && !grabbed) {
                part = Math.max(0f, Math.min(1f, music.position() / (float) duration));
            }
            String elapsed = clock((long) (part * duration));
            String wanted = duration <= 0 ? "" : Parts.loafEnd(WIDTH, part) + " " + elapsed + " " + duration;
            if (!wanted.equals(drawn)) {
                drawn = wanted;
                look = duration <= 0 ? null : new PixelDrawable(draw(elapsed, clock(duration)));
                setContentDescription(duration <= 0 ? null : elapsed);
                invalidate();
            }
            if (music.isPlaying() && duration > 0 && isShown()) {
                postDelayed(tick, TICK_MS);
            }
        }

        private String clock(long millis) {
            long seconds = millis / 1000;
            return seconds < 3600 ? String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)
                : String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
        }

        private Sheet draw(String elapsed, String total) {
            Sheet sheet = new Sheet(Sheet.WIDTH, HEIGHT);
            sheet.text(type.text, elapsed, TEXT_X, TIME_LINE, grabbed ? Ink.YELLOW : Ink.WHITE);
            sheet.text(type.text, total, LEFT + WIDTH, TIME_LINE, Ink.WHITE, 1f);
            Parts.loaf(sheet, LEFT, LOAF_Y, WIDTH, part);
            return sheet;
        }

        @Override
        public void onVisibilityAggregated(boolean visible) {
            super.onVisibilityAggregated(visible);
            if (visible) {
                refresh();
            } else {
                removeCallbacks(tick);
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (look != null) {
                look.draw(canvas);
            }
        }

        private float partAt(float x) {
            return Math.max(0f, Math.min(1f, (x / PixelDrawable.SCALE - LEFT) / WIDTH));
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    if (!music.canSeek() || event.getY() < TOUCH_TOP * PixelDrawable.SCALE) {
                        return false;
                    }
                    downX = event.getX();
                    downY = event.getY();
                    float end = LEFT + Parts.loafEnd(WIDTH, part);
                    grabbed = Math.abs(downX / PixelDrawable.SCALE - end) <= GRAB;
                    if (grabbed) {
                        getParent().requestDisallowInterceptTouchEvent(true);
                        refresh();
                    }
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (grabbed) {
                        part = partAt(event.getX());
                        refresh();
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    boolean tapped = Math.abs(event.getX() - downX) <= slop && Math.abs(event.getY() - downY) <= slop;
                    boolean dragged = grabbed && !tapped;
                    grabbed = false;
                    if (tapped || dragged) {
                        part = partAt(event.getX());
                        music.seekTo((long) (part * music.duration()));
                    }
                    drawn = "";
                    refresh();
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    grabbed = false;
                    drawn = "";
                    refresh();
                    return true;
                default:
                    return true;
            }
        }
    }
}
