package dev.kotwicha.zflip3.plugins;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.AssetManager;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.database.DatabaseErrorHandler;
import android.database.sqlite.SQLiteDatabase;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.LayoutInflater;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;

final class PluginContext extends ContextWrapper {
    private static final String DIRECTORY = "plugins";

    private final ApplicationInfo app;
    private final ClassLoader loader;
    private final Context storage;
    private final Resources resources;
    private final PluginContext application;
    private Resources.Theme theme;
    private LayoutInflater inflater;

    private PluginContext(Context base, ApplicationInfo app, ClassLoader loader, Resources resources, PluginContext application) {
        super(base);
        this.app = app;
        this.loader = loader;
        this.resources = resources;
        this.application = application;
        storage = base.createDeviceProtectedStorageContext();
    }

    static PluginContext forApplication(Context host, PluginInfo plugin, ClassLoader loader) throws PackageManager.NameNotFoundException {
        Context base = host.getApplicationContext().createConfigurationContext(coverConfiguration(host));
        return new PluginContext(base, plugin.app, loader, pluginResources(base, plugin.app), null);
    }

    PluginContext forWindow(Context window) throws PackageManager.NameNotFoundException {
        return new PluginContext(window, app, loader, pluginResources(window, app), root());
    }

    private PluginContext root() {
        return application != null ? application : this;
    }

    private static Configuration coverConfiguration(Context context) {
        Configuration config = new Configuration(context.getResources().getConfiguration());
        config.densityDpi = DisplayMetrics.DENSITY_MEDIUM;
        config.fontScale = 1f;
        return config;
    }

    private static Resources pluginResources(Context context, ApplicationInfo app) throws PackageManager.NameNotFoundException {
        return context.createPackageContext(app.packageName, 0).createConfigurationContext(coverConfiguration(context)).getResources();
    }

    @Override
    public Context getApplicationContext() {
        return root();
    }

    @Override
    public ClassLoader getClassLoader() {
        return loader;
    }

    @Override
    public Resources getResources() {
        return resources;
    }

    @Override
    public AssetManager getAssets() {
        return resources.getAssets();
    }

    @Override
    public Resources.Theme getTheme() {
        if (theme == null) {
            theme = resources.newTheme();
            theme.applyStyle(android.R.style.Theme_DeviceDefault_NoActionBar_Fullscreen, true);
            if (app.theme != 0) {
                theme.applyStyle(app.theme, true);
            }
        }
        return theme;
    }

    @Override
    public void setTheme(int resource) {
        getTheme().applyStyle(resource, true);
    }

    @Override
    public String getPackageName() {
        return app.packageName;
    }

    @Override
    public ApplicationInfo getApplicationInfo() {
        return app;
    }

    @Override
    public String getPackageResourcePath() {
        return app.publicSourceDir;
    }

    @Override
    public String getPackageCodePath() {
        return app.sourceDir;
    }

    @Override
    public Object getSystemService(String name) {
        if (LAYOUT_INFLATER_SERVICE.equals(name)) {
            if (inflater == null) {
                inflater = LayoutInflater.from(getBaseContext()).cloneInContext(this);
            }
            return inflater;
        }
        return super.getSystemService(name);
    }

    @Override
    public Context createConfigurationContext(Configuration override) {
        Resources changed = createResources(override);
        return new PluginContext(getBaseContext().createConfigurationContext(override), app, loader, changed, root());
    }

    private Resources createResources(Configuration override) {
        try {
            return getBaseContext().createPackageContext(app.packageName, 0).createConfigurationContext(override).getResources();
        } catch (PackageManager.NameNotFoundException gone) {
            return resources;
        }
    }

    @Override
    public Context createDisplayContext(Display display) {
        return new PluginContext(getBaseContext().createDisplayContext(display), app, loader, resources, root());
    }

    @Override
    public Context createDeviceProtectedStorageContext() {
        return this;
    }

    @Override
    public boolean isDeviceProtectedStorage() {
        return true;
    }

    static String preferencesName(String packageName, String name) {
        return "plugin_" + packageName + "_" + name;
    }

    @Override
    public SharedPreferences getSharedPreferences(String name, int mode) {
        return storage.getSharedPreferences(preferencesName(app.packageName, name), mode);
    }

    @Override
    public boolean deleteSharedPreferences(String name) {
        return storage.deleteSharedPreferences(preferencesName(app.packageName, name));
    }

    static File directory(Context host, String packageName) {
        return new File(new File(host.createDeviceProtectedStorageContext().getDataDir(), DIRECTORY), packageName);
    }

    private File folder(String name) {
        File folder = new File(directory(storage, app.packageName), name);
        folder.mkdirs();
        return folder;
    }

    @Override
    public File getDataDir() {
        File data = directory(storage, app.packageName);
        data.mkdirs();
        return data;
    }

    @Override
    public File getFilesDir() {
        return folder("files");
    }

    @Override
    public File getNoBackupFilesDir() {
        return folder("no_backup");
    }

    @Override
    public File getCacheDir() {
        return folder("cache");
    }

    @Override
    public File getCodeCacheDir() {
        return folder("code_cache");
    }

    @Override
    public File getDir(String name, int mode) {
        return folder("app_" + name);
    }

    @Override
    public File getFileStreamPath(String name) {
        return new File(getFilesDir(), name);
    }

    @Override
    public FileInputStream openFileInput(String name) throws FileNotFoundException {
        return new FileInputStream(getFileStreamPath(name));
    }

    @Override
    public FileOutputStream openFileOutput(String name, int mode) throws FileNotFoundException {
        return new FileOutputStream(getFileStreamPath(name), (mode & MODE_APPEND) != 0);
    }

    @Override
    public boolean deleteFile(String name) {
        return getFileStreamPath(name).delete();
    }

    @Override
    public String[] fileList() {
        String[] names = getFilesDir().list();
        return names == null ? new String[0] : names;
    }

    @Override
    public File getDatabasePath(String name) {
        return name.startsWith(File.separator) ? new File(name) : new File(folder("databases"), name);
    }

    @Override
    public SQLiteDatabase openOrCreateDatabase(String name, int mode, SQLiteDatabase.CursorFactory factory) {
        return storage.openOrCreateDatabase(getDatabasePath(name).getPath(), mode, factory);
    }

    @Override
    public SQLiteDatabase openOrCreateDatabase(String name, int mode, SQLiteDatabase.CursorFactory factory, DatabaseErrorHandler handler) {
        return storage.openOrCreateDatabase(getDatabasePath(name).getPath(), mode, factory, handler);
    }

    @Override
    public boolean deleteDatabase(String name) {
        return SQLiteDatabase.deleteDatabase(getDatabasePath(name));
    }

    @Override
    public String[] databaseList() {
        String[] names = folder("databases").list();
        return names == null ? new String[0] : names;
    }
}
