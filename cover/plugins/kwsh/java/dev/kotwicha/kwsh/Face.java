package dev.kotwicha.kwsh;

import java.util.List;

record Face(String id, String label, int size, Spot hour, Spot minute, Spot info, int infoWidth, boolean paper, int left, int right) {
    private static final int FULL_WIDTH = 230;
    private static final int NARROW_WIDTH = 98;

    static final List<Face> ALL = List.of(
        new Face("corruption", "Corruption", 56, Spot.left(9, 124), Spot.right(248, 124), Spot.center(128, 119), NARROW_WIDTH, false, Ink.BLUE, Ink.MAGENTA),
        new Face("brick", "Brick", 58, Spot.left(9, 123), Spot.right(248, 123), Spot.center(128, 119), NARROW_WIDTH, false, Ink.BLUE, Ink.RED),
        new Face("note", "Note", 36, Spot.center(125, 72), null, Spot.center(126, 89), NARROW_WIDTH, true, Ink.RED, Ink.RED),
        new Face("goth", "Goth", 62, Spot.right(234, 52), Spot.right(234, 101), Spot.center(198, 120), FULL_WIDTH, false, Ink.BLACK, Ink.RED));

    String art() {
        return id + ".png";
    }
}
