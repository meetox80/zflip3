package dev.kotwicha.kwsh;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.BatteryManager;
import android.text.format.DateFormat;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

final class PixelView extends View {
    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_BATTERY_CHANGED.equals(intent.getAction())) {
                readBattery(intent);
            }
            refresh();
        }
    };

    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Rect bounds = new Rect();
    private final Scene scene;
    private String time = "";
    private String info = "";
    private int battery = -1;
    private boolean charging;
    private boolean drawnCharging;

    PixelView(Context context, Scene scene) {
        super(context);
        this.scene = scene;
        refresh();
    }

    void setChoice(int color) {
        scene.setChoice(color);
        redraw();
    }

    private void redraw() {
        scene.render();
        invalidate();
    }

    private void refresh() {
        Date now = new Date();
        String hour = format(DateFormat.is24HourFormat(getContext()) ? "HH" : "h", now);
        String minute = format("mm", now);
        String day = format("EEE d", now);
        String nextTime = hour + ":" + minute;
        String nextInfo = battery < 0 ? day : day + " · " + battery + "%";
        if (nextTime.equals(time) && nextInfo.equals(info) && charging == drawnCharging) {
            return;
        }
        time = nextTime;
        info = nextInfo;
        scene.setTime(hour, minute);
        drawnCharging = charging;
        scene.setInfo(info, charging);
        setContentDescription(nextTime + ", " + nextInfo);
        redraw();
    }

    private static String format(String pattern, Date now) {
        return new SimpleDateFormat(pattern, Locale.getDefault()).format(now);
    }

    private void readBattery(Intent intent) {
        int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN);
        if (level >= 0 && scale > 0) {
            battery = level * 100 / scale;
        }
        charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        IntentFilter filter = new IntentFilter(Intent.ACTION_TIME_TICK);
        filter.addAction(Intent.ACTION_TIME_CHANGED);
        filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        filter.addAction(Intent.ACTION_DATE_CHANGED);
        filter.addAction(Intent.ACTION_LOCALE_CHANGED);
        filter.addAction(Intent.ACTION_BATTERY_CHANGED);
        Intent sticky = getContext().registerReceiver(receiver, filter);
        if (sticky != null) {
            readBattery(sticky);
        }
        refresh();
    }

    @Override
    protected void onDetachedFromWindow() {
        getContext().unregisterReceiver(receiver);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        bounds.set(0, 0, getWidth(), getHeight());
        canvas.drawBitmap(scene.bitmap(), null, bounds, paint);
    }
}
