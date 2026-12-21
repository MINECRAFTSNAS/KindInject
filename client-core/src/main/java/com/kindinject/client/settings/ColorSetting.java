package com.kindinject.client.settings;

import java.util.Locale;

/** ARGB color, serialized as #AARRGGBB. Edited with the HSV color picker. */
public final class ColorSetting extends Setting<Integer> {
    private final boolean alpha;

    public ColorSetting(String name, int argb, boolean alpha) {
        super(name, alpha ? argb : (argb | 0xFF000000));
        this.alpha = alpha;
    }

    public boolean hasAlpha() { return alpha; }

    @Override
    public void set(Integer v) {
        if (v == null) return;
        super.set(alpha ? v : (v | 0xFF000000));
    }

    public String serialize() { return String.format(Locale.ROOT, "#%08X", value); }

    public boolean deserialize(String text) {
        if (text == null) return false;
        String t = text.trim();
        if (t.startsWith("#")) t = t.substring(1);
        if (t.length() != 6 && t.length() != 8) return false;
        try {
            long l = Long.parseLong(t, 16);
            if (t.length() == 6) l |= 0xFF000000L;
            set((int) l);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    // ---- HSV helpers (h, s, v in [0,1]) ------------------------------------------------------

    public static float[] toHsv(int argb) {
        float r = ((argb >> 16) & 0xFF) / 255f, g = ((argb >> 8) & 0xFF) / 255f, b = (argb & 0xFF) / 255f;
        float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b)), d = max - min;
        float h = 0;
        if (d > 0) {
            if (max == r) h = ((g - b) / d) % 6f;
            else if (max == g) h = (b - r) / d + 2f;
            else h = (r - g) / d + 4f;
            h /= 6f;
            if (h < 0) h += 1f;
        }
        return new float[] { h, max == 0 ? 0 : d / max, max };
    }

    public static int fromHsv(float h, float s, float v, int alpha) {
        h = (h % 1f + 1f) % 1f;
        float c = v * s, x = c * (1 - Math.abs((h * 6f) % 2f - 1)), m = v - c;
        float r, g, b;
        int sector = (int) (h * 6f);
        switch (sector) {
            case 0: r = c; g = x; b = 0; break;
            case 1: r = x; g = c; b = 0; break;
            case 2: r = 0; g = c; b = x; break;
            case 3: r = 0; g = x; b = c; break;
            case 4: r = x; g = 0; b = c; break;
            default: r = c; g = 0; b = x; break;
        }
        return (alpha & 0xFF) << 24 | Math.round((r + m) * 255) << 16 | Math.round((g + m) * 255) << 8 | Math.round((b + m) * 255);
    }
}
