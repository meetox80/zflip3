package dev.kotwicha.zflip3.plugins;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.os.Build;

import dalvik.system.PathClassLoader;

import dev.kotwicha.zflip3.plugin.CoverPlugin;

import java.io.File;

final class PluginLoader extends PathClassLoader {
    private static final String API_PACKAGE = CoverPlugin.class.getPackageName() + ".";

    private static final class ApiLoader extends ClassLoader {
        ApiLoader() {
            super(Context.class.getClassLoader());
        }

        @Override
        protected Class<?> findClass(String name) throws ClassNotFoundException {
            if (name.startsWith(API_PACKAGE)) {
                return CoverPlugin.class.getClassLoader().loadClass(name);
            }
            throw new ClassNotFoundException(name);
        }
    }

    PluginLoader(ApplicationInfo app) {
        super(codePath(app), libraryPath(app), new ApiLoader());
    }

    private static String codePath(ApplicationInfo app) {
        StringBuilder path = new StringBuilder(app.sourceDir);
        if (app.splitSourceDirs != null) {
            for (String split : app.splitSourceDirs) {
                path.append(File.pathSeparator).append(split);
            }
        }
        return path.toString();
    }

    private static String libraryPath(ApplicationInfo app) {
        StringBuilder path = new StringBuilder(app.nativeLibraryDir);
        for (String apk : codePath(app).split(File.pathSeparator)) {
            path.append(File.pathSeparator).append(apk).append("!/lib/").append(Build.SUPPORTED_ABIS[0]);
        }
        return path.toString();
    }

    CoverPlugin create(String className) throws ReflectiveOperationException {
        return loadClass(className).asSubclass(CoverPlugin.class).getDeclaredConstructor().newInstance();
    }

    boolean defines(String className) {
        Class<?> loaded = findLoadedClass(className);
        return loaded != null && loaded.getClassLoader() == this;
    }
}
