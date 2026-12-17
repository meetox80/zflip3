package dev.kotwicha.kwsh;

record Spot(int x, int line, float anchor) {
    static Spot left(int x, int line) {
        return new Spot(x, line, 0f);
    }

    static Spot center(int x, int line) {
        return new Spot(x, line, 0.5f);
    }

    static Spot right(int x, int line) {
        return new Spot(x, line, 1f);
    }

    float start(float width) {
        return x - width * anchor;
    }
}
