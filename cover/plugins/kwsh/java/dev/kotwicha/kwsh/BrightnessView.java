package dev.kotwicha.kwsh;

import android.content.Context;
import android.graphics.Canvas;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import dev.kotwicha.zflip3.plugin.CoverBrightness;

final class BrightnessView extends Board {
    private static final int COUNT = 10;
    private static final int LEFT = 54;
    private static final int STEP = 19;

    BrightnessView(Context context, Type type, CoverBrightness brightness) {
        super(context);
        Sheet sheet = Sheet.page(Ink.BLACK);
        sheet.sprite(Sprite.BACK, 20, 20, Ink.WHITE);
        sheet.text(type.heading, "Brightness", 34, 28, Ink.WHITE);
        sheet.sprite(Sprite.SUN, 30, 78, Ink.YELLOW);
        setBackground(new PixelDrawable(sheet));
        put(new Bar(context, brightness), 0, 42, Sheet.WIDTH, 72);
        hotspot(0, 0, 130, 40, "Back", brightness::close);
    }

    @Override
    public void invalidate() {
        super.invalidate();
        for (int index = 0; index < getChildCount(); index++) {
            getChildAt(index).invalidate();
        }
    }

    private static final class Bar extends View {
        private final CoverBrightness brightness;
        private final int slop;
        private PixelDrawable look;
        private int drawn = -1;
        private int wanted;
        private float downX;
        private boolean dragging;

        Bar(Context context, CoverBrightness brightness) {
            super(context);
            this.brightness = brightness;
            slop = ViewConfiguration.get(context).getScaledTouchSlop();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int on = dragging ? wanted : Math.round(brightness.level() * COUNT);
            if (on != drawn) {
                drawn = on;
                Sheet sheet = new Sheet(Sheet.WIDTH, 72);
                Parts.segments(sheet, LEFT, 12, COUNT, on, 15, 48, STEP, Ink.YELLOW);
                look = new PixelDrawable(sheet);
                setContentDescription(on * 100 / COUNT + "%");
            }
            look.draw(canvas);
        }

        private void follow(float x, boolean done) {
            int at = Math.max(0, Math.min(COUNT, (int) Math.ceil((x / PixelDrawable.SCALE - LEFT) / STEP)));
            if (at != wanted || done) {
                wanted = at;
                brightness.set(at / (float) COUNT, done);
                invalidate();
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = event.getX();
                    wanted = -1;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (!dragging && Math.abs(event.getX() - downX) > slop) {
                        dragging = true;
                        getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    if (dragging) {
                        follow(event.getX(), false);
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    follow(event.getX(), true);
                    dragging = false;
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    dragging = false;
                    invalidate();
                    return true;
                default:
                    return true;
            }
        }
    }
}
