package com.kindinject.clickgui;

/** Frame-rate independent exponential approach towards a target in [0,1]. */
public final class Animation {
    private float value;
    private float target;
    private long last = -1;
    private final float speed;

    public Animation(float initial, float speed) {
        this.value = initial;
        this.target = initial;
        this.speed = speed;
    }

    public void target(float t) { target = t; }

    public float update(long nowNanos) {
        if (last < 0) { last = nowNanos; return value; }
        float dt = Math.min(0.1f, (nowNanos - last) / 1_000_000_000f);
        last = nowNanos;
        float k = 1f - (float) Math.exp(-speed * dt);
        value += (target - value) * k;
        if (Math.abs(target - value) < 0.002f) value = target;
        return value;
    }

    public float value() { return value; }
}
