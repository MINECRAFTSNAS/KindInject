package com.kindinject.clickgui;

/**
 * Time based animation of one value with a fixed duration and ease-out curve. Driven by the real
 * frame time ({@link System#nanoTime()}), so it runs at the same speed at any FPS.
 */
public final class Tween {
    public static final int HOVER = 120, TOGGLE = 160, CATEGORY = 180, OPEN = 220, CLOSE = 180, PANEL = 180;

    private final long duration;
    private float from, to;
    private long start = -1;

    public Tween(float initial, int millis) {
        this.from = initial;
        this.to = initial;
        this.duration = Math.max(1, millis) * 1_000_000L;
    }

    /** Starts animating towards {@code target} from the current value (no-op when unchanged). */
    public Tween target(float target, long now) {
        if (target == to) return this;
        from = value(now);
        to = target;
        start = now;
        return this;
    }

    /** Jumps to a value without animation. */
    public void set(float v) { from = to = v; start = -1; }

    /** Restarts from {@code fromValue} to the current target. */
    public void restart(float fromValue, long now) { from = fromValue; start = now; }

    public float target() { return to; }

    public float value(long now) {
        if (start < 0) return to;
        float t = (now - start) / (float) duration;
        if (t >= 1f || t < 0f) { start = -1; return to; }
        return from + (to - from) * ease(t);
    }

    public boolean done(long now) { value(now); return start < 0; }

    static float ease(float t) {
        float u = 1f - t;
        return 1f - u * u * u; // ease-out cubic
    }
}
