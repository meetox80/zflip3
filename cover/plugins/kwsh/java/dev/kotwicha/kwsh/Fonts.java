package dev.kotwicha.kwsh;

import android.content.res.AssetManager;
import android.graphics.Typeface;
import android.graphics.fonts.Font;
import android.graphics.fonts.FontFamily;
import android.graphics.fonts.FontStyle;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

final class Fonts {
    private static final String FILE = "GoogleSansFlex.ttf";
    private static final float MIN_OPTICAL_SIZE = 6f;
    private static final float MAX_OPTICAL_SIZE = 144f;

    private final AssetManager assets;
    private final Map<String, Typeface> cache = new HashMap<>();
    private ByteBuffer data;

    Fonts(AssetManager assets) {
        this.assets = assets;
    }

    Typeface get(int weight, int width, float size) {
        return cache.computeIfAbsent(axes(weight, width, size), axes -> typeface(new FontFamily.Builder(font(axes, FontStyle.FONT_WEIGHT_NORMAL)).build()));
    }

    private static String axes(int weight, int width, float size) {
        float optical = Math.max(MIN_OPTICAL_SIZE, Math.min(MAX_OPTICAL_SIZE, size));
        return String.format(Locale.ROOT, "'wght' %d, 'wdth' %d, 'ROND' 100, 'opsz' %.1f", weight, width, optical);
    }

    private static Typeface typeface(FontFamily family) {
        return new Typeface.CustomFallbackBuilder(family).setSystemFallback("sans-serif").build();
    }

    private Font font(String axes, int weight) {
        try {
            if (data == null) {
                data = read();
            }
            return new Font.Builder(data).setFontVariationSettings(axes).setWeight(weight).build();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private ByteBuffer read() throws IOException {
        try (InputStream in = assets.open(FILE)) {
            byte[] bytes = in.readAllBytes();
            ByteBuffer buffer = ByteBuffer.allocateDirect(bytes.length);
            buffer.put(bytes);
            buffer.flip();
            return buffer;
        }
    }
}
