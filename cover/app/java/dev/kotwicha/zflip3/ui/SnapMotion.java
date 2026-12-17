package dev.kotwicha.zflip3.ui;

public final class SnapMotion {
    private static final float SPRING_RATE = 28f;
    private static final float SPRING_RATE_MAX = 46f;
    private static final float REST_DISTANCE = 0.4f;
    private static final long LATE_FRAME_NANOS = 34_000_000L;
    private static final long FRAME_NANOS = 16_666_667L;

    private boolean running;
    private boolean gliding;
    private boolean started;
    private float target;
    private float offset;
    private float slope;
    private float rate;
    private float duration;
    private long start;

    public boolean isRunning() {
        return running;
    }

    float target() {
        return target;
    }

    public void stop() {
        running = false;
    }

    public void spring(float from, float to, float velocity, float unit, long startNanos) {
        begin(from, to, startNanos);
        float distance = Math.abs(to - from);
        float direction = Math.signum(to - from);
        float toward = Math.max(0f, velocity * direction);
        float base = SPRING_RATE / (float) Math.sqrt(Math.max(1f, distance / unit));
        rate = Math.max(base, Math.min(SPRING_RATE_MAX, toward / Math.max(REST_DISTANCE, distance)));
        toward = Math.min(toward, rate * distance);
        slope = toward * direction + rate * offset;
        gliding = false;
    }

    void glide(float from, float to, float velocity, long startNanos) {
        begin(from, to, startNanos);
        duration = 3f * Math.abs(to - from) / Math.abs(velocity);
        gliding = true;
    }

    private void begin(float from, float to, long startNanos) {
        target = to;
        offset = from - to;
        start = startNanos;
        started = false;
        running = Math.abs(offset) > REST_DISTANCE;
    }

    private float elapsed(long nanos) {
        return Math.max(0f, (nanos - start) / 1e9f);
    }

    public float at(long nanos) {
        if (!running) {
            return target;
        }
        if (!started) {
            started = true;
            if (nanos - start > LATE_FRAME_NANOS) {
                start = nanos - FRAME_NANOS;
            }
        }
        float time = elapsed(nanos);
        float remaining;
        if (gliding) {
            float left = Math.max(0f, 1f - time / duration);
            remaining = offset * left * left * left;
        } else {
            remaining = (offset + slope * time) * (float) Math.exp(-rate * time);
        }
        if (Math.abs(remaining) <= REST_DISTANCE) {
            running = false;
            return target;
        }
        return target + remaining;
    }

    float velocityAt(long nanos) {
        if (!running) {
            return 0f;
        }
        float time = elapsed(nanos);
        if (gliding) {
            float left = Math.max(0f, 1f - time / duration);
            return -3f * offset * left * left / duration;
        }
        return (slope - rate * (offset + slope * time)) * (float) Math.exp(-rate * time);
    }
}
