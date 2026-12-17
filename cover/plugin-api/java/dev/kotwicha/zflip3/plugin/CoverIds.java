package dev.kotwicha.zflip3.plugin;

import java.util.regex.Pattern;

final class CoverIds {
    private static final Pattern VALID = Pattern.compile("[A-Za-z0-9._-]+");

    private CoverIds() {
    }

    static String check(String id) {
        if (id == null || !VALID.matcher(id).matches()) {
            throw new IllegalArgumentException("Use only letters, digits, dots, dashes and underscores in an id: " + id);
        }
        return id;
    }
}
