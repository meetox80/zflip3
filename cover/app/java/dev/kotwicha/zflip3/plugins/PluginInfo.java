package dev.kotwicha.zflip3.plugins;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;
import android.os.Bundle;

import dev.kotwicha.zflip3.plugin.Cover;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;

public final class PluginInfo {
    private static final String META_CLASS = "dev.kotwicha.zflip3.plugin";
    private static final String META_API = "dev.kotwicha.zflip3.plugin.api";

    public final String packageName;
    final String className;
    final String versionName;
    final String signer;
    final int api;
    final ApplicationInfo app;

    private PluginInfo(PackageInfo info, String className, int api) {
        packageName = info.packageName;
        app = info.applicationInfo;
        versionName = info.versionName == null ? "" : info.versionName;
        signer = signerOf(info.signingInfo);
        this.className = className.startsWith(".") ? packageName + className : className;
        this.api = api;
    }

    static PluginInfo read(Context context, String packageName) {
        PackageInfo info;
        try {
            info = context.getPackageManager().getPackageInfo(packageName, PackageManager.GET_META_DATA | PackageManager.GET_SIGNING_CERTIFICATES);
        } catch (PackageManager.NameNotFoundException gone) {
            return null;
        }
        if (info.applicationInfo == null || !info.applicationInfo.enabled || !declaresPlugin(info.applicationInfo)) {
            return null;
        }
        Bundle meta = info.applicationInfo.metaData;
        return new PluginInfo(info, meta.getString(META_CLASS), meta.getInt(META_API, 1));
    }

    static List<PluginInfo> scan(Context context) {
        List<PluginInfo> found = new ArrayList<>();
        for (ApplicationInfo app : context.getPackageManager().getInstalledApplications(PackageManager.GET_META_DATA)) {
            if (declaresPlugin(app)) {
                PluginInfo info = read(context, app.packageName);
                if (info != null) {
                    found.add(info);
                }
            }
        }
        return found;
    }

    private static boolean declaresPlugin(ApplicationInfo app) {
        return app.metaData != null && app.metaData.getString(META_CLASS) != null;
    }

    boolean isSupported() {
        return api <= Cover.API_VERSION;
    }

    public CharSequence label(Context context) {
        return context.getPackageManager().getApplicationLabel(app);
    }

    private static String signerOf(SigningInfo signing) {
        if (signing == null) {
            return "";
        }
        Signature[] signatures = signing.hasMultipleSigners() ? signing.getApkContentsSigners() : signing.getSigningCertificateHistory();
        if (signatures == null || signatures.length == 0) {
            return "";
        }
        try {
            StringBuilder text = new StringBuilder();
            for (byte part : MessageDigest.getInstance("SHA-256").digest(signatures[0].toByteArray())) {
                text.append(String.format("%02x", part));
            }
            return text.toString();
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
