package dev.kotwicha.kwsh;

import android.graphics.drawable.Drawable;

import java.util.Calendar;

final class Parts {
    static final int BUTTON_HEIGHT = 25 + Sheet.EDGE * 2;

    private static final int FOLD = 9;
    private static final int TAPE_WIDTH = 46;
    private static final int TAPE_HEIGHT = 11;
    private static final int TAPE_STRIPES = 10;
    private static final int LOAF_HEIGHT = 14;
    private static final int LOAF_CUTS = 14;
    private static final int CRUMBS = 6;
    private static final int HALFTONE_STEP = 5;
    private static final double HALFTONE_DOT = 5;
    private static final int TAPE_STEPS = 240;
    private static final int TAPE_LOOPS = 6;
    private static final int BUTTON_PADDING = 24;
    private static final double ICON_DEPTH = 0.08;
    private static final int BADGE_SCALE = 3;
    private static final int BADGE_OUT = 4;

    private Parts() {
    }

    static void paper(Sheet sheet, int x, int y, int w, int h, int color) {
        Mask shape = sheet.mask().rect(x, y, w, h - FOLD);
        for (int row = 0; row < FOLD; row++) {
            shape.rect(x, y + h - FOLD + row, w - row - 1, 1);
        }
        sheet.sticker(shape, color);
        for (int row = 0; row < FOLD; row++) {
            sheet.rect(x + w - FOLD - 1, y + h - FOLD - 1 + row, FOLD - row + 1, 1, Ink.BLACK);
        }
        for (int row = 0; row < FOLD - 2; row++) {
            sheet.rect(x + w - FOLD, y + h - FOLD + row, FOLD - 2 - row, 1, Ink.WHITE);
        }
    }

    static void tape(Sheet sheet, int cx, int y) {
        int x = cx - TAPE_WIDTH / 2;
        Mask strip = sheet.mask();
        Mask stripes = sheet.mask();
        for (int row = 0; row < TAPE_HEIGHT; row++) {
            int bite = row % 4 < 2 ? row % 4 : 4 - row % 4;
            strip.rect(x + bite, y + row, TAPE_WIDTH - bite * 2, 1);
            for (int at = -TAPE_HEIGHT; at < TAPE_WIDTH; at += TAPE_STRIPES) {
                stripes.rect(x + at + TAPE_HEIGHT - row, y + row, TAPE_STRIPES / 2, 1);
            }
        }
        sheet.edged(strip, 1, Ink.BLACK, Ink.WHITE);
        sheet.stamp(stripes.keep(strip), Ink.RED);
    }

    static void appIcon(Sheet sheet, Drawable icon, Drawable badge, int cx, int cy, int radius, int size) {
        sheet.stamp(sheet.mask().cookie(cx, cy, radius, ICON_DEPTH), Ink.BLACK);
        if (icon != null) {
            sheet.silhouette(icon, cx, cy, size, Ink.WHITE);
        }
        if (badge != null) {
            int wide = radius * BADGE_SCALE;
            sheet.drawable(badge, cx + radius + BADGE_OUT - wide, cy + radius + BADGE_OUT - wide, wide);
        }
    }

    static int loafEnd(int width, float part) {
        return Math.max(LOAF_HEIGHT, Math.round(width * part));
    }

    static void loaf(Sheet sheet, int x, int y, int width, float part) {
        int end = loafEnd(width, part);
        for (int at = x + end + CRUMBS; at < x + width - 2; at += CRUMBS) {
            sheet.rect(at, y + 6, 3, 3, Ink.WHITE);
        }
        sheet.sticker(sheet.mask().round(x, y, end, LOAF_HEIGHT, LOAF_HEIGHT / 2), Ink.YELLOW);
        for (int at = x + 9; at + 12 < x + end; at += LOAF_CUTS) {
            for (int row = 0; row < 8; row++) {
                sheet.rect(at + row, y + 10 - row, 3, 1, Ink.RED);
            }
        }
        sheet.rect(x + 6, y + 1, end - 14, 1, Ink.WHITE);
    }

