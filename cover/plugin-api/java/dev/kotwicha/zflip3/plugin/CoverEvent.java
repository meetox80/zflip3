package dev.kotwicha.zflip3.plugin;

public record CoverEvent(CharSequence title, long begin, long end, boolean allDay, int color) {
}
