package dev.kotwicha.kwsh;

import java.util.Arrays;

final class Mask {
    private static final int COOKIE_WAVES = 8;

    final int width;
    final int height;
    private final boolean[] cells;

    Mask(int width, int height) {
        this.width = width;
        this.height = height;
        cells = new boolean[width * height];
    }

    boolean get(int x, int y) {
        return x >= 0 && y >= 0 && x < width && y < height && cells[y * width + x];
    }

    void set(int x, int y) {
        if (x >= 0 && y >= 0 && x < width && y < height) {
            cells[y * width + x] = true;
        }
    }

    Mask rect(int x, int y, int w, int h) {
        int from = Math.max(0, x);
        int to = Math.min(width, x + w);
        for (int row = Math.max(0, y); row < Math.min(height, y + h) && from < to; row++) {
            Arrays.fill(cells, row * width + from, row * width + to, true);
        }
        return this;
    }

    Mask round(int x, int y, int w, int h, int radius) {
        for (int row = 0; row < h; row++) {
            double depth = Math.max(0, Math.max(radius - row - 0.5, row + 0.5 - (h - radius)));
            int cut = depth > 0 ? (int) Math.round(radius - Math.sqrt(Math.max(0, radius * radius - depth * depth))) : 0;
            rect(x + cut, y + row, w - cut * 2, 1);
        }
        return this;
    }

    Mask disc(double cx, double cy, double radius) {
        return cookie(cx, cy, radius, 0);
    }

    Mask cookie(double cx, double cy, double radius, double depth) {
        int bottom = (int) Math.ceil(cy + radius);
        int right = (int) Math.ceil(cx + radius);
        for (int y = (int) Math.floor(cy - radius); y <= bottom; y++) {
            for (int x = (int) Math.floor(cx - radius); x <= right; x++) {
                double dx = x + 0.5 - cx;
                double dy = y + 0.5 - cy;
                double reach = depth == 0 ? radius : radius * (1 - depth + depth * Math.cos(COOKIE_WAVES * Math.atan2(dy, dx)));
                if (Math.hypot(dx, dy) <= reach) {
                    set(x, y);
                }
            }
        }
        return this;
    }

    Mask line(double x0, double y0, double x1, double y1, double radius) {
        double vx = x1 - x0;
        double vy = y1 - y0;
        double length = vx * vx + vy * vy;
        int bottom = (int) Math.ceil(Math.max(y0, y1) + radius);
        int right = (int) Math.ceil(Math.max(x0, x1) + radius);
        for (int y = (int) Math.floor(Math.min(y0, y1) - radius); y <= bottom; y++) {
            for (int x = (int) Math.floor(Math.min(x0, x1) - radius); x <= right; x++) {
                double dx = x + 0.5 - x0;
                double dy = y + 0.5 - y0;
                double along = Math.max(0, Math.min(1, (dx * vx + dy * vy) / length));
                if (Math.hypot(dx - along * vx, dy - along * vy) <= radius) {
                    set(x, y);
                }
            }
        }
        return this;
    }

    Mask keep(Mask other) {
        for (int index = 0; index < cells.length; index++) {
            cells[index] &= other.cells[index];
        }
        return this;
    }

    Mask cut(Mask other) {
        for (int index = 0; index < cells.length; index++) {
            cells[index] &= !other.cells[index];
        }
        return this;
    }

    Mask grow(int edge, int stretch) {
        Mask grown = new Mask(width, height);
        for (int y = 0; y < height; y++) {
            int x = 0;
            while (x < width) {
                if (!cells[y * width + x]) {
                    x++;
                    continue;
                }
                int end = x;
                while (end < width && cells[y * width + end]) {
                    end++;
                }
                for (int down = -edge; down <= edge; down++) {
                    int reach = edge - Math.abs(down) + stretch;
                    grown.rect(x - reach, y + down, end - x + reach * 2, 1);
                }
                x = end;
            }
        }
        return grown;
    }

    void paint(int[] pixels, int shift, int color) {
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (get(x - shift, y)) {
                    pixels[y * width + x] = color;
                }
            }
        }
    }
}
