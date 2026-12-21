package com.kindinject.client.settings;

import java.util.Locale;

/**
 * Bounded number. Shown as a slider by default or as a typed input box ({@link #input()});
 * {@link #isInteger()} decides between the integer and the decimal input.
 */
public final class NumberSetting extends Setting<Double> {
    public enum Style { SLIDER, INPUT }

    private final double min, max, step;
    private Style style = Style.SLIDER;

    public NumberSetting(String name, double value, double min, double max, double step) {
        super(name, clamp(value, min, max, step));
        if (min > max) throw new IllegalArgumentException("min > max");
        this.min = min; this.max = max; this.step = step;
    }

    public NumberSetting input() { style = Style.INPUT; return this; }
    public Style style() { return style; }
    public double min() { return min; }
    public double max() { return max; }
    public double step() { return step; }

    public boolean isInteger() {
        return step >= 1 && step == Math.rint(step) && min == Math.rint(min);
    }

    /** Position of the value in [0,1] for sliders. */
    public double fraction() { return max == min ? 0 : (value - min) / (max - min); }

    public void setFraction(double f) { set(min + Math.max(0, Math.min(1, f)) * (max - min)); }

    @Override
    public void set(Double v) {
        if (v == null || v.isNaN()) return;
        super.set(clamp(v, min, max, step));
    }

    private static double clamp(double v, double min, double max, double step) {
        double c = Math.max(min, Math.min(max, v));
        if (step > 0) c = Math.round((c - min) / step) * step + min;
        c = Math.max(min, Math.min(max, c));
        return Math.round(c * 1e6) / 1e6; // drop floating point noise from the step math
    }

    /** Text for the UI: no decimals for integer settings, otherwise up to the step's precision. */
    public String display() {
        if (isInteger()) return String.valueOf((long) Math.rint(value));
        int decimals = 2;
        if (step > 0) {
            String s = new java.math.BigDecimal(String.valueOf(step)).stripTrailingZeros().toPlainString();
            int dot = s.indexOf('.');
            decimals = dot < 0 ? 0 : Math.min(4, s.length() - dot - 1);
        }
        return String.format(Locale.ROOT, "%." + decimals + "f", value);
    }

    public String serialize() { return isInteger() ? String.valueOf((long) Math.rint(value)) : String.valueOf(value); }

    public boolean deserialize(String text) {
        try { set(Double.parseDouble(text.trim())); return true; } catch (RuntimeException e) { return false; }
    }
}