    static void halftone(Sheet sheet, int reach, int color) {
        Mask dots = sheet.mask();
        for (int row = 0; row * HALFTONE_STEP < sheet.height + HALFTONE_STEP; row++) {
            for (int x = row % 2 * HALFTONE_STEP; x < reach; x += HALFTONE_STEP * 2) {
                int y = row * HALFTONE_STEP;
                double size = HALFTONE_DOT * (1 - (x + y * 0.8) / reach);
                if (size > 0.6) {
                    dots.disc(x, y, size);
                }
            }
        }
        sheet.stamp(dots, color);
    }

    static void looseTape(Sheet sheet) {
        Mask ribbon = sheet.mask();
        double fromX = 42;
        double fromY = 88;
        for (int step = 1; step <= TAPE_STEPS; step++) {
            double part = step / (double) TAPE_STEPS;
            double angle = part * TAPE_LOOPS * Math.PI * 2;
            double x = 42 + part * 222 - Math.sin(angle) * 13;
            double y = 112 - Math.cos(angle) * 9 - 15 * Math.max(0, 1 - part * 12);
            ribbon.line(fromX, fromY, x, y, 1.5);
            fromX = x;
            fromY = y;
        }
        sheet.edged(ribbon, 1, Ink.WHITE, Ink.BLACK);
    }

    static void cassette(Sheet sheet, int x, int y) {
        sheet.sticker(sheet.mask().round(x, y, 96, 62, 6), Ink.WHITE);
        Mask foot = sheet.mask();
        for (int row = 0; row < 12; row++) {
            foot.rect(x + 22 - row / 3, y + 50 + row, 52 + row / 3 * 2, 1);
        }
        sheet.edged(foot, 1, Ink.BLACK, Ink.WHITE);
        sheet.stamp(sheet.mask().disc(x + 32, y + 57, 2).disc(x + 64, y + 57, 2).rect(x + 45, y + 55, 6, 4), Ink.BLACK);
        Mask label = sheet.mask().round(x + 7, y + 6, 82, 39, 4);
        sheet.edged(label, 1, Ink.BLACK, Ink.YELLOW);
        sheet.stamp(sheet.mask().rect(x + 7, y + 17, 82, 22).keep(label), Ink.RED);
        sheet.rect(x + 14, y + 12, 68, 1, Ink.BLACK);
        sheet.edged(sheet.mask().round(x + 18, y + 19, 60, 18, 9), 1, Ink.WHITE, Ink.BLACK);
        for (int side = -1; side <= 1; side += 2) {
            reel(sheet, x + 48 + side * 20, y + 28);
        }
        sheet.rect(x + 41, y + 23, 14, 10, Ink.WHITE);
        sheet.rect(x + 42, y + 24, 12, 8, Ink.BLUE);
        for (int corner = 0; corner < 4; corner++) {
            sheet.stamp(sheet.mask().disc(x + 4 + corner % 2 * 88, y + 4 + corner / 2 * 54, 1.5), Ink.BLACK);
        }
    }

    private static void reel(Sheet sheet, int cx, int cy) {
        sheet.stamp(sheet.mask().disc(cx, cy, 7), Ink.WHITE);
        Mask teeth = sheet.mask().disc(cx, cy, 4.5);
        for (int index = 0; index < 6; index++) {
            double angle = index * Math.PI / 3;
            teeth.cut(sheet.mask().disc(cx + Math.sin(angle) * 4, cy - Math.cos(angle) * 4, 1));
        }
        sheet.stamp(teeth, Ink.BLACK);
    }

    static void segments(Sheet sheet, int x, int y, int count, int on, int w, int h, int step, int color) {
        for (int index = 0; index < count; index++) {
            int left = x + index * step;
            sheet.stamp(sheet.mask().round(left, y, w, h, Math.min(5, w / 2)), index < on ? color : Ink.WHITE);
            if (index >= on) {
                sheet.stamp(sheet.mask().round(left + 2, y + 2, w - 4, h - 4, Math.max(1, Math.min(3, w / 2 - 2))), Ink.BLACK);
            }
        }
    }

