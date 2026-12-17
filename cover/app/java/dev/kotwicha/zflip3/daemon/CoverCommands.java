package dev.kotwicha.zflip3.daemon;

import android.content.Context;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

public final class CoverCommands {
    public static final String EXTRA_SHOW_VOLUME = "show_volume";
    public static final String EXTRA_VOLUME_WOKE = "volume_woke";

    private static final String TAG = "Flip3Cover";
    public static final String BRIGHTNESS = "brightness";
    static final String COMMAND = "command";
    public static final String FADE_OUT = "fade_out";
    public static final String FADE_IN = "fade_in";
    public static final long FADE_OUT_MS = 150;

    private CoverCommands() {
    }

    public static void command(Context context, String name) {
        write(context, COMMAND, System.currentTimeMillis() + " " + name);
    }

    public static File directory(Context context) {
        return context.createDeviceProtectedStorageContext().getFilesDir();
    }

    public static void write(Context context, String name, String value) {
        File dir = directory(context);
        File temp = new File(dir, name + ".tmp");
        try (FileOutputStream out = new FileOutputStream(temp)) {
            out.write(value.getBytes(StandardCharsets.UTF_8));
        } catch (IOException failed) {
            Log.e(TAG, "Could not write " + name, failed);
            return;
        }
        if (!temp.renameTo(new File(dir, name))) {
            Log.e(TAG, "Could not publish " + name);
        }
    }
}
