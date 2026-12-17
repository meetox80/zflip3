package dev.kotwicha.kwsh;

final class Ink {
    static final int BLACK = 0xFF000000;
    static final int WHITE = 0xFFFFFFFF;
    static final int RED = 0xFFFF0000;
    static final int YELLOW = 0xFFFFFF00;
    static final int GREEN = 0xFF00FF00;
    static final int CYAN = 0xFF00FFFF;
    static final int BLUE = 0xFF0000FF;
    static final int MAGENTA = 0xFFFF00FF;

    private Ink() {
    }

    static void stamp(int[] pixels, Mask mask, Mask edge, int fringe, int left, int right, int color) {
        edge.paint(pixels, 0, BLACK);
        mask.paint(pixels, -fringe, left);
        mask.paint(pixels, fringe, right);
        mask.paint(pixels, 0, color);
    }
}
