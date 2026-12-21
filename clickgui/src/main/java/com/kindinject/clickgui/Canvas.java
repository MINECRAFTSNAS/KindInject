package com.kindinject.clickgui;

import java.util.ArrayDeque;

/**
 * Drawing helpers on top of a version {@link GuiRenderer}: global opacity (open / close and
 * content fades), software clipping (scroll areas, so no GL scissor state is touched), rounded
 * shapes, gradients, outlines, soft shadows, pixel icons and text utilities. Everything is made of
 * axis aligned rectangles, which both render pipelines draw reliably.
 */
public final class Canvas {
    private GuiRenderer r;
    private float alpha = 1f;
    private final ArrayDeque<int[]> clips = new ArrayDeque<int[]>();
    private int cx1 = Integer.MIN_VALUE / 2, cy1 = Integer.MIN_VALUE / 2, cx2 = Integer.MAX_VALUE / 2, cy2 = Integer.MAX_VALUE / 2;
    private int calls;

    public Canvas bind(GuiRenderer renderer) {
        this.r = renderer;
        this.alpha = 1f;
        clips.clear();
        cx1 = cy1 = Integer.MIN_VALUE / 2;
        cx2 = cy2 = Integer.MAX_VALUE / 2;
        calls = 0;
        return this;
    }

    public GuiRenderer renderer() { return r; }
    public int drawCalls() { return calls; }
    public int width() { return r.screenWidth(); }
    public int height() { return r.screenHeight(); }
    public int fontHeight() { return r.fontHeight(); }
    public int textWidth(String s) { return s == null || s.isEmpty() ? 0 : r.textWidth(s); }

    public float alpha() { return alpha; }
    public float setAlpha(float a) { float old = alpha; alpha = Math.max(0f, Math.min(1f, a)); return old; }

    // ---- clipping --------------------------------------------------------------------------

    public void pushClip(int x1, int y1, int x2, int y2) {
        clips.push(new int[] { cx1, cy1, cx2, cy2 });
        cx1 = Math.max(cx1, x1); cy1 = Math.max(cy1, y1);
        cx2 = Math.min(cx2, x2); cy2 = Math.min(cy2, y2);
    }

    public void popClip() {
        int[] c = clips.pop();
        cx1 = c[0]; cy1 = c[1]; cx2 = c[2]; cy2 = c[3];
    }

    public boolean visible(int x1, int y1, int x2, int y2) { return x2 > cx1 && x1 < cx2 && y2 > cy1 && y1 < cy2; }

    /** The part of a rectangle inside the current clip, or null. */
    public int[] intersect(int x1, int y1, int x2, int y2) {
        int a1 = Math.max(x1, cx1), b1 = Math.max(y1, cy1), a2 = Math.min(x2, cx2), b2 = Math.min(y2, cy2);
        return a2 <= a1 || b2 <= b1 ? null : new int[] { a1, b1, a2, b2 };
    }

    public boolean inClip(double x, double y) { return x >= cx1 && x < cx2 && y >= cy1 && y < cy2; }

    // ---- primitives --------------------------------------------------------------------------

    public void rect(int x1, int y1, int x2, int y2, int argb) {
        int a1 = Math.max(x1, cx1), b1 = Math.max(y1, cy1), a2 = Math.min(x2, cx2), b2 = Math.min(y2, cy2);
        if (a2 <= a1 || b2 <= b1) return;
        int c = Theme.alpha(argb, alpha);
        if ((c >>> 24) == 0) return;
        calls++;
        r.rect(a1, b1, a2, b2, c);
    }

    public void gradientV(int x1, int y1, int x2, int y2, int top, int bottom) {
        int a1 = Math.max(x1, cx1), a2 = Math.min(x2, cx2), b1 = Math.max(y1, cy1), b2 = Math.min(y2, cy2);
        if (a2 <= a1 || b2 <= b1) return;
        float h = y2 - y1;
        int t = Theme.mix(top, bottom, (b1 - y1) / h), b = Theme.mix(top, bottom, (b2 - y1) / h);
        calls++;
        r.gradient(a1, b1, a2, b2, Theme.alpha(t, alpha), Theme.alpha(b, alpha));
    }

