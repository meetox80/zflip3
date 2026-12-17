package dev.kotwicha.zflip3.widgets;

import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.UserHandle;
import android.os.UserManager;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.RemoteViews;

import dev.kotwicha.zflip3.ui.Profiles;

import java.util.ArrayList;
import java.util.List;

public final class WidgetHost {
    private static final String TAG = "Flip3Cover";
    private static final int HOST_ID = 1911;
    private static final int WIDGET_DENSITY = 240;
    private static final int PANEL_WIDTH = 512;
    private static final int PANEL_HEIGHT = 260;
    private static final int CATEGORY_COVER = 2048;

    private final Context widgetContext;
    private final AppWidgetManager manager;
    private final AppWidgetHost host;
    private final UserManager users;
    private final boolean readyAtStart;
    private boolean listening;

    public WidgetHost(Context context) {
        Configuration config = new Configuration(context.getResources().getConfiguration());
        config.densityDpi = WIDGET_DENSITY;
        widgetContext = context.createConfigurationContext(config);
        manager = AppWidgetManager.getInstance(widgetContext);
        host = new AppWidgetHost(widgetContext, HOST_ID);
        users = context.getSystemService(UserManager.class);
        readyAtStart = isReady();
    }

    public boolean isReady() {
        return users.isUserUnlocked();
    }

    public boolean missedUnlock() {
        return !readyAtStart && isReady();
    }

    public void startListening() {
        if (!listening && isReady()) {
            listening = true;
            host.startListening();
        }
    }

    public void stopListening() {
        if (listening) {
            listening = false;
            host.stopListening();
        }
    }

    private static int toWidgetDp(int pixels) {
        return pixels * 160 / WIDGET_DENSITY;
    }

    private static int pageDp(int panelPixels) {
        return panelPixels * 160 / WIDGET_DENSITY;
    }

    public List<AppWidgetProviderInfo> available() {
        List<AppWidgetProviderInfo> installed = new ArrayList<>();
        if (!isReady()) {
            return installed;
        }
        for (UserHandle profile : Profiles.all(widgetContext)) {
            installed.addAll(manager.getInstalledProvidersForProfile(profile));
        }
        List<AppWidgetProviderInfo> usable = new ArrayList<>();
        for (AppWidgetProviderInfo info : installed) {
            boolean category = (info.widgetCategory & (AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN | AppWidgetProviderInfo.WIDGET_CATEGORY_KEYGUARD | CATEGORY_COVER)) != 0;
            boolean fits = toWidgetDp(info.minWidth) <= pageDp(PANEL_WIDTH) && toWidgetDp(info.minHeight) <= pageDp(PANEL_HEIGHT);
            boolean needsSetup = info.configure != null && (info.widgetFeatures & AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL) == 0;
            if (category && fits && !needsSetup) {
                usable.add(info);
            }
        }
        return usable;
    }

    public CharSequence label(AppWidgetProviderInfo info) {
        return Profiles.badgedLabel(widgetContext, info.loadLabel(widgetContext.getPackageManager()), info.getProfile());
    }

    public Drawable previewImage(AppWidgetProviderInfo info) {
        return info.loadPreviewImage(widgetContext, 0);
    }

    public View livePreview(Context context, AppWidgetProviderInfo info) {
        RemoteViews generated = generatedPreview(info);
        if (generated == null && info.previewLayout == 0) {
            return null;
        }
        AppWidgetProviderInfo shown = info.clone();
        if (generated == null) {
            shown.initialLayout = info.previewLayout;
        }
        boolean[] failed = new boolean[1];
        AppWidgetHostView view = new AppWidgetHostView(widgetContext) {
            @Override
            public boolean dispatchTouchEvent(MotionEvent event) {
                return false;
            }

            @Override
            protected View getErrorView() {
                failed[0] = true;
                return super.getErrorView();
            }
        };
        view.setAppWidget(AppWidgetManager.INVALID_APPWIDGET_ID, shown);
        view.updateAppWidget(generated);
        return failed[0] ? null : panelSized(context, view);
    }

    private RemoteViews generatedPreview(AppWidgetProviderInfo info) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            return null;
        }
        for (int category : new int[] {CATEGORY_COVER, AppWidgetProviderInfo.WIDGET_CATEGORY_KEYGUARD, AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN}) {
            if ((info.generatedPreviewCategories & category) != 0) {
                RemoteViews preview = manager.getWidgetPreview(info.provider, info.getProfile(), category);
                if (preview != null) {
                    return preview;
                }
            }
        }
        return null;
    }

    public int bind(AppWidgetProviderInfo info) {
        int id = host.allocateAppWidgetId();
        if (manager.bindAppWidgetIdIfAllowed(id, info.getProfile(), info.provider, null)) {
            return id;
        }
        Log.e(TAG, "Not allowed to bind " + info.provider);
        host.deleteAppWidgetId(id);
        return -1;
    }

    public void delete(int id) {
        host.deleteAppWidgetId(id);
    }

    public AppWidgetProviderInfo info(int id) {
        return isReady() ? manager.getAppWidgetInfo(id) : null;
    }

    public View createView(Context pageContext, int id) {
        AppWidgetProviderInfo info = info(id);
        if (info == null) {
            return null;
        }
        AppWidgetHostView view = host.createView(widgetContext, id, info);
        view.updateAppWidgetSize(null, pageDp(PANEL_WIDTH), pageDp(PANEL_HEIGHT), pageDp(PANEL_WIDTH), pageDp(PANEL_HEIGHT));
        return panelSized(pageContext, view);
    }

    private static View panelSized(Context pageContext, AppWidgetHostView view) {
        int inflatedDensity = pageContext.getApplicationContext().getResources().getConfiguration().densityDpi;
        float scale = inflatedDensity / (float) WIDGET_DENSITY;
        view.setPadding(0, 0, 0, 0);
        FrameLayout page = new FrameLayout(pageContext);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(Math.round(PANEL_WIDTH * scale), Math.round(PANEL_HEIGHT * scale));
        view.setPivotX(0f);
        view.setPivotY(0f);
        view.setScaleX(1f / scale);
        view.setScaleY(1f / scale);
        page.addView(view, params);
        page.setClipChildren(true);
        return page;
    }
}
