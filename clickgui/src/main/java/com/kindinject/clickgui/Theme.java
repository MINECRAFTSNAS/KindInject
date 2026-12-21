package com.kindinject.clickgui;

import java.io.InputStream;
import java.util.Properties;

/**
 * Modern Dark Purple palette. Defaults follow the design spec; /themes/dark.properties may
 * override any color. Colors are ARGB; panel colors carry their own translucency.
 */
public final class Theme {
    public String name = "Dark Purple";

    public int background = 0xEB0D0E19;
    public int sidebar = 0xF2121425;
    public int panel = 0xE6191B30;
    public int card = 0xFF22243C;
    public int cardHover = 0xFF2A2D49;
    public int border = 0x33A5A3BD;
    public int borderStrong = 0x55C4B5FD;

    public int primary = 0xFF713CF5;
    public int secondary = 0xFFA855F7;
    public int accent = 0xFFC4B5FD;
    public int indigo = 0xFF4F46E5;

    public int text = 0xFFF5F3FF;
    public int textSecondary = 0xFFA5A3BD;
    public int textDisabled = 0xFF64647D;

    public int success = 0xFF42D99A;
    public int error = 0xFFF87171;

    public int switchOff = 0xFF3A3C57;
    public int knob = 0xFFFFFFFF;
    public int shadow = 0x66000000;

    public int radius = 6;

    // ---- legacy names kept for HUD modules written against 0.1.0 ----------------------------
    public int textDim() { return textSecondary; }

    public static Theme load() {
        Theme t = new Theme();
        InputStream in = Theme.class.getResourceAsStream("/themes/dark.properties");
        if (in == null) return t;
        try {
            Properties p = new Properties();
            p.load(in);
            t.name = p.getProperty("name", t.name);
            t.background = color(p, "background", t.background);
            t.sidebar = color(p, "sidebar", t.sidebar);
            t.panel = color(p, "panel", t.panel);
            t.card = color(p, "card", t.card);
            t.cardHover = color(p, "cardHover", t.cardHover);
            t.border = color(p, "border", t.border);
            t.borderStrong = color(p, "borderStrong", t.borderStrong);
            t.primary = color(p, "primary", t.primary);
            t.secondary = color(p, "secondary", t.secondary);
            t.accent = color(p, "accent", t.accent);
            t.indigo = color(p, "indigo", t.indigo);
            t.text = color(p, "text", t.text);
            t.textSecondary = color(p, "textSecondary", t.textSecondary);
            t.textDisabled = color(p, "textDisabled", t.textDisabled);
            t.success = color(p, "success", t.success);
            t.error = color(p, "error", t.error);
            t.switchOff = color(p, "switchOff", t.switchOff);
            t.knob = color(p, "knob", t.knob);
            t.shadow = color(p, "shadow", t.shadow);
            t.radius = Integer.parseInt(p.getProperty("radius", String.valueOf(t.radius)).trim());
        } catch (Exception ignored) {
            // malformed theme file: keep the defaults
        } finally {
            try { in.close(); } catch (Exception ignored) { }
        }
        return t;
    }

    static int color(Properties p, String key, int def) {
        String v = p.getProperty(key);
        if (v == null) return def;
        v = v.trim();
        if (v.startsWith("#")) v = v.substring(1);
        if (v.startsWith("0x") || v.startsWith("0X")) v = v.substring(2);
        long l = Long.parseLong(v, 16);
        if (v.length() <= 6) l |= 0xFF000000L;
        return (int) l;
    }

    // ---- color math ---------------------------------------------------------------------------

    public static int alpha(int argb, float a) {
        int al = Math.round(((argb >>> 24) & 0xFF) * Math.max(0f, Math.min(1f, a)));
        return (al << 24) | (argb & 0xFFFFFF);
    }

    public static int withAlpha(int argb, int alpha) { return (Math.max(0, Math.min(255, alpha)) << 24) | (argb & 0xFFFFFF); }

    public static int mix(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int aa = (a >>> 24) & 0xFF, ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int ba = (b >>> 24) & 0xFF, br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        return (Math.round(aa + (ba - aa) * t) << 24) | (Math.round(ar + (br - ar) * t) << 16)
                | (Math.round(ag + (bg - ag) * t) << 8) | Math.round(ab + (bb - ab) * t);
    }
}
