package dev.kotwicha.kwsh;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.ColorDrawable;
import android.text.StaticLayout;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import dev.kotwicha.zflip3.plugin.CoverNotification;

import java.util.ArrayList;
import java.util.List;

final class DetailsView extends Board {
    private static final int LEFT = 16;
    private static final int TEXT_WIDTH = 222;
    private static final int PAPER_X = 7;
    private static final int PAPER_TOP = 10;
    private static final int PAPER_WIDTH = 241;
    private static final int PAPER_MARGIN = 6;
    private static final int TITLE_LINES = 3;
    private static final int PICTURE_WIDTH = 206;
    private static final int PICTURE_MIN = 40;
    private static final int PICTURE_MAX = 150;
    private static final int OPEN_WIDTH = 132;
    private static final int CLEAR_WIDTH = 78;
    private static final int BUTTON_GAP = 12;
    private static final int REPLY_HEIGHT = 30;
    private static final int REPLY_STEP = 39;
    private static final int REPLY_GAP = 12;
    private static final int CONFIRM_HEIGHT = 39;
    private static final int CONFIRM_WIDTH = 108;

    private final Type type;
    private final CoverNotification notification;
    private final List<View> bubbles = new ArrayList<>();
    private Board confirm;
    private CharSequence chosen;

    DetailsView(Context context, Type type, CoverNotification notification) {
        super(context, new ColorDrawable(Ink.RED));
        this.type = type;
        this.notification = notification;
        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(OVER_SCROLL_NEVER);
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(column, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        LinearLayout note = new LinearLayout(context);
        note.setOrientation(LinearLayout.VERTICAL);
        note.setMinimumHeight(Sheet.HEIGHT * PixelDrawable.SCALE);
        note.setBackground(new PaperDrawable(PAPER_X, PAPER_TOP, PAPER_WIDTH, PAPER_MARGIN, notification.isSilent() ? Ink.WHITE : Ink.YELLOW));
        column.addView(note, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        note.addView(head());
        Bitmap picture = notification.picture();
        if (picture != null) {
            note.addView(photo(picture));
        }
        View buttons = buttons();
        if (buttons != null) {
            note.addView(buttons);
        }
        List<String> replies = notification.replies();
        if (!replies.isEmpty()) {
            column.addView(replies(replies));
            confirm = confirmBar();
            addView(confirm, new LayoutParams(LayoutParams.MATCH_PARENT, CONFIRM_HEIGHT * PixelDrawable.SCALE, Gravity.BOTTOM));
        }
    }

    private View head() {
        CharSequence app = notification.app();
        CharSequence title = notification.title();
        CharSequence text = notification.text();
        StaticLayout titleLines = TextUtils.isEmpty(title) || TextUtils.equals(title, app) ? null : Sheet.paragraph(type.text, title, TEXT_WIDTH, TITLE_LINES);
        StaticLayout textLines = TextUtils.isEmpty(text) ? null : Sheet.paragraph(type.text, text, TEXT_WIDTH, Integer.MAX_VALUE);
        int line = 65;
        int titleLine = line;
        if (titleLines != null) {
            line += titleLines.getLineCount() * Type.LINE + 3;
        }
        int textLine = line;
        if (textLines != null) {
            line += textLines.getLineCount() * Type.LINE;
        }
        Sheet sheet = new Sheet(Sheet.WIDTH, line - 4);
        Parts.tape(sheet, Sheet.WIDTH / 2, 4);
        sheet.sprite(Sprite.BACK, 20, 33, Ink.BLACK);
        Parts.appIcon(sheet, notification.icon(), notification.badge(), 43, 33, 14, 18);
        String time = DateFormat.format(DateFormat.is24HourFormat(getContext()) ? "HH:mm" : "h:mm a", notification.time()).toString();
        int timeWidth = Type.width(type.text, time);
        sheet.heading(type, app, 238 - timeWidth - 8 - 64, 64, 41, Ink.BLACK, 0f);
        sheet.text(type.text, time, 238, 39, Ink.BLACK, 1f);
        if (titleLines != null) {
            sheet.paragraph(titleLines, LEFT, titleLine, Ink.BLACK);
            for (int index = 0; index < titleLines.getLineCount(); index++) {
                sheet.rect(LEFT + Math.round(titleLines.getLineLeft(index)), titleLine + index * Type.LINE + 3, Math.round(titleLines.getLineWidth(index)), 1, Ink.RED);
            }
        }
        if (textLines != null) {
            sheet.paragraph(textLines, LEFT, textLine, Ink.BLACK);
        }
        Board head = new Board(getContext());
        View words = head.put(picture(getContext(), new PixelDrawable(sheet)), 0, 0);
        words.setContentDescription(app + ", " + time + ", " + title + (TextUtils.isEmpty(text) ? "" : ", " + text));
        head.hotspot(0, 10, 60, 44, "Back", notification::close);
        return head;
    }

    private View photo(Bitmap picture) {
        int height = Math.max(PICTURE_MIN, Math.min(PICTURE_MAX, Math.round(PICTURE_WIDTH * picture.getHeight() / (float) picture.getWidth())));
        Board holder = new Board(getContext());
        holder.put(picture(getContext(), Photo.framed(getResources(), picture, PICTURE_WIDTH, height)), PAPER_X + (PAPER_WIDTH - PICTURE_WIDTH) / 2 - Photo.MARGIN, 4);
        return holder;
    }

    private View buttons() {
        if (!notification.canOpen() && !notification.canClear()) {
            return null;
        }
        Board row = new Board(getContext());
        int width = (notification.canOpen() ? OPEN_WIDTH : 0) + (notification.canClear() ? CLEAR_WIDTH : 0)
            + (notification.canOpen() && notification.canClear() ? BUTTON_GAP : 0);
        int x = PAPER_X + (PAPER_WIDTH - width) / 2;
        if (notification.canOpen()) {
            showOpen(row, x, "Open app");
            x += OPEN_WIDTH + BUTTON_GAP;
        }
        if (notification.canClear()) {
            row.button(type, "Clear", x, 10, CLEAR_WIDTH, Ink.BLACK, Ink.WHITE, notification::clear);
        }
        row.setPadding(0, 0, 0, 20 * PixelDrawable.SCALE);
        return row;
    }

    private void showOpen(Board row, int x, CharSequence label) {
        View[] button = new View[1];
        button[0] = row.button(type, label, x, 10, OPEN_WIDTH, Ink.RED, Ink.WHITE, () -> {
            if (notification.open()) {
                row.removeView(button[0]);
                showOpen(row, x, "Open your phone");
            }
        });
    }

    private View replies(List<String> words) {
        Board area = new Board(getContext());
        int limit = Sheet.WIDTH - Sheet.SIDE * 2 - 8;
        int y = 6;
        int index = 0;
        while (index < words.size()) {
            int end = index;
            int width = 0;
            while (end < words.size()) {
                int next = width + (end > index ? REPLY_GAP : 0) + replyWidth(words.get(end));
                if (next > limit && end > index) {
                    break;
                }
                width = next;
                end++;
            }
            int x = (Sheet.WIDTH - width) / 2;
            for (; index < end; index++) {
                addReply(area, words.get(index), x, y);
                x += replyWidth(words.get(index)) + REPLY_GAP;
            }
            y += REPLY_STEP;
        }
        area.setPadding(0, 0, 0, (CONFIRM_HEIGHT + 4) * PixelDrawable.SCALE);
        return area;
    }

    private int replyWidth(CharSequence word) {
        return Math.max(REPLY_HEIGHT, Type.width(type.text, word) + 22);
    }

    private void addReply(Board area, CharSequence word, int x, int y) {
        View bubble = picture(getContext(), PixelDrawable.selectable(reply(word, Ink.WHITE), reply(word, Ink.YELLOW)));
        bubble.setContentDescription(word);
        bubble.setOnClickListener(view -> {
            choose(word);
            for (View other : bubbles) {
                other.setSelected(other == view);
            }
        });
        bubbles.add(bubble);
        area.put(bubble, x - Sheet.SIDE, y - Sheet.EDGE);
    }

    private Sheet reply(CharSequence word, int color) {
        Sheet sheet = new Sheet(replyWidth(word) + Sheet.SIDE * 2, REPLY_HEIGHT + Sheet.EDGE * 2);
        sheet.sticker(sheet.mask().round(Sheet.SIDE, Sheet.EDGE, sheet.width - Sheet.SIDE * 2, REPLY_HEIGHT, 12), color);
        return sheet.text(type.text, word, sheet.width / 2, Sheet.EDGE + 20, Ink.BLACK, 0.5f);
    }

    private void choose(CharSequence word) {
        chosen = word;
        confirm.setVisibility(word == null ? GONE : VISIBLE);
    }

    private Board confirmBar() {
        Sheet sheet = new Sheet(Sheet.WIDTH, CONFIRM_HEIGHT).fill(Ink.BLACK);
        sheet.rect(0, 2, Sheet.WIDTH, 2, Ink.WHITE);
        Board bar = new Board(getContext(), new PixelDrawable(sheet));
        bar.setClickable(true);
        bar.button(type, "Cancel", 12, 9, CONFIRM_WIDTH, Ink.BLUE, Ink.WHITE, () -> {
            choose(null);
            for (View bubble : bubbles) {
                bubble.setSelected(false);
            }
        });
        bar.button(type, "Send", 136, 9, CONFIRM_WIDTH, Ink.RED, Ink.WHITE, () -> {
            if (chosen != null) {
                notification.reply(chosen);
            }
        });
        bar.setVisibility(GONE);
        return bar;
    }
}