    static void alarmClock(Sheet sheet, int cx, int cy, int radius, Calendar time) {
        Mask back = sheet.mask().line(cx, cy - radius, cx, cy - radius * 1.2, 2.5);
        for (int side = -1; side <= 1; side += 2) {
            back.disc(cx + side * radius * 0.72, cy - radius * 0.82, radius * 0.4);
            back.line(cx + side * radius * 0.5, cy + radius * 0.7, cx + side * radius * 0.82, cy + radius * 1.12, 3);
        }
        sheet.sticker(back, Ink.RED);
        sheet.sticker(sheet.mask().disc(cx, cy, radius), Ink.RED);
        sheet.edged(sheet.mask().disc(cx, cy, radius - 5), 1, Ink.BLACK, Ink.WHITE);
        Mask marks = sheet.mask();
        for (int index = 0; index < 12; index++) {
            double angle = index * Math.PI / 6;
            marks.disc(Math.round(cx + Math.sin(angle) * (radius - 8)), Math.round(cy - Math.cos(angle) * (radius - 8)), index % 3 == 0 ? 1.8 : 0.8);
        }
        sheet.stamp(marks, Ink.BLACK);
        double minute = time.get(Calendar.MINUTE) * Math.PI / 30;
        double hour = (time.get(Calendar.HOUR) + time.get(Calendar.MINUTE) / 60.0) * Math.PI / 6;
        sheet.stamp(hand(sheet, cx, cy, hour, radius * 0.4, 2), Ink.BLACK);
        sheet.stamp(hand(sheet, cx, cy, minute, radius * 0.6, 1.2), Ink.RED);
        sheet.stamp(sheet.mask().disc(cx, cy, 2.5), Ink.BLACK);
    }

    private static Mask hand(Sheet sheet, int cx, int cy, double angle, double length, double thickness) {
        return sheet.mask().line(cx, cy, cx + Math.sin(angle) * length, cy - Math.cos(angle) * length, thickness);
    }

    static void calendar(Sheet sheet, Type type, int x, int y, int w, int h, int size, String weekday, String day) {
        int top = Math.round(h * 0.3f);
        Mask page = sheet.mask().round(x, y, w, h, 6);
        sheet.sticker(page, Ink.WHITE);
        sheet.stamp(sheet.mask().rect(x, y, w, top).keep(page), Ink.RED);
        sheet.rect(x, y + top, w, 2, Ink.BLACK);
        for (float at : new float[] {0.25f, 0.75f}) {
            sheet.edged(sheet.mask().round(Math.round(x + w * at) - 2, y - 4, 5, 10, 2), 1, Ink.BLACK, Ink.WHITE);
        }
        if (weekday != null) {
            sheet.text(type.text, weekday, x + w / 2, y + top - 4, Ink.WHITE, 0.5f);
        }
        sheet.text(type.digits(size), day, x + w / 2, Math.round(y + top + (h - top) / 2f + size * 0.37f), Ink.BLACK, 0.5f);
    }

    static void padlock(Sheet sheet, int cx, int cy) {
        Mask shackle = sheet.mask().round(cx - 13, cy - 24, 26, 34, 13);
        shackle.cut(sheet.mask().round(cx - 7, cy - 18, 14, 34, 7));
        sheet.sticker(shackle, Ink.WHITE);
        sheet.sticker(sheet.mask().round(cx - 20, cy - 4, 40, 30, 6), Ink.YELLOW);
        sheet.stamp(sheet.mask().disc(cx, cy + 7, 4).rect(cx - 2, cy + 8, 4, 10), Ink.BLACK);
    }

    static int buttonWidth(Type type, CharSequence label) {
        return Type.width(type.text, label) + BUTTON_PADDING;
    }

    static PixelDrawable button(Type type, CharSequence label, int width, int color, int ink) {
        return PixelDrawable.pressable(buttonFace(type, label, width, color, ink), buttonFace(type, label, width, Ink.WHITE, Ink.BLACK));
    }

    static Sheet buttonFace(Type type, CharSequence label, int width, int color, int ink) {
        Sheet sheet = new Sheet(width + Sheet.SIDE * 2, BUTTON_HEIGHT);
        sheet.sticker(sheet.mask().round(Sheet.SIDE, Sheet.EDGE, width, BUTTON_HEIGHT - Sheet.EDGE * 2, 12), color);
        return sheet.text(type.text, label, sheet.width / 2, Sheet.EDGE + 17, ink, 0.5f);
    }
}
