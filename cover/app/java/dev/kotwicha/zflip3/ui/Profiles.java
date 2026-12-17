package dev.kotwicha.zflip3.ui;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.os.Process;
import android.os.UserHandle;
import android.os.UserManager;
import android.util.Log;

import java.util.List;

public final class Profiles {
    private static final String TAG = "Flip3Cover";

    private Profiles() {
    }

    public static List<UserHandle> all(Context context) {
        return context.getSystemService(UserManager.class).getUserProfiles();
    }

    private static boolean isOther(Context context, UserHandle user) {
        return user != null && !Process.myUserHandle().equals(user) && all(context).contains(user);
    }

    private static ApplicationInfo find(Context context, String packageName, UserHandle user) {
        try {
            if (isOther(context, user)) {
                return context.getSystemService(LauncherApps.class).getApplicationInfo(packageName, 0, user);
            }
            return context.getPackageManager().getApplicationInfo(packageName, 0);
        } catch (PackageManager.NameNotFoundException | SecurityException unavailable) {
            return null;
        }
    }

    public static CharSequence appLabel(Context context, String packageName, UserHandle user) {
        ApplicationInfo app = find(context, packageName, user);
        return app == null ? packageName : context.getPackageManager().getApplicationLabel(app);
    }

    public static Drawable appIcon(Context context, String packageName, UserHandle user) {
        ApplicationInfo app = find(context, packageName, user);
        PackageManager packages = context.getPackageManager();
        Drawable icon = app == null ? packages.getDefaultActivityIcon() : packages.getApplicationIcon(app);
        return isOther(context, user) ? packages.getUserBadgedIcon(icon, user) : icon;
    }

    public static CharSequence badgedLabel(Context context, CharSequence label, UserHandle user) {
        return isOther(context, user) ? context.getPackageManager().getUserBadgedLabel(label, user) : label;
    }

    public static Drawable loadIcon(Context context, Icon icon, String packageName, UserHandle user) {
        if (isOther(context, user) && icon.getType() == Icon.TYPE_RESOURCE) {
            ApplicationInfo app = find(context, packageName, user);
            if (app != null) {
                try {
                    return context.getPackageManager().getResourcesForApplication(app).getDrawable(icon.getResId(), null);
                } catch (PackageManager.NameNotFoundException | RuntimeException failed) {
                    Log.w(TAG, "Could not load an icon from another profile", failed);
                }
            }
        }
        return icon.loadDrawable(context);
    }

    public static Drawable badge(Context context, UserHandle user, int size) {
        if (!isOther(context, user)) {
            return null;
        }
        Drawable empty = new ColorDrawable(0) {
            @Override
            public int getIntrinsicWidth() {
                return size;
            }

            @Override
            public int getIntrinsicHeight() {
                return size;
            }
        };
        return context.getPackageManager().getUserBadgedIcon(empty, user);
    }
}
