package com.kindinject.clickgui;

/** Shape helpers built only from axis aligned rectangles (works on both render pipelines). */
public final class Draw {
    private Draw() {}

    /** Rounded rectangle approximated with stepped rows at the corners. */
    public static void roundRect(GuiRenderer r, int x1, int y1, int x2, int y2, int radius, int argb) {
        int w = x2 - x1, h = y2 - y1;
        if (w <= 0 || h <= 0) return;
        radius = Math.max(0, Math.min(radius, Math.min(w, h) / 2));
        if (radius == 0) { r.rect(x1, y1, x2, y2, argb); return; }
        r.rect(x1, y1 + radius, x2, y2 - radius, argb);
        for (int i = 0; i < radius; i++) {
            double dy = radius - i - 0.5;
            int inset = (int) Math.round(radius - Math.sqrt(Math.max(0, radius * radius - dy * dy)));
            r.rect(x1 + inset, y1 + i, x2 - inset, y1 + i + 1, argb);
            r.rect(x1 + inset, y2 - i - 1, x2 - inset, y2 - i, argb);
        }
    }

    /** Soft drop shadow made of a few translucent expanding round rects. */
    public static void shadow(GuiRenderer r, int x1, int y1, int x2, int y2, int radius, int argb) {
        int baseAlpha = (argb >>> 24) & 0xFF;
        int rgb = argb & 0xFFFFFF;
        for (int i = 4; i >= 1; i--) {
            int a = baseAlpha / (i + 1);
            roundRect(r, x1 - i, y1 - i + 2, x2 + i, y2 + i + 2, radius + i, (a << 24) | rgb);
        }
    }

    public static int mix(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int aa = (a >>> 24) & 0xFF, ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int ba = (b >>> 24) & 0xFF, br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        return ((int) (aa + (ba - aa) * t) << 24) | ((int) (ar + (br - ar) * t) << 16)
                | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }

    public static boolean inside(double mx, double my, int x1, int y1, int x2, int y2) {
        return mx >= x1 && mx < x2 && my >= y1 && my < y2;
    }
}