    /** Horizontal gradient as narrow vertical strips. */
    public void gradientH(int x1, int y1, int x2, int y2, int left, int right) {
        int w = x2 - x1;
        if (w <= 0) return;
        int step = Math.max(1, w / 48);
        for (int x = x1; x < x2; x += step) {
            int xe = Math.min(x2, x + step);
            rect(x, y1, xe, y2, Theme.mix(left, right, (x + xe) / 2f - x1 == 0 ? 0 : ((x + xe) / 2f - x1) / w));
        }
    }

    /** Inset of a rounded corner at row {@code i} (0 = outermost row). */
    static int inset(int radius, int i) {
        double dy = radius - i - 0.5;
        return (int) Math.round(radius - Math.sqrt(Math.max(0, radius * radius - dy * dy)));
    }

    public void round(int x1, int y1, int x2, int y2, int radius, int argb) {
        int w = x2 - x1, h = y2 - y1;
        if (w <= 0 || h <= 0) return;
        radius = Math.max(0, Math.min(radius, Math.min(w, h) / 2));
        if (radius == 0) { rect(x1, y1, x2, y2, argb); return; }
        rect(x1, y1 + radius, x2, y2 - radius, argb);
        for (int i = 0; i < radius; i++) {
            int in = inset(radius, i);
            rect(x1 + in, y1 + i, x2 - in, y1 + i + 1, argb);
            rect(x1 + in, y2 - i - 1, x2 - in, y2 - i, argb);
        }
    }

    /** Rounded rectangle with only the left (or only the right) corners rounded. */
    public void roundSide(int x1, int y1, int x2, int y2, int radius, int argb, boolean left) {
        int w = x2 - x1, h = y2 - y1;
        if (w <= 0 || h <= 0) return;
        radius = Math.max(0, Math.min(radius, Math.min(w, h) / 2));
        rect(x1, y1 + radius, x2, y2 - radius, argb);
        for (int i = 0; i < radius; i++) {
            int in = inset(radius, i);
            int a = left ? x1 + in : x1, b = left ? x2 : x2 - in;
            rect(a, y1 + i, b, y1 + i + 1, argb);
            rect(a, y2 - i - 1, b, y2 - i, argb);
        }
    }

    /** Rounded rectangle filled with a horizontal gradient. */
    public void roundGradientH(int x1, int y1, int x2, int y2, int radius, int left, int right) {
        int w = x2 - x1, h = y2 - y1;
        if (w <= 0 || h <= 0) return;
        radius = Math.max(0, Math.min(radius, Math.min(w, h) / 2));
        int step = Math.max(1, w / 40);
        int x = x1;
        while (x < x2) {
            int dl = x - x1, dr = x2 - 1 - x;
            boolean corner = dl < radius || dr < radius;
            int sw = corner ? 1 : Math.min(step, Math.max(1, (x2 - radius) - x));
            int xe = Math.min(x2, x + sw);
            int in = 0;
            if (dl < radius) in = cornerInset(radius, dl);
            else if (dr < radius) in = cornerInset(radius, dr);
            float t = ((x + xe) / 2f - x1) / w;
            rect(x, y1 + in, xe, y2 - in, Theme.mix(left, right, t));
            x = xe;
        }
    }

    /** Vertical inset of column {@code d} (0 = outermost) of a rounded corner. */
    static int cornerInset(int radius, int d) {
        double dx = radius - d - 0.5;
        return (int) Math.round(radius - Math.sqrt(Math.max(0, radius * radius - dx * dx)));
    }

    /** One pixel rounded border. */
    public void outline(int x1, int y1, int x2, int y2, int radius, int argb) {
        int w = x2 - x1, h = y2 - y1;
        if (w <= 2 || h <= 2) return;
        radius = Math.max(1, Math.min(radius, Math.min(w, h) / 2));
        rect(x1 + radius, y1, x2 - radius, y1 + 1, argb);
        rect(x1 + radius, y2 - 1, x2 - radius, y2, argb);
        rect(x1, y1 + radius, x1 + 1, y2 - radius, argb);
        rect(x2 - 1, y1 + radius, x2, y2 - radius, argb);
        int ri = radius - 1;
        for (int i = 0; i < radius; i++) {
            int o = inset(radius, i);
            int n = i == 0 ? radius : (ri <= 0 ? 1 : inset(ri, Math.min(ri - 1, i - 1)) + 1);
            n = Math.max(n, o + 1);
            n = Math.min(n, radius);
            rect(x1 + o, y1 + i, x1 + n, y1 + i + 1, argb);
            rect(x2 - n, y1 + i, x2 - o, y1 + i + 1, argb);
            rect(x1 + o, y2 - i - 1, x1 + n, y2 - i, argb);
            rect(x2 - n, y2 - i - 1, x2 - o, y2 - i, argb);
        }
    }

