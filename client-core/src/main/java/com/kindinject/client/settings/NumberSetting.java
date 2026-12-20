package com.kindinject.client.settings;

public final class NumberSetting extends Setting<Double> {
    private final double min, max, step;

    public NumberSetting(String name, double value, double min, double max, double step) {
        super(name, value);
        if (min > max) throw new IllegalArgumentException("min > max");
        this.min = min; this.max = max; this.step = step;
        set(value);
    }

    public double min() { return min; }
    public double max() { return max; }

    @Override
    public void set(Double v) {
        double c = Math.max(min, Math.min(max, v));
        if (step > 0) c = Math.round((c - min) / step) * step + min;
        value = Math.max(min, Math.min(max, c));
    }

    public String serialize() { return String.valueOf(value); }

    public boolean deserialize(String text) {
        try { set(Double.parseDouble(text)); return true; } catch (NumberFormatException e) { return false; }
    }
}
