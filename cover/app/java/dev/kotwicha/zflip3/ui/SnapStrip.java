package dev.kotwicha.zflip3.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.view.Choreographer;
import android.view.MotionEvent;
import android.widget.HorizontalScrollView;

public final class SnapStrip extends HorizontalScrollView {
    private static final float FRICTION = 1557f;
    private static final float INFLEXION = 0.35f;
    private static final float DISTANCE_POWER = 1.7364f;
    private static final float SPRING_REACH = 1.25f;
    private static final float CARRY = 0.8f;
    private static final float MAX_VELOCITY = 14000f;
    private static final float EDGE = 0.05f;
    private static final long CARRY_NANOS = 350_000_000L;
    private static final long QUICK_SWIPE_MS = 300;
    private static final float QUICK_SWIPE_VELOCITY = 300f;
    private static final int QUICK_SWIPE_TRAVEL = 20;

    private int pitch;
    private final SnapMotion motion = new SnapMotion();
    private final Choreographer.FrameCallback frame = this::onFrame;
    private int count;
    private boolean flung;
    private float carried;
    private long caughtAt;
    private long eventNanos;
    private int downScroll;

    public SnapStrip(Context context, int pitch) {
        super(context);
        this.pitch = pitch;
        setHorizontalScrollBarEnabled(false);
        setOverScrollMode(OVER_SCROLL_NEVER);
        setClipChildren(false);
    }

    public void setPitch(int value) {
        pitch = value;
    }

    public void setCount(int value) {
        count = value;
    }

    public int index() {
        return clamp(Math.round(getScrollX() / (float) pitch));
    }

    private int clamp(int index) {
        return Math.max(0, Math.min(count - 1, index));
    }

    public void jumpTo(int index) {
        motion.stop();
        scrollTo(clamp(index) * pitch, 0);
    }

    public void settleTo(int index) {
        spring(clamp(index) * pitch, 0f, System.nanoTime());
    }

    public void settleBy(int steps) {
        float from = motion.isRunning() ? motion.target() : getScrollX();
        spring(from + steps * pitch, 0f, System.nanoTime());
    }

    void settleNearest() {
        settleTo(index());
    }

    private void spring(float target, float velocity, long nanos) {
        motion.spring(getScrollX(), target, velocity, pitch, nanos);
        run();
    }

    private void run() {
        Choreographer.getInstance().removeFrameCallback(frame);
        if (!ValueAnimator.areAnimatorsEnabled()) {
            motion.stop();
        }
        if (motion.isRunning()) {
            Choreographer.getInstance().postFrameCallback(frame);
        } else {
            scrollTo(Math.round(motion.target()), 0);
        }
    }

    private void onFrame(long nanos) {
        if (!motion.isRunning()) {
            return;
        }
        scrollTo(Math.round(motion.at(nanos)), 0);
        if (motion.isRunning()) {
            Choreographer.getInstance().postFrameCallback(frame);
        }
    }

    private static float naturalDistance(float velocity) {
        return FRICTION * (float) Math.pow(INFLEXION * Math.abs(velocity) / FRICTION, DISTANCE_POWER);
    }

    @Override
    public void fling(int velocityX) {
        if (velocityX == 0 || count == 0) {
            return;
        }
        flung = true;
        float velocity = velocityX;
        if (eventNanos - caughtAt < CARRY_NANOS && carried * velocity > 0f) {
            velocity += carried * CARRY;
        }
        carried = 0f;
        velocity = Math.max(-MAX_VELOCITY, Math.min(MAX_VELOCITY, velocity));
        float at = getScrollX() / (float) pitch;
        boolean forward = velocity > 0f;
        int next = forward ? (int) Math.floor(at + EDGE) + 1 : (int) Math.ceil(at - EDGE) - 1;
        int natural = Math.round(at + Math.signum(velocity) * naturalDistance(velocity) / pitch);
        int landing = forward ? Math.max(next, natural) : Math.min(next, natural);
        int target = clamp(landing) * pitch;
        if (Math.abs(target - getScrollX()) > pitch * SPRING_REACH) {
            motion.glide(getScrollX(), target, velocity, eventNanos);
            run();
        } else {
            spring(target, velocity, eventNanos);
        }
    }

    private boolean catchMotion(MotionEvent event) {
        eventNanos = event.getEventTimeNanos();
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            downScroll = getScrollX();
        }
        if (event.getActionMasked() != MotionEvent.ACTION_DOWN || !motion.isRunning()) {
            return false;
        }
        carried = motion.velocityAt(eventNanos);
        caughtAt = eventNanos;
        motion.stop();
        return true;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        boolean caught = catchMotion(event);
        return super.onInterceptTouchEvent(event) || caught;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        catchMotion(event);
        int action = event.getActionMasked();
        flung = false;
        boolean handled = super.onTouchEvent(event);
        if (!flung && action == MotionEvent.ACTION_UP) {
            settleSwipe(event);
        } else if (!flung && action == MotionEvent.ACTION_CANCEL) {
            settleNearest();
        }
        return handled;
    }

    private void settleSwipe(MotionEvent event) {
        int moved = getScrollX() - downScroll;
        long duration = event.getEventTime() - event.getDownTime();
        boolean quick = duration > 0 && duration <= QUICK_SWIPE_MS && Math.abs(moved) * 1000f / duration >= QUICK_SWIPE_VELOCITY;
        if (!quick || Math.abs(moved) < QUICK_SWIPE_TRAVEL) {
            settleNearest();
            return;
        }
        float at = getScrollX() / (float) pitch;
        settleTo(moved > 0 ? (int) Math.ceil(at) : (int) Math.floor(at));
    }

    @Override
    protected void onDetachedFromWindow() {
        motion.stop();
        Choreographer.getInstance().removeFrameCallback(frame);
        super.onDetachedFromWindow();
    }
}
