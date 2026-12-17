package dev.kotwicha.kwsh;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.View;
import android.widget.ScrollView;

import dev.kotwicha.zflip3.plugin.Cover;
import dev.kotwicha.zflip3.plugin.CoverAlarm;
import dev.kotwicha.zflip3.plugin.CoverBrightness;
import dev.kotwicha.zflip3.plugin.CoverEvent;
import dev.kotwicha.zflip3.plugin.CoverIcon;
import dev.kotwicha.zflip3.plugin.CoverMusic;
import dev.kotwicha.zflip3.plugin.CoverNotification;
import dev.kotwicha.zflip3.plugin.CoverSkin;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class KwshSkin extends CoverSkin {
    private static final int CARD_HEIGHT = 63;
    private static final int CARD_WIDTH = 120;
    private static final int TILE = 59;
    private static final int FRAME = 4;
    private static final int COLOR_DOT = 18;
    private static final int REMOVE = 22;
    private static final int MINUTE_MS = 60000;
    private static final int CARDS_KEPT = 24;

    private final AssetManager assets;
    private final Type type;
    private final Map<String, Bitmap[]> cards = new LinkedHashMap<>(CARDS_KEPT, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Bitmap[]> eldest) {
            return size() > CARDS_KEPT;
        }
    };

    KwshSkin(AssetManager assets, Type type) {
        this.assets = assets;
        this.type = type;
    }

    private Sheet art(String name) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inScaled = false;
        try (InputStream in = assets.open(name)) {
            return new Sheet(Sheet.WIDTH, Sheet.HEIGHT).copy(BitmapFactory.decodeStream(in, null, options));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public Drawable pageBackground(Context context, String pageId) {
        return new ColorDrawable(Cover.PAGE_NOTIFICATIONS.equals(pageId) ? Ink.RED : Ink.BLACK);
    }

    private static View spoken(View view, CoverNotification notification) {
        CharSequence preview = notification.preview();
        view.setContentDescription(TextUtils.isEmpty(preview) ? notification.title() : notification.title() + ", " + preview);
        return view;
    }

    private Sheet card(CoverNotification notification, int height, int y, int color) {
        Sheet sheet = new Sheet(Sheet.WIDTH, height);
        Parts.paper(sheet, 9, y, 237, 51, color);
        Parts.appIcon(sheet, notification.icon(), notification.badge(), 31, y + 26, 14, 18);
        CharSequence preview = notification.preview();
        boolean single = TextUtils.isEmpty(preview);
        sheet.heading(type, notification.title(), 184, 53, y + (single ? 33 : 24), Ink.BLACK, 0f);
        return single ? sheet : sheet.text(type.text, Type.fit(type.text, preview, 180), 53, y + 42, Ink.BLACK);
    }

    @Override
    public View notificationCard(Context context, CoverNotification notification) {
        String key = notification.source().getKey() + notification.source().getPostTime() + notification.title() + notification.preview() + notification.isSilent();
        Bitmap[] looks = cards.computeIfAbsent(key, made -> new Bitmap[] {
            card(notification, CARD_HEIGHT, 7, notification.isSilent() ? Ink.WHITE : Ink.YELLOW).bitmap(),
            card(notification, CARD_HEIGHT, 7, notification.isSilent() ? Ink.YELLOW : Ink.WHITE).bitmap()
        });
        return spoken(Board.picture(context, new PixelDrawable(looks[0], looks[1], android.R.attr.state_pressed, 0)), notification);
    }

    @Override
    public View notificationPopup(Context context, CoverNotification notification) {
        Sheet normal = card(notification, 66, 10, Ink.YELLOW);
        Sheet pressed = card(notification, 66, 10, Ink.WHITE);
        Parts.tape(normal, Sheet.WIDTH / 2, 4);
        Parts.tape(pressed, Sheet.WIDTH / 2, 4);
        return spoken(Board.picture(context, PixelDrawable.pressable(normal, pressed)), notification);
    }

    @Override
    public View notificationAlert(Context context, CoverNotification notification) {
        Sheet sheet = Sheet.page(Ink.RED);
        Parts.paper(sheet, 18, 13, 220, 108, Ink.YELLOW);
        Parts.tape(sheet, Sheet.WIDTH / 2, 7);
        Parts.appIcon(sheet, notification.icon(), notification.badge(), 128, 47, 21, 26);
        sheet.heading(type, notification.title(), 200, 128, 88, Ink.BLACK, 0.5f);
        CharSequence preview = notification.preview();
        if (!TextUtils.isEmpty(preview)) {
            sheet.text(type.text, Type.fit(type.text, preview, 190), 128, 107, Ink.BLACK, 0.5f);
        }
        return spoken(Board.picture(context, new PixelDrawable(sheet)), notification);
    }

    @Override
    public View notificationDetails(Context context, CoverNotification notification) {
        return new DetailsView(context, type, notification);
    }

    @Override
    public View noNotifications(Context context) {
        Sheet sheet = art("note.png");
        sheet.text(type.heading, "Nothing", 126, 60, Ink.BLACK, 0.5f);
        sheet.text(type.heading, "new", 126, 78, Ink.BLACK, 0.5f);
        View view = Board.picture(context, new PixelDrawable(sheet));
        view.setContentDescription("Nothing new");
        return view;
    }

    @Override
    public View music(Context context, CoverMusic music) {
        Sheet sheet = Sheet.page(Ink.RED);
        Parts.halftone(sheet, 150, Ink.BLACK);
        Parts.looseTape(sheet);
        Parts.cassette(sheet, 16, 30);
        sheet.text(type.heading, "No music", 128, 55, Ink.WHITE);
        Board quiet = new Board(context, new PixelDrawable(sheet));
        quiet.setContentDescription("No music");
        quiet.button(type, "Play", 128, 68, 92, Ink.BLACK, Ink.WHITE, music::resumeLast);
        return new MusicView(context, music, type, quiet);
    }

    @Override
    public View alarm(Context context, CoverAlarm alarm) {
        Sheet sheet = Sheet.page(Ink.YELLOW);
        Calendar time = Calendar.getInstance();
        if (alarm == null) {
            Parts.alarmClock(sheet, 47, 69, 33, time);
            sheet.text(type.heading, "No alarms", 98, 62, Ink.BLACK);
            sheet.text(type.text, "in the next 24 hours", 98, 82, Ink.BLACK);
            Board board = new Board(context, new PixelDrawable(sheet));
            board.setContentDescription("No alarms in the next 24 hours");
            return board;
        }
        long left = Math.max(0, (alarm.time() - time.getTimeInMillis() + MINUTE_MS - 1) / MINUTE_MS);
        time.setTimeInMillis(alarm.time());
        Parts.alarmClock(sheet, 47, 69, 33, time);
        boolean fullDay = DateFormat.is24HourFormat(context);
        CharSequence clock = DateFormat.format(fullDay ? "HH:mm" : "h:mm", time);
        String when = DateFormat.format(fullDay ? "EEE" : "EEE a", time) + ", " + remaining(left);
        sheet.text(type.text, "Next alarm", 98, 24, Ink.BLACK);
        sheet.sticker(sheet.letters(type.digits(48), clock, 97, 66, 0f), Ink.WHITE);
        sheet.text(type.text, Type.fit(type.text, when, 152), 98, 86, Ink.BLACK);
        Board board = new Board(context, new PixelDrawable(sheet));
        board.setContentDescription("Next alarm, " + clock + ", " + when);
        board.button(type, "Dismiss", 99, 96, 138, Ink.RED, Ink.WHITE, alarm::dismiss);
        return board;
    }

    private static String remaining(long minutes) {
        if (minutes < 60) {
            return "in " + minutes + " min";
        }
        return "in " + minutes / 60 + " h" + (minutes % 60 == 0 ? "" : " " + minutes % 60 + " min");
    }

    @Override
    public View schedule(Context context, List<CoverEvent> events) {
        Sheet sheet = Sheet.page(Ink.RED);
        Calendar now = Calendar.getInstance();
        Parts.calendar(sheet, type, events.isEmpty() ? 18 : 11, 24, 76, 88, 54, DateFormat.format("EEE", now).toString(), DateFormat.format("d", now).toString());
        if (events.isEmpty()) {
            sheet.text(type.text, "Today's schedule", 112, 40, Ink.WHITE);
            sheet.text(type.heading, "No events", 112, 72, Ink.WHITE);
            sheet.text(type.heading, "today", 112, 94, Ink.WHITE);
        }
        Board board = new Board(context, new PixelDrawable(sheet));
        if (events.isEmpty()) {
            board.setContentDescription("No events today");
            return board;
        }
        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        Board list = new Board(context);
        int y = Math.max(4, (Sheet.HEIGHT - events.size() * 42) / 2);
        for (CoverEvent event : events) {
            list.put(event(context, event), 0, y);
            y += 42;
        }
        list.setPadding(0, 0, 0, 4 * PixelDrawable.SCALE);
        scroll.addView(list);
        board.put(scroll, 100, 0, 156, Sheet.HEIGHT);
        return board;
    }

    private View event(Context context, CoverEvent event) {
        String hours = DateFormat.is24HourFormat(context) ? "HH:mm" : "h:mm a";
        String time = event.allDay() ? "All day" : DateFormat.format(hours, event.begin()) + " - " + DateFormat.format(hours, event.end());
        Sheet sheet = new Sheet(152, 40);
        Mask card = sheet.mask().round(Sheet.SIDE, Sheet.EDGE, 144, 36, 5);
        sheet.sticker(card, Ink.WHITE);
        sheet.stamp(sheet.mask().rect(Sheet.SIDE, Sheet.EDGE, 6, 36).keep(card), event.color() >>> 24 == 0 ? Ink.BLUE : event.color() | Ink.BLACK);
        sheet.text(type.text, Type.fit(type.text, event.title(), 126), 16, 17, Ink.BLACK);
        sheet.text(type.text, Type.fit(type.text, time, 126), 16, 32, Ink.RED);
        View view = Board.picture(context, new PixelDrawable(sheet));
        view.setContentDescription(event.title() + ", " + time);
        return view;
    }

    private Sheet addPage(int color, int ink) {
        Sheet sheet = Sheet.page(Ink.BLACK);
        Mask ring = sheet.mask().round(64, 14, 128, 78, 12).cut(sheet.mask().round(67, 17, 122, 72, 9));
        Mask gaps = sheet.mask();
        for (int index = 0; index < 10; index++) {
            gaps.rect(79 + index * 11, 10, 4, 90);
        }
        for (int index = 0; index < 6; index++) {
            gaps.rect(60, 28 + index * 10, 140, 4);
        }
        sheet.stamp(ring.cut(gaps), color == Ink.RED ? Ink.WHITE : color);
        sheet.stamp(sheet.mask().cookie(128, 53, 24, 0.1), color);
        sheet.sprite(Sprite.PLUS, 128, 53, ink);
        return sheet.text(type.text, "Add widget", 128, 114, Ink.WHITE, 0.5f);
    }

    @Override
    public View addWidget(Context context) {
        View view = Board.picture(context, PixelDrawable.pressable(addPage(Ink.RED, Ink.WHITE), addPage(Ink.YELLOW, Ink.BLACK)));
        view.setContentDescription("Add widget");
        return view;
    }

    @Override
    public View locked(Context context, CharSequence label) {
        Sheet sheet = Sheet.page(Ink.RED);
        Parts.padlock(sheet, 128, 40);
        sheet.heading(type, label, 230, 128, 94, Ink.WHITE, 0.5f);
        sheet.text(type.text, "Unlock your phone to view", 128, 113, Ink.WHITE, 0.5f);
        View view = Board.picture(context, new PixelDrawable(sheet));
        view.setContentDescription(label + ", unlock your phone to view");
        return view;
    }

    private static Sheet tileFace(CoverIcon icon, Drawable custom, boolean filled, int color, int ink) {
        Sheet sheet = new Sheet(TILE, TILE);
        double middle = TILE / 2.0;
        if (filled) {
            sheet.stamp(sheet.mask().cookie(middle, middle, middle, 0.1), color);
        } else {
            sheet.stamp(sheet.mask().disc(middle, middle, 27.4), Ink.WHITE);
            sheet.stamp(sheet.mask().disc(middle, middle, 25.4), color);
        }
        if (icon != null) {
            sheet.sprite(Icons.of(icon), TILE / 2, TILE / 2, ink);
        } else if (custom != null) {
            sheet.drawable(custom, TILE / 2 - 12, TILE / 2 - 12, 24);
        }
        return sheet;
    }

    @Override
    public Drawable tile(Context context, CoverIcon icon, Drawable custom, boolean on) {
        return PixelDrawable.pressable(tileFace(icon, custom, on, on ? Ink.RED : Ink.BLACK, Ink.WHITE), tileFace(icon, custom, on, Ink.YELLOW, Ink.BLACK));
    }

    @Override
    public View brightness(Context context, CoverBrightness brightness) {
        return new BrightnessView(context, type, brightness);
    }

    @Override
    public View volume(Context context) {
        return new VolumeView(context);
    }

    @Override
    public void onVolumeChanged(View view, CoverIcon icon, float level) {
        ((VolumeView) view).show(icon, level);
    }

    @Override
    public Drawable pageDot(Context context, String pageId, boolean selected) {
        int color = selected ? Ink.YELLOW : Ink.WHITE;
        Sprite sprite = Cover.PAGE_NOTIFICATIONS.equals(pageId) ? Sprite.MESSAGE : Cover.PAGE_CLOCK.equals(pageId) ? Sprite.HOME : null;
        Sheet sheet = new Sheet(sprite != null ? 15 : selected ? 15 : 10, 14);
        Mask mask = sprite != null ? sheet.place(sprite, 7, 7) : sheet.mask().round(selected ? 3 : 2, 5, selected ? 9 : 5, 5, 2);
        return new PixelDrawable(sheet.edged(mask, 1, Ink.BLACK, color));
    }

    @Override
    public boolean pageDotsOnTop() {
        return true;
    }

    private Sheet widgetFace(String pageId, int color) {
        Sheet sheet = new Sheet(CARD_WIDTH, 82);
        Parts.paper(sheet, Sheet.SIDE, Sheet.EDGE, 112, 78, color);
        if (Cover.PAGE_ALARM.equals(pageId)) {
            Parts.alarmClock(sheet, 60, 44, 23, Calendar.getInstance());
        } else if (Cover.PAGE_SCHEDULE.equals(pageId)) {
            Parts.calendar(sheet, type, 33, 15, 54, 55, 34, null, DateFormat.format("d", Calendar.getInstance()).toString());
        } else if (Cover.PAGE_MUSIC.equals(pageId)) {
            sheet.stamp(sheet.mask().cookie(60, 41, 27, 0.1), Ink.BLACK);
            sheet.sprite(Sprite.SONG, 60, 41, Ink.WHITE);
        }
        return sheet;
    }

    @Override
    public View widgetCard(Context context, String pageId, CharSequence label, Bitmap snapshot) {
        boolean drawn = Cover.PAGE_ALARM.equals(pageId) || Cover.PAGE_SCHEDULE.equals(pageId) || Cover.PAGE_MUSIC.equals(pageId);
        if (!drawn && snapshot == null) {
            return null;
        }
        Board board = new Board(context, PixelDrawable.selectable(widgetFace(pageId, Ink.WHITE), widgetFace(pageId, Ink.YELLOW)));
        board.setContentDescription(label);
        if (!drawn) {
            board.put(Board.picture(context, Photo.framed(context.getResources(), snapshot, 88, 46)), 60 - 44 - Photo.MARGIN, 39 - 23 - Photo.MARGIN);
        }
        return board;
    }

    @Override
    public Drawable previewFrame(Context context) {
        int width = Sheet.WIDTH / 2 + FRAME * 2;
        int height = Sheet.HEIGHT / 2 + FRAME * 2;
        Sheet sheet = new Sheet(width, height);
        sheet.edged(sheet.mask().round(2, 2, width - 4, height - 4, 6), 2, Ink.BLACK, Ink.WHITE);
        sheet.erase(sheet.mask().round(FRAME, FRAME, width - FRAME * 2, height - FRAME * 2, 4));
        return PixelDrawable.framing(sheet, FRAME);
    }

    @Override
    public float previewScale() {
        return 0.5f;
    }

    @Override
    public Drawable colorDot(Context context, int color, boolean selected) {
        Sheet sheet = new Sheet(COLOR_DOT, COLOR_DOT);
        double middle = COLOR_DOT / 2.0;
        if (selected) {
            sheet.stamp(sheet.mask().disc(middle, middle, 9), Ink.WHITE);
        }
        sheet.stamp(sheet.mask().disc(middle, middle, 7.5), Ink.BLACK);
        return new PixelDrawable(sheet.stamp(sheet.mask().disc(middle, middle, selected ? 5.5 : 6.5), color));
    }

    @Override
    public Drawable icon(Context context, CoverIcon icon) {
        if (icon != CoverIcon.REMOVE) {
            Sprite sprite = Icons.of(icon);
            return new PixelDrawable(new Sheet(sprite.width, sprite.height).sprite(sprite, sprite.width / 2, sprite.height / 2, Ink.WHITE));
        }
        Sheet sheet = new Sheet(REMOVE, REMOVE);
        sheet.stamp(sheet.mask().disc(REMOVE / 2.0, REMOVE / 2.0, 11), Ink.WHITE);
        sheet.stamp(sheet.mask().disc(REMOVE / 2.0, REMOVE / 2.0, 9), Ink.BLACK);
        return new PixelDrawable(sheet.sprite(Sprite.MINUS, REMOVE / 2, REMOVE / 2, Ink.WHITE));
    }

    @Override
    public View button(Context context, CharSequence label) {
        View view = Board.picture(context, Parts.button(type, label, Math.max(58, Parts.buttonWidth(type, label)), Ink.BLACK, Ink.WHITE));
        view.setContentDescription(label);
        return view;
    }

    @Override
    public View label(Context context, CharSequence text, boolean heading) {
        return new Label(context, type, text, heading);
    }
}
