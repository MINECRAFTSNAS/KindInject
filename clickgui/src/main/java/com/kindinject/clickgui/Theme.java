package com.kindinject.clickgui;

import java.io.InputStream;
import java.util.Properties;

/** Shared visual constants. Loaded from /themes/dark.properties when present on the class path. */
public final class Theme {
    public int background = 0xF0141519;
    public int header = 0xFF1B1D23;
    public int panel = 0xFF1F2128;
    public int row = 0xFF23262E;
    public int rowHover = 0xFF2C3039;
    public int accent = 0xFF7C5CFF;
    public int accentDim = 0xFF4B3A99;
    public int text = 0xFFE8E9ED;
    public int textDim = 0xFF8A8F9C;
    public int switchOff = 0xFF3A3E49;
    public int knob = 0xFFFFFFFF;
    public int shadow = 0x40000000;
    public int radius = 4;
    public int width = 300;
    public int height = 214;

    public static Theme load() {
        Theme t = new Theme();
        InputStream in = Theme.class.getResourceAsStream("/themes/dark.properties");
        if (in == null) return t;
        try {
            Properties p = new Properties();
            p.load(in);
            t.background = color(p, "background", t.background);
            t.header = color(p, "header", t.header);
            t.panel = color(p, "panel", t.panel);
            t.row = color(p, "row", t.row);
            t.rowHover = color(p, "rowHover", t.rowHover);
            t.accent = color(p, "accent", t.accent);
            t.accentDim = color(p, "accentDim", t.accentDim);
            t.text = color(p, "text", t.text);
            t.textDim = color(p, "textDim", t.textDim);
            t.switchOff = color(p, "switchOff", t.switchOff);
            t.knob = color(p, "knob", t.knob);
            t.shadow = color(p, "shadow", t.shadow);
            t.radius = Integer.parseInt(p.getProperty("radius", String.valueOf(t.radius)));
        } catch (Exception ignored) {
            // malformed theme: keep defaults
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
}