    /** Soft shadow: stacked translucent rounded rectangles that fade outwards. */
    public void shadow(int x1, int y1, int x2, int y2, int radius, int size, int argb) {
        int base = (argb >>> 24) & 0xFF;
        for (int i = size; i >= 1; i--) {
            float f = 1f - i / (float) (size + 1);
            int a = Math.round(base * f * f / size * 2.2f);
            round(x1 - i, y1 - i + 2, x2 + i, y2 + i + 2, radius + i, Theme.withAlpha(argb, a));
        }
    }

    /** Subtle colored glow around a shape. */
    public void glow(int x1, int y1, int x2, int y2, int radius, int size, int argb) {
        int base = (argb >>> 24) & 0xFF;
        for (int i = size; i >= 1; i--) {
            float f = 1f - i / (float) (size + 1);
            round(x1 - i, y1 - i, x2 + i, y2 + i, radius + i, Theme.withAlpha(argb, Math.round(base * f * f / size * 1.8f)));
        }
    }

    public void circle(int cx, int cy, int radius, int argb) {
        round(cx - radius, cy - radius, cx + radius, cy + radius, radius, argb);
    }

    // ---- text --------------------------------------------------------------------------------

    public void text(String s, int x, int y, int argb, boolean shadow) {
        if (s == null || s.isEmpty()) return;
        int c = Theme.alpha(argb, alpha);
        // 1.8.9's FontRenderer treats alpha < 4 as opaque: never send nearly invisible text
        if (((c >>> 24) & 0xFF) < 12) return;
        int fh = r.fontHeight();
        if (y < cy1 || y + fh - 1 > cy2) return;
        if (x < cx1 || x + textWidth(s) > cx2 + 1) return;
        calls++;
        r.text(s, x, y, c, shadow);
    }

    public void textCentered(String s, int cx, int y, int argb, boolean shadow) {
        text(s, cx - textWidth(s) / 2, y, argb, shadow);
    }

    public void textRight(String s, int right, int y, int argb, boolean shadow) {
        text(s, right - textWidth(s), y, argb, shadow);
    }

    /** Text drawn at {@code scale} (falls back to normal size when the renderer cannot scale). */
    public void textScaled(String s, int x, int y, float scale, int argb, boolean shadow) {
        if (!r.supportsTransform() || scale == 1f) { text(s, x, y, argb, shadow); return; }
        int c = Theme.alpha(argb, alpha);
        if (((c >>> 24) & 0xFF) < 12) return;
        int w = Math.round(textWidth(s) * scale), h = Math.round(r.fontHeight() * scale);
        if (x < cx1 || y < cy1 || x + w > cx2 + 1 || y + h > cy2 + 1) return;
        calls++;
        r.pushTransform(x, y, scale);
        try { r.text(s, 0, 0, c, shadow); } finally { r.popTransform(); }
    }

    public int scaledWidth(String s, float scale) {
        return r.supportsTransform() ? Math.round(textWidth(s) * scale) : textWidth(s);
    }

    /** Cuts {@code s} to fit {@code max} units, adding "..." when shortened. */
    public String ellipsize(String s, int max) {
        if (s == null) return "";
        if (textWidth(s) <= max) return s;
        String dots = "...";
        int dw = textWidth(dots);
        if (dw > max) return "";
        int lo = 0, hi = s.length();
        while (lo < hi) {
            int mid = (lo + hi + 1) / 2;
            if (textWidth(s.substring(0, mid)) + dw <= max) lo = mid; else hi = mid - 1;
        }
        return s.substring(0, lo).trim() + dots;
    }

    // ---- icons ------------------------------------------------------------------------------

    public void icon(String id, int x, int y, int px, int argb) { Icons.draw(this, id, x, y, px, argb); }
}
